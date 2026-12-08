#!/usr/bin/env python3
"""Builds assets/data/frlg.de.json and frlg.en.json: every fact of FireRed and LeafGreen the app shows.

The same shape as gen1.*.json (see tools/gen1.py), so the app reads both the same way. Facts come from pret's
decompilation of FireRed/LeafGreen (pokefirered: stats, types, abilities, moves, learnsets, wild data, trainers,
items, maps, both versions apart where they differ), German names and Pokédex texts from PokeAPI, the hand-written
parts (walkthrough, tips, edition differences, gifts) from content/frlg/. Graphics, music and cries are NOT put into
the app: it loads them at runtime from the same pret archive.

    python3 -I tools/frlg.py <cache dir> <project dir>
"""
import glob
import json
import os
import re
import sys
import tarfile

sys.dont_write_bytecode = True   # no __pycache__ in tools/
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen1 as g1   # noqa: E402  (shared helpers: downloads, PokeAPI, text cleanup, guide parser)

PRET = ("pokefirered", "ce6406d8c2eaf46d543c8a2606de0c3cb1951982")
VERSIONS = {"firered": "FIRERED", "leafgreen": "LEAFGREEN"}
CACHE, ROOT = sys.argv[1], sys.argv[2]
DE, EN = "6", "9"
LANG = "de"
CSVS = g1.CSVS + ["locations", "location_names", "abilities", "ability_names", "ability_flavor_text", "pokemon_species"]


def T(de, en):
    return de if LANG == "de" else en


def pret_tree():
    repo, sha = PRET
    tgz = g1.fetch(f"https://codeload.github.com/pret/{repo}/tar.gz/{sha}", f"{CACHE}/{repo}-{sha}.tar.gz")
    files = {}
    with tarfile.open(tgz) as t:
        for m in t.getmembers():
            if m.isfile() and (m.name.endswith((".h", ".inc", ".json", ".cfg", ".s", ".txt")) or m.name.endswith(("/src/graphics.c", "/src/event_object_movement.c"))):
                files[m.name.split("/", 1)[1]] = t.extractfile(m).read().decode("utf-8", "replace")
    return files


def cpp_filter(text, version):
    """Keeps what one version compiles: C (#if defined(FIRERED) / #elif / #else / #endif) and asm (.ifdef / .else /
    .endif) conditionals."""
    keep, stack = [], []
    for l in text.split("\n"):
        s = l.strip()
        m = re.match(r"#if\s+defined\((\w+)\)|\.ifdef\s+(\w+)", s)
        if m:
            stack.append([(m.group(1) or m.group(2)) == version, (m.group(1) or m.group(2)) == version])
            continue
        m = re.match(r"#elif\s+defined\((\w+)\)", s)
        if m and stack:
            stack[-1][0] = not stack[-1][1] and m.group(1) == version
            stack[-1][1] = stack[-1][1] or stack[-1][0]
            continue
        if s in ("#else", ".else") and stack:
            stack[-1][0] = not stack[-1][1]
            continue
        if s in ("#endif", ".endif") and stack:
            stack.pop()
            continue
        if all(x[0] for x in stack):
            keep.append(l)
    return "\n".join(keep)


def blocks(text, pattern):
    """[SPECIES_X] = {...} style blocks: {key: body}."""
    out = {}
    for m in re.finditer(pattern, text, re.S):
        out[m.group(1)] = m.group(2)
    return out


def field(body, name, default=None):
    m = re.search(r"\." + name + r"\s*=\s*(\{[^}]*\}|[^,\n]+)", body)
    return m.group(1).strip().rstrip(",") if m else default


def key(c):
    return re.sub(r"[^a-z0-9]", "", c.lower())


# The rest of a map constant after its section, in German and English: "MART" -> Pokémon-Supermarkt.
PART = {"MART": ("Pokémon-Supermarkt", "Poké Mart"), "POKEMON_CENTER_1F": ("Pokémon-Center", "Pokémon Center"),
        "POKEMON_CENTER_2F": ("Pokémon-Center 1. OG", "Pokémon Center 2F"), "GYM": ("Arena", "Gym"),
        "HARBOR": ("Hafen", "Harbor"), "PLAYERS_HOUSE_1F": ("Dein Haus", "Your house"),
        "PLAYERS_HOUSE_2F": ("Dein Zimmer", "Your room"), "RIVALS_HOUSE": ("Haus von Blau", "Blue's house"),
        "PROFESSOR_OAKS_LAB": ("Eichs Labor", "Oak's Lab"), "MUSEUM_1F": ("Museum", "Museum"), "MUSEUM_2F": ("Museum 1. OG", "Museum 2F"),
        "BIKE_SHOP": ("Fahrradladen", "Bike Shop"), "GAME_CORNER": ("Spielhalle", "Game Corner"),
        "GAME_CORNER_PRIZE_ROOM": ("Preisbörse", "Prize Room"), "DEPARTMENT_STORE_ROOF": ("Kaufhaus, Dach", "Dept. Store roof"),
        "DEPARTMENT_STORE_ELEVATOR": ("Kaufhaus, Aufzug", "Dept. Store elevator"), "DOJO": ("Dojo", "Dojo"),
        "POKEMON_FAN_CLUB": ("Fanclub", "Fan Club"), "POKEMON_DAY_CARE": ("Pension", "Day Care"),
        "SEA_COTTAGE": ("Bills Haus", "Bill's house"), "SILPH_CO": ("Silph Co.", "Silph Co."),
        "POKEMON_LAB_ENTRANCE": ("Pokémon-Labor", "Pokémon Lab"), "POKEMON_LAB_LOUNGE": ("Pokémon-Labor, Lounge", "Pokémon Lab lounge"),
        "POKEMON_LAB_RESEARCH_ROOM": ("Pokémon-Labor, Forschung", "Pokémon Lab research room"),
        "POKEMON_LAB_EXPERIMENT_ROOM": ("Pokémon-Labor, Versuchsraum", "Pokémon Lab testing room"),
        "POKEMON_TRAINER_FAN_CLUB": ("Trainer-Fanclub", "Trainer Fan Club"), "SCHOOL": ("Trainerschule", "Trainer school"),
        "LORELEIS_HOUSE": ("Loreleis Haus", "Lorelei's house"), "JOYFUL_GAME_CORNER": ("Spielhalle", "Joyful Game Corner"),
        "FISHING_HOUSE": ("Haus des Anglers", "Fishing house"), "COPYCATS_HOUSE_1F": ("Haus der Nachahmerin", "Copycat's house"),
        "COPYCATS_HOUSE_2F": ("Haus der Nachahmerin 1. OG", "Copycat's house 2F"), "MR_PSYCHICS_HOUSE": ("Haus von Mr. Psycho", "Mr. Psychic's house"),
        "WARDENS_HOUSE": ("Haus des Wärters", "Warden's house"), "SAFARI_ZONE_OFFICE": ("Safari-Zone", "Safari Zone"),
        "POKEMON_TRADING_HOUSE": ("Tauschhaus", "Trade house"), "NAME_RATERS_HOUSE": ("Namensbewerter", "Name Rater"),
        "VOLUNTEER_POKEMON_HOUSE": ("Mr. Fujis Haus", "Mr. Fuji's house"), "EXTERIOR": ("", ""), "ENTRANCE": ("Eingang", "Entrance"),
        "NORTH_ENTRANCE": ("Nordeingang", "North entrance"), "SOUTH_ENTRANCE": ("Südeingang", "South entrance"),
        "EAST_ENTRANCE": ("Osteingang", "East entrance"), "WEST_ENTRANCE": ("Westeingang", "West entrance"),
        "NORTH": ("Nord", "North"), "SOUTH": ("Süd", "South"), "EAST": ("Ost", "East"), "WEST": ("West", "West"), "CENTER": ("Mitte", "Center"),
        "SUMMIT": ("Gipfel", "Summit"), "SUMMIT_PATH": ("Gipfelpfad", "Summit path"), "RUBY_PATH": ("Rubinpfad", "Ruby path"),
        "HOUSE": ("Haus", "House"), "BACK": ("hinten", "back"), "CORRIDOR": ("Gang", "Corridor"), "KITCHEN": ("Küche", "Kitchen"),
        "CAPTAINS_OFFICE": ("Kapitän", "Captain's office"), "DECK": ("Deck", "Deck"), "ROOF": ("Dach", "Roof"), "ROOF_ROOM": ("Dachzimmer", "Roof room"),
        "ELEVATOR": ("Aufzug", "Elevator"), "CONDOMINIUMS": ("Prisma-Villa", "Celadon Mansion"), "HOTEL": ("Hotel", "Hotel"),
        "RESTAURANT": ("Restaurant", "Restaurant"), "BUILDING": ("Gebäude", "Building"), "CONNECTION": ("Übergang", "Connection"),
        "STAIRS": ("Treppe", "Stairs"), "ROOM": ("Raum", "Room"), "SAPPHIRE_ROOM": ("Saphirraum", "Sapphire room"),
        "BASE": ("Grund", "Base"), "BASE_PATH": ("Pfad", "Path"), "TOP": ("Spitze", "Top"), "FORK": ("Gabelung", "Fork"),
        "DOWN": ("unten", "down"), "UP": ("oben", "up"), "UNUSED_HOUSE": ("Haus", "House"), "TANOBY_KEY": ("Tanibo-Schlüssel", "Tanoby Key"),
        "DEPARTMENT_STORE": ("Kaufhaus", "Dept. Store"), "LOBBY": ("Halle", "Lobby"), "LOUNGE": ("Lounge", "Lounge"),
        "POKEMON_CENTER": ("Pokémon-Center", "Pokémon Center"), "PLAYERS_HOUSE": ("Dein Haus", "Your house"),
        "COPYCATS_HOUSE": ("Haus der Nachahmerin", "Copycat's house"), "REST_HOUSE": ("Rasthaus", "Rest house"),
        "NORTH_SOUTH_TUNNEL": ("Nord-Süd-Tunnel", "North-South tunnel"), "EAST_WEST_TUNNEL": ("West-Ost-Tunnel", "East-West tunnel"),
        "CENTER_REST_HOUSE": ("Rasthaus Mitte", "Center rest house"), "EAST_REST_HOUSE": ("Rasthaus Ost", "East rest house"),
        "NORTH_REST_HOUSE": ("Rasthaus Nord", "North rest house"), "WEST_REST_HOUSE": ("Rasthaus West", "West rest house"),
        "SECRET_HOUSE": ("Geheimhaus", "Secret house"), "UNION_ROOM": ("Union-Raum", "Union Room"), "TRADE_CENTER": ("Tauschcenter", "Trade Center"),
        "RECORD_CORNER": ("Rekordecke", "Record Corner"), "BATTLE_COLOSSEUM_2P": ("Kolosseum", "Colosseum"),
        "BATTLE_COLOSSEUM_4P": ("Kolosseum", "Colosseum"), "ROOM_ROOM": ("Raum", "Room"), "HOUSE_ROOM": ("Haus", "House"),
        "DEPARTMENT_STORE_1F": ("Kaufhaus", "Dept. Store"), "WAREHOUSE": ("Lagerhaus", "Warehouse"),
        "EXPERIMENT_ROOM": ("Versuchsraum", "Testing room"), "RESEARCH_ROOM": ("Forschung", "Research room"),
        "POKEMON_LAB": ("Pokémon-Labor", "Pokémon Lab"),
        "VIRIDIAN_FOREST_NORTH_ENTRANCE": ("Vertania-Wald, Nordeingang", "Viridian Forest north entrance"),
        "VIRIDIAN_FOREST_SOUTH_ENTRANCE": ("Vertania-Wald, Südeingang", "Viridian Forest south entrance"),
        "EAST_BUILDING": ("Gebäude", "Building"), "RUBY_PATH_STAIRS": ("Rubinpfad, Treppe", "Ruby path stairs"),
        "CONDOMINIUMS_ROOF_ROOM": ("Prisma-Villa, Dachzimmer", "Celadon Mansion roof room"),
        "CONDOMINIUMS_ROOF": ("Prisma-Villa, Dach", "Celadon Mansion roof"),
        "SAFARI_ZONE_ENTRANCE": ("Safari-Zone, Eingang", "Safari Zone entrance")}
