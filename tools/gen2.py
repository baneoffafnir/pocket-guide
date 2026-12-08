#!/usr/bin/env python3
"""Builds assets/data/gen2.de.json and gen2.en.json: every fact of Gold, Silver and Crystal the app shows.

The same shape as gen1.*.json and frlg.*.json (see tools/gen1.py, tools/frlg.py), so the app reads all packs the same
way. Facts come from pret's disassemblies: pokegold (Gold and Silver, `IF DEF(_GOLD)` / `ELIF DEF(_SILVER)` filtered
per version) and pokecrystal (Crystal): stats, types, learnsets, egg moves, evolutions, wild Pokémon by time of day,
fishing, Headbutt trees, trainers, items, marts, maps. German names and Pokédex texts come from PokeAPI, the
hand-written parts (walkthrough, tips, edition differences, gifts) from content/gen2/. Graphics, music and cries are
NOT put into the app: it loads them at runtime from the same pret archives.

    python3 -I tools/gen2.py <cache dir> <project dir>
"""
import json
import os
import re
import sys
import tarfile

sys.dont_write_bytecode = True   # no __pycache__ in tools/
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen1 as g1   # noqa: E402  (shared helpers: downloads, PokeAPI, text cleanup, guide parser)

PRET = {"gs": ("pokegold", "5141f8d2348550609e7a9d181fb4c82007254805"),
        "c": ("pokecrystal", "96e5274b540c3b7f82be6622c18b6c419ea81f72")}
# game id -> (side, the version symbol pokegold builds it with)
VERSIONS = {"gold": ("gs", "_GOLD"), "silver": ("gs", "_SILVER"), "crystal": ("c", "_CRYSTAL")}
CACHE, ROOT = sys.argv[1], sys.argv[2]
DE, EN = "6", "9"
LANG = "de"
CSVS = g1.CSVS + ["locations", "location_names", "pokemon_species"]
DEX_VERSION = {"gold": "4", "silver": "5", "crystal": "6"}


def T(de, en):
    return de if LANG == "de" else en


def key(c):
    return re.sub(r"[^a-z0-9]", "", c.lower())


def pret_tree(side):
    repo, sha = PRET[side]
    tgz = g1.fetch(f"https://codeload.github.com/pret/{repo}/tar.gz/{sha}", f"{CACHE}/{repo}-{sha}.tar.gz")
    files = {}
    with tarfile.open(tgz) as t:
        for m in t.getmembers():
            if m.isfile() and m.name.endswith(".asm"):
                files[m.name.split("/", 1)[1]] = t.extractfile(m).read().decode("utf-8", "replace")
    return files


def asm_filter(text, version):
    """Keeps what one version assembles: `IF DEF(_GOLD)` / `ELIF DEF(_SILVER)` / `ELSE` / `ENDC` blocks (rgbds,
    any case). Conditionals on other things (macro arguments, debug builds) stay as they are, with all their lines."""
    keep, stack = [], []
    for l in text.split("\n"):
        s = l.strip()
        low = s.lower()
        m = re.match(r"(if|elif)\s+(.*?)\s*(;.*)?$", low)
        version_cond = m and re.search(r"def\(_\w+\)", m.group(2))
        if m and m.group(1) == "if":
            if version_cond:
                want = version.lower() in re.findall(r"def\((_\w+)\)", m.group(2)) and "!def" not in m.group(2)
                stack.append(["v", want, want])
            else:
                stack.append(["o"])
                keep.append(l)
            continue
        if m and m.group(1) == "elif" and stack:
            if stack[-1][0] == "v":
                want = not stack[-1][2] and version.lower() in re.findall(r"def\((_\w+)\)", m.group(2))
                stack[-1][1] = want
                stack[-1][2] = stack[-1][2] or want
            else:
                keep.append(l)
            continue
        if re.match(r"else\b", low) and stack:
            if stack[-1][0] == "v":
                stack[-1][1] = not stack[-1][2]
            else:
                keep.append(l)
            continue
        if re.match(r"endc\b", low) and stack:
            if stack.pop()[0] == "o":
                keep.append(l)
            continue
        if all(x[0] == "o" or x[1] for x in stack):
            keep.append(l)
    return "\n".join(keep)


def checkver(text, version):
    """Gold/Silver scripts that branch at run time: `checkver` / `iftrue .Label` runs .Label in Silver and the lines
    after it in Gold. Keeps the branch of one version (each branch runs up to the next label)."""
    m = re.search(r"\bcheckver\s*\n\s*iftrue (\.\w+)", text)
    if not m:
        return text
    lines, out, skip = text.split("\n"), [], False
    label = m.group(1)
    after = False
    for l in lines:
        is_label = re.match(r"^\.?\w+:", l) is not None
        if is_label:
            skip = version == "_GOLD" and l.startswith(label + ":")
            after = False
        if re.match(r"\s*iftrue " + re.escape(label) + r"\s*$", l) and version == "_SILVER":
            after = True
            out.append(l)
            continue
        if skip or after:
            continue
        out.append(l)
    return checkver("\n".join(out).replace("checkver", "checkver_done", 1), version).replace("checkver_done", "checkver")


def filtered(tree, version):
    return {p: asm_filter(t, version) if "DEF(_" in t or "def(_" in t else t for p, t in tree.items()}


def code(text):
    """Lines without comments."""
    return [l.split(";")[0].rstrip() for l in text.split("\n")]


def args(s):
    return [a.strip() for a in s.split(",")]


def num(s):
    s = s.strip()
    if s.startswith("$"):
        return int(s[1:], 16)
    m = re.match(r"(\d+)\s*percent(\s*\+\s*(\d+))?", s)
    if m:   # rgbds `percent`: \1 * $ff / 100
        return int(m.group(1)) * 255 // 100 + (int(m.group(3)) if m.group(3) else 0)
    return int(s)


def labels(text):
    """{label: body} for `Label:` / `Label::` sections of an asm file."""
    out, cur = {}, None
    for l in text.split("\n"):
        m = re.match(r"^\.?(\w+):{1,2}\s*(;.*)?$", l)
        if m and not l.startswith(("\t", " ")):
            cur = m.group(1)
            out[cur] = []
            continue
        if cur:
            out[cur].append(l)
    return {k: "\n".join(v) for k, v in out.items()}


TYPE_OF = {"PSYCHIC_TYPE": "psychic", "CURSE_TYPE": "mystery"}
GROWTH = {"GROWTH_MEDIUM_FAST": ("Mittelschnell", "Medium Fast"), "GROWTH_SLIGHTLY_FAST": ("Etwas schnell", "Slightly Fast"),
          "GROWTH_SLIGHTLY_SLOW": ("Etwas langsam", "Slightly Slow"), "GROWTH_MEDIUM_SLOW": ("Mittellangsam", "Medium Slow"),
          "GROWTH_FAST": ("Schnell", "Fast"), "GROWTH_SLOW": ("Langsam", "Slow")}
GENDER = {"GENDER_F0": 0, "GENDER_F12_5": 12.5, "GENDER_F25": 25, "GENDER_F50": 50, "GENDER_F75": 75, "GENDER_F100": 100, "GENDER_UNKNOWN": -1}
EGG = {"EGG_MONSTER": "Monster", "EGG_WATER_1": "Water 1", "EGG_BUG": "Bug", "EGG_FLYING": "Flying", "EGG_GROUND": "Field",
       "EGG_FAIRY": "Fairy", "EGG_PLANT": "Grass", "EGG_HUMANSHAPE": "Human Like", "EGG_WATER_3": "Water 3", "EGG_MINERAL": "Mineral",
       "EGG_INDETERMINATE": "Amorphous", "EGG_WATER_2": "Water 2", "EGG_DITTO": "Ditto", "EGG_DRAGON": "Dragon", "EGG_NONE": "Undiscovered"}
TYPES = ["normal", "fighting", "flying", "poison", "ground", "rock", "bug", "ghost", "steel", "fire", "water", "grass",
         "electric", "psychic", "ice", "dragon", "dark"]

# Item names PokeAPI does not have (or has only in later spellings), German and English as the games print them.
ITEM_NAME = {"PSNCUREBERRY": ("Ggngiftbeere", "PSNCureBerry"), "PRZCUREBERRY": ("Antiparbeere", "PRZCureBerry"),
             "BURNT_BERRY": ("Brandbeere", "Burnt Berry"), "ICE_BERRY": ("Eisbeere", "Ice Berry"), "BITTER_BERRY": ("Bitterbeere", "Bitter Berry"),
             "MINT_BERRY": ("Minzbeere", "Mint Berry"), "MIRACLEBERRY": ("Wunderbeere", "MiracleBerry"), "MYSTERYBERRY": ("Rätselbeere", "MysteryBerry"),
             "GOLD_BERRY": ("Goldbeere", "Gold Berry"), "BERRY": ("Beere", "Berry"), "PINK_BOW": ("Rosa Band", "Pink Bow"),
             "POLKADOT_BOW": ("Punkt-Band", "Polkadot Bow"), "BERSERK_GENE": ("Berserk-Gen", "Berserk Gene"),
             "SQUIRTBOTTLE": ("Schiggykanne", "SquirtBottle"),   # checked on PokéWiki
             # PokeAPI has the later games' names; Gold/Silver/Crystal keep Red/Blue's (gen1.py)
             "X_DEFEND": ("X-Abwehr", "X Defend"), "X_SPECIAL": ("X-Spezial", "X Special"), "ITEMFINDER": ("Detektor", "Itemfinder")}
ITEM_SLUG = {"PARLYZ_HEAL": "paralyze-heal", "X_SPECIAL": "x-sp-atk", "X_DEFEND": "x-defense", "EXP_SHARE": "exp-share", "ITEMFINDER": "dowsing-machine",
             "S_S_TICKET": "ss-ticket", "SILVERPOWDER": "silver-powder", "BLACKGLASSES": "black-glasses", "TWISTEDSPOON": "twisted-spoon",
             "NEVERMELTICE": "never-melt-ice", "BRIGHTPOWDER": "bright-powder", "UP_GRADE": "up-grade", "KINGS_ROCK": "kings-rock",
             "POKE_DOLL": "poke-doll", "GUARD_SPEC": "guard-spec", "SQUIRTBOTTLE": "squirt-bottle", "SECRETPOTION": "secret-potion",
             "MAX_ELIXER": "max-elixir", "ELIXER": "elixir", "THUNDERSTONE": "thunder-stone", "SILVER_WING": "silver-wing",
             "RAINBOW_WING": "rainbow-wing", "CLEAR_BELL": "clear-bell", "GS_BALL": "gs-ball", "BLUE_CARD": "blue-card",
             "MYSTERY_EGG": "mystery-egg", "CARD_KEY": "card-key", "BASEMENT_KEY": "basement-key", "LOST_ITEM": "lost-item",
             "MACHINE_PART": "machine-part", "RED_SCALE": "red-scale", "COIN_CASE": "coin-case", "OLD_ROD": "old-rod",
             "GOOD_ROD": "good-rod", "SUPER_ROD": "super-rod", "BERRY_JUICE": "berry-juice", "SACRED_ASH": "sacred-ash",
             "PASS": "pass", "POKEGEAR": "pokegear", "SLOWPOKETAIL": "slowpoke-tail", "LEFTOVERS": "leftovers", "DRAGON_FANG": "dragon-fang",
             "PINK_BOW": "pink-bow", "POLKADOT_BOW": "polkadot-bow", "DRAGON_SCALE": "dragon-scale", "METAL_COAT": "metal-coat",
             "LIGHT_BALL": "light-ball", "LUCKY_PUNCH": "lucky-punch", "METAL_POWDER": "metal-powder", "THICK_CLUB": "thick-club",
             "STICK": "leek", "MOON_STONE": "moon-stone", "FIRE_STONE": "fire-stone", "WATER_STONE": "water-stone", "LEAF_STONE": "leaf-stone",
             "SUN_STONE": "sun-stone", "HP_UP": "hp-up", "PP_UP": "pp-up", "RARE_CANDY": "rare-candy", "TOWN_MAP": "town-map",
             "FLOWER_MAIL": "flower-mail", "SURF_MAIL": "surf-mail", "LITEBLUEMAIL": "light-blue-mail", "PORTRAITMAIL": "portrait-mail",
             "LOVELY_MAIL": "lovely-mail", "EON_MAIL": "eon-mail", "MORPH_MAIL": "morph-mail", "MUSIC_MAIL": "music-mail",
             "MIRAGE_MAIL": "mirage-mail", "BLUESKY_MAIL": "bluesky-mail", "RED_APRICORN": "red-apricorn", "BLU_APRICORN": "blue-apricorn",
             "YLW_APRICORN": "yellow-apricorn", "GRN_APRICORN": "green-apricorn", "WHT_APRICORN": "white-apricorn",
             "BLK_APRICORN": "black-apricorn", "PNK_APRICORN": "pink-apricorn", "FRIEND_BALL": "friend-ball", "HEAVY_BALL": "heavy-ball",
             "LEVEL_BALL": "level-ball", "LOVE_BALL": "love-ball", "LURE_BALL": "lure-ball", "MOON_BALL": "moon-ball", "FAST_BALL": "fast-ball",
             "PARK_BALL": "park-ball", "MIRACLEBERRY": "miracleberry", "MYSTERYBERRY": "mysteryberry", "GOLD_BERRY": "gold-berry",
             "PSNCUREBERRY": "psncureberry", "PRZCUREBERRY": "przcureberry", "BURNT_BERRY": "burnt-berry", "ICE_BERRY": "ice-berry",
             "BITTER_BERRY": "bitter-berry", "MINT_BERRY": "mint-berry", "BERRY": "berry", "X_ACCURACY": "x-accuracy",
             "DIRE_HIT": "dire-hit", "SMOKE_BALL": "smoke-ball", "FOCUS_BAND": "focus-band", "SCOPE_LENS": "scope-lens",
             "QUICK_CLAW": "quick-claw", "AMULET_COIN": "amulet-coin", "CLEANSE_TAG": "cleanse-tag", "LUCKY_EGG": "lucky-egg",
             "EVERSTONE": "everstone", "SOFT_SAND": "soft-sand", "SHARP_BEAK": "sharp-beak", "POISON_BARB": "poison-barb",
             "SPELL_TAG": "spell-tag", "HARD_STONE": "hard-stone", "MIRACLE_SEED": "miracle-seed", "MYSTIC_WATER": "mystic-water",
             "MAGNET": "magnet", "CHARCOAL": "charcoal", "SILK_SCARF": "silk-scarf", "BLACKBELT_I": "black-belt", "TINYMUSHROOM": "tiny-mushroom",
             "BIG_MUSHROOM": "big-mushroom", "BIG_PEARL": "big-pearl", "STARDUST": "stardust", "STAR_PIECE": "star-piece",
             "BRICK_PIECE": "brick-piece", "SQUIRTBOTTLE_": "squirt-bottle"}