FLOOR = {"1F": ("EG", "1F"), "2F": ("1. OG", "2F"), "3F": ("2. OG", "3F"), "4F": ("3. OG", "4F"), "5F": ("4. OG", "5F"),
         "6F": ("5. OG", "6F"), "7F": ("6. OG", "7F"), "8F": ("7. OG", "8F"), "9F": ("8. OG", "9F"), "10F": ("9. OG", "10F"),
         "11F": ("10. OG", "11F")}
SECTION_EXTRA = {"MAPSEC_EMBER_SPA": ("Glutbad", "Ember Spa"), "MAPSEC_ROCKET_WAREHOUSE": ("Rocket-Lagerhaus", "Rocket Warehouse"),
                 "MAPSEC_DOTTED_HOLE": ("Punktloch", "Dotted Hole"), "MAPSEC_TANOBY_KEY": ("Tanibo-Schlüssel", "Tanoby Key"),
                 "MAPSEC_SILPH_CO": ("Silph Co.", "Silph Co."), "MAPSEC_ROCKET_HIDEOUT": ("Rocket-Versteck", "Rocket Hideout"),
                 "MAPSEC_POKEMON_LEAGUE": ("Pokémon-Liga", "Pokémon League"), "MAPSEC_UNDERGROUND_PATH": ("Tunnelpfad", "Underground Path"),
                 "MAPSEC_UNDERGROUND_PATH_2": ("Tunnelpfad", "Underground Path"), "MAPSEC_TRAINER_TOWER_2": ("Trainerturm", "Trainer Tower"),
                 "MAPSEC_KANTO_VICTORY_ROAD": ("Siegesstraße", "Victory Road"), "MAPSEC_THREE_ISLE_PATH": ("Tri-Eiland-Pfad", "Three Isle Path"),
                 "MAPSEC_SPECIAL_AREA": ("Sonderbereich", "Special area"), "MAPSEC_S_S_ANNE": ("M.S. Anne", "S.S. Anne"),
                 "MAPSEC_INDIGO_PLATEAU": ("Indigo Plateau", "Indigo Plateau"), "MAPSEC_POKEMON_MANSION": ("Pokémon-Villa", "Pokémon Mansion"),
                 "MAPSEC_POWER_PLANT": ("Kraftwerk", "Power Plant")}
ROOM_DE = {"LORELEIS_ROOM": ("Loreleis Raum", "Lorelei's room"), "BRUNOS_ROOM": ("Brunos Raum", "Bruno's room"),
           "AGATHAS_ROOM": ("Agathes Raum", "Agatha's room"), "LANCES_ROOM": ("Siegfrieds Raum", "Lance's room"),
           "CHAMPIONS_ROOM": ("Raum des Champs", "Champion's room"), "HALL_OF_FAME": ("Ruhmeshalle", "Hall of Fame")}

CLASS = {"YOUNGSTER": ("Knirps", "Youngster"), "BUG_CATCHER": ("Käfersammler", "Bug Catcher"), "LASS": ("Göre", "Lass"),
         "SAILOR": ("Matrose", "Sailor"), "CAMPER": ("Camper", "Camper"), "PICNICKER": ("Picknickerin", "Picnicker"),
         "POKEMANIAC": ("Pokémaniac", "PokéManiac"), "SUPER_NERD": ("Supernerd", "Super Nerd"), "HIKER": ("Wanderer", "Hiker"),
         "BIKER": ("Rowdy", "Biker"), "BURGLAR": ("Dieb", "Burglar"), "ENGINEER": ("Ingenieur", "Engineer"),
         "FISHERMAN": ("Angler", "Fisherman"), "SWIMMER_M": ("Schwimmer", "Swimmer"), "CUE_BALL": ("Raufbold", "Cue Ball"),
         "GAMER": ("Zocker", "Gamer"), "BEAUTY": ("Schönheit", "Beauty"), "SWIMMER_F": ("Schwimmerin", "Swimmer"),
         "PSYCHIC": ("Psycho", "Psychic"), "ROCKER": ("Rocker", "Rocker"), "JUGGLER": ("Jongleur", "Juggler"),
         "TAMER": ("Dompteur", "Tamer"), "BIRD_KEEPER": ("Vogelfänger", "Bird Keeper"), "BLACK_BELT": ("Schwarzgurt", "Black Belt"),
         "RIVAL_EARLY": ("Rivale", "Rival"), "RIVAL_LATE": ("Rivale", "Rival"), "SCIENTIST": ("Forscher", "Scientist"),
         "BOSS": ("Boss", "Boss"), "LEADER": ("Arenaleiter", "Leader"), "TEAM_ROCKET": ("Rocket-Rüpel", "Team Rocket"),
         "COOLTRAINER": ("Ass-Trainer", "Cooltrainer"), "ELITE_FOUR": ("Top Vier", "Elite Four"), "GENTLEMAN": ("Gentleman", "Gentleman"),
         "CHAMPION": ("Champ", "Champion"), "CHANNELER": ("Medium", "Channeler"), "TWINS": ("Zwillinge", "Twins"),
         "COOL_COUPLE": ("Cooles Paar", "Cool Couple"), "YOUNG_COUPLE": ("Junges Paar", "Young Couple"), "CRUSH_KIN": ("Kampfgeschwister", "Crush Kin"),
         "SIS_AND_BRO": ("Geschwister", "Sis and Bro"), "PKMN_PROF": ("Pokémon-Prof.", "Pokémon Prof."), "CRUSH_GIRL": ("Kämpferin", "Crush Girl"),
         "TUBER": ("Planscher", "Tuber"), "PKMN_BREEDER": ("Pokémon-Züchter", "Pokémon Breeder"), "PKMN_RANGER": ("Pokémon Ranger", "Pokémon Ranger"),
         "AROMA_LADY": ("Aroma-Lady", "Aroma Lady"), "RUIN_MANIAC": ("Ruinenmaniac", "Ruin Maniac"), "LADY": ("Lady", "Lady"),
         "PAINTER": ("Malerin", "Painter"), "PKMN_TRAINER": ("Pokémon-Trainer", "Pokémon Trainer")}
BOSS_NAME = {"BROCK": "Rocko", "MISTY": "Misty", "LT_SURGE": "Major Bob", "ERIKA": "Erika", "KOGA": "Koga", "SABRINA": "Sabrina",
             "BLAINE": "Pyro", "GIOVANNI": "Giovanni", "LORELEI": "Lorelei", "BRUNO": "Bruno", "AGATHA": "Agathe", "LANCE": "Siegfried"}
BOSS_EN = {"LT_SURGE": "Lt. Surge"}

GROWTH = {"GROWTH_MEDIUM_FAST": ("Mittelschnell", "Medium Fast"), "GROWTH_ERRATIC": ("Unregelmäßig", "Erratic"),
          "GROWTH_FLUCTUATING": ("Schwankend", "Fluctuating"), "GROWTH_MEDIUM_SLOW": ("Mittellangsam", "Medium Slow"),
          "GROWTH_FAST": ("Schnell", "Fast"), "GROWTH_SLOW": ("Langsam", "Slow")}

GYMS = [("PEWTER_CITY", "PEWTER_CITY_GYM", "LEADER_BROCK", "rock", "Felsorden", "Boulder Badge"),
        ("CERULEAN_CITY", "CERULEAN_CITY_GYM", "LEADER_MISTY", "water", "Quellorden", "Cascade Badge"),
        ("VERMILION_CITY", "VERMILION_CITY_GYM", "LEADER_LT_SURGE", "electric", "Donnerorden", "Thunder Badge"),
        ("CELADON_CITY", "CELADON_CITY_GYM", "LEADER_ERIKA", "grass", "Farborden", "Rainbow Badge"),
        ("FUCHSIA_CITY", "FUCHSIA_CITY_GYM", "LEADER_KOGA", "poison", "Seelenorden", "Soul Badge"),
        ("SAFFRON_CITY", "SAFFRON_CITY_GYM", "LEADER_SABRINA", "psychic", "Sumpforden", "Marsh Badge"),
        ("CINNABAR_ISLAND", "CINNABAR_ISLAND_GYM", "LEADER_BLAINE", "fire", "Vulkanorden", "Volcano Badge"),
        ("VIRIDIAN_CITY", "VIRIDIAN_CITY_GYM", "LEADER_GIOVANNI", "ground", "Erdorden", "Earth Badge")]

# Babies that hatch only with an incense FireRed/LeafGreen do not have.
NO_BREED = {"azurill", "wynaut"}

# Item categories of the dial; the rest follows from the bag pocket and what the item does.
EVO_ITEMS = {"FIRE_STONE", "WATER_STONE", "THUNDER_STONE", "LEAF_STONE", "MOON_STONE", "SUN_STONE", "KINGS_ROCK", "METAL_COAT",
             "DRAGON_SCALE", "UP_GRADE", "DEEP_SEA_TOOTH", "DEEP_SEA_SCALE"}
BOOST = {"HP_UP", "PROTEIN", "IRON", "CARBOS", "CALCIUM", "ZINC", "RARE_CANDY", "PP_UP", "PP_MAX"}
BATTLE = {"X_ATTACK", "X_DEFEND", "X_SPEED", "X_SPECIAL", "X_ACCURACY", "GUARD_SPEC", "DIRE_HIT", "POKE_DOLL", "FLUFFY_TAIL"}
FIELD = {"ESCAPE_ROPE", "REPEL", "SUPER_REPEL", "MAX_REPEL", "NUGGET", "PEARL", "BIG_PEARL", "STARDUST", "STAR_PIECE",
         "TINY_MUSHROOM", "BIG_MUSHROOM", "BLUE_FLUTE", "YELLOW_FLUTE", "RED_FLUTE", "BLACK_FLUTE", "WHITE_FLUTE",
         "HEART_SCALE", "SHOAL_SALT", "SHOAL_SHELL", "RED_SHARD", "BLUE_SHARD", "YELLOW_SHARD", "GREEN_SHARD"}