# The berries of Gold/Silver/Crystal have no artwork of their own; they show the berry that took their place from
# Ruby/Sapphire on (same effect): PSNCureBerry -> Pecha Berry and so on.
BERRY_ART = {"PSNCUREBERRY": "pecha-berry", "PRZCUREBERRY": "cheri-berry", "BURNT_BERRY": "aspear-berry", "ICE_BERRY": "rawst-berry",
             "BITTER_BERRY": "persim-berry", "MINT_BERRY": "chesto-berry", "MIRACLEBERRY": "lum-berry", "MYSTERYBERRY": "leppa-berry",
             "BERRY": "oran-berry", "GOLD_BERRY": "sitrus-berry"}
EVO_ITEMS = {"MOON_STONE", "FIRE_STONE", "THUNDERSTONE", "WATER_STONE", "LEAF_STONE", "SUN_STONE", "KINGS_ROCK", "METAL_COAT", "DRAGON_SCALE", "UP_GRADE"}
BOOST = {"HP_UP", "PROTEIN", "IRON", "CARBOS", "CALCIUM", "RARE_CANDY", "PP_UP"}
BATTLE = {"X_ATTACK", "X_DEFEND", "X_SPEED", "X_SPECIAL", "X_ACCURACY", "GUARD_SPEC", "DIRE_HIT", "POKE_DOLL"}
FIELD = {"ESCAPE_ROPE", "REPEL", "SUPER_REPEL", "MAX_REPEL", "NUGGET", "PEARL", "BIG_PEARL", "STARDUST", "STAR_PIECE", "TINYMUSHROOM",
         "BIG_MUSHROOM", "SLOWPOKETAIL", "BRICK_PIECE", "RED_APRICORN", "BLU_APRICORN", "YLW_APRICORN", "GRN_APRICORN", "WHT_APRICORN",
         "BLK_APRICORN", "PNK_APRICORN"}
MED_EXTRA = {"BERRY_JUICE", "SACRED_ASH", "MOOMOO_MILK", "RAGECANDYBAR", "ENERGYPOWDER", "ENERGY_ROOT", "HEAL_POWDER", "REVIVAL_HERB",
             "FRESH_WATER", "SODA_POP", "LEMONADE", "ETHER", "MAX_ETHER", "ELIXER", "MAX_ELIXER"}
ITEM_TEXT = {
    "ITEMFINDER": ("Zeigt an, ob in der Nähe ein Item versteckt ist.", "Tells you whether an item is hidden nearby."),
    "BICYCLE": ("Ein faltbares Fahrrad: doppelt so schnell wie zu Fuß.", "A folding bicycle: twice as fast as walking."),
}
# German texts PokeAPI lacks for Gen 2 items (the English ones come from the game's own descriptions).
ITEM_TEXT_DE = {
    "BERSERK_GENE": "Erhöht im Kampf den Angriff stark, verwirrt aber das Pokémon, das es trägt. Wirkt einmal.",
    "PSNCUREBERRY": "Eine Beere zum Tragen: heilt eine Vergiftung.", "PRZCUREBERRY": "Eine Beere zum Tragen: heilt eine Paralyse.",
    "BURNT_BERRY": "Eine Beere zum Tragen: taut ein eingefrorenes Pokémon auf.", "ICE_BERRY": "Eine Beere zum Tragen: heilt eine Verbrennung.",
    "BITTER_BERRY": "Eine Beere zum Tragen: heilt Verwirrung.", "MINT_BERRY": "Eine Beere zum Tragen: weckt ein schlafendes Pokémon.",
    "MYSTERYBERRY": "Eine Beere zum Tragen: füllt 5 AP einer Attacke auf.", "BERRY": "Eine Beere zum Tragen: stellt 10 KP wieder her.",
    "GOLD_BERRY": "Eine Beere zum Tragen: stellt 30 KP wieder her.", "PINK_BOW": "Getragen verstärkt sie Normal-Attacken.",
    "FLOWER_MAIL": "Briefpapier mit Blumenmuster. Ein Pokémon kann den Brief tragen.",
    "SURF_MAIL": "Briefpapier mit Wellenmuster. Ein Pokémon kann den Brief tragen.",
    "LITEBLUEMAIL": "Hellblaues Briefpapier. Ein Pokémon kann den Brief tragen.",
    "PORTRAITMAIL": "Briefpapier mit dem Bild des Pokémon, das den Brief trägt.",
    "LOVELY_MAIL": "Briefpapier mit Herzmuster. Ein Pokémon kann den Brief tragen.",
    "EON_MAIL": "Briefpapier mit Evoli-Motiv. Ein Pokémon kann den Brief tragen.",
}
# Items the games know but no European cartridge hands out: the GS Ball was a Japan-only event.
NOT_IN_EUROPE = {"GS_BALL"}

# What a fixed encounter needs (checked in the map scripts): (species, map) -> (German, English)
STATIC_NOTE = {("LAPRAS", "UNION_CAVE_B2F"): ("Nur freitags", "Fridays only"),
               ("SUDOWOODO", "ROUTE_36"): ("Mit der Schiggykanne gießen", "Water it with the SquirtBottle"),
               ("SNORLAX", "VERMILION_CITY"): ("Mit dem Pokéflöten-Sender im Radio wecken", "Wake it with the Poké Flute channel on the radio"),
               ("GYARADOS", "LAKE_OF_RAGE"): ("Das rote, schillernde Garados", "The red, shiny Gyarados"),
               ("HO_OH", "TIN_TOWER_ROOF"): ("Braucht die Buntschwinge", "Needs the Rainbow Wing"),
               ("LUGIA", "WHIRL_ISLAND_LUGIA_CHAMBER"): ("Braucht den Silberflügel", "Needs the Silver Wing")}

# Trainer classes as the German and English games name them.
CLASS = {"YOUNGSTER": ("Knirps", "Youngster"), "BUG_CATCHER": ("Käfersammler", "Bug Catcher"), "LASS": ("Göre", "Lass"),
         "BIRD_KEEPER": ("Vogelfänger", "Bird Keeper"), "SAILOR": ("Matrose", "Sailor"), "CAMPER": ("Camper", "Camper"),
         "PICNICKER": ("Picknickerin", "Picnicker"), "POKEMANIAC": ("Pokémaniac", "PokéManiac"), "SUPER_NERD": ("Supernerd", "Super Nerd"),
         "HIKER": ("Wanderer", "Hiker"), "BIKER": ("Rowdy", "Biker"), "BURGLAR": ("Dieb", "Burglar"), "FIREBREATHER": ("Feuerspucker", "Firebreather"),
         "JUGGLER": ("Jongleur", "Juggler"), "BLACKBELT_T": ("Schwarzgurt", "Blackbelt"), "PSYCHIC_T": ("Psycho", "Psychic"),
         "SCHOOLBOY": ("Schulkind", "Schoolboy"), "POKEFANM": ("Pokéfan", "Pokéfan"), "POKEFANF": ("Pokéfan", "Pokéfan"),
         "FISHER": ("Angler", "Fisher"), "SWIMMERM": ("Schwimmer", "Swimmer"), "SWIMMERF": ("Schwimmerin", "Swimmer"),
         "GENTLEMAN": ("Gentleman", "Gentleman"), "BEAUTY": ("Schönheit", "Beauty"), "COOLTRAINERM": ("Ass-Trainer", "Cooltrainer"),
         "COOLTRAINERF": ("Ass-Trainerin", "Cooltrainer"), "SCIENTIST": ("Forscher", "Scientist"), "GRUNTM": ("Rocket-Rüpel", "Rocket Grunt"),
         "GRUNTF": ("Rocket-Rüpel", "Rocket Grunt"), "EXECUTIVEM": ("Rocket-Vorstand", "Rocket Executive"),
         "EXECUTIVEF": ("Rocket-Vorstand", "Rocket Executive"), "SAGE": ("Weiser", "Sage"), "MEDIUM": ("Medium", "Medium"),
         "BOARDER": ("Snowboarder", "Boarder"), "SKIER": ("Skifahrerin", "Skier"), "TEACHER": ("Lehrerin", "Teacher"),
         "GUITARIST": ("Gitarrist", "Guitarist"), "KIMONO_GIRL": ("Kimono-Girl", "Kimono Girl"), "TWINS": ("Zwillinge", "Twins"),
         "OFFICER": ("Polizist", "Officer"), "POKEMON_PROF": ("Pokémon-Prof.", "Pokémon Prof."), "MYSTICALMAN": ("Mystiker", "Mysticalman"),
         "CAL": ("Pokémon-Trainer", "Pokémon Trainer"), "RED": ("Pokémon-Trainer", "Pokémon Trainer"), "BLUE": ("Arenaleiter", "Leader"),
         "RIVAL1": ("Rivale", "Rival"), "RIVAL2": ("Rivale", "Rival"), "CHAMPION": ("Champ", "Champion")}
LEADERS = {"FALKNER": ("Falk", "Falkner"), "BUGSY": ("Kai", "Bugsy"), "WHITNEY": ("Bianka", "Whitney"), "MORTY": ("Jens", "Morty"),
           "CHUCK": ("Hartwig", "Chuck"), "JASMINE": ("Jasmin", "Jasmine"), "PRYCE": ("Norbert", "Pryce"), "CLAIR": ("Sandra", "Clair"),
           "WILL": ("Willi", "Will"), "KOGA": ("Koga", "Koga"), "BRUNO": ("Bruno", "Bruno"), "KAREN": ("Melanie", "Karen"),
           "BROCK": ("Rocko", "Brock"), "MISTY": ("Misty", "Misty"), "LT_SURGE": ("Major Bob", "Lt. Surge"), "ERIKA": ("Erika", "Erika"),
           "JANINE": ("Janina", "Janine"), "SABRINA": ("Sabrina", "Sabrina"), "BLAINE": ("Pyro", "Blaine"), "BLUE": ("Blau", "Blue")}
ELITE = {"WILL", "KOGA", "BRUNO", "KAREN"}

GYMS = [("VIOLET_CITY", "VIOLET_GYM", "FALKNER:FALKNER1", "flying", "Flügelorden", "Zephyr Badge"),
        ("AZALEA_TOWN", "AZALEA_GYM", "BUGSY:BUGSY1", "bug", "Insektorden", "Hive Badge"),
        ("GOLDENROD_CITY", "GOLDENROD_GYM", "WHITNEY:WHITNEY1", "normal", "Basisorden", "Plain Badge"),
        ("ECRUTEAK_CITY", "ECRUTEAK_GYM", "MORTY:MORTY1", "ghost", "Phantomorden", "Fog Badge"),
        ("CIANWOOD_CITY", "CIANWOOD_GYM", "CHUCK:CHUCK1", "fighting", "Faustorden", "Storm Badge"),
        ("OLIVINE_CITY", "OLIVINE_GYM", "JASMINE:JASMINE1", "steel", "Stahlorden", "Mineral Badge"),
        ("MAHOGANY_TOWN", "MAHOGANY_GYM", "PRYCE:PRYCE1", "ice", "Eisorden", "Glacier Badge"),
        ("BLACKTHORN_CITY", "BLACKTHORN_GYM", "CLAIR:CLAIR1", "dragon", "Drachenorden", "Rising Badge")]
KANTO_GYMS = [("PEWTER_CITY", "PEWTER_GYM", "BROCK:BROCK1", "rock", "Felsorden", "Boulder Badge"),
              ("CERULEAN_CITY", "CERULEAN_GYM", "MISTY:MISTY1", "water", "Quellorden", "Cascade Badge"),
              ("VERMILION_CITY", "VERMILION_GYM", "LT_SURGE:LT_SURGE1", "electric", "Donnerorden", "Thunder Badge"),
              ("CELADON_CITY", "CELADON_GYM", "ERIKA:ERIKA1", "grass", "Farborden", "Rainbow Badge"),
              ("FUCHSIA_CITY", "FUCHSIA_GYM", "JANINE:JANINE1", "poison", "Seelenorden", "Soul Badge"),
              ("SAFFRON_CITY", "SAFFRON_GYM", "SABRINA:SABRINA1", "psychic", "Sumpforden", "Marsh Badge"),
              ("CINNABAR_ISLAND", "SEAFOAM_GYM", "BLAINE:BLAINE1", "fire", "Vulkanorden", "Volcano Badge"),
              ("VIRIDIAN_CITY", "VIRIDIAN_GYM", "BLUE:BLUE1", "ground", "Erdorden", "Earth Badge")]

# The rest of a map constant after its place, German and English.
PART = {"POKECENTER_1F": ("Pokémon-Center", "Pokémon Center"), "POKECENTER_2F": ("Pokémon-Center 1. OG", "Pokémon Center 2F"),
        "MART": ("Pokémon-Supermarkt", "Poké Mart"), "GYM": ("Arena", "Gym"), "HOUSE": ("Haus", "House"), "SPEECH_HOUSE": ("Haus", "House"),
        "ELMS_LAB": ("Lindes Labor", "Elm's Lab"), "ELMS_HOUSE": ("Lindes Haus", "Elm's house"), "PLAYERS_HOUSE_1F": ("Dein Haus", "Your house"),
        "PLAYERS_HOUSE_2F": ("Dein Zimmer", "Your room"), "PLAYERS_NEIGHBORS_HOUSE": ("Nachbarhaus", "Neighbor's house"),
        "DEPT_STORE": ("Kaufhaus", "Dept. Store"), "DEPT_STORE_ROOF": ("Kaufhaus, Dach", "Dept. Store roof"),
        "DEPT_STORE_ELEVATOR": ("Kaufhaus, Aufzug", "Dept. Store elevator"), "DEPT_STORE_B1F": ("Kaufhaus, Keller", "Dept. Store basement"),
        "GAME_CORNER": ("Spielhalle", "Game Corner"), "GAME_CORNER_PRIZE_ROOM": ("Preisbörse", "Prize Room"), "RADIO_TOWER": ("Radioturm", "Radio Tower"),
        "UNDERGROUND": ("Untergrund", "Underground"), "BIKE_SHOP": ("Fahrradladen", "Bike Shop"), "FLOWER_SHOP": ("Blumenladen", "Flower Shop"),
        "MAGNET_TRAIN_STATION": ("Magnetzug-Bahnhof", "Magnet Train station"), "DAY_CARE": ("Pension", "Day Care"), "GATE": ("Tor", "Gate"),
        "PORT": ("Hafen", "Port"), "PORT_PASSAGE": ("Hafen, Durchgang", "Port passage"), "LIGHTHOUSE": ("Leuchtturm", "Lighthouse"),
        "CAFE": ("Café", "Café"), "PHARMACY": ("Apotheke", "Pharmacy"), "DANCE_THEATER": ("Tanztheater", "Dance Theater"),
        "TRADE_SPEECH_HOUSE": ("Tauschhaus", "Trade house"), "BERRY_HOUSE": ("Beerenhaus", "Berry house"), "ENTRANCE": ("Eingang", "Entrance"),
        "OUTSIDE": ("", ""), "INSIDE": ("innen", "inside"), "ROOF": ("Dach", "Roof"), "ELEVATOR": ("Aufzug", "Elevator"),
        "BURNED_TOWER": ("Turmruine", "Burned Tower"), "SCHOOL": ("Trainerschule", "Trainer School"), "MUSEUM": ("Museum", "Museum"),
        "LAB": ("Labor", "Lab"), "FAN_CLUB": ("Fanclub", "Fan Club"), "DOJO": ("Dojo", "Dojo"), "MANSION": ("Villa", "Mansion"),
        "NAME_RATER": ("Namensbewerter", "Name Rater"), "HOTEL": ("Hotel", "Hotel"), "REST_HOUSE": ("Rasthaus", "Rest house"),
        "FISHING_HOUSE": ("Haus des Anglers", "Fishing house"), "GOOD_ROD_HOUSE": ("Haus des Anglers", "Fishing house"),
        "POWER_PLANT": ("Kraftwerk", "Power Plant"), "COPYCATS_HOUSE": ("Haus der Nachahmerin", "Copycat's house"),
        "MR_PSYCHICS_HOUSE": ("Haus von Mr. Psycho", "Mr. Psychic's house"), "TOWER": ("Turm", "Tower"), "BOSS_ROOM": ("Raum des Bosses", "Boss room"),
        "HALL_OF_FAME": ("Ruhmeshalle", "Hall of Fame"), "WILLS_ROOM": ("Willis Raum", "Will's room"), "KOGAS_ROOM": ("Kogas Raum", "Koga's room"),
        "BRUNOS_ROOM": ("Brunos Raum", "Bruno's room"), "KARENS_ROOM": ("Melanies Raum", "Karen's room"), "LANCES_ROOM": ("Siegfrieds Raum", "Lance's room"),
        "OAKS_LAB": ("Eichs Labor", "Oak's Lab"), "REDS_HOUSE": ("Rots Haus", "Red's house"), "BLUES_HOUSE": ("Blaus Haus", "Blue's house"),
        "MR_POKEMONS_HOUSE": ("Haus von Mr. Pokémon", "Mr. Pokémon's house"), "POKEMON_FAN_CLUB": ("Pokémon-Fanclub", "Pokémon Fan Club"),
        "MR_FUJIS_HOUSE": ("Mr. Fujis Haus", "Mr. Fuji's house"), "EARLS_POKEMON_ACADEMY": ("Trainerschule", "Earl's Pokémon Academy"),
        "KURTS_HOUSE": ("Kurts Haus", "Kurt's house"), "BILLS_HOUSE": ("Bills Haus", "Bill's house"), "MOVE_DELETERS_HOUSE": ("Attacken-Verlerner", "Move Deleter"),
        "BLACKTHORN_SIDE": ("Seite Ebenholz City", "Blackthorn side"), "MAHOGANY_SIDE": ("Seite Mahagonia City", "Mahogany side"),
        "VIOLET_ENTRANCE": ("Eingang Viola City", "Violet entrance"), "BLACKTHORN_ENTRANCE": ("Eingang Ebenholz City", "Blackthorn entrance"),
        "POKECENTER": ("Pokémon-Center", "Pokémon Center"), "ROOM": ("Raum", "Room"), "ITEM_ROOMS": ("Itemräume", "Item rooms"),
        "ITEM_ROOM": ("Itemraum", "item room"), "WORD_ROOM": ("Inschriftenraum", "word room"), "INNER_CHAMBER": ("Innere Kammer", "Inner chamber"),
        "CAVE": ("Höhle", "Cave"), "BATTLE_ROOM": ("Kampfraum", "Battle room"), "WISE_TRIOS_ROOM": ("Raum der Weisen", "Wise Trio's room"),
        "SWITCH_ROOM_ENTRANCES": ("Schalterraum", "Switch room"), "CHARCOAL_KILN": ("Köhlerei", "Charcoal Kiln"),
        "DRAGON_SHRINE": ("Drachenschrein", "Dragon Shrine"), "FIGHTING_DOJO": ("Kampf-Dojo", "Fighting Dojo"), "SILPH_CO": ("Silph Co.", "Silph Co."),
        "CABINS_SE_SSE_CAPTAINS_CABIN": ("Kabinen und Kapitänskajüte", "Cabins and captain's cabin"),
        "CABINS_NNW_NNE_NE": ("Kabinen Nord", "Cabins north"), "CABINS_SW_SSW_NW": ("Kabinen West", "Cabins west"), "BUG_CONTEST": ("Käferturnier", "Bug-Catching Contest"),
        "TEAM_ROCKET_BASE": ("Team Rocket Versteck", "Team Rocket HQ"),
        "UNDERGROUND_WAREHOUSE": ("Team Rocket Untergrund · Lager", "Underground Warehouse"),
        "UNDERGROUND_SWITCH_ROOM_ENTRANCES": ("Team Rocket Untergrund · Schalterraum", "Underground switch room"),
        "UNDERGROUND_PATH_ENTRANCE": ("Tunnelpfad, Eingang", "Underground Path entrance"), "SQUARE": ("Platz", "Square"), "GIFT_SHOP": ("Andenkenladen", "Gift shop"), "CABINS": ("Kabinen", "Cabins"), "SIDE": ("Seite", "side"),
        "BACK": ("hinten", "back"), "FRONT": ("vorne", "front"), "NORTH": ("Nord", "North"), "SOUTH": ("Süd", "South"),
        "EAST": ("Ost", "East"), "WEST": ("West", "West"), "NW": ("Nordwest", "Northwest"), "NE": ("Nordost", "Northeast"),
        "SW": ("Südwest", "Southwest"), "SE": ("Südost", "Southeast"), "CENTER": ("Mitte", "Center"), "UNDERGROUND_PATH": ("Tunnelpfad", "Underground path"),
        "BARN": ("Stall", "Barn"), "FARMHOUSE": ("Bauernhaus", "Farmhouse"), "SEAFOAM_GYM": ("Arena", "Gym"), "WARDENS_HOME": ("Haus des Wärters", "Warden's home"),
        "RESEARCH_CENTER": ("Forschungszentrum", "Research Center")}
FLOOR = {"1F": ("EG", "1F"), "2F": ("1. OG", "2F"), "3F": ("2. OG", "3F"), "4F": ("3. OG", "4F"), "5F": ("4. OG", "5F"), "6F": ("5. OG", "6F"),
         "7F": ("6. OG", "7F"), "8F": ("7. OG", "8F"), "9F": ("8. OG", "9F"), "10F": ("9. OG", "10F"), "11F": ("10. OG", "11F")}
# Places PokeAPI names differently (or not at all): landmark constant -> PokeAPI identifier or (German, English)
LANDMARK_API = {"SILVER_CAVE": "mt-silver-cave", "TIN_TOWER": "bell-tower", "LIGHTHOUSE": "johto-lighthouse", "ROCKET_BASE": "team-rocket-hq", "FAST_SHIP": "ss-aqua",
                "MT_SILVER": "mt-silver", "UNDERGROUND": "goldenrod-tunnel", "INDIGO_PLATEAU": "indigo-plateau", "VICTORY_ROAD": "kanto-victory-road-2",
                "DIGLETTS_CAVE": "digletts-cave", "MT_MOON": "mt-moon", "ROCK_TUNNEL": "rock-tunnel", "POWER_PLANT": "power-plant",
                "SILPH_CO": "silph-co", "POKEMON_TOWER": "pokemon-tower", "SEAFOAM_ISLANDS": "seafoam-islands"}
LANDMARK_NAME = {"SPECIAL": ("", ""), "SILVER_CAVE": ("Silberberg", "Mt. Silver"), "LAV_RADIO_TOWER": ("Radioturm Lavandia", "Lavender Radio Tower"), "RADIO_TOWER": ("Radioturm", "Radio Tower"), "DARK_CAVE": ("Dunkelhöhle", "Dark Cave"),
                 "KURTS_HOUSE": ("Kurts Haus", "Kurt's house"), "POKEMON_LEAGUE": ("Pokémon-Liga", "Pokémon League"),
                 "DRAGONS_DEN": ("Drachenhöhle", "Dragon's Den"), "BATTLE_TOWER": ("Duellturm", "Battle Tower"),
                 "UNDERGROUND_PATH": ("Tunnelpfad", "Underground Path"),
                 # PokeAPI's English names are the later games' (Bell Tower, Sea Route 40); Gold/Silver/Crystal say these
                 "TIN_TOWER": ("Glockenturm", "Tin Tower"), "POWER_PLANT": ("Kraftwerk", "Power Plant"),
                 **{f"ROUTE_{n}": (f"Route {n}", f"Route {n}") for n in (19, 20, 21, 40, 41)}}

# German Gold/Silver/Crystal Pokédex texts in PokeAPI lost the spaces at the game's line breaks ("Kopfaus",
# "seinemPanzer"). A word that occurs only there is split when it is a known word plus a short function word.
FUN = {"aus", "auf", "und", "in", "im", "mit", "an", "am", "zu", "zum", "zur", "ist", "es", "er", "sie", "der", "die", "das", "den", "dem", "des",
       "sich", "von", "vom", "bei", "nach", "ein", "eine", "einen", "einem", "einer", "als", "so", "wie", "wenn", "um", "über", "unter", "nicht",
       "sehr", "noch", "kann", "wird", "hat", "sind", "für", "seinen", "seinem", "seiner", "sein", "seine", "ihre", "ihren", "ihrem", "ihr",
       "aber", "oder", "nur", "auch", "durch", "ins", "ans"}