# PokeAPI has the later games' names; FireRed/LeafGreen say these (PokéWiki, pokefirered items.json)
ITEM_NAME = {"X_DEFEND": ("X-Abwehr", "X Defend"), "X_SPECIAL": ("X-Spezial", "X Special"), "ITEMFINDER": ("Detektor", "Itemfinder")}
ITEM_SLUG = {"PARALYZE_HEAL": "paralyze-heal", "X_DEFEND": "x-defense", "X_SPECIAL": "x-sp-atk", "EXP_SHARE": "exp-share",
             "SS_TICKET": "ss-ticket", "ELIXIR": "elixir", "MAX_ELIXIR": "max-elixir", "ITEMFINDER": "dowsing-machine",
             "POKE_FLUTE": "poke-flute", "OAKS_PARCEL": "oaks-parcel", "BIKE_VOUCHER": "bike-voucher", "GOLD_TEETH": "gold-teeth",
             "COIN_CASE": "coin-case", "CARD_KEY": "card-key", "LIFT_KEY": "lift-key", "SECRET_KEY": "secret-key",
             "SILPH_SCOPE": "silph-scope", "TOWN_MAP": "town-map", "GUARD_SPEC": "guard-spec", "POKE_DOLL": "poke-doll",
             "UP_GRADE": "up-grade", "KINGS_ROCK": "kings-rock", "TM_CASE": "tm-case", "BERRY_POUCH": "berry-pouch",
             "TEACHY_TV": "teachy-tv", "TRI_PASS": "tri-pass", "RAINBOW_PASS": "rainbow-pass", "FAME_CHECKER": "fame-checker",
             "VS_SEEKER": "vs-seeker", "MYSTIC_TICKET": "mystic-ticket", "AURORA_TICKET": "aurora-ticket", "POWDER_JAR": "powder-jar",
             "RUBY": "ruby", "SAPPHIRE": "sapphire", "MAGMA_EMBLEM": "magma-emblem", "OLD_SEA_MAP": "old-sea-map",
             "BLACK_GLASSES": "black-glasses", "TWISTED_SPOON": "twisted-spoon", "SILK_SCARF": "silk-scarf", "NEVER_MELT_ICE": "never-melt-ice",
             "DEEP_SEA_TOOTH": "deep-sea-tooth", "DEEP_SEA_SCALE": "deep-sea-scale", "SILVER_POWDER": "silver-powder",
             "SOFT_SAND": "soft-sand", "THICK_CLUB": "thick-club", "LUCKY_PUNCH": "lucky-punch", "METAL_POWDER": "metal-powder",
             "QUICK_CLAW": "quick-claw", "SCOPE_LENS": "scope-lens", "FOCUS_BAND": "focus-band", "LUCKY_EGG": "lucky-egg",
             "MACHO_BRACE": "macho-brace", "SOOTHE_BELL": "soothe-bell", "LEFTOVERS": "leftovers", "AMULET_COIN": "amulet-coin",
             "CLEANSE_TAG": "cleanse-tag", "SMOKE_BALL": "smoke-ball", "EVERSTONE": "everstone", "CHOICE_BAND": "choice-band",
             "SHELL_BELL": "shell-bell", "MENTAL_HERB": "mental-herb", "WHITE_HERB": "white-herb", "BRIGHT_POWDER": "bright-powder"}
ITEM_TEXT = {
    "ITEMFINDER": ("Zeigt an, ob in der Nähe ein Item versteckt ist.", "Tells you whether an item is hidden nearby."),
    "BICYCLE": ("Ein faltbares Fahrrad: doppelt so schnell wie zu Fuß.", "A folding bicycle: twice as fast as walking."),
    "EXP_SHARE": ("Das Pokémon, das es trägt, bekommt einen Teil der Erfahrungspunkte, auch wenn es nicht kämpft.",
                  "The holder gets a share of the experience points even if it did not battle."),
}

TYPES = ["normal", "fighting", "flying", "poison", "ground", "rock", "bug", "ghost", "steel", "fire", "water", "grass",
         "electric", "psychic", "ice", "dragon", "dark"]


def main():
    global LANG
    for LANG in ("de", "en"):
        g1.LANG = LANG
        build()