PREFIX = {"auf", "ein", "über", "zu", "an", "aus", "um", "vor", "er", "mit", "durch", "unter", "in", "bei", "nach", "von"}
ARTICLE = {"des", "der", "den", "dem", "die", "das"}


def unglue(t, corpus):
    def fix(m):
        w = m.group(0)
        if corpus.get(w, 0) > 1 or len(w) < 5:
            return w
        best, score = None, 0
        for i in range(2, len(w) - 1):
            a, b = w[:i], w[i:]
            if a.lower() not in FUN and b.lower() not in FUN:
                continue
            if b in ("er", "es") and not a.endswith("t") and a.lower() not in FUN:
                continue   # weicher|es: an ending; verfügt|es is two words
            if a.lower() in PREFIX and b[0].islower() and b.lower() not in FUN:
                continue   # auf|wachen, ein|gräbt: a verb with its prefix
            if b in ARTICLE and a[0].islower():
                continue   # stechen|der: an ending, not an article
            if b[0].isupper() and a[-1].isupper():
                continue
            ca, cb = corpus.get(a, 0), corpus.get(b, 0)
            noun = a[0].isupper() and len(a) >= 4 and b.lower() in FUN   # "Blattes" may be rare: a noun before "auf"
            if (ca >= 2 or noun and ca >= 1) and cb >= 2 and ca * cb > score:
                best, score = a + " " + b, ca * cb
        return best or w
    return re.sub(r"[A-Za-zÄÖÜäöüß]+", fix, t)


def dehyphen(t):
    """Line-break hyphens of the Game Boy text ("Tempe-ratur"): a lower-case letter follows the hyphen."""
    return re.sub(r"([a-zäöüß])-\s*([a-zäöüß])", r"\1\2", t)


def main():
    global LANG
    for LANG in ("de", "en"):
        g1.LANG = LANG
        build()


def build():
    trees = {s: pret_tree(s) for s in PRET}
    ver = {v: filtered(trees[s], sym) for v, (s, sym) in VERSIONS.items()}
    cr, gs = trees["c"], ver["gold"]
    api = {n: g1.pokeapi(n) for n in CSVS}
    L = DE if LANG == "de" else EN

    # ---------------------------------------------------------------- PokeAPI lookups
    sp_names = {r["pokemon_species_id"]: r for r in api["pokemon_species_names"] if r["local_language_id"] == L}
    sp_en = {r["pokemon_species_id"]: r for r in api["pokemon_species_names"] if r["local_language_id"] == EN}
    size = {r["species_id"]: r for r in api["pokemon"] if r["id"] == r["species_id"]}
    flavor = {}
    for r in api["pokemon_species_flavor_text"]:
        if r["language_id"] == L:
            for v, vid in DEX_VERSION.items():
                if r["version_id"] == vid:
                    flavor[(r["species_id"], v)] = r["flavor_text"]
    # German Gold/Silver/Crystal texts are missing in PokeAPI for some species: then the closest later one
    flavor_any = {}
    for r in api["pokemon_species_flavor_text"]:
        if r["language_id"] == L:
            vid = int(r["version_id"])
            prev = flavor_any.get(r["species_id"])
            if prev is None or abs(vid - 6) < abs(prev[0] - 6):
                flavor_any[r["species_id"]] = (vid, r["flavor_text"])
    corpus = {}
    for r in api["pokemon_species_flavor_text"]:
        if r["language_id"] == DE:
            for w in re.findall(r"[A-Za-zÄÖÜäöüß]+", dehyphen(r["flavor_text"])):
                corpus[w] = corpus.get(w, 0) + 1
    move_names = {r["move_id"]: r["name"] for r in api["move_names"] if r["local_language_id"] == L}
    move_en = {r["move_id"]: r["name"] for r in api["move_names"] if r["local_language_id"] == EN}
    move_txt = {}
    for r in api["move_flavor_text"]:
        if r["language_id"] == L and not g1.UNUSABLE.search(r["flavor_text"]):
            vg = int(r["version_group_id"])
            rank = 0 if vg in (3, 4) else vg
            prev = move_txt.get(r["move_id"])
            if prev is None or rank < prev[0]:
                move_txt[r["move_id"]] = (rank, r["flavor_text"])
    loc_id = {r["identifier"]: r["id"] for r in api["locations"]}
    loc_name = {}
    for r in api["location_names"]:
        loc_name.setdefault(r["location_id"], {})[r["local_language_id"]] = r["name"]

    # ---------------------------------------------------------------- species
    species = []
    for l in code(cr["constants/pokemon_constants.asm"]):
        m = re.match(r"\s*const\s+(\w+)$", l)
        if m:
            species.append(m.group(1))
        if len(species) == 251:
            break
    const_no = {c: i + 1 for i, c in enumerate(species)}
    if species[0] != "BULBASAUR" or species[250] != "CELEBI":
        raise SystemExit("Artenliste unerwartet: " + species[0] + " … " + species[-1])

    # ---------------------------------------------------------------- moves
    moves, move_by_const = [], {}
    for i, l in enumerate(x for x in code(cr["data/moves/moves.asm"]) if x.strip().startswith("move ")):
        a = args(l.strip()[5:])
        mid = i + 1
        t = a[3]
        mv = {"id": mid, "c": a[0], "name": move_names.get(str(mid), a[0].title()), "en": move_en.get(str(mid), a[0].title()),
              "type": TYPE_OF.get(t, t.lower()), "power": num(a[2]), "acc": num(a[4]), "pp": num(a[5]), "effect": a[1],
              "text": g1.clean(move_txt.get(str(mid), (0, ""))[1])}
        moves.append(mv)
        move_by_const[a[0]] = mv
    if len(moves) != 251:
        raise SystemExit(f"{len(moves)} Attacken statt 251")
    tm_of_move, tm_list, tutor_moves = {}, [], []
    for l in code(cr["constants/item_constants.asm"]):
        m = re.match(r"\s*add_(tm|hm|mt)\s+(\w+)", l)
        if not m:
            continue
        kind, mv = m.group(1), m.group(2)
        if kind == "mt":
            tutor_moves.append(mv)
            continue
        n = sum(1 for x in tm_list if x[0] == kind) + 1
        label = ("TM%02d" if kind == "tm" else T("VM%02d", "HM%02d")) % n
        tm_of_move[mv] = label
        tm_list.append((kind, n, mv, label))
    for mv in moves:
        mv["tmlabel"] = tm_of_move.get(mv["c"], "")
    if len(tm_list) != 57:
        raise SystemExit(f"{len(tm_list)} TMs/VMs statt 57")

    # ---------------------------------------------------------------- items: constants, names, prices
    item_consts = []
    for l in code(cr["constants/item_constants.asm"]):
        m = re.match(r"\s*const\s+(\w+)$", l)
        if m:
            item_consts.append(m.group(1))
        if l.strip().startswith("DEF TM01"):
            break
    item_consts = item_consts[1:]   # NO_ITEM
    attr = [args(l.strip()[len("item_attribute "):]) for l in code(cr["data/items/attributes.asm"]) if l.strip().startswith("item_attribute ")]
    item_attr = {c: {"price": num(a[0]), "held": a[1], "pocket": a[4]} for c, a in zip(item_consts, attr)}
    names_en = re.findall(r'li "([^"]*)"', cr["data/items/names.asm"])
    item_game_en = dict(zip(item_consts, names_en))
    item_names = {r["item_id"]: r["name"] for r in api["item_names"] if r["local_language_id"] == L}
    slug_id = {r["identifier"]: r["id"] for r in api["items"]}

    def item_slug(c):
        if c in ITEM_SLUG:
            return ITEM_SLUG[c]
        s = c.lower().replace("_", "-")
        if s in slug_id:
            return s
        en = item_game_en.get(c, "")
        for ident in slug_id:
            if key(ident) == key(en):
                return ident
        return s

    def item_name(c):
        if c.startswith(("TM_", "HM_")):
            mv = c[3:]
            return f"{tm_of_move.get(mv, c)} {move_by_const[mv]['name']}" if mv in move_by_const else c
        if c in ITEM_NAME:
            return ITEM_NAME[c][0 if LANG == "de" else 1]
        iid = slug_id.get(item_slug(c))
        n = item_names.get(iid) if iid else None
        return n or item_game_en.get(c, c).title()

    # ---------------------------------------------------------------- Pokémon data per side
    def base_stats(tree):
        stems = re.findall(r'base_stats/(\w+)\.asm', tree["data/pokemon/base_stats.asm"])
        out = {}
        for stem in stems:
            dbs, tm, dn = [], [], []
            for l in code(tree[f"data/pokemon/base_stats/{stem}.asm"]):
                s = l.strip()
                if s.startswith("db "):
                    dbs.append(args(s[3:]))
                elif s.startswith("dn "):
                    dn = args(s[3:])
                elif s.startswith("tmhm "):
                    tm = [x for x in args(s[5:]) if x]
            c = dbs[0][0]
            out[c] = {"stats": [num(x) for x in dbs[1]], "types": list(dict.fromkeys(TYPE_OF.get(x, x.lower()) for x in dbs[2])),
                      "catch": num(dbs[3][0]), "exp": num(dbs[4][0]), "items": [x for x in dbs[5] if x != "NO_ITEM"],
                      "gender": dbs[6][0], "hatch": num(dbs[8][0]), "growth": dbs[10][0] if len(dbs) > 10 else dbs[-1][0],
                      "egg": [EGG[x] for x in dict.fromkeys(dn)], "tm": tm}
            g = [d[0] for d in dbs if d[0].startswith("GROWTH_")]
            out[c]["growth"] = g[0]
        return out
    stats = {"gs": base_stats(gs), "c": base_stats(cr)}

    def evos_attacks(tree):
        ptr = re.findall(r"dw (\w+EvosAttacks)", tree["data/pokemon/evos_attacks_pointers.asm"])
        secs = labels(tree["data/pokemon/evos_attacks.asm"])
        evo, learn = {}, {}
        for c, lab in zip(species, ptr):
            body = [args(l.strip()[3:]) for l in code(secs[lab]) if l.strip().startswith("db ")]
            i, ev = 0, []
            while body[i][0] != "0":
                ev.append(body[i]); i += 1
            i += 1
            lm = []
            while body[i][0] != "0":
                lm.append([num(body[i][0]), move_by_const[body[i][1]]["id"]]); i += 1
            evo[c], learn[c] = ev, lm
        return evo, learn
    evo_raw, learn_gs = evos_attacks(gs)
    evo_c, learn_c = evos_attacks(cr)

    def egg_moves(tree):
        ptr = re.findall(r"dw (\w+)", tree["data/pokemon/egg_move_pointers.asm"])
        secs = labels(tree["data/pokemon/egg_moves.asm"])
        out = {}
        for c, lab in zip(species, ptr):
            out[c] = [move_by_const[l.strip()[3:].strip()]["id"] for l in code(secs.get(lab, "")) if l.strip().startswith("db ") and l.strip()[3:].strip() != "-1"]
        return out
    eggs = egg_moves(cr)

    def evo_list(c):
        out = []
        for e in evo_c[c]:
            how, to = e[0], e[-1]
            x = {"to": const_no[to]}
            if how == "EVOLVE_LEVEL":
                x |= {"how": "level", "lv": num(e[1])}
            elif how == "EVOLVE_ITEM":
                x |= {"how": "item", "item": item_name(e[1])}
            elif how == "EVOLVE_TRADE":
                x |= {"how": "trade"} | ({"item": item_name(e[1])} if e[1] != "-1" else {})
            elif how == "EVOLVE_HAPPINESS":
                x |= {"how": "friend", "when": {"TR_MORNDAY": "day", "TR_NITE": "night"}.get(e[1], "")}
            elif how == "EVOLVE_STAT":
                x |= {"how": "level", "lv": num(e[1]), "cond": {"ATK_GT_DEF": "atk>def", "ATK_LT_DEF": "atk<def", "ATK_EQ_DEF": "atk=def"}[e[2]]}
            else:
                raise SystemExit("Unbekannte Entwicklung " + how)
            out.append(x)
        return out

    cries = [args(l.strip()[8:]) for l in code(cr["data/pokemon/cries.asm"]) if l.strip().startswith("mon_cry ")]
    # the cry's header label: CRY_* constants in the order of the Cries table (audio/cry_pointers.asm)
    cry_head = dict(zip(re.findall(r"const (CRY_\w+)", cr["constants/cry_constants.asm"]), re.findall(r"dba (Cry_\w+)", cr["audio/cry_pointers.asm"])))

    # ---------------------------------------------------------------- maps
    def map_tables(tree):
        consts, sizes, group, g = [], {}, {}, 0
        for l in code(tree["constants/map_constants.asm"]):
            if re.match(r"\s*newgroup\b", l):
                g += 1
            m = re.match(r"\s*map_const\s+(\w+),\s*(\d+),\s*(\d+)", l)
            if m:
                consts.append(m.group(1))
                sizes[m.group(1)] = (int(m.group(2)), int(m.group(3)))
                group[m.group(1)] = g
        rows = [args(l.strip()[4:]) for l in code(tree["data/maps/maps.asm"]) if l.strip().startswith("map ")]
        info = {}
        for c, r in zip(consts, rows):
            info[c] = {"label": r[0], "tileset": r[1], "env": r[2], "landmark": r[3].replace("LANDMARK_", ""), "music": r[4],
                       "palette": r[6], "fish": r[7], "w": sizes[c][0], "h": sizes[c][1], "grp": group[c]}
        # several maps share one block file: all labels above an INCBIN point to it
        blk, waiting = {}, []
        for l in code(tree["data/maps/blocks.asm"]):
            m = re.match(r"\s*(\w+)_Blocks:", l)
            if m:
                waiting.append(m.group(1))
            m = re.search(r'INCBIN "([^"]+)"', l)
            if m:
                for lab in waiting:
                    blk[lab] = m.group(1)
                waiting = []
        conn, cur = {}, None
        for l in code(tree["data/maps/attributes.asm"]):
            m = re.match(r"\s*map_attributes\s+(\w+),\s*(\w+)", l)
            if m:
                cur = m.group(2)
                conn[cur] = []
                continue
            m = re.match(r"\s*connection\s+(\w+),\s*(\w+),\s*(\w+),\s*(-?\d+)", l)
            if m and cur:
                conn[cur].append([m.group(3), m.group(1), int(m.group(4))])
        for c, i in info.items():
            i["blk"] = blk.get(i["label"], "")
            i["conn"] = conn.get(c, [])
        return info
    map_info = {"gs": map_tables(gs), "c": map_tables(cr)}
    # a map's MUSIC_* constant as the song the app plays ("C:Music_..." from pokecrystal)
    music_label = dict(zip(re.findall(r"const (MUSIC_\w+)", cr["constants/music_constants.asm"]),
                           re.findall(r"dba (Music_\w+)", cr["audio/music_pointers.asm"])))


    def gfx_tables(tree):
        """Overworld sprite files (and their default colours), trainer pictures per class, roof tiles per map group."""
        files = {}
        for f in ("gfx/sprites.asm", "gfx/pics.asm", "gfx/pics_gold.asm"):
            for lab, path in re.findall(r'^(\w+)::?\s*INCBIN "([^"]+)"', tree.get(f, ""), re.M):
                files[lab] = re.sub(r"\.2bpp(\.lz)?$", ".png", path)
        consts = [c for c in re.findall(r"const (SPRITE_\w+)", tree["constants/sprite_constants.asm"])]
        rows = re.findall(r"overworld_sprite (\w+),\s*\d+,\s*\w+,\s*PAL_OW_(\w+)", tree["data/sprites/sprites.asm"])
        pal_no = {"RED": 0, "BLUE": 1, "GREEN": 2, "BROWN": 3, "PINK": 4, "EMOTE": 5, "TREE": 6, "ROCK": 7, "SILVER": 5}
        sprites = {c: (files.get(lab, ""), pal_no.get(pal, 0)) for c, (lab, pal) in zip(consts[1:], rows)}
        pics = [files.get(lab, "") for lab in re.findall(r"dba_pic (\w+)", tree["data/trainers/pic_pointers.asm"])]
        roofs_txt = tree["data/maps/roofs.asm"]
        names = [re.sub(r"\.2bpp$", "", x).split("/")[-1] for x in re.findall(r'INCBIN "(gfx/tilesets/roofs/[^"]+)"', roofs_txt)]
        rconst = re.findall(r"const (ROOF_\w+)", roofs_txt)
        groups = re.findall(r"^\s*db (-1|ROOF_\w+)", roofs_txt.split("MapGroupRoofs:")[1].split("Roofs:")[0], re.M)
        roofs = {g: names[rconst.index(r)] for g, r in enumerate(groups) if r != "-1"}
        return sprites, pics, roofs
    gfx = {"gs": gfx_tables(gs), "c": gfx_tables(cr)}
    label_map = {side: {i["label"]: c for c, i in mi.items()} for side, mi in map_info.items()}

    landmark_en = {}
    for lab, txt in re.findall(r"^(\w+)Name:\s+db \"([^\"]*)\"", cr["data/maps/landmarks.asm"], re.M):
        landmark_en[key(lab)] = txt.replace("<BSP>", " ").replace("@", "").replace("¯", " ")
    landmark_consts = [m.group(1) for m in re.finditer(r"const LANDMARK_(\w+)", cr["constants/landmark_constants.asm"])]
    landmark_label = re.findall(r"landmark\s+-?\d+,\s*-?\d+,\s*(\w+)Name", cr["data/maps/landmarks.asm"])
    lm_en = {c: landmark_en.get(key(lab), c.replace("_", " ").title()) for c, lab in zip(landmark_consts, landmark_label)}

    def landmark_name(lm):
        if lm in LANDMARK_NAME:
            return LANDMARK_NAME[lm][0 if LANG == "de" else 1]
        ident = lm.lower().replace("_", "-")
        cands = [LANDMARK_API.get(lm, ""), ident, "johto-" + ident, "kanto-" + ident, ident.replace("route-", "johto-route-"),
                 ident.replace("route-", "kanto-route-"), ident.replace("route-", "johto-sea-route-"), ident.replace("route-", "kanto-sea-route-")]
        for cand in cands:
            lid = loc_id.get(cand)
            if lid and loc_name.get(lid, {}).get(L):
                return loc_name[lid][L]
        en = lm_en.get(lm, lm.replace("_", " ").title()).title().replace("'S", "'s").replace("Pokemon", "Pokémon")
        return en

    # landmarks by constant, and the cities by their short name (BLACKTHORN): words inside map constants
    city_short = {lm.rsplit("_", 1)[0]: lm for lm in landmark_consts if lm.endswith(("_CITY", "_TOWN"))}
    city_short.update({"NEW_BARK": "NEW_BARK_TOWN", "CINNABAR": "CINNABAR_ISLAND"})

    def words_name(toks):
        """Map constant words in the language: landmarks and cities by their names, the rest by PART or as written."""
        i_, out, k = (0 if LANG == "de" else 1), [], 0
        while k < len(toks):
            for j in range(len(toks), k, -1):
                seq = "_".join(toks[k:j]).replace("MOUNT_", "MT_")
                if seq in landmark_consts and seq != "SPECIAL":
                    out.append(landmark_name(seq)); k = j; break
                if seq in city_short:
                    out.append(landmark_name(city_short[seq])); k = j; break
                if seq in PART and j - k > 1:
                    out.append(PART[seq][i_]); k = j; break
            else:
                w = toks[k]
                out.append(PART.get(w, (w.title(), w.title()))[i_])
                k += 1
        return " ".join(x for x in out if x)

    def map_name(c, side="c"):
        i = map_info[side].get(c) or map_info["c"].get(c) or map_info["gs"][c]
        lm = i["landmark"]
        base = landmark_name(lm)
        rest = c.replace("MOUNT_", "MT_")
        for pre in sorted({lm, lm.replace("_CITY", ""), lm.replace("_TOWN", ""), lm.replace("_ISLAND", "")} | set(city_short), key=len, reverse=True):
            if rest == pre or rest.startswith(pre + "_"):
                rest = rest[len(pre):].lstrip("_")
                break
        for pre in (lm, lm.rstrip("S")):   # OLIVINE_LIGHTHOUSE_1F in the Lighthouse, WHIRL_ISLAND_... in the Whirl Islands
            if rest == pre or rest.startswith(pre + "_"):
                rest = rest[len(pre):].lstrip("_")
                break
        rest = re.sub(r"_?BETA$", "", rest)
        if not rest:
            return base
        i_ = 0 if LANG == "de" else 1
        toks = rest.split("_")
        floor = next((t for t in toks if re.fullmatch(r"B?\d+F", t)), None)
        toks = [t for t in toks if t != floor]
        rest = "_".join(toks)
        if rest == "POKECENTER" and floor == "1F":
            floor = None
        parts = []
        cham = re.match(r"(\w+?)_(CHAMBER|ITEM_ROOM|WORD_ROOM)$", rest)
        if rest in PART:
            parts.append(PART[rest][i_])
        elif cham and cham.group(1) in const_no:   # the chambers and rooms of the Ruins of Alph, Lugia's chamber
            sp = sp_names[str(const_no[cham.group(1)])]["name"]
            kind = {"CHAMBER": ("Kammer", "chamber")}.get(cham.group(2)) or PART[cham.group(2)]
            parts.append(T(sp + "-" + kind[0], sp + " " + kind[1]))
        elif rest.endswith("HOUSE"):
            parts.append(T("Haus", "House"))
        elif rest.endswith("GATE"):
            parts.append(T("Tor", "Gate"))
        elif rest:
            name = words_name(toks)
            if name != base:
                parts.append(name)
        if floor:
            parts.append(T("UG ", "B") + floor[1:-1] + T("", "F") if floor.startswith("B") else FLOOR.get(floor, (floor, floor))[i_])
        parts = [p for p in parts if p and p != base]
        if c == "UNDERGROUND_PATH":
            return T("Tunnelpfad", "Underground Path")
        return (base + (" · " + " ".join(parts) if parts else "")).lstrip(" ·")

    # ---------------------------------------------------------------- map scripts per version
    def map_texts(v):
        side = VERSIONS[v][0]
        t = ver[v]
        sym = VERSIONS[v][1]
        return {c: checkver(t.get(f"maps/{i['label']}.asm", ""), sym) for c, i in map_info[side].items()}
    scripts = {v: map_texts(v) for v in VERSIONS}

    # ---------------------------------------------------------------- trainers
    def trainer_tables(tree):
        classes, ids = [], {}
        cur = None
        for l in code(tree["constants/trainer_constants.asm"]):
            m = re.match(r"\s*trainerclass\s+(\w+)", l)
            if m:
                cur = m.group(1)
                classes.append(cur)
                ids[cur] = []
                continue
            m = re.match(r"\s*const\s+(\w+)$", l)
            if m and cur:
                ids[cur].append(m.group(1))
        secs = labels(tree["data/trainers/parties.asm"])
        groups = re.findall(r"dw (\w+Group)", tree["data/trainers/party_pointers.asm"])
        parties = {}
        for cls, grp in zip(classes[1:], groups):
            body = code(secs.get(grp, ""))
            cur_t, n = None, 0
            for l in body:
                s = l.strip()
                m = re.match(r'db "([^"]*)",\s*(TRAINERTYPE_\w+)', s)
                if m:
                    tid = ids[cls][n] if n < len(ids[cls]) else f"{cls}_{n + 1}"
                    cur_t = {"name": m.group(1).replace("@", ""), "kind": m.group(2), "team": []}
                    parties[f"{cls}:{tid}"] = cur_t
                    n += 1
                    continue
                if s.startswith("db ") and cur_t is not None:
                    a = args(s[3:])
                    if a[0] == "-1":
                        cur_t = None
                        continue
                    mon = [const_no[a[1]], num(a[0])]
                    extra = {}
                    k = cur_t["kind"]
                    if k in ("TRAINERTYPE_ITEM", "TRAINERTYPE_ITEM_MOVES") and a[2] != "NO_ITEM":
                        extra["item"] = item_name(a[2])
                    if k in ("TRAINERTYPE_MOVES", "TRAINERTYPE_ITEM_MOVES"):
                        mv = a[3:] if k == "TRAINERTYPE_ITEM_MOVES" else a[2:]
                        extra["moves"] = [move_by_const[x]["id"] for x in mv if x != "NO_MOVE"]
                    cur_t["team"].append(mon + ([extra] if extra else []))
        return parties
    parties = {"gs": trainer_tables(gs), "c": trainer_tables(cr)}

    def class_pics(tree, side):
        classes = re.findall(r"^\s*trainerclass\s+(\w+)", tree["constants/trainer_constants.asm"], re.M)
        return {c: gfx[side][1][i - 1] for i, c in enumerate(classes) if 0 < i <= len(gfx[side][1])}
    pics = {"gs": class_pics(gs, "gs"), "c": class_pics(cr, "c")}

    def trainers(v):
        side = VERSIONS[v][0]
        found = {}
        for c, text in scripts[v].items():
            for cls, tid in re.findall(r"(?:trainer|loadtrainer)\s+(\w+),\s*(\w+)", text):
                k = f"{cls}:{tid}"
                if k in parties[side]:
                    found.setdefault(k, [])
                    if c not in found[k]:
                        found[k].append(c)
        out = {}
        for k, maps in found.items():
            cls, tid = k.split(":")
            p = parties[side][k]
            pname = p["name"].title() if p["name"] not in ("?", "") else ""
            boss = cls in LEADERS or cls in ("RIVAL1", "RIVAL2", "CHAMPION", "RED", "EXECUTIVEM", "EXECUTIVEF")
            i = 0 if LANG == "de" else 1
            if cls in LEADERS:
                role = T("Top Vier", "Elite Four") if cls in ELITE else T("Arenaleiter", "Leader")
                name = f"{role} {LEADERS[cls][i]}"
            elif cls == "CHAMPION":
                name = T("Champ Siegfried", "Champion Lance")
            elif cls in ("RIVAL1", "RIVAL2"):
                name = T("Rivale", "Rival")
            elif cls == "RED":
                name = T("Rot", "Red")
            else:
                cn = CLASS.get(cls, (cls.replace("_", " ").title(), cls.replace("_", " ").title()))[i]
                name = cn if LANG == "de" else f"{cn} {pname}".strip()
            out[k] = {"cls": cls, "name": name, "team": p["team"], "where": "", "boss": boss, "maps": maps, "gfx": pics[side].get(cls, "")}
            if LANG == "de" and pname and not boss:
                out[k]["en"] = pname
        return out
    tr = {v: trainers(v) for v in VERSIONS}

    # ---------------------------------------------------------------- wild Pokémon
    locs = {v: {} for v in VERSIONS}

    def add(v, no, e):
        locs[v].setdefault(no, []).append(e)
    grass_p = [30, 30, 20, 10, 5, 4, 1]
    water_p = [60, 30, 10]
    for v in VERSIONS:
        t = ver[v]
        normal = {}
        for f in ("data/wild/johto_grass.asm", "data/wild/kanto_grass.asm"):
            for mp, body in re.findall(r"def_grass_wildmons (\w+)(.*?)end_grass_wildmons", t[f], re.S):
                rows = [args(l.strip()[3:]) for l in code(body) if l.strip().startswith("db ")][1:]
                for ti, time in enumerate(("m", "d", "n")):
                    for slot in range(7):
                        lv, sp = rows[ti * 7 + slot]
                        normal.setdefault(mp, set()).add(sp)
                        add(v, const_no[sp], {"map": mp, "how": "grass", "lv": [num(lv)] * 2, "p": grass_p[slot] / 100, "t": time})
        # swarms: a phone call says where Pokémon gather for a day (Yanma, Dunsparce ...); only the ones the map
        # does not have anyway (the swarm table replaces the whole map table)
        for mp, body in re.findall(r"(?:def_grass_wildmons|map_id) (\w+)(.*?)(?=end_grass_wildmons|map_id|\Z)", t["data/wild/swarm_grass.asm"], re.S):
            rows = [args(l.strip()[3:]) for l in code(body) if l.strip().startswith("db ")][1:]
            for ti, time in enumerate(("m", "d", "n")):
                for slot in range(7):
                    if ti * 7 + slot >= len(rows):
                        continue
                    lv, sp = rows[ti * 7 + slot]
                    if sp in const_no and sp not in normal.get(mp, set()):
                        add(v, const_no[sp], {"map": mp, "how": "swarm", "lv": [num(lv)] * 2, "p": grass_p[slot] / 100, "t": time})
        water_maps = set()
        for f in ("data/wild/johto_water.asm", "data/wild/kanto_water.asm"):
            for mp, body in re.findall(r"def_water_wildmons (\w+)(.*?)end_water_wildmons", t[f], re.S):
                water_maps.add(mp)
                rows = [args(l.strip()[3:]) for l in code(body) if l.strip().startswith("db ")][1:]
                for slot, (lv, sp) in enumerate(rows):
                    add(v, const_no[sp], {"map": mp, "how": "water", "lv": [num(lv)] * 2, "p": water_p[slot] / 100})
        # fishing: each map names its fish group; the tables are cumulative chances out of 255
        fish = t["data/wild/fish.asm"]
        groups = re.findall(r"fishgroup [^,]+,\s*\.(\w+)_Old,\s*\.(\w+)_Good,\s*\.(\w+)_Super", fish)
        group_names = [m.group(1) for m in re.finditer(r"const FISHGROUP_(\w+)", t["constants/map_data_constants.asm"])][1:]
        secs = labels(fish)
        timegroups = [args(l.strip()[3:]) for l in code(secs.get("TimeFishGroups", "")) if l.strip().startswith("db ")]
        fishtables = {}
        for gname, (old, _, _) in zip(group_names, groups):
            fishtables[gname] = {}
            for rod in ("Old", "Good", "Super"):
                rows = [args(l.strip()[3:]) for l in code(secs.get(f"{old}_{rod}", "")) if l.strip().startswith("db ")]
                prev, out = 0, []
                for r in rows:
                    thr = num(r[0])
                    p = (thr - prev) / 255
                    prev = thr
                    if r[1].startswith("time_group"):
                        tg = timegroups[int(r[1].split()[-1])] if r[1].split()[-1].isdigit() else timegroups[num(r[2])]
                        out.append((tg[0], num(tg[1]), p, "dm"))
                        out.append((tg[2], num(tg[3]), p, "n"))
                    else:
                        out.append((r[1], num(r[2]), p, ""))
                fishtables[gname][rod] = out
        side = VERSIONS[v][0]
        for c, i in map_info[side].items():
            g = i["fish"].replace("FISHGROUP_", "")
            if g in ("NONE",) or g not in fishtables or c not in water_maps:
                continue   # every map names a fish group, but only maps with water (where you can surf) have fish
            for rod, how in (("Old", "old"), ("Good", "good"), ("Super", "super")):
                for sp, lv, p, time in fishtables[g][rod]:
                    if sp in const_no:
                        e = {"map": c, "how": how, "lv": [lv, lv], "p": round(p, 3)}
                        if time:
                            e["t"] = time
                        add(v, const_no[sp], e)
        # Headbutt trees (common trees) and Rock Smash
        sets = labels(t["data/wild/treemons.asm"])
        for mp, st in re.findall(r"treemon_map (\w+),\s*TREEMON_SET_(\w+)", t["data/wild/treemon_maps.asm"]):
            body = sets.get("TreeMonSet_" + st.title().replace("_", ""), sets.get("TreeMonSet_" + st.title(), ""))
            rows = [args(l.strip()[3:]) for l in code(body) if l.strip().startswith("db ")]
            common = [r for r in rows if r[0] != "-1"]   # common and rare trees together
            for pc, sp, lv in common:
                add(v, const_no[sp], {"map": mp, "how": "rock" if st == "ROCK" else "headbutt", "lv": [num(lv)] * 2, "p": num(pc) / 100})
        # Bug-Catching Contest in the National Park
        for l in code(t["data/wild/bug_contest_mons.asm"]):
            m = re.match(r"\s*db\s+(\d+),\s*(\w+),\s*(\d+),\s*(\d+)", l)
            if m and m.group(2) in const_no:
                add(v, const_no[m.group(2)], {"map": "NATIONAL_PARK_BUG_CONTEST", "how": "contest", "lv": [int(m.group(3)), int(m.group(4))], "p": int(m.group(1)) / 100})

    # static encounters, gifts, eggs, trades, Game Corner prizes
    trades = {}
    tnames = [m.group(1) for m in re.finditer(r"const NPC_TRADE_(\w+)", cr["constants/npc_trade_constants.asm"])]
    for v in VERSIONS:
        t = ver[v]
        rows = [args(l.strip()[9:]) for l in code(t["data/events/npc_trades.asm"]) if l.strip().startswith("npctrade ")]
        trades[v] = {n: {"give": const_no[r[1]], "get": const_no[r[2]], "nick": r[3].strip('"').title()} for n, r in zip(tnames, rows)}
    for v in VERSIONS:
        for c, text in scripts[v].items():
            if c.startswith("TEAM_ROCKET_BASE") or c == "ROUTE_29":
                continue   # the Rattata of Route 29 is the catching lesson; the Rocket base's "items" are traps
            text = text.replace("loadwildmon CELEBI", "")   # Ilex Forest's Celebi needs the GS Ball, a Japan-only event
            for sp, lv in re.findall(r"loadwildmon (\w+), (\d+)", text):
                if sp in const_no:
                    e = {"map": c, "how": "static", "lv": [int(lv)] * 2}
                    if (sp, c) in STATIC_NOTE:
                        e["note"] = STATIC_NOTE[(sp, c)][0 if LANG == "de" else 1]
                    add(v, const_no[sp], e)
            prize = "GAME_CORNER" in c
            coins = None
            for line in text.split("\n"):
                m = re.search(r"checkcoins (\d+)", line)
                if m:
                    coins = int(m.group(1))
                m = re.search(r"givepoke (\w+), (\d+)", line)
                if m and m.group(1) in const_no:
                    e = {"map": c, "how": "prize" if prize else "gift", "lv": [int(m.group(2))] * 2}
                    if prize and coins:
                        e["coins"] = coins
                    add(v, const_no[m.group(1)], e)
                m = re.search(r"giveegg (\w+)", line)
                if m and m.group(1) in const_no:
                    add(v, const_no[m.group(1)], {"map": c, "how": "egg"})
                m = re.search(r"\btrade NPC_TRADE_(\w+)", line)
                if m and m.group(1) in trades[v]:
                    x = trades[v][m.group(1)]
                    add(v, x["get"], {"map": c, "how": "trade", "give": x["give"], "nick": x["nick"]})
    content = os.path.join(ROOT, "content/gen2")
    gifts = json.load(open(os.path.join(content, "gifts.json"), encoding="utf-8")) if os.path.exists(os.path.join(content, "gifts.json")) else {}
    for v in VERSIONS:
        for g in gifts.get(v, []) + gifts.get("all", []) + (gifts.get("gs", []) if v != "crystal" else []):
            e = {"map": g["map"], "how": g.get("how", "gift")}
            if "lv" in g:
                e["lv"] = [g["lv"], g["lv"]]
            e["note"] = g.get("note" if LANG == "de" else "note_en", g.get("note", ""))
            add(v, g["no"], e)

    # ---------------------------------------------------------------- which Pokémon are there
    pre = {}
    for c in species:
        for e in evo_list(c):
            pre[e["to"]] = const_no[c]
    no_const = {n: c for c, n in const_no.items()}

    def obtainable(v):
        have = {no for no, l in locs[v].items() if any(e["how"] != "event" for e in l)}
        changed = True
        while changed:
            changed = False
            for no in list(have):
                for e in evo_list(no_const[no]):
                    if e["to"] not in have:
                        have.add(e["to"]); changed = True
                # breeding: the first stage hatches from an egg (Day Care on Route 34)
                st = stats[VERSIONS[v][0]][no_const[no]]
                if "Undiscovered" not in st["egg"] or no in pre:
                    root = no
                    while root in pre:
                        root = pre[root]
                        if root not in have:
                            have.add(root); changed = True
        return have
    have = {v: obtainable(v) for v in VERSIONS}

    # ---------------------------------------------------------------- Pokémon entries
    pokemon = []
    for c in species:
        no = const_no[c]
        s = stats["c"][c]
        sg = stats["gs"][c]
        hp, atk, df, spd, spa, sdf = s["stats"]
        sz = size[str(no)]
        dex = {}
        for v in VERSIONS:
            txt = flavor.get((str(no), v)) or flavor_any.get(str(no), (0, ""))[1]
            if LANG == "de":   # a capital inside a word is always a lost space in German ("seinemRücken")
                txt = unglue(re.sub(r"([a-zäöüß])([A-ZÄÖÜ])", r"\1 \2", dehyphen(txt)), corpus).replace(" diees ", " die es ")
                txt = re.sub(r"(\w)-\s+([A-ZÄÖÜ])", r"\1-\2", txt)   # "Vogel- Pokémon" keeps its hyphen
                txt = re.sub(r"([,;!?])(?=[A-Za-zÄÖÜäöüß])", r"\1 ", txt)   # "Bohren,wenn"
            dex[v] = g1.clean(txt)
        p = {"no": no, "name": sp_names[str(no)]["name"], "en": sp_en[str(no)]["name"], "genus": g1.genus(sp_names[str(no)]["genus"]),
             "types": s["types"], "stats": {"hp": hp, "atk": atk, "def": df, "spa": spa, "spd2": sdf, "spd": spd},
             "catch": s["catch"], "exp": s["exp"], "growth": GROWTH[s["growth"]][0 if LANG == "de" else 1],
             "female": GENDER[s["gender"]], "eggGroups": s["egg"], "hatch": s["hatch"],
             "height": int(sz["height"]) / 10, "weight": int(sz["weight"]) / 10, "dex": dex,
             "learn": {"gs": learn_gs[c]}, "tm": {"gs": [tm_of_move[x] for x in sg["tm"] if x in tm_of_move]},
             "egg": eggs[c], "evo": evo_list(c), "cry": [cry_head[cries[no - 1][0]], int(cries[no - 1][1]), int(cries[no - 1][2])],
             "gfx": "unown_a" if c == "UNOWN" else c.lower()}   # the picture folder in pret: gfx/pokemon/<gfx>/
        if learn_c[c] != learn_gs[c]:
            p["learn"]["c"] = learn_c[c]
        tmc = [tm_of_move[x] for x in s["tm"] if x in tm_of_move]
        if tmc != p["tm"]["gs"]:
            p["tm"]["c"] = tmc
        tut = [move_by_const[x]["id"] for x in s["tm"] if x in tutor_moves]
        if tut:
            p["tutor"] = tut
        if s["items"]:
            p["held"] = [item_name(x) for x in dict.fromkeys(s["items"])]
        if no in (151, 251):
            p["event"] = True   # only from official events: Mew, and Celebi (the GS Ball was a Japan-only event)
        pokemon.append(p)
    by_no = {p["no"]: p for p in pokemon}
    for p in pokemon:
        if p["no"] in pre:
            p["from"] = pre[p["no"]]
        if "from" not in p and not any(locs[v].get(p["no"]) for v in VERSIONS) and p["evo"]:
            p["breed"] = sorted({e["to"] for e in p["evo"] if any(locs[v].get(e["to"]) for v in VERSIONS)})

    loc_maps = set()
    for v in VERSIONS:
        for no, entries in locs[v].items():
            merged = {}
            for e in entries:
                k = (e["map"], e["how"], e.get("give"), e.get("coins"))
                if k not in merged:
                    m = merged[k] = dict(e)
                    if "t" in e and "p" in e:
                        m["pt"] = {e["t"]: e["p"]}
                    continue
                m = merged[k]
                if "lv" in e and "lv" in m:
                    m["lv"] = [min(m["lv"][0], e["lv"][0]), max(m["lv"][1], e["lv"][1])]
                if "p" in e:
                    if "t" in e:
                        m.setdefault("pt", {})
                        for tt in e["t"]:
                            m["pt"][tt] = round(m["pt"].get(tt, 0) + e["p"], 4)
                    else:
                        m["p"] = round(m.get("p", 0) + e["p"], 4)
            out = []
            for m in merged.values():
                if "pt" in m:   # by time of day: the best chance, and when it shows up at all
                    pt = {}
                    for tt, pp in m.pop("pt").items():
                        for ch in tt:
                            pt[ch] = round(pt.get(ch, 0) + pp, 4)
                    m["p"] = round(max(pt.values()), 3)
                    times = "".join(ch for ch in "mdn" if pt.get(ch))
                    m.pop("t", None)
                    if times != "mdn":
                        m["t"] = times
                elif "p" in m:
                    m["p"] = round(m["p"], 3)
                    if m.get("t") == "":
                        m.pop("t")
                out.append(m)
                loc_maps.add(m["map"])
            if no in by_no:
                by_no[no].setdefault("loc", {})[v] = out

    # ---------------------------------------------------------------- items: everything the games hand out
    fruit_maps = [re.sub(r"^\s*db\s+\w+\s*;\s*", "", l).strip() for l in cr["data/items/fruit_trees.asm"].split("\n") if re.match(r"\s*db\s+\w+\s*;", l)]
    fruit_items = [re.match(r"\s*db\s+(\w+)", l).group(1) for l in cr["data/items/fruit_trees.asm"].split("\n") if re.match(r"\s*db\s+\w+\s*;", l)]
    fruit = dict(zip(fruit_maps, fruit_items))
    mart_consts = [m.group(1) for m in re.finditer(r"const (MART_\w+)", cr["constants/mart_constants.asm"])]

    def item_sources(v):
        t = ver[v]
        side = VERSIONS[v][0]
        src = {}

        def put(c, how, mp, **kw):
            if c in ("NO_ITEM", "ITEM_FROM_MEM", "USE_SCRIPT_VAR") or (c not in item_attr and not c.startswith(("TM_", "HM_"))):
                return
            e = {"how": how, "map": mp} | kw
            if e not in src.setdefault(c, []):
                src[c].append(e)
        mtables = labels(t["data/items/marts.asm"])
        mlabels = re.findall(r"dw (Mart\w+)", t["data/items/marts.asm"])
        mart_items = {}
        mconsts = [m.group(1) for m in re.finditer(r"const (MART_\w+)", t["constants/mart_constants.asm"])]
        for mc, lab in zip(mconsts, mlabels):
            mart_items[mc] = [l.strip()[3:].strip() for l in code(mtables.get(lab, "")) if l.strip().startswith("db ")][1:]
        for c, text in scripts[v].items():
            prize = "GAME_CORNER" in c
            coins = None
            for line in code(text):
                s = line.strip()
                m = re.match(r"itemball (\w+)", s)
                if m:
                    put(m.group(1), "ball", c)
                m = re.match(r"hiddenitem (\w+)", s)
                if m:
                    put(m.group(1), "hidden", c)
                m = re.match(r"(?:verbose)?giveitem (\w+)", s)
                if m:
                    if prize:
                        put(m.group(1), "prize", c, **({"coins": coins} if coins else {}))
                    else:
                        put(m.group(1), "gift", c)
                m = re.search(r"checkcoins (\d+)", s)
                if m:
                    coins = int(m.group(1))
                m = re.match(r"pokemart \w+,\s*(MART_\w+)", s)
                if m:
                    for it in [x for x in mart_items.get(m.group(1), []) if x != "-1"]:
                        put(it, "mart", c, price=item_attr.get(it, {}).get("price", 0))
                m = re.match(r"fruittree FRUITTREE_(\w+)", s)
                if m and m.group(1) in fruit:
                    put(fruit[m.group(1)], "tree", c)
        return src
    item_src = {v: item_sources(v) for v in VERSIONS}
    hd = {x["path"][:-4] for x in json.load(open(g1.fetch(f"https://api.github.com/repos/PokeAPI/sprites/git/trees/{g1.SPRITES}:sprites/items/dream-world",
                                                           f"{CACHE}/sprites-{g1.SPRITES[:8]}-dream-world.json"), encoding="utf-8"))["tree"]}
    item_txt = {}
    for r in api["item_flavor_text"]:
        if r["language_id"] == L:
            vg = int(r["version_group_id"])
            rank = 0 if vg in (3, 4) else vg
            prev = item_txt.get(r["item_id"])
            if prev is None or rank < prev[0]:
                item_txt[r["item_id"]] = (rank, r["flavor_text"])
    desc_en = {}
    secs = labels(cr["data/items/descriptions.asm"])
    for c, lab in zip(item_consts, re.findall(r"dw (\w+Desc)", cr["data/items/descriptions.asm"])):
        body = " ".join(re.findall(r'"([^"]*)"', secs.get(lab, "")))
        desc_en[c] = g1.clean(body.replace("@", "").replace("#", "Poké"))

    def category(c):
        a = item_attr[c]
        if a["pocket"] == "BALL":
            return "ball"
        if a["pocket"] == "KEY_ITEM":
            return "key"
        if c in EVO_ITEMS:
            return "evo"
        if c in BOOST:
            return "boost"
        if c in BATTLE:
            return "battle"
        if c.endswith("MAIL"):
            return "mail"
        if "BERRY" in c:
            return "berry"
        if c in FIELD:
            return "field"
        if a["held"].startswith("HELD_") and a["held"] not in ("HELD_NONE", "HELD_BERRY") and "HEAL" not in a["held"] and "RESTORE" not in a["held"]:
            return "hold"
        return "med"
    item_list = []
    for c in item_consts + [f"TM_{x[2]}" if x[0] == "tm" else f"HM_{x[2]}" for x in tm_list]:
        where = {v: item_src[v].get(c, []) for v in VERSIONS}
        if not any(where.values()) or c in NOT_IN_EUROPE:
            continue
        if c.startswith(("TM_", "HM_")):
            mvc = c[3:]
            kind, n, _, label = next(x for x in tm_list if x[2] == mvc)
            mv = move_by_const[mvc]
            e = {"c": c, "cat": "tm" if kind == "tm" else "hm", "tm": label, "name": mv["name"], "move": mv["id"], "type": mv["type"], "text": mv["text"]}
            price = 0
        else:
            slug = item_slug(c)
            iid = slug_id.get(slug)
            text = ITEM_TEXT[c][0 if LANG == "de" else 1] if c in ITEM_TEXT else g1.clean(item_txt.get(iid, (0, ""))[1])
            if not text and LANG == "de":
                text = ITEM_TEXT_DE.get(c, "")
            text = text.replace("PokéBALL", "Pokéball").replace("POKéBALL", "Pokéball")
            if not text and LANG == "en":
                text = desc_en.get(c, "")
            art = BERRY_ART.get(c, slug)
            e = {"c": c, "cat": category(c), "name": item_name(c), "img": art, "hd": art in hd, "text": text}
            if not text:
                print("  Item ohne Beschreibung:", c)
            price = item_attr[c]["price"]
        if price and price != 0x9999 and e["cat"] not in ("key", "hm"):
            e["price"] = price
        e["where"] = {v: w for v, w in where.items() if w}
        item_list.append(e)
    cats = ["ball", "med", "battle", "boost", "evo", "berry", "hold", "field", "mail", "key", "hm", "tm"]
    item_list.sort(key=lambda e: (cats.index(e["cat"]), int(e.get("tm", "0")[2:] or 0) if e["cat"] in ("tm", "hm") else 0))
    for e in item_list:
        for w in e["where"].values():
            loc_maps.update(x["map"] for x in w)

    # ---------------------------------------------------------------- hand-written content
    def read(name, default=""):
        p = os.path.join(content, name)
        return open(p, encoding="utf-8").read() if os.path.exists(p) else default
    tips = g1.parse_tips(read("tips." + LANG + ".txt"))
    games = g1.localize(json.load(open(os.path.join(content, "games.json"), encoding="utf-8")))
    # the shared parser knows [rb]/[y]: @boss[gs] and @boss[c] go through it under those names
    guide = g1.parse_guide(read("guide." + LANG + ".txt").replace("@boss[gs]", "@boss[rb]").replace("@boss[c]", "@boss[y]"))
    for ch in guide:
        ch["games"] = "gs c" if ch["games"] == "rb y" else ch["games"]
        b = ch.pop("bosses", {})
        ch["bosses"] = {"gs": b.get("rb", []), "c": b.get("y", [])}
        gym = next((i + 1 for i, x in enumerate(GYMS + KANTO_GYMS) if ch["badge"] and T(x[4], x[5]) == ch["badge"]), 0)
        if ch["badge"] and not gym:
            raise SystemExit(f"Kapitel {ch['title']}: unbekannter Orden {ch['badge']}")
        if gym:
            ch["gym"] = gym
    for p in pokemon:
        p["tips"] = auto_tips(p, moves) + tips.get(p["no"], [])
    for g in games["games"]:
        v = g["id"]
        # Gold and Silver are twins; Crystal stands against both
        others = set().union(*(have[o] for o in ({"gold": ["silver"], "silver": ["gold"]}.get(v, ["gold", "silver"]))))
        g["have"] = sorted(n for n in have[v] if n in by_no)
        g["only"] = sorted(n for n in have[v] - others if n in by_no)
        g["missing"] = sorted(n for n in others - have[v] if n in by_no)

    used = set(loc_maps)
    for ch in guide:
        used.update(ch["maps"])
        for side in ("gs", "c"):
            for t in ch["bosses"][side]:
                if t not in tr["crystal" if side == "c" else "gold"]:
                    raise SystemExit(f"Kapitel {ch['title']}: unbekannter Trainer {t}")
        if ch["music"] and ch["music"][2:] not in music_label.values():
            raise SystemExit(f"Kapitel {ch['title']}: unbekannte Musik {ch['music']}")
        for c in ch["maps"]:
            if c not in map_info["c"] and c not in map_info["gs"]:
                raise SystemExit(f"Kapitel {ch['title']}: unbekannte Karte {c}")
    for v in VERSIONS:
        for t in tr[v].values():
            used.update(t["maps"])

    def map_entry(c, side):
        i = map_info[side][c]
        v = "crystal" if side == "c" else "gold"
        text = scripts[v].get(c, "")
        secs = labels(text)
        objs = []
        for l in code(text):
            m = re.match(r"\s*object_event\s+(.*)", l)
            if not m:
                continue
            # object_event x, y, sprite, movement, rx, ry, hour1, hour2, palette, type, sight, script, flag
            a = args(m.group(1))
            spr, dpal = gfx[side][0].get(a[2], ("", 0))
            e = {"x": num(a[0]), "y": num(a[1]), "s": spr}
            if len(a) > 8 and a[8] != "0":
                dpal = {"RED": 0, "BLUE": 1, "GREEN": 2, "BROWN": 3, "PINK": 4, "EMOTE": 5, "SILVER": 5, "TREE": 6, "ROCK": 7}.get(a[8].replace("PAL_NPC_", ""), dpal)
            if dpal:
                e["p"] = dpal
            body = code(secs.get(a[11], "")) if len(a) > 11 else []
            if a[9] == "OBJECTTYPE_ITEMBALL":
                it = next((re.match(r"\s*itemball (\w+)", x) for x in body if re.match(r"\s*itemball (\w+)", x)), None)
                if it:
                    e["item"] = item_name(it.group(1))
            if a[9] == "OBJECTTYPE_TRAINER":
                tm = next((re.match(r"\s*trainer (\w+),\s*(\w+)", x) for x in body if re.match(r"\s*trainer (\w+),\s*(\w+)", x)), None)
                e["t"] = [f"{tm.group(1)}:{tm.group(2)}"] if tm and f"{tm.group(1)}:{tm.group(2)}" in tr[v] else []
            objs.append(e)
        hidden = []
        for l in code(text):
            m = re.match(r"\s*bg_event\s+(\d+),\s*(\d+),\s*BGEVENT_ITEM,\s*(\w+)", l)
            if m:
                it = next((re.match(r"\s*hiddenitem (\w+)", x) for x in code(secs.get(m.group(3), "")) if re.match(r"\s*hiddenitem (\w+)", x)), None)
                if it:
                    hidden.append([int(m.group(1)), int(m.group(2)), item_name(it.group(1))])
        ts = i["tileset"].replace("TILESET_", "").lower()
        ts = "johto" if ts == "0" else ts
        roof = gfx[side][2].get(i["grp"], "") if ts in ("johto", "johto_modern", "battle_tower_outside") else ""
        return {"label": i["label"], "name": map_name(c, side), "w": i["w"], "h": i["h"], "tileset": i["tileset"], "blk": i["blk"],
                "tiles": ts, "grp": i["grp"], "roof": roof,
                "music": "C:" + music_label[i["music"]] if i["music"] in music_label else "", "env": i["env"], "palette": i["palette"], "objs": objs, "hidden": hidden, "conn": i["conn"]}
    outdoor = ("TOWN", "ROUTE")

    # ---------------------------------------------------------------- the region map (world)
    lm_consts = landmark_consts
    lm_xy = [tuple(int(v) for v in x) for x in re.findall(r"landmark\s+(-?\d+),\s*(-?\d+),", cr["data/maps/landmarks.asm"])]
    kanto_from = lm_consts.index("PALLET_TOWN")

    def world(side):
        """Outdoor maps placed by their connections (in steps, two per block): Johto from New Bark Town, Kanto from
        Pallet Town, and Route 28 with Mt. Silver; Kanto and Route 28 meet Route 26 at the Victory Road gate."""
        mi = map_info[side]
        pos = {}

        def place(start, x, y):
            todo = [start]
            pos[start] = (x, y)
            while todo:
                c = todo.pop()
                cx, cy = pos[c]
                for nb, d, off in mi[c]["conn"]:
                    if nb in pos or nb not in mi:
                        continue
                    n = mi[nb]
                    pos[nb] = {"north": (cx + off, cy - n["h"]), "south": (cx + off, mi[c]["h"] + cy),
                               "west": (cx - n["w"], cy + off), "east": (cx + mi[c]["w"], cy + off)}[d]
                    todo.append(nb)
        place("NEW_BARK_TOWN", 0, 0)
        # the Victory Road gate sits at the top of Route 26: Route 22 (Kanto) leaves it east, Route 28 west
        x26, y26 = pos["ROUTE_26"]
        place("ROUTE_22", x26 + mi["ROUTE_26"]["w"] + 2, y26 - mi["ROUTE_22"]["h"] - 1)
        before = set(pos)
        place("ROUTE_28", x26 - 2 - mi["ROUTE_28"]["w"], y26 - mi["ROUTE_28"]["h"] - 1)

        def hits(group):
            return any(pos[a][0] < pos[b][0] + mi[b]["w"] and pos[b][0] < pos[a][0] + mi[a]["w"] and
                       pos[a][1] < pos[b][1] + mi[b]["h"] and pos[b][1] < pos[a][1] + mi[a]["h"] for a in group for b in before)
        group = set(pos) - before
        while hits(group):   # Mt. Silver rises north of Blackthorn City: move it up until it is clear
            for c in group:
                pos[c] = (pos[c][0], pos[c][1] - 1)
        # outdoor maps reached only through gates or warps (Ruins of Alph, National Park, ports ...) stay floors of their place
        x0 = min(x for x, _ in pos.values())
        y0 = min(y for _, y in pos.values())
        maps_ = [{"id": c, "x": (x - x0) * 2, "y": (y - y0) * 2, "w": mi[c]["w"] * 2, "h": mi[c]["h"] * 2, "town": mi[c]["env"] == "TOWN"}
                 for c, (x, y) in sorted(pos.items()) if mi[c]["blk"]]
        W = max(m["x"] + m["w"] for m in maps_)
        H = max(m["y"] + m["h"] for m in maps_)
        # places: one per landmark, with all its maps; caves, towers and buildings are dungeons (their floors)
        by_lm = {}
        for c, i in mi.items():
            by_lm.setdefault(i["landmark"], []).append(c)
        places, dungeons = [], []
        for k, lm in enumerate(lm_consts):
            if lm == "SPECIAL" or lm not in by_lm:
                continue
            ms = sorted(by_lm[lm], key=lambda c: (c not in pos, c))
            town = any(mi[c]["env"] == "TOWN" for c in ms)
            kind = "route" if lm.startswith("ROUTE_") else "city" if town else "place"
            places.append({"id": lm, "x": lm_xy[k][0], "y": lm_xy[k][1], "region": "kanto" if k >= kanto_from else "johto",
                           "maps": ms, "outdoor": any(c in pos for c in ms), "name": landmark_name(lm), "kind": kind})
            if kind == "place":
                for c in ms:
                    if c not in pos and mi[c]["blk"]:
                        dungeons.append({"id": c, "x": 0, "y": 0, "w": mi[c]["w"] * 2, "h": mi[c]["h"] * 2})
        return {"w": W, "h": H, "maps": maps_, "dungeons": dungeons}, places
    worlds = {side: world(side) for side in ("gs", "c")}
    for side in ("gs", "c"):
        used.update(d["id"] for d in worlds[side][0]["dungeons"])
    maps = {side: {c: map_entry(c, side) for c in sorted(map_info[side]) if c in used or map_info[side][c]["env"] in outdoor}
            for side in ("gs", "c")}

    data = {
        "gen": 2,
        "moves": [{k: m[k] for k in ("id", "name", "en", "type", "power", "acc", "pp", "text")} | {"tm": tm_of_move.get(m["c"], "")} for m in moves],
        "pokemon": pokemon,
        "trainers": {"gs": tr["gold"], "c": tr["crystal"]} | ({"s": {k: x for k, x in tr["silver"].items() if tr["gold"].get(k, {}).get("team") != x["team"]}}
                                                                 if any(tr["gold"].get(k, {}).get("team") != x["team"] for k, x in tr["silver"].items()) else {}),
        "maps": maps,
        "mapNames": {c: map_name(c) for c in sorted(set(map_info["c"]) | set(map_info["gs"]))},
        "games": games,
        "region": {"gs": worlds["gs"][1], "c": worlds["c"][1], "gyms": [{"n": i + 1, "city": c, "map": gm, "leader": l, "type": t, "badge": T(de, en)}
                                                                         for i, (c, gm, l, t, de, en) in enumerate(GYMS + KANTO_GYMS)]},
        "world": {"gs": worlds["gs"][0], "c": worlds["c"][0]},
        "guide": guide,
        "items": item_list,
        "tutors": [move_by_const[m]["id"] for m in tutor_moves],
        "pret": {s: {"repo": r, "sha": sha} for s, (r, sha) in PRET.items()},
    }
    out = os.path.join(ROOT, f"assets/data/gen2.{LANG}.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
    print(f"gen2.{LANG}.json: {len(pokemon)} Pokémon, {len(moves)} Attacken, {len(guide)} Kapitel, {len(item_list)} Items, "
          f"{len(maps['c'])} Karten, {os.path.getsize(out) // 1024} KB")


CHART = None


def chart2():
    global CHART
    if CHART is None:
        types = json.load(open(os.path.join(ROOT, "assets/data/types.json"), encoding="utf-8"))
        CHART = next(e for e in types["eras"] if e["id"] == "2")["chart"]
    return CHART


def eff(atk, types):
    m = 1
    for t in types:
        m *= chart2().get(atk, {}).get(t, 1)
    return m


TYPE_NAME = {"normal": ("Normal", "Normal"), "fighting": ("Kampf", "Fighting"), "flying": ("Flug", "Flying"), "poison": ("Gift", "Poison"),
             "ground": ("Boden", "Ground"), "rock": ("Gestein", "Rock"), "bug": ("Käfer", "Bug"), "ghost": ("Geist", "Ghost"),
             "steel": ("Stahl", "Steel"), "fire": ("Feuer", "Fire"), "water": ("Wasser", "Water"), "grass": ("Pflanze", "Grass"),
             "electric": ("Elektro", "Electric"), "psychic": ("Psycho", "Psychic"), "ice": ("Eis", "Ice"), "dragon": ("Drache", "Dragon"),
             "dark": ("Unlicht", "Dark")}
PHYSICAL = {"normal", "fighting", "flying", "poison", "ground", "rock", "bug", "ghost", "steel"}
WEAK_EFFECTS = {"EFFECT_RAZOR_WIND", "EFFECT_SKY_ATTACK", "EFFECT_SKULL_BASH", "EFFECT_SOLARBEAM", "EFFECT_OHKO", "EFFECT_SELFDESTRUCT",
                "EFFECT_HYPER_BEAM", "EFFECT_LEVEL_DAMAGE", "EFFECT_STATIC_DAMAGE", "EFFECT_SUPER_FANG", "EFFECT_FUTURE_SIGHT", "EFFECT_SNORE",
                "EFFECT_DREAM_EATER", "EFFECT_REVERSAL", "EFFECT_RETURN", "EFFECT_FRUSTRATION", "EFFECT_PRESENT", "EFFECT_MAGNITUDE",
                "EFFECT_ROLLOUT", "EFFECT_HIDDEN_POWER", "EFFECT_TRIPLE_KICK", "EFFECT_BIDE", "EFFECT_RAMPAGE", "EFFECT_FLY",
                "EFFECT_COUNTER", "EFFECT_MIRROR_COAT", "EFFECT_PSYWAVE", "EFFECT_FALSE_SWIPE", "EFFECT_SUCKER_PUNCH", "EFFECT_PURSUIT",
                "EFFECT_RAPID_SPIN", "EFFECT_FURY_CUTTER", "EFFECT_THIEF", "EFFECT_PAY_DAY", "EFFECT_RAGE", "EFFECT_SKY_UPPERCUT"}


def auto_tips(p, moves):
    """Tips that follow from the data: four-times weaknesses, immunities, the physical/special split by type (Gen 2
    splits the Special stat, not the moves), a strong move set from level-up moves and TMs."""
    tips = []
    tn = {t: TYPE_NAME[t][0 if LANG == "de" else 1] for t in TYPE_NAME}
    x4 = [t for t in TYPES if eff(t, p["types"]) >= 4]
    immune = [t for t in TYPES if eff(t, p["types"]) == 0]
    if x4:
        tips.append(T("Vierfach anfällig gegen ", "Takes four times damage from ") + ", ".join(tn[t] for t in x4) + T(": solche Attacken meiden.", " moves: keep it away from them."))
    if immune:
        tips.append(T("Immun gegen ", "Immune to ") + ", ".join(tn[t] for t in immune) + T("-Attacken: ideal zum Einwechseln.", " moves: a safe switch-in."))
    s = p["stats"]
    phys = s["atk"] >= s["spa"]
    if abs(s["atk"] - s["spa"]) >= 20:
        tips.append(T("In Gen 2 entscheidet der Typ einer Attacke, ob sie physisch oder speziell ist. ", "In Gen 2 a move's type decides whether it is physical or special. ")
                    + (T(f"Mit Angriff {s['atk']} gegenüber Sp. Ang. {s['spa']} lohnen sich physische Typen: Normal, Kampf, Flug, Gift, Boden, Gestein, Käfer, Geist, Stahl.",
                         f"With Attack {s['atk']} against Sp. Atk {s['spa']}, go for physical types: Normal, Fighting, Flying, Poison, Ground, Rock, Bug, Ghost, Steel.")
                       if phys else
                       T(f"Mit Sp. Ang. {s['spa']} gegenüber Angriff {s['atk']} lohnen sich spezielle Typen: Feuer, Wasser, Pflanze, Elektro, Psycho, Eis, Drache, Unlicht.",
                         f"With Sp. Atk {s['spa']} against Attack {s['atk']}, go for special types: Fire, Water, Grass, Electric, Psychic, Ice, Dragon, Dark.")))
    learn = {mid for _, mid in p["learn"]["c"]} if "c" in p["learn"] else {mid for _, mid in p["learn"]["gs"]}
    tms = set(p["tm"].get("c", p["tm"]["gs"]))
    pool = [m for m in moves if m["power"] > 1 and (m["id"] in learn or m.get("tmlabel") in tms) and m["effect"] not in WEAK_EFFECTS]

    def score(m):
        stab = 1.5 if m["type"] in p["types"] else 1
        side = s["atk"] if m["type"] in PHYSICAL else s["spa"]
        cov = sum(1 for t in TYPES if eff(m["type"], [t]) >= 2)
        return m["power"] * stab * (m["acc"] or 100) / 100 * side / 100 + cov * 3
    pick, used = [], set()
    for m in sorted(pool, key=score, reverse=True):
        if m["type"] in used and len(pool) > 4:
            continue
        pick.append(m); used.add(m["type"])
        if len(pick) == 3:
            break
    status = ["THUNDER_WAVE", "SLEEP_POWDER", "HYPNOSIS", "SPORE", "LOVELY_KISS", "SING", "STUN_SPORE", "GLARE", "TOXIC",
              "SWORDS_DANCE", "CURSE", "AMNESIA", "AGILITY", "RECOVER", "SOFTBOILED", "MILK_DRINK", "REST"]
    known = {m["c"]: m for m in moves if m["id"] in learn or m.get("tmlabel") in tms}
    extra = [known[c] for c in status if c in known][:1]
    if pick:
        tips.append(T("Starkes Set für den Durchlauf: ", "A strong set for the playthrough: ") + ", ".join(m["name"] for m in (pick + extra)[:4]) + ".")
    return tips


if __name__ == "__main__":
    main()