def build():
    tree = pret_tree()
    api = {n: g1.pokeapi(n) for n in CSVS}
    L = DE if LANG == "de" else EN
    other = {v: cpp_filter_all(tree, VERSIONS[v]) for v in VERSIONS}
    fr = other["firered"]

    # ---------------------------------------------------------------- PokeAPI lookups
    sp_names = {r["pokemon_species_id"]: r for r in api["pokemon_species_names"] if r["local_language_id"] == L}
    sp_en = {r["pokemon_species_id"]: r for r in api["pokemon_species_names"] if r["local_language_id"] == EN}
    species_api = {r["identifier"]: r for r in api["pokemon_species"]}
    size = {r["species_id"]: r for r in api["pokemon"] if r["id"] == r["species_id"]}
    flavor = {}
    for r in api["pokemon_species_flavor_text"]:
        if r["language_id"] == L and r["version_id"] in ("10", "11"):
            flavor[(r["species_id"], {"10": "firered", "11": "leafgreen"}[r["version_id"]])] = r["flavor_text"]
    move_names = {r["move_id"]: r["name"] for r in api["move_names"] if r["local_language_id"] == L}
    move_en = {r["move_id"]: r["name"] for r in api["move_names"] if r["local_language_id"] == EN}
    move_txt = {}
    for r in api["move_flavor_text"]:
        if r["language_id"] == L and not g1.UNUSABLE.search(r["flavor_text"]):
            vg = int(r["version_group_id"])
            rank = 0 if vg == 7 else vg
            prev = move_txt.get(r["move_id"])
            if prev is None or rank < prev[0]:
                move_txt[r["move_id"]] = (rank, r["flavor_text"])
    ab_id = {r["identifier"]: r["id"] for r in api["abilities"]}
    ab_name = {r["ability_id"]: r["name"] for r in api["ability_names"] if r["local_language_id"] == L}
    ab_txt = {}
    for r in api["ability_flavor_text"]:
        if r["language_id"] == L:
            vg = int(r["version_group_id"])
            # the Gen 4 texts (Platinum, HeartGold) first: the same abilities, written out instead of "Erhöht PFL.-Att. i. d. Not."
            rank = {10: 0, 9: 1, 8: 2, 7: 3}.get(vg, 10 + vg)
            prev = ab_txt.get(r["ability_id"])
            if prev is None or rank < prev[0]:
                ab_txt[r["ability_id"]] = (rank, r["flavor_text"])
    loc_id = {r["identifier"]: r["id"] for r in api["locations"]}
    loc_name = {}
    for r in api["location_names"]:
        loc_name.setdefault(r["location_id"], {})[r["local_language_id"]] = r["name"]

    # ---------------------------------------------------------------- species: constants, national numbers
    species_no = {}
    for ident, r in species_api.items():
        species_no[key(ident)] = int(r["id"])
    const_no = {}
    for m in re.finditer(r"#define SPECIES_(\w+)\s+(\d+)", tree["include/constants/species.h"]):
        c = m.group(1)
        if c in ("NONE", "EGG") or c.startswith("OLD_UNOWN") or c == "NUM":
            continue
        k = key(c.replace("NIDORAN_F", "NIDORANF").replace("NIDORAN_M", "NIDORANM"))
        if k in species_no:
            const_no[c] = species_no[k]
    if len(const_no) != 386:
        raise SystemExit(f"{len(const_no)} Arten statt 386")
    no_const = {v: k for k, v in const_no.items()}
    ident_of = {int(r["id"]): ident for ident, r in species_api.items()}

    # ---------------------------------------------------------------- moves
    moves, move_by_const = [], {}
    mtext = tree["src/data/battle_moves.h"]
    mconst = {m.group(1): int(m.group(2)) for m in re.finditer(r"#define MOVE_(\w+)\s+(\d+)", tree["include/constants/moves.h"])}
    for c, body in blocks(mtext, r"\[MOVE_(\w+)\]\s*=\s*\{((?:(?!\n    \[).)*?)\n    \}").items():
        if c == "NONE":
            continue
        mid = mconst[c]
        t = field(body, "type").replace("TYPE_", "").lower()
        mv = {"id": mid, "c": c, "name": move_names.get(str(mid), c.title()), "en": move_en.get(str(mid), c.title()),
              "type": "mystery" if t == "mystery" else t, "power": int(field(body, "power", "0")), "acc": int(field(body, "accuracy", "0")),
              "pp": int(field(body, "pp", "0")), "effect": field(body, "effect"), "prio": int(field(body, "priority", "0")),
              "text": g1.clean(move_txt.get(str(mid), (0, ""))[1])}
        moves.append(mv)
        move_by_const[c] = mv
    moves.sort(key=lambda m: m["id"])
    # TMs and HMs: ITEM_TM01_FOCUS_PUNCH ... ITEM_HM08_DIVE
    tm_of_move, tm_list = {}, []
    for m in re.finditer(r"#define ITEM_(TM|HM)(\d+)_(\w+)\s", tree["include/constants/items.h"]):
        kind, n, mvc = m.group(1), int(m.group(2)), m.group(3)
        mvc = {"SOLARBEAM": "SOLAR_BEAM"}.get(mvc, mvc)
        if mvc not in move_by_const:
            mvc = next((x for x in move_by_const if key(x) == key(mvc)), mvc)
        label = ("TM%02d" if kind == "TM" else T("VM%02d", "HM%02d")) % n
        tm_of_move[mvc] = label
        tm_list.append((kind, n, mvc, label, f"ITEM_{kind}{n:02d}_{m.group(3)}"))
    if len(tm_list) != 58:
        raise SystemExit(f"{len(tm_list)} TMs/VMs statt 58")

    # ---------------------------------------------------------------- Pokémon data
    info = blocks(tree["src/data/pokemon/species_info.h"], r"\[SPECIES_(\w+)\]\s*=\s*\{((?:(?!\n    \[).)*?)\n    \}")
    def learnsets(version):
        text = other[version]["src/data/pokemon/level_up_learnsets.h"]
        arrays = {m.group(1): re.findall(r"LEVEL_UP_MOVE\(\s*(\d+),\s*MOVE_(\w+)\)", m.group(2))
                  for m in re.finditer(r"static const u16 (\w+)\[\] = \{(.*?)\};", text, re.S)}
        ptr = dict(re.findall(r"\[SPECIES_(\w+)\]\s*=\s*(\w+),", tree["src/data/pokemon/level_up_learnset_pointers.h"]))
        return {c: [[int(lv), move_by_const[mv]["id"]] for lv, mv in arrays.get(ptr.get(c, ""), [])] for c in const_no}
    learn = {v: learnsets(v) for v in VERSIONS}
    tmhm = {}
    for m in re.finditer(r"\[SPECIES_(\w+)\]\s*=\s*TMHM_LEARNSET\((.*?)\),", tree["src/data/pokemon/tmhm_learnsets.h"], re.S):
        tmhm[m.group(1)] = [f"{k}{int(n):02d}" for k, n in re.findall(r"TMHM\((TM|HM)(\d+)_\w+\)", m.group(2))]
    def tm_label(s):
        return s if s.startswith("TM") else T("VM", "HM") + s[2:]
    tutor = {}
    tutor_text = tree["src/data/pokemon/tutor_learnsets.h"]
    for m in re.finditer(r"\[SPECIES_(\w+)\]\s*=\s*(TUTOR\(.*?)[,\n]\s*\n", tutor_text, re.S):
        tutor[m.group(1)] = [move_by_const[x]["id"] for x in re.findall(r"TUTOR\(MOVE_(\w+)\)", m.group(2))]
    egg = {}
    for m in re.finditer(r"egg_moves\((\w+),(.*?)\)", tree["src/data/pokemon/egg_moves.h"], re.S):
        egg[m.group(1)] = [move_by_const[x]["id"] for x in re.findall(r"MOVE_(\w+)", m.group(2))]
    evo = {}
    for m in re.finditer(r"\[SPECIES_(\w+)\]\s*=\s*\{(\{.*?\})\},", tree["src/data/pokemon/evolution.h"], re.S):
        evo[m.group(1)] = re.findall(r"\{(EVO_\w+),\s*(\w+),\s*SPECIES_(\w+)\}", m.group(2))

    # items: names for evolutions and the item list
    items_json = json.loads(tree["src/data/items.json"])["items"]
    item_by_const = {it["itemId"][5:]: it for it in items_json}
    item_names = {r["item_id"]: r["name"] for r in api["item_names"] if r["local_language_id"] == L}
    slug_id = {r["identifier"]: r["id"] for r in api["items"]}
    def item_slug(c):
        if c in ITEM_SLUG:
            return ITEM_SLUG[c]
        s = c.lower().replace("_", "-")
        if s in slug_id:
            return s
        en = item_by_const.get(c, {}).get("english", "")
        for ident in slug_id:
            if key(ident) == key(en):
                return ident
        return s
    def item_name(c):
        if c in ITEM_NAME:
            return ITEM_NAME[c][0 if LANG == "de" else 1]
        iid = slug_id.get(item_slug(c))
        n = item_names.get(iid) if iid else None
        return n or item_by_const.get(c, {}).get("english", c).title()

    def evo_list(c):
        out = []
        for how, arg, to in evo.get(c, []):
            if to not in const_no:
                continue
            e = {"to": const_no[to]}
            if how == "EVO_LEVEL":
                e |= {"how": "level", "lv": int(arg)}
            elif how == "EVO_ITEM":
                e |= {"how": "item", "item": item_name(arg[5:])}
            elif how == "EVO_TRADE":
                e |= {"how": "trade"}
            elif how == "EVO_TRADE_ITEM":
                e |= {"how": "trade", "item": item_name(arg[5:])}
            elif how in ("EVO_FRIENDSHIP", "EVO_FRIENDSHIP_DAY", "EVO_FRIENDSHIP_NIGHT"):
                e |= {"how": "friend", "when": {"EVO_FRIENDSHIP_DAY": "day", "EVO_FRIENDSHIP_NIGHT": "night"}.get(how, "")}
            elif how in ("EVO_LEVEL_ATK_GT_DEF", "EVO_LEVEL_ATK_EQ_DEF", "EVO_LEVEL_ATK_LT_DEF"):
                e |= {"how": "level", "lv": int(arg), "cond": {"EVO_LEVEL_ATK_GT_DEF": "atk>def", "EVO_LEVEL_ATK_EQ_DEF": "atk=def",
                                                               "EVO_LEVEL_ATK_LT_DEF": "atk<def"}[how]}
            elif how in ("EVO_LEVEL_SILCOON", "EVO_LEVEL_CASCOON"):
                e |= {"how": "level", "lv": int(arg), "cond": "random"}
            elif how == "EVO_LEVEL_NINJASK":
                e |= {"how": "level", "lv": int(arg)}
            elif how == "EVO_LEVEL_SHEDINJA":
                e |= {"how": "level", "lv": int(arg), "cond": "shedinja"}
            elif how == "EVO_BEAUTY":
                e |= {"how": "beauty"}
            else:
                raise SystemExit("Unbekannte Entwicklung " + how)
            out.append(e)
        return out

    # ---------------------------------------------------------------- maps, sections and their names
    maps_raw = {}
    for path, text in tree.items():
        if path.startswith("data/maps/") and path.endswith("/map.json"):
            mj = json.loads(text)
            maps_raw[mj["id"][4:]] = mj | {"folder": path.split("/")[2]}
    layouts = {l["id"]: l for l in json.loads(tree["data/layouts/layouts.json"])["layouts"] if "id" in l}

    def section_name(sec):
        if sec in SECTION_EXTRA:
            return SECTION_EXTRA[sec][0 if LANG == "de" else 1]
        ident = sec[7:].lower().replace("_", "-")
        for cand in (ident, "kanto-" + ident, ident.replace("route-", "kanto-route-"), ident.replace("route-", "kanto-sea-route-"),
                     ident.replace("isle", "island"), ident.replace("viapois", "viapos")):
            lid = loc_id.get(cand)
            if lid and loc_name.get(lid, {}).get(L):
                return loc_name[lid][L]
        return sec[7:].replace("_", " ").title()

    def map_name(c):
        mj = maps_raw[c]
        sec = mj["region_map_section"]
        base = section_name(sec)
        words = sec[7:]
        rest = c
        for pre in (words, words.replace("KANTO_", ""), "SSANNE", "POKEMON_LEAGUE", "UNDERGROUND_PATH", "SEVEN_ISLAND_SEVAULT_CANYON",
                    "SEVEN_ISLAND_TANOBY_RUINS", "SIX_ISLAND", "FIVE_ISLAND", "FOUR_ISLAND", "THREE_ISLAND", "TWO_ISLAND", "ONE_ISLAND",
                    "SEVEN_ISLAND", "MT_EMBER", "NAVEL_ROCK", "TRAINER_TOWER", "BIRTH_ISLAND", "SAFARI_ZONE", "SILPH_CO", "ROCKET_HIDEOUT",
                    re.sub(r"_(\d+)$", r"\1", words)):
            if rest == pre or rest.startswith(pre + "_"):
                rest = rest[len(pre):].lstrip("_")
                break
        for pre in ("LOST_CAVE", "ICEFALL_CAVE", "DOTTED_HOLE", "BERRY_FOREST", "WATER_PATH", "CAPE_BRINK", "KINDLE_ROAD",
                    "RESORT_GORGEOUS", "TANOBY_RUINS", "SEVAULT_CANYON"):
            if rest.startswith(pre):
                rest = rest[len(pre):].lstrip("_")
        if not rest:
            return base
        if rest in ROOM_DE:
            return ROOM_DE[rest][0 if LANG == "de" else 1]
        if key(rest) in key(words) or rest in ("DUNSPARCE_TUNNEL", "PORT"):
            return base   # the map is the whole section: FIVE_ISLAND_MEADOW in Five Isle Meadow
        i = 0 if LANG == "de" else 1
        if rest == "PLAYERS_HOUSE_2F":
            return base + " · " + PART["PLAYERS_HOUSE_2F"][i]
        toks = rest.split("_")
        floor = next((t for t in toks if re.fullmatch(r"B?\d+F", t)), None)
        toks = [t for t in toks if t != floor]
        rest = "_".join(toks)
        if rest == "POKEMON_CENTER" and floor == "1F" or rest in ("PLAYERS_HOUSE", "MUSEUM") and floor == "1F":
            floor = None
        parts = []
        if rest:
            mm = re.match(r"(.*?)_?(\d+)$", rest)
            if rest in PART:
                parts.append(PART[rest][i])
            elif rest + "_1F" in PART:
                parts.append(PART[rest + "_1F"][i])
            elif mm and mm.group(1) in PART:
                parts.append(PART[mm.group(1)][i] + " " + mm.group(2))
            else:
                parts.append(" ".join(PART.get(w, (w.title(), w.title()))[i] for w in rest.split("_")))
        if floor:
            if floor.startswith("B"):
                parts.append(T("UG ", "B") + floor[1:-1] + T("", "F"))
            else:
                parts.append(FLOOR.get(floor, (floor, floor))[0 if LANG == "de" else 1])
        parts = [p for p in parts if p]
        return base + (" · " + " ".join(parts) if parts else "")

    # ---------------------------------------------------------------- scripts per map: trainers, items, gifts, encounters
    script_map = {}   # script label -> map const (object events refer to labels)
    for c, mj in maps_raw.items():
        for o in mj.get("object_events", []):
            script_map[o.get("script", "")] = c
    item_ball = dict(re.findall(r"^(\w+)::\s*\n\s*finditem ITEM_(\w+)", tree["data/scripts/item_ball_scripts.inc"], re.M))

    def map_scripts(version):
        """{map const: script text of the version}"""
        out = {}
        for c, mj in maps_raw.items():
            out[c] = other[version].get(f"data/maps/{mj['folder']}/scripts.inc", "")
        return out
    scripts = {v: map_scripts(v) for v in VERSIONS}

    # scripts of a map that live in the shared files (event_scripts.s, data/scripts/): "VermilionCity_PokemonCenter_1F_EventScript_VSSeekerWoman"
    folder_map = {mj["folder"]: c for c, mj in maps_raw.items()}
    shared = {}
    for path, text in tree.items():
        if path == "data/event_scripts.s" or (path.startswith("data/scripts/") and path.endswith(".inc") and "item_ball" not in path):
            for label, body in re.findall(r"(?m)^(\w+)::\s*\n(.*?)(?=^\w+::|\Z)", text, re.S | re.M):
                f = label.split("_EventScript_")[0] if "_EventScript_" in label else None
                if f in folder_map:
                    shared.setdefault(folder_map[f], []).append(label + "::\n" + body)
    for v in VERSIONS:
        for c, bodies in shared.items():
            scripts[v][c] = scripts[v].get(c, "") + "\n" + "\n".join(cpp_filter(b, VERSIONS[v]) for b in bodies)
    # trainers
    trainer_info = blocks(tree["src/data/trainers.h"], r"\[TRAINER_(\w+)\]\s*=\s*\{((?:(?!\n    \[).)*?)\n    \}")
    parties = {}
    for v in VERSIONS:
        ptext = other[v]["src/data/trainer_parties.h"]
        parties[v] = {}
        for m in re.finditer(r"static const struct \w+ (sParty_\w+)\[\] = \{((?:(?!\nstatic ).)*?)\};", ptext, re.S):
            mons = []
            for b in re.findall(r"\{(.*?)\}", re.sub(r"\.moves\s*=\s*\{[^}]*\}", lambda x: x.group(0).replace("{", "(").replace("}", ")"), m.group(2)), re.S):
                sp = re.search(r"\.species\s*=\s*SPECIES_(\w+)", b)
                lv = re.search(r"\.lvl\s*=\s*(\d+)", b)
                if sp and lv and sp.group(1) in const_no:
                    e = [const_no[sp.group(1)], int(lv.group(1))]
                    mv = re.search(r"\.moves\s*=\s*\((.*?)\)", b)
                    it = re.search(r"\.heldItem\s*=\s*ITEM_(\w+)", b)
                    extra = {}
                    if mv:
                        extra["moves"] = [move_by_const[x]["id"] for x in re.findall(r"MOVE_(\w+)", mv.group(1)) if x != "NONE"]
                    if it and it.group(1) != "NONE":
                        extra["item"] = item_name(it.group(1))
                    mons.append(e + ([extra] if extra else []))
            parties[v][m.group(1)] = mons
    trainer_maps = {}
    for c, text in scripts["firered"].items():
        for t in re.findall(r"trainerbattle\w*\s+TRAINER_(\w+)", text):
            trainer_maps.setdefault(t, [])
            if c not in trainer_maps[t]:
                trainer_maps[t].append(c)
    def trainers(version):
        out = {}
        for t, body in trainer_info.items():
            if t not in trainer_maps:
                continue
            cls = field(body, "trainerClass", "").replace("TRAINER_CLASS_", "")
            pname = re.search(r'trainerName = _\("(.*)"\)', body)
            pname = pname.group(1).title() if pname else ""
            party = re.search(r"\((sParty_\w+)\)", body)
            team = parties[version].get(party.group(1), []) if party else []
            boss = cls in ("LEADER", "ELITE_FOUR", "CHAMPION", "BOSS", "RIVAL_EARLY", "RIVAL_LATE") or "ROCKET_ADMIN" in t
            cn = CLASS.get(cls, (cls.title(), cls.title()))[0 if LANG == "de" else 1]
            up = pname.upper().replace(".", "").replace(" ", "_")
            if cls in ("LEADER", "ELITE_FOUR", "BOSS"):
                who = re.sub(r"^(LEADER|ELITE_FOUR|BOSS)_|_2$", "", t)
                nm = BOSS_NAME.get(who, pname) if LANG == "de" else BOSS_EN.get(who, pname)
                name = f"{cn} {nm}"
            elif "ROCKET_ADMIN" in t:
                name = T("Rocket-Vorstand", "Rocket Admin")
            elif cls in ("RIVAL_EARLY", "RIVAL_LATE", "CHAMPION"):
                name = T("Rivale Blau", "Rival Blue") if cls != "CHAMPION" else T("Champ Blau", "Champion Blue")
            else:
                name = cn if LANG == "de" else f"{cn} {pname}".strip()
            out[t] = {"cls": cls, "name": name, "team": team, "where": "", "boss": boss, "maps": trainer_maps[t],
                      "double": field(body, "doubleBattle", "FALSE") == "TRUE"}
            pic = field(body, "trainerPic", "").replace("TRAINER_PIC_", "").lower().replace("cooltrainer", "cool_trainer")
            if pic:
                out[t]["pic"] = [f"graphics/trainers/front_pics/{pic}_front_pic.png", f"graphics/trainers/palettes/{pic}.pal"]
            if up and LANG == "de" and not boss:
                out[t]["en"] = pname
        return out
    tr = {v: trainers(v) for v in VERSIONS}

    # ---------------------------------------------------------------- wild Pokémon
    wild = json.loads(tree["src/data/wild_encounters.json"])["wild_encounter_groups"][0]
    rates = {f["type"]: f["encounter_rates"] for f in wild["fields"]}
    groups = {f["type"]: f.get("groups") for f in wild["fields"]}
    locs = {v: {} for v in VERSIONS}

    def add(v, no, e):
        locs[v].setdefault(no, []).append(e)
    for enc in wild["encounters"]:
        lab = enc["base_label"]
        v = "firered" if lab.endswith("_FireRed") else "leafgreen" if lab.endswith("_LeafGreen") else None
        vs = [v] if v else list(VERSIONS)
        mp = enc["map"][4:]
        for kind, how in (("land_mons", "grass"), ("water_mons", "water"), ("rock_smash_mons", "rock")):
            if kind in enc:
                r = rates[kind]
                for slot, mon in enumerate(enc[kind]["mons"]):
                    for vv in vs:
                        add(vv, const_no[mon["species"][8:]], {"map": mp, "how": how, "lv": [mon["min_level"], mon["max_level"]], "p": r[slot] / 100})
        if "fishing_mons" in enc:
            r = rates["fishing_mons"]
            for rod, slots in groups["fishing_mons"].items():
                total = sum(r[s] for s in slots)
                for s in slots:
                    mon = enc["fishing_mons"]["mons"][s]
                    for vv in vs:
                        add(vv, const_no[mon["species"][8:]], {"map": mp, "how": {"old_rod": "old", "good_rod": "good", "super_rod": "super"}[rod],
                                                              "lv": [mon["min_level"], mon["max_level"]], "p": r[s] / total})
    # static encounters, gifts, trades, prizes
    trades_c = {}
    for v in VERSIONS:
        ttext = other[v]["src/data/ingame_trades.h"]
        for m in re.finditer(r"\[INGAME_TRADE_(\w+)\]\s*=\s*\{(.*?)\n    \}", ttext, re.S):
            b = m.group(2)
            trades_c.setdefault(v, {})[m.group(1)] = {"get": const_no[re.search(r"\.species = SPECIES_(\w+)", b).group(1)],
                                                     "give": const_no[re.search(r"\.requestedSpecies = SPECIES_(\w+)", b).group(1)],
                                                     "nick": re.search(r'\.nickname = _\("(.*?)"\)', b).group(1).title()}
    for v in VERSIONS:
        for c, text in scripts[v].items():
            for sp, lv, after in re.findall(r"setwildbattle SPECIES_(\w+), (\d+)\s*\n\s*(.*)", text):
                if "Marowak" not in after:   # the ghost in Pokémon Tower can't be caught
                    add(v, const_no[sp], {"map": c, "how": "static", "lv": [int(lv), int(lv)]})
            for sp, lv in re.findall(r"seteventmon SPECIES_(\w+), (\d+)", text):
                add(v, const_no[sp], {"map": c, "how": "event", "lv": [int(lv), int(lv)]})
            for sp, lv in re.findall(r"givemon SPECIES_(\w+), (\d+)", text):
                add(v, const_no[sp], {"map": c, "how": "gift", "lv": [int(lv), int(lv)]})
            for sp in re.findall(r"giveegg SPECIES_(\w+)", text):
                add(v, const_no[sp], {"map": c, "how": "egg"})
            for t in re.findall(r"setvar VAR_0x8008, INGAME_TRADE_(\w+)", text):
                x = trades_c[v][t]
                add(v, x["get"], {"map": c, "how": "trade", "give": x["give"], "nick": x["nick"]})
        # Game Corner: species and price per version, level from the matching Give script
        text = scripts[v]["CELADON_CITY_GAME_CORNER_PRIZE_ROOM"]
        lvls = {}
        for name, body in re.findall(r"EventScript_Give(\w+)::\s*\n(.*?)\n\s*end", text, re.S):
            m = re.search(r"givemon VAR_TEMP_1, (\d+)", body)
            if m:
                lvls[key(name)] = int(m.group(1))
        for sp, coins in re.findall(r"setvar VAR_TEMP_1, SPECIES_(\w+)\s*\n\s*setvar VAR_TEMP_2, (\d+)", text):
            add(v, const_no[sp], {"map": "CELADON_CITY_GAME_CORNER_PRIZE_ROOM", "how": "prize", "lv": [lvls.get(key(sp), 0)] * 2, "coins": int(coins)})
    content = os.path.join(ROOT, "content/frlg")
    gifts = json.load(open(os.path.join(content, "gifts.json"), encoding="utf-8"))
    for v in VERSIONS:
        for g in gifts.get(v, []) + gifts.get("both", []):
            e = {"map": g["map"], "how": g.get("how", "gift")}
            if "lv" in g:
                e["lv"] = [g["lv"], g["lv"]]
            e["note"] = g.get("note" if LANG == "de" else "note_en", g.get("note", ""))
            add(v, g["no"], e)

    # ---------------------------------------------------------------- which Pokémon are there
    pre = {}
    for c in const_no:
        for e in evo_list(c):
            pre[e["to"]] = const_no[c]
    def egg_groups(no):
        b = info[no_const[no]]
        return re.findall(r"EGG_GROUP_(\w+)", field(b, "eggGroups", "") or "")
    def obtainable(v):
        have = {no for no, l in locs[v].items() if any(e["how"] != "event" for e in l)}
        changed = True
        while changed:
            changed = False
            for no in list(have):
                for e in evo_list(no_const[no]):
                    if e.get("when"):
                        continue   # no clock in FireRed/LeafGreen: Espeon and Umbreon only by trade
                    if e["to"] not in have:
                        have.add(e["to"]); changed = True
                # breeding: the first stage hatches from an egg (Four Island's Day Care)
                if no in pre and "UNDISCOVERED" not in egg_groups(no) or (no in pre and no_const[no] in ("PIKACHU", "CLEFAIRY", "JIGGLYPUFF")):
                    root = no
                    while root in pre:
                        root = pre[root]
                        if ident_of[root] in NO_BREED:
                            break
                        if root not in have:
                            have.add(root); changed = True
        return have
    have = {v: obtainable(v) for v in VERSIONS}
    events = {no for v in VERSIONS for no, l in locs[v].items() if all(e["how"] == "event" for e in l)}
    dex = sorted(set(range(1, 152)) | have["firered"] | have["leafgreen"] | events)

    # ---------------------------------------------------------------- pictures and cries in the pret archive
    incbin = dict(re.findall(r"(\w+)\[\] = INCBIN_U\d+\(\"([^\"]+)\"\)", tree["src/data/graphics/pokemon.h"]))
    def png(sym, ext):
        return re.sub(r"\.(4bpp|gbapal)(\.lz)?$", ext, incbin[sym])
    front = dict(re.findall(r"SPECIES_SPRITE\((\w+), (\w+)\)", tree["src/data/pokemon_graphics/front_pic_table.h"]))
    pal = dict(re.findall(r"SPECIES_PAL\((\w+), (\w+)\)", tree["src/data/pokemon_graphics/palette_table.h"]))
    shiny = dict(re.findall(r"SPECIES_SHINY_PAL\((\w+), (\w+)\)", tree["src/data/pokemon_graphics/shiny_palette_table.h"]))
    # the cry table is in the game's cry order (Hoenn shuffled); its labels name the species: Cry_NidoranF
    cry_file = {key(l[4:]): f.replace(".bin", ".wav") for l, f in re.findall(r"^(Cry_\w+)::\s*\n\s*\.incbin \"([^\"]+)\"", tree["sound/direct_sound_data.inc"], re.M)}
    cry_of = {c: cry_file[key(c)] for c in const_no if key(c) in cry_file}

    # ---------------------------------------------------------------- Pokémon entries
    names = {int(k): r["name"] for k, r in sp_names.items()}
    pokemon = []
    for no in dex:
        c = no_const[no]
        b = info[c]
        abil = [a for a in re.findall(r"ABILITY_(\w+)", field(b, "abilities", "")) if a != "NONE"]
        abilities = []
        for a in dict.fromkeys(abil):
            aid = ab_id.get(a.lower().replace("_", "-"))
            abilities.append({"name": ab_name.get(aid, a.title()), "text": g1.clean(ab_txt.get(aid, (0, ""))[1])})
        types = list(dict.fromkeys(x.lower() for x in re.findall(r"TYPE_(\w+)", field(b, "types", ""))))
        gender = field(b, "genderRatio", "")
        if "GENDERLESS" in gender:
            fem = -1
        elif "PERCENT_FEMALE" in gender:
            fem = float(re.search(r"PERCENT_FEMALE\(([\d.]+)\)", gender).group(1))
        else:
            fem = {"MON_MALE": 0, "MON_FEMALE": 100}.get(gender, 50)
        sz = size[str(no)]
        p = {"no": no, "name": names[no], "en": sp_en[str(no)]["name"], "genus": g1.genus(sp_names[str(no)]["genus"]), "types": types,
             "stats": {"hp": int(field(b, "baseHP")), "atk": int(field(b, "baseAttack")), "def": int(field(b, "baseDefense")),
                       "spa": int(field(b, "baseSpAttack")), "spd2": int(field(b, "baseSpDefense")), "spd": int(field(b, "baseSpeed"))},
             "catch": int(field(b, "catchRate")), "exp": int(field(b, "expYield")),
             "growth": GROWTH[field(b, "growthRate")][0 if LANG == "de" else 1], "abilities": abilities, "female": fem,
             "eggGroups": [x.replace("_", " ").title() for x in dict.fromkeys(egg_groups(no))], "hatch": int(field(b, "eggCycles", "0")),
             "height": int(sz["height"]) / 10, "weight": int(sz["weight"]) / 10,
             "dex": {v: g1.clean(flavor.get((str(no), v), "")) for v in VERSIONS},
             "learn": {"frlg": learn["firered"][c]}, "tm": {"frlg": [tm_label(x) for x in tmhm.get(c, [])]},
             "tutor": tutor.get(c, []), "egg": egg.get(c, []), "evo": evo_list(c), "cry": cry_of[c],
             "gfx": [png(front[c], ".png"), png(pal[c], ".pal"), png(shiny[c], ".pal")]}
        if learn["leafgreen"][c] != learn["firered"][c]:
            p["learn"]["lg"] = learn["leafgreen"][c]
        for it in ("itemCommon", "itemRare"):
            x = field(b, it, "ITEM_NONE")[5:]
            if x != "NONE":
                p.setdefault("held", []).append(item_name(x))
        if no not in have["firered"] | have["leafgreen"]:
            p["event"] = True   # only from official events (Mew, Lugia, Ho-Oh, Deoxys)
        pokemon.append(p)
    by_no = {p["no"]: p for p in pokemon}
    for p in pokemon:
        if p["no"] in pre and pre[p["no"]] in by_no:
            p["from"] = pre[p["no"]]
        p["evo"] = [e for e in p["evo"] if e["to"] in by_no]
        if "from" not in p and not any(locs[v].get(p["no"]) for v in VERSIONS) and p["evo"]:
            # a baby that only hatches from an egg: the Pokémon to leave at the Day Care
            p["breed"] = sorted({e["to"] for e in p["evo"] if any(locs[v].get(e["to"]) for v in VERSIONS)})

    loc_maps = set()
    for v in VERSIONS:
        for no, entries in locs[v].items():
            merged = {}
            for e in entries:
                k = (e["map"], e["how"], e.get("give"), e.get("coins"))
                if k not in merged:
                    merged[k] = dict(e)
                else:
                    m = merged[k]
                    if "lv" in e:
                        m["lv"] = [min(m["lv"][0], e["lv"][0]), max(m["lv"][1], e["lv"][1])]
                    if "p" in e:
                        m["p"] = round(m.get("p", 0) + e["p"], 4)
            out = list(merged.values())
            for e in out:
                if "p" in e:
                    e["p"] = round(e["p"], 3)
                loc_maps.add(e["map"])
            if no in by_no:
                by_no[no].setdefault("loc", {})[v] = out

    # ---------------------------------------------------------------- items: everything the games hand out
    price = {c: it["price"] for c, it in item_by_const.items()}
    def item_sources(v):
        src = {}
        def put(c, how, mp, **kw):
            if c in ("NONE",) or c not in item_by_const:
                return
            e = {"how": how, "map": mp} | kw
            if e not in src.setdefault(c, []):
                src[c].append(e)
        for c, mj in maps_raw.items():
            for o in mj.get("object_events", []):
                it = item_ball.get(o.get("script", ""))
                if it:
                    put(it, "ball", c)
            for bg in mj.get("bg_events", []):
                if bg.get("type") == "hidden_item":
                    put(bg["item"][5:], "hidden", c)
        for c, text in scripts[v].items():
            for label in re.findall(r"pokemart (\w+)", text):
                m = re.search(re.escape(label) + r"::?\s*\n(.*?)\.2byte ITEM_NONE", text, re.S)
                for it in re.findall(r"\.2byte ITEM_(\w+)", m.group(1) if m else ""):
                    put(it, "mart", c, price=price.get(it, 0))
            for it in re.findall(r"(?:giveitem|additem|giveitem_msg [^\n]*?,)\s*ITEM_(\w+)", text):
                put(it, "gift", c)
            if c == "CELADON_CITY_GAME_CORNER_PRIZE_ROOM":
                for it, coins in re.findall(r"setvar VAR_TEMP_1, ITEM_(\w+)\s*\n\s*setvar VAR_TEMP_2, (\d+)", text):
                    put(it, "prize", c, coins=int(coins))
            elif c == "CELADON_CITY_DEPARTMENT_STORE_ROOF":
                for it in re.findall(r"setvar VAR_0x8009, ITEM_(\w+)", text):
                    put(it, "gift", c)
                for it in re.findall(r"setvar VAR_TEMP_0, ITEM_(\w+)", text):
                    put(it, "vending", c, price=price.get(it, 0))
            else:
                for var, it in re.findall(r"setvar (VAR_\w+), ITEM_(\w+)", text):
                    if re.search(r"(?:giveitem|additem)\s+" + var, text):
                        put(it, "gift", c)
        return src
    item_src = {v: item_sources(v) for v in VERSIONS}
    hd = {t["path"][:-4] for t in json.load(open(g1.fetch(f"https://api.github.com/repos/PokeAPI/sprites/git/trees/{g1.SPRITES}:sprites/items/dream-world",
                                                           f"{CACHE}/sprites-{g1.SPRITES[:8]}-dream-world.json"), encoding="utf-8"))["tree"]}
    item_txt = {}
    for r in api["item_flavor_text"]:
        if r["language_id"] == L:
            vg = int(r["version_group_id"])
            rank = 0 if vg == 7 else vg
            prev = item_txt.get(r["item_id"])
            if prev is None or rank < prev[0]:
                item_txt[r["item_id"]] = (rank, r["flavor_text"])
    tm_items = {f"{t[0]}{t[1]:02d}": t for t in tm_list}
    def category(c, it):
        if c in tm_items:
            return "tm" if tm_items[c][0] == "TM" else "hm"
        pocket = it["pocket"]
        if pocket == "POCKET_POKE_BALLS":
            return "ball"
        if pocket == "POCKET_KEY_ITEMS":
            return "key"
        if pocket == "POCKET_BERRY_POUCH":
            return "berry"
        if c in EVO_ITEMS:
            return "evo"
        if c in BOOST:
            return "boost"
        if c in BATTLE:
            return "battle"
        if c.endswith("_MAIL"):
            return "mail"
        if c in FIELD or it["fieldUseFunc"] in ("FieldUseFunc_Repel", "FieldUseFunc_EscapeRope") or it.get("holdEffect") == "HOLD_EFFECT_NONE" and it["price"] > 0 and "Medicine" not in it["fieldUseFunc"] and it["battleUsage"] == 0:
            return "field"
        if "Medicine" in it["fieldUseFunc"] or it["fieldUseFunc"] in ("FieldUseFunc_PpUp", "FieldUseFunc_Ether") or it["battleUsage"]:
            return "med"
        return "hold"
    item_list = []
    order = [c for c in item_by_const if c != "NONE"]
    for c in order:
        it = item_by_const[c]
        where = {v: item_src[v].get(c, []) for v in VERSIONS}
        if not any(where.values()):
            continue
        cat = category(c, it)
        if cat in ("tm", "hm"):
            kind, n, mvc, label, _ = tm_items[c]
            mv = move_by_const[mvc]
            e = {"c": c, "cat": cat, "tm": label, "name": mv["name"], "move": mv["id"], "type": mv["type"], "text": mv["text"]}
        else:
            slug = item_slug(c)
            iid = slug_id.get(slug)
            text = ITEM_TEXT[c][0 if LANG == "de" else 1] if c in ITEM_TEXT else g1.clean(item_txt.get(iid, (0, ""))[1])
            if not text and LANG == "en":
                text = g1.clean(it["description_english"].replace("\\n", " "))
            e = {"c": c, "cat": cat, "name": item_name(c), "img": slug, "hd": slug in hd, "text": text}
            if not text:
                print("  Item ohne Beschreibung:", c)
        if it["price"]:
            e["price"] = it["price"]
        if c in ("ITEMFINDER", "TM_CASE", "BERRY_POUCH") or cat in ("hm", "key"):
            e.pop("price", None)
        e["where"] = {v: w for v, w in where.items() if w}
        item_list.append(e)
    cats = ["ball", "med", "battle", "boost", "evo", "berry", "hold", "field", "mail", "key", "hm", "tm"]
    item_list.sort(key=lambda e: (cats.index(e["cat"]), int(e.get("tm", "0")[2:] or 0) if e["cat"] in ("tm", "hm") else 0))
    for e in item_list:
        for w in e["where"].values():
            loc_maps.update(x["map"] for x in w)

    # ---------------------------------------------------------------- hand-written content
    tips = g1.parse_tips(open(os.path.join(content, "tips." + LANG + ".txt"), encoding="utf-8").read())
    games = g1.localize(json.load(open(os.path.join(content, "games.json"), encoding="utf-8")))
    guide = g1.parse_guide(open(os.path.join(content, "guide." + LANG + ".txt"), encoding="utf-8").read())
    for ch in guide:
        ch["games"] = ch["games"].replace("rb y", "frlg") if ch["games"] == "rb y" else ch["games"]
        b = ch.pop("bosses", {})
        ch["bosses"] = {"frlg": b.get("rb", []) + [x for x in b.get("y", []) if x not in b.get("rb", [])]}
    chart = {}
    for p in pokemon:
        p["tips"] = auto_tips(p, moves, tm_of_move) + tips.get(p["no"], [])
    for g in games["games"]:
        v = g["id"]
        o = [x for x in VERSIONS if x != v][0]
        g["have"] = sorted(n for n in have[v] if n in by_no)
        g["only"] = sorted(n for n in have[v] - have[o] if n in by_no)
        g["missing"] = sorted(n for n in have[o] - have[v] if n in by_no)

    songs = set(re.findall(r"song (\w+),", tree["sound/song_table.inc"]))
    used = set(loc_maps)
    for ch in guide:
        used.update(ch["maps"])
        for t in ch["bosses"]["frlg"]:
            if t not in tr["firered"]:
                raise SystemExit(f"Kapitel {ch['title']}: unbekannter Trainer {t}")
        for c in ch["maps"]:
            if c not in maps_raw:
                raise SystemExit(f"Kapitel {ch['title']}: unbekannte Karte {c}")
        if ch["music"] and ch["music"] not in songs:
            raise SystemExit(f"Kapitel {ch['title']}: unbekannte Musik {ch['music']}")
    for t in tr["firered"].values():
        used.update(t["maps"])

    def map_entry(c):
        mj = maps_raw[c]
        lay = layouts[mj["layout"]]
        objs = []
        for o in mj.get("object_events", []):
            if o.get("type") != "object":
                continue
            e = {"x": o["x"], "y": o["y"], "g": o["graphics_id"].replace("OBJ_EVENT_GFX_", "").lower()}
            if o.get("script") in item_ball:
                e["item"] = item_name(item_ball[o["script"]])
            if o.get("trainer_type", "TRAINER_TYPE_NONE") != "TRAINER_TYPE_NONE":
                m = re.search(re.escape(o.get("script", "")) + r"::\s*\n\s*trainerbattle\w*\s+TRAINER_(\w+)", scripts["firered"].get(c, ""))
                e["t"] = [m.group(1)] if m and m.group(1) in tr["firered"] else []
            objs.append(e)
        hidden = [[b["x"], b["y"], item_name(b["item"][5:])] for b in mj.get("bg_events", []) if b.get("type") == "hidden_item"]
        return {"label": mj["folder"], "name": map_name(c), "w": lay["width"], "h": lay["height"], "layout": lay["blockdata_filepath"],
                "primary": lay["primary_tileset"], "secondary": lay["secondary_tileset"], "music": mj["music"].lower(),
                "section": mj["region_map_section"], "type": mj["map_type"], "objs": objs, "hidden": hidden,
                "conn": [[x["map"][4:], x["direction"], x["offset"]] for x in mj.get("connections", []) or []
                         if x["direction"] in ("up", "down", "left", "right")]}
    maps = {c: map_entry(c) for c in sorted(maps_raw) if c in used or maps_raw[c]["map_type"] in ("MAP_TYPE_TOWN", "MAP_TYPE_CITY", "MAP_TYPE_ROUTE", "MAP_TYPE_OCEAN_ROUTE")}

    region, world = world_data(tree, maps_raw, layouts, maps, section_name)
    world["objgfx"] = object_pictures(tree, {o["g"] for m in maps.values() for o in m["objs"]})

    data = {
        "gen": 3,
        "moves": [{k: m[k] for k in ("id", "name", "en", "type", "power", "acc", "pp", "text")} | {"tm": tm_of_move.get(m["c"], "")} for m in moves],
        "pokemon": pokemon,
        "trainers": {"frlg": tr["firered"]} | ({"lg": {k: v for k, v in tr["leafgreen"].items() if v["team"] != tr["firered"][k]["team"]}}
                                              if any(v["team"] != tr["firered"][k]["team"] for k, v in tr["leafgreen"].items()) else {}),
        "maps": {"frlg": maps},
        "mapNames": {c: map_name(c) for c in sorted(maps_raw)},
        "games": games,
        "world": world,
        "region": {"frlg": region, "gyms": [{"n": i + 1, "city": c, "map": gm, "leader": l, "type": t, "badge": T(de, en)}
                                        for i, (c, gm, l, t, de, en) in enumerate(GYMS)]},
        "guide": guide,
        "items": item_list,
        "tutors": [move_by_const[m]["id"] for m in re.findall(r"= MOVE_(\w+),", tutor_text.split("sTutorMoves", 1)[1].split("};", 1)[0])],
        "pret": {"frlg": {"repo": PRET[0], "sha": PRET[1]}},
    }
    out = os.path.join(ROOT, f"assets/data/frlg.{LANG}.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
    print(f"frlg.{LANG}.json: {len(pokemon)} Pokémon, {len(moves)} Attacken, {len(guide)} Kapitel, {len(item_list)} Items, "
          f"{len(maps)} Karten, {os.path.getsize(out) // 1024} KB")


OUTDOOR = ("MAP_TYPE_TOWN", "MAP_TYPE_CITY", "MAP_TYPE_ROUTE", "MAP_TYPE_OCEAN_ROUTE")
# The Town Map screens: Kanto, and the three of the Sevii Islands, placed to the right of Kanto in Town Map cells
SCREENS = [("region_map_layout_kanto.h", 0, 0), ("region_map_layout_sevii_123.h", 24, 0),
           ("region_map_layout_sevii_45.h", 24, 16), ("region_map_layout_sevii_67.h", 46, 16)]
CITY_SECTIONS = ("_TOWN", "_CITY", "_ISLAND", "INDIGO_PLATEAU")


def world_data(tree, maps_raw, layouts, maps, section_name):
    """The region map of FireRed/LeafGreen: outdoor maps stitched together by their connections (each group of
    connected maps on its own), the groups placed where the game's Town Map shows them, the places of the Town Map
    with their maps, and the floors of caves, towers and buildings. Positions in steps (16 px)."""
    # Town Map cells per section; X_POKECENTER sections belong to X
    cells = {}
    for fname, ox, oy in SCREENS:
        text = tree["src/data/region_map/" + fname]
        for layer in ("LAYER_MAP", "LAYER_DUNGEON"):
            part = text.split("[" + layer + "] =", 1)[1].split("},\n    [", 1)[0] if "[" + layer + "] =" in text else ""
            rows = re.findall(r"\{(MAPSEC_[^}]*)\}", part)
            for y, row in enumerate(rows):
                for x, sec in enumerate(re.findall(r"MAPSEC_\w+", row)):
                    if sec == "MAPSEC_NONE":
                        continue
                    sec = sec.replace("_POKECENTER", "")
                    cells.setdefault(sec, []).append((x + ox, y + oy))
    def anchor(sec):
        c = cells.get(sec.replace("_POKECENTER", ""))
        return (sum(x for x, _ in c) / len(c) + 0.5, sum(y for _, y in c) / len(c) + 0.5) if c else None

    # connected groups of outdoor maps, positions from the connections
    out = {c for c, m in maps_raw.items() if m["map_type"] in OUTDOOR and not c.startswith("PROTOTYPE")}
    size = {c: (layouts[maps_raw[c]["layout"]]["width"], layouts[maps_raw[c]["layout"]]["height"]) for c in maps_raw}
    # connections both ways (a map may list only one side)
    adj = {c: [] for c in sorted(out)}
    for a in sorted(out):   # a fixed order: placement must not depend on the hash seed
        for con in maps_raw[a].get("connections") or []:
            b, d, o = con["map"][4:], con["direction"], int(con["offset"])
            if b in out and d in ("up", "down", "left", "right"):
                adj[a].append((b, d, o))
                back = {"up": "down", "down": "up", "left": "right", "right": "left"}[d]
                if not any(x == a for x, _, _ in adj.setdefault(b, [])):
                    adj[b].append((a, back, -o))
    groups, seen = [], set()
    for start in ["PALLET_TOWN"] + sorted(out):
        if start in seen:
            continue
        pos = {start: (0, 0)}
        queue = [start]
        while queue:
            a = queue.pop(0)
            ax, ay = pos[a]
            aw, ah = size[a]
            for b, d, o in adj.get(a, []):
                if b in pos:
                    continue
                bw, bh = size[b]
                pos[b] = {"up": (ax + o, ay - bh), "down": (ax + o, ay + ah), "left": (ax - bw, ay + o), "right": (ax + aw, ay + o)}[d]
                queue.append(b)
        seen.update(pos)
        # a single map without connections (Viridian Forest, the Safari Zone) is a place of its own, not part of the world
        if len(pos) > 1 or maps_raw[start]["map_type"] in ("MAP_TYPE_TOWN", "MAP_TYPE_CITY"):
            groups.append(pos)
    # steps per Town Map cell, from Kanto: map centers against their sections' cells
    pairs = []
    for c, (x, y) in groups[0].items():
        an = anchor(maps_raw[c]["region_map_section"])
        if an:
            w, h = size[c]
            pairs.append((an[0], an[1], x + w / 2, y + h / 2))
    def fit(i):
        n = len(pairs); sx = sum(p[i] for p in pairs); sy = sum(p[i + 2] for p in pairs)
        sxx = sum(p[i] ** 2 for p in pairs); sxy = sum(p[i] * p[i + 2] for p in pairs)
        k = (n * sxy - sx * sy) / (n * sxx - sx * sx)
        return k, (sy - k * sx) / n
    (kx, bx), (ky, by) = fit(0), fit(1)
    k0 = groups[0]
    print(f"  Stadtkarte: {kx:.1f}/{ky:.1f} Schritte je Feld, Kanto x {min(x for x, _ in k0.values())}..{max(x + size[c][0] for c, (x, y) in k0.items())}")
    placed, boxes = {}, []
    for gi, g in enumerate(groups):
        if gi == 0:
            dx = dy = 0
        else:
            ans = [(anchor(maps_raw[c]["region_map_section"]), c) for c in g]
            ans = [(a, c) for a, c in ans if a]
            if not ans:
                continue   # no place on the Town Map (Navel Rock, Birth Island): not part of the region map
            want_x = sum(kx * a[0] + bx for a, _ in ans) / len(ans)
            want_y = sum(ky * a[1] + by for a, _ in ans) / len(ans)
            have_x = sum(g[c][0] + size[c][0] / 2 for _, c in ans) / len(ans)
            have_y = sum(g[c][1] + size[c][1] / 2 for _, c in ans) / len(ans)
            dx, dy = round(want_x - have_x), round(want_y - have_y)
        x0 = min(x for x, _ in g.values()) + dx; y0 = min(y for _, y in g.values()) + dy
        x1 = max(x + size[c][0] for c, (x, y) in g.items()) + dx; y1 = max(y + size[c][1] for c, (x, y) in g.items()) + dy
        while any(x0 < b[2] + 6 and b[0] < x1 + 6 and y0 < b[3] + 6 and b[1] < y1 + 6 for b in boxes):
            dx += 8; x0 += 8; x1 += 8   # a group may not cover another one
        boxes.append((x0, y0, x1, y1))
        for c, (x, y) in g.items():
            placed[c] = (x + dx, y + dy)
    mx = min(x for x, _ in placed.values()) - 8; my = min(y for _, y in placed.values()) - 8
    def entry(c, x=0, y=0):
        lay = layouts[maps_raw[c]["layout"]]
        return {"id": c, "x": x, "y": y, "w": lay["width"], "h": lay["height"], "layout": lay["blockdata_filepath"],
                "primary": lay["primary_tileset"], "secondary": lay["secondary_tileset"], "town": maps_raw[c]["map_type"] in ("MAP_TYPE_TOWN", "MAP_TYPE_CITY")}
    wmaps = [entry(c, x - mx, y - my) for c, (x, y) in sorted(placed.items())]
    W = max(m["x"] + m["w"] for m in wmaps) + 8
    H = max(m["y"] + m["h"] for m in wmaps) + 8
    # places of the Town Map: every section with cells, its maps; town map coordinates in cells (Sevii shifted)
    by_sec = {}
    for c, m in maps_raw.items():
        if c.startswith(("PROTOTYPE", "BATTLE_COLOSSEUM", "TRADE_CENTER", "RECORD_CORNER", "UNION_ROOM")):
            continue
        by_sec.setdefault(m["region_map_section"].replace("_POKECENTER", ""), []).append(c)
    places = []
    for sec, ms in sorted(by_sec.items()):
        an = anchor(sec)
        if not an:
            continue
        ms = sorted(ms, key=lambda c: (c not in placed, c))
        kind = "route" if re.match(r"MAPSEC_ROUTE_\d+$", sec) else "city" if sec.endswith(CITY_SECTIONS) and "BIRTH" not in sec and "OUTCAST" not in sec else "place"
        places.append({"id": sec[7:], "x": round(an[0], 2), "y": round(an[1], 2), "maps": ms, "outdoor": any(c in placed for c in ms),
                       "name": section_name(sec), "kind": kind})
    # dungeon floors: the indoor maps of places that are no town or route, and the outdoor maps that did not fit
    dungeons = []
    for pl in places:
        if pl["kind"] in ("city", "route"):
            continue
        for c in pl["maps"]:
            if c not in placed:
                dungeons.append(entry(c))
    # metatile behaviours for the overview: water and tall grass
    mb = {m.group(1): int(m.group(2), 16) for m in re.finditer(r"#define (MB_\w+) 0x([0-9A-Fa-f]+)", tree["include/constants/metatile_behaviors.h"])}
    water = sorted(v for k, v in mb.items() if any(w in k for w in ("WATER", "WATERFALL", "OCEAN", "POND", "CURRENT", "SEAWEED")) and "SHALLOW" not in k and "PUDDLE" not in k)
    grass = sorted(v for k, v in mb.items() if "TALL_GRASS" in k or "LONG_GRASS" in k)
    # tilesets: their folder (tiles.png, palettes/NN.pal, metatiles.bin, metatile_attributes.bin)
    incbin = {}
    for path in ("src/graphics.c", "src/data/tilesets/graphics.h", "src/data/tilesets/metatiles.h"):
        for m in re.finditer(r"(\w+)\[\]\s*=\s*INCBIN_\w+\(\"([^\"]+)\"\)", tree.get(path, "")):
            incbin[m.group(1)] = m.group(2)
    tilesets = {}
    for m in re.finditer(r"const struct Tileset (\w+) =\s*\{(.*?)\};", tree["src/data/tilesets/headers.h"], re.S):
        tiles = re.search(r"\.tiles = (\w+)", m.group(2)).group(1)
        meta = re.search(r"\.metatiles = (\w+)", m.group(2)).group(1)
        if tiles in incbin and meta in incbin:
            tilesets[m.group(1)] = {"dir": incbin[tiles].rsplit("/", 1)[0], "secondary": "TRUE" in re.search(r"\.isSecondary = (\w+)", m.group(2)).group(1)}
    used = {m["primary"] for m in wmaps + dungeons} | {m["secondary"] for m in wmaps + dungeons}
    for mp in maps.values():
        used |= {mp["primary"], mp["secondary"]}
    missing = used - set(tilesets)
    if missing:
        raise SystemExit("Tileset ohne Dateien: " + ", ".join(sorted(missing)))
    world = {"w": W, "h": H, "maps": wmaps, "dungeons": dungeons, "water": water, "grass": grass,
             "tilesets": {k: v for k, v in sorted(tilesets.items()) if k in used}}
    print(f"  Welt: {len(wmaps)} Karten in {len(boxes)} Gruppen, {len(dungeons)} Etagen, {len(places)} Orte, {W}x{H} Schritte")
    return places, world


def object_pictures(tree, used):
    """The overworld picture of each object kind the maps use: {"youngster": [png, pal, width, height]}."""
    ptr = dict(re.findall(r"\[OBJ_EVENT_GFX_(\w+)\]\s*=\s*&(\w+),", tree["src/data/object_events/object_event_graphics_info_pointers.h"]))
    info = {m.group(1): m.group(2) for m in re.finditer(r"const struct ObjectEventGraphicsInfo (\w+) = \{(.*?)\};", tree["src/data/object_events/object_event_graphics_info.h"], re.S)}
    pics = {m.group(1): m.group(2) for m in re.finditer(r"static const struct SpriteFrameImage (\w+)\[\] = \{\s*\n?\s*(?:overworld_frame|obj_frame_tiles)\((\w+)", tree["src/data/object_events/object_event_pic_tables.h"])}
    files = dict(re.findall(r"(\w+)\[\] = INCBIN_U\d+\(\"([^\"]+)\"\)", tree["src/data/object_events/object_event_graphics.h"]))
    tags = {t: p for p, t in re.findall(r"\{(gObjectEventPal_\w+),\s*(OBJ_EVENT_PAL_TAG_\w+)\}", tree["src/event_object_movement.c"])}
    out = {}
    for g in sorted(used):
        inf = info.get(ptr.get(g.upper(), ""))
        if not inf:
            continue
        pic = pics.get(re.search(r"\.images = (\w+)", inf).group(1))
        pal = tags.get(re.search(r"\.paletteTag = (\w+)", inf).group(1))
        if not pic or not pal or pic not in files or pal not in files:
            continue
        out[g] = [re.sub(r"\.4bpp(\.lz)?$", ".png", files[pic]), files[pal].replace(".gbapal", ".pal"),
                  int(re.search(r"\.width = (\d+)", inf).group(1)), int(re.search(r"\.height = (\d+)", inf).group(1))]
    return out


def cpp_filter_all(tree, version):
    """The files whose content differs between the versions, filtered for one; the rest as they are."""
    return {p: cpp_filter(t, version) if ("FIRERED" in t or "LEAFGREEN" in t) else t for p, t in tree.items()}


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
WEAK_EFFECTS = {"EFFECT_RAZOR_WIND", "EFFECT_SKY_ATTACK", "EFFECT_SKULL_BASH", "EFFECT_SOLAR_BEAM", "EFFECT_OHKO", "EFFECT_EXPLOSION",
                "EFFECT_RECHARGE", "EFFECT_LEVEL_DAMAGE", "EFFECT_DRAGON_RAGE", "EFFECT_SONICBOOM", "EFFECT_SUPER_FANG", "EFFECT_FOCUS_PUNCH",
                "EFFECT_FUTURE_SIGHT", "EFFECT_SNORE", "EFFECT_DREAM_EATER", "EFFECT_SPIT_UP", "EFFECT_FAKE_OUT", "EFFECT_ERUPTION",
                "EFFECT_FLAIL", "EFFECT_RETURN", "EFFECT_FRUSTRATION", "EFFECT_PRESENT", "EFFECT_MAGNITUDE", "EFFECT_ROLLOUT",
                "EFFECT_LOW_KICK", "EFFECT_HIDDEN_POWER", "EFFECT_TRIPLE_KICK", "EFFECT_BIDE", "EFFECT_RAMPAGE", "EFFECT_REVENGE",
                "EFFECT_SEMI_INVULNERABLE", "EFFECT_OVERHEAT", "EFFECT_SUPERPOWER", "EFFECT_ENDEAVOR", "EFFECT_COUNTER", "EFFECT_MIRROR_COAT",
                "EFFECT_PSYWAVE", "EFFECT_LOW_KICK", "EFFECT_SECRET_POWER", "EFFECT_WEATHER_BALL", "EFFECT_FALSE_SWIPE"}


def auto_tips(p, moves, tm_of_move):
    """Tips that follow from the data: four-times weaknesses, immunities, the Gen 3 physical/special split by type, a
    strong move set from level-up moves and TMs."""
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
        tips.append(T("In Gen 3 entscheidet der Typ einer Attacke, ob sie physisch oder speziell ist. ", "In Gen 3 a move's type decides whether it is physical or special. ")
                    + (T(f"Mit Angriff {s['atk']} gegenüber Sp. Ang. {s['spa']} lohnen sich physische Typen: Normal, Kampf, Flug, Gift, Boden, Gestein, Käfer, Geist, Stahl.",
                         f"With Attack {s['atk']} against Sp. Atk {s['spa']}, go for physical types: Normal, Fighting, Flying, Poison, Ground, Rock, Bug, Ghost, Steel.")
                       if phys else
                       T(f"Mit Sp. Ang. {s['spa']} gegenüber Angriff {s['atk']} lohnen sich spezielle Typen: Feuer, Wasser, Pflanze, Elektro, Psycho, Eis, Drache, Unlicht.",
                         f"With Sp. Atk {s['spa']} against Attack {s['atk']}, go for special types: Fire, Water, Grass, Electric, Psychic, Ice, Dragon, Dark.")))
    learn = {mid for _, mid in p["learn"]["frlg"]}
    tms = set(p["tm"]["frlg"])
    pool = [m for m in moves if m["power"] > 1 and (m["id"] in learn or tm_of_move.get(m["c"]) in tms) and m["effect"] not in WEAK_EFFECTS]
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
    status = ["THUNDER_WAVE", "SLEEP_POWDER", "HYPNOSIS", "SPORE", "LOVELY_KISS", "SING", "STUN_SPORE", "GLARE", "WILL_O_WISP", "TOXIC",
              "SWORDS_DANCE", "DRAGON_DANCE", "BULK_UP", "CALM_MIND", "AMNESIA", "AGILITY", "RECOVER", "SOFT_BOILED", "REST"]
    known = {m["c"]: m for m in moves if m["id"] in learn or tm_of_move.get(m["c"]) in tms}
    extra = [known[c] for c in status if c in known][:1]
    if pick:
        tips.append(T("Starkes Set für den Durchlauf: ", "A strong set for the playthrough: ") + ", ".join(m["name"] for m in (pick + extra)[:4]) + ".")
    return tips


if __name__ == "__main__":
    main()
