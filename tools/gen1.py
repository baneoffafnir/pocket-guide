#!/usr/bin/env python3
"""Builds assets/data/gen1.de.json and gen1.en.json: every Gen 1 fact the app shows, in German and English.

Facts come from the pret disassemblies of Red/Blue and Yellow (stats, types, moves, learnsets, wild data, trainers,
items, maps), German names and Pokédex texts from PokeAPI, the hand-written parts (walkthrough, tips, edition
differences) from content/gen1/. Graphics, music and cries are NOT put into the app: it loads them at runtime.

    python3 -I tools/gen1.py <cache dir> <project dir>
"""
import csv
import io
import json
import os
import re
import sys
import tarfile
import urllib.request

PRET = {"rb": ("pokered", "1982c0c7c5fee5ce28c6e3406cca1f4dc6b2b9c7"),
        "y": ("pokeyellow", "b452f2ab07185075140061c5084ab866d5e4a794")}
POKEAPI = "5787c890a4d0650e4c624bf1d17e5e7286b4500c"
CSVS = ["pokemon_species_names", "pokemon_species_flavor_text", "pokemon", "moves", "move_names", "move_flavor_text",
        "items", "item_names", "item_flavor_text"]
# The item pictures the app loads (same pinned commit as its Pokémon pictures): the smooth Dream World artwork where
# there is one, else the small bag icon.
SPRITES = "0d6e185f8fae244c5b0defb4d0e5b9aca4db9ed1"
DE, EN = "6", "9"

CACHE, ROOT = sys.argv[1], sys.argv[2]
LANG = "de"



def genus(g):
    """PokeAPI leaves the suffix off many German categories ("Raupe", "DNS"); the games say "Raupen-Pokémon"."""
    if not g or "Pokémon" in g or "Pokemon" in g:
        return g
    return g + ("Pokémon" if g.endswith("-") else "-Pokémon")

def T(de, en):
    """The text for the language being built."""
    return de if LANG == "de" else en


def fetch(url, dest):
    if not os.path.exists(dest):
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        req = urllib.request.Request(url, headers={"User-Agent": "dexpedition-build"})
        with urllib.request.urlopen(req, timeout=120) as r:
            data = r.read()
        with open(dest + ".part", "wb") as f:
            f.write(data)
        os.replace(dest + ".part", dest)
    return dest


def pret_tree(key):
    repo, sha = PRET[key]
    tgz = fetch(f"https://codeload.github.com/pret/{repo}/tar.gz/{sha}", f"{CACHE}/{repo}-{sha}.tar.gz")
    files = {}
    with tarfile.open(tgz) as t:
        for m in t.getmembers():
            if m.isfile() and m.name.endswith(".asm"):
                files[m.name.split("/", 1)[1]] = t.extractfile(m).read().decode("utf-8")
    return files


def pokeapi(name):
    p = fetch(f"https://raw.githubusercontent.com/PokeAPI/pokeapi/{POKEAPI}/data/v2/csv/{name}.csv", f"{CACHE}/pokeapi-{POKEAPI[:8]}/{name}.csv")
    with open(p, encoding="utf-8") as f:
        return list(csv.DictReader(f))


def lines(text):
    """Asm lines without comments, stripped, empty ones dropped."""
    out = []
    for l in text.split("\n"):
        l = l.split(";", 1)[0].rstrip()
        if l.strip():
            out.append(l)
    return out


def args(l):
    """'db 3, PIDGEY' -> ['3', 'PIDGEY']"""
    l = l.strip()
    parts = l.split(None, 1)
    return [a.strip() for a in parts[1].split(",")] if len(parts) > 1 else []


def num(s):
    s = s.strip()
    if s.startswith("$"):
        return int(s[1:], 16)
    if s.startswith("%"):
        return int(s[1:], 2)
    return int(s)


def ifdef_filter(text, version):
    """Keeps the lines that the given version (RED / BLUE / YELLOW) assembles."""
    keep, stack = [], []
    for l in text.split("\n"):
        s = l.split(";", 1)[0].strip()
        m = re.match(r"IF\s+DEF\(_(\w+)\)", s)
        if m:
            stack.append(m.group(1) == version)
            continue
        if s == "ELSE" and stack:
            stack[-1] = not stack[-1]
            continue
        if s == "ENDC" and stack:
            stack.pop()
            continue
        if all(stack):
            keep.append(l)
    return "\n".join(keep)


def key(c):
    return re.sub(r"[^a-z0-9]", "", c.lower())


def norm_en(s):
    return re.sub(r"[^a-z0-9]", "", s.lower().replace("é", "e"))


# --------------------------------------------------------------------------------------------- German word lists
TYPES = ["normal", "fighting", "flying", "poison", "ground", "rock", "bug", "ghost", "fire", "water", "grass",
         "electric", "psychic", "ice", "dragon"]
TYPE_DE = {"normal": "Normal", "fighting": "Kampf", "flying": "Flug", "poison": "Gift", "ground": "Boden",
           "rock": "Gestein", "bug": "Käfer", "ghost": "Geist", "fire": "Feuer", "water": "Wasser", "grass": "Pflanze",
           "electric": "Elektro", "psychic": "Psycho", "ice": "Eis", "dragon": "Drache"}
TYPE_COLOR = {"normal": "#A8A77A", "fighting": "#C22E28", "flying": "#A98FF3", "poison": "#A33EA1", "ground": "#E2BF65",
              "rock": "#B6A136", "bug": "#A6B91A", "ghost": "#735797", "fire": "#EE8130", "water": "#6390F0",
              "grass": "#7AC74C", "electric": "#F7D02C", "psychic": "#F95587", "ice": "#96D9D6", "dragon": "#6F35FC"}
TYPE_EN = {t: t.title() for t in ["normal", "fighting", "flying", "poison", "ground", "rock", "bug", "ghost", "fire", "water",
                                   "grass", "electric", "psychic", "ice", "dragon"]}
GROWTH_EN = {"GROWTH_MEDIUM_FAST": "Medium Fast", "GROWTH_SLIGHTLY_FAST": "Slightly Fast", "GROWTH_SLIGHTLY_SLOW": "Slightly Slow",
             "GROWTH_MEDIUM_SLOW": "Medium Slow", "GROWTH_FAST": "Fast", "GROWTH_SLOW": "Slow"}
LEADER_EN = {"RIVAL1": "Rival Blue", "RIVAL2": "Rival Blue", "RIVAL3": "Champion Blue", "PROF_OAK": "Prof. Oak",
             "LT_SURGE": "Lt. Surge", "ROCKET": "Rocket Grunt", "JR_TRAINER_M": "Jr. Trainer♂", "JR_TRAINER_F": "Jr. Trainer♀",
             "POKEMANIAC": "PokéManiac", "COOLTRAINER_M": "Cooltrainer♂", "COOLTRAINER_F": "Cooltrainer♀", "PSYCHIC_TR": "Psychic",
             "UNUSED_JUGGLER": "Juggler", "BLACKBELT": "Black Belt", "FISHER": "Fisherman"}
GROWTH_DE = {"GROWTH_MEDIUM_FAST": "Mittelschnell", "GROWTH_SLIGHTLY_FAST": "Etwas schnell",
             "GROWTH_SLIGHTLY_SLOW": "Etwas langsam", "GROWTH_MEDIUM_SLOW": "Mittellangsam", "GROWTH_FAST": "Schnell",
             "GROWTH_SLOW": "Langsam"}
TRAINER_DE = {"YOUNGSTER": "Knirps", "BUG_CATCHER": "Käfersammler", "LASS": "Göre", "SAILOR": "Matrose",
              "JR_TRAINER_M": "Jungtrainer", "JR_TRAINER_F": "Jungtrainerin", "POKEMANIAC": "Pokémaniac",
              "SUPER_NERD": "Supernerd", "HIKER": "Wanderer", "BIKER": "Rowdy", "BURGLAR": "Dieb",
              "ENGINEER": "Ingenieur", "UNUSED_JUGGLER": "Jongleur", "FISHER": "Angler", "SWIMMER": "Schwimmer",
              "CUE_BALL": "Raufbold", "GAMBLER": "Zocker", "BEAUTY": "Schönheit", "PSYCHIC_TR": "Psycho",
              "ROCKER": "Rocker", "JUGGLER": "Jongleur", "TAMER": "Dompteur", "BIRD_KEEPER": "Vogelfänger",
              "BLACKBELT": "Schwarzgurt", "RIVAL1": "Rivale Blau", "PROF_OAK": "Prof. Eich", "CHIEF": "Chef",
              "SCIENTIST": "Forscher", "GIOVANNI": "Giovanni", "ROCKET": "Rocket-Rüpel",
              "COOLTRAINER_M": "Ass-Trainer", "COOLTRAINER_F": "Ass-Trainerin", "BRUNO": "Bruno", "BROCK": "Rocko",
              "MISTY": "Misty", "LT_SURGE": "Major Bob", "ERIKA": "Erika", "KOGA": "Koga", "BLAINE": "Pyro",
              "SABRINA": "Sabrina", "GENTLEMAN": "Gentleman", "RIVAL2": "Rivale Blau", "RIVAL3": "Champ Blau",
              "LORELEI": "Lorelei", "CHANNELER": "Medium", "AGATHA": "Agathe", "LANCE": "Siegfried"}
BOSSES = {"BROCK", "MISTY", "LT_SURGE", "ERIKA", "KOGA", "SABRINA", "BLAINE", "GIOVANNI", "LORELEI", "BRUNO",
          "AGATHA", "LANCE", "RIVAL1", "RIVAL2", "RIVAL3"}
ITEM_DE_EXTRA = {"ITEMFINDER": "Detektor", "COIN_CASE": "Münzkorb", "OAKS_PARCEL": "Eichs Paket",
                 "SILPH_SCOPE": "Silph Scope", "POKE_FLUTE": "Pokéflöte", "LIFT_KEY": "Liftöffner",
                 "CARD_KEY": "Türöffner", "BIKE_VOUCHER": "Rad-Coupon", "EXP_ALL": "EP-Teiler",
                 "GOLD_TEETH": "Goldzähne", "SECRET_KEY": "?-Öffner", "HELIX_FOSSIL": "Helixfossil",
                 "DOME_FOSSIL": "Domfossil", "OLD_AMBER": "Altbernstein", "MAX_ELIXER": "Top-Elixier",
                 "ELIXER": "Elixier", "PARLYZ_HEAL": "Para-Heiler", "X_SPECIAL": "X-Spezial", "SS_TICKET": "Bootsticket",
                 "TOWN_MAP": "Karte", "BICYCLE": "Fahrrad", "SURFBOARD": "Surfbrett", "SAFARI_BALL": "Safariball",
                 "POKEDEX": "Pokédex", "COIN": "Münze", "OLD_ROD": "Angel", "GOOD_ROD": "Profiangel",
                 "SUPER_ROD": "Superangel", "PP_UP": "AP-Plus", "NUGGET": "Nugget", "DIRE_HIT": "Angriffplus",
                 "GUARD_SPEC": "Megablock", "POKE_DOLL": "Poképuppe", "RARE_CANDY": "Sonderbonbon",
                 "MOON_STONE": "Mondstein", "THUNDER_STONE": "Donnerstein", "FIRE_STONE": "Feuerstein",
                 "WATER_STONE": "Wasserstein", "LEAF_STONE": "Blattstein", "FULL_RESTORE": "Top-Genesung",
                 "MAX_POTION": "Top-Trank", "HYPER_POTION": "Hypertrank", "SUPER_POTION": "Supertrank",
                 "POTION": "Trank", "ESCAPE_ROPE": "Fluchtseil", "REPEL": "Schutz", "SUPER_REPEL": "Superschutz",
                 "MAX_REPEL": "Top-Schutz", "ETHER": "Äther", "MAX_ETHER": "Top-Äther", "CARBOS": "Carbon",
                 "CALCIUM": "Kalzium", "HP_UP": "KP-Plus", "PROTEIN": "Protein", "IRON": "Eisen",
                 "FULL_HEAL": "Hyperheiler", "REVIVE": "Beleber", "MAX_REVIVE": "Top-Beleber",
                 "ANTIDOTE": "Gegengift", "BURN_HEAL": "Feuerheiler", "ICE_HEAL": "Eisheiler",
                 "AWAKENING": "Aufwecker", "POKE_BALL": "Pokéball", "GREAT_BALL": "Superball",
                 "ULTRA_BALL": "Hyperball", "MASTER_BALL": "Meisterball", "X_ATTACK": "X-Angriff",
                 "X_DEFEND": "X-Abwehr", "X_SPEED": "X-Tempo", "X_ACCURACY": "X-Treffer", "FRESH_WATER": "Tafelwasser",
                 "SODA_POP": "Sprudel", "LEMONADE": "Limonade"}

MAP_BASE = [  # (regex on the map constant, German name). First match wins; the rest of the constant becomes the floor.
    (r"^PALLET_TOWN|^REDS_HOUSE|^BLUES_HOUSE|^OAKS_LAB", "Alabastia"),
    (r"^VIRIDIAN_FOREST", "Vertania-Wald"), (r"^VIRIDIAN", "Vertania City"),
    (r"^PEWTER", "Marmoria City"), (r"^CERULEAN_CAVE", "Azuria-Höhle"), (r"^CERULEAN", "Azuria City"),
    (r"^LAVENDER", "Lavandia"), (r"^VERMILION", "Orania City"), (r"^CELADON", "Prismania City"),
    (r"^GAME_CORNER", "Prismania City"), (r"^FUCHSIA|^WARDENS_HOUSE", "Fuchsania City"),
    (r"^CINNABAR|^POKEMON_MANSION", "Zinnoberinsel"), (r"^INDIGO_PLATEAU|^LORELEIS|^BRUNOS|^AGATHAS|^LANCES|^CHAMPIONS|^HALL_OF_FAME", "Indigo Plateau"),
    (r"^SAFFRON|^SILPH_CO|^COPYCATS|^FIGHTING_DOJO|^MR_PSYCHICS", "Saffronia City"),
    (r"^MT_MOON", "Mondberg"), (r"^ROCK_TUNNEL", "Felstunnel"), (r"^POWER_PLANT", "Kraftwerk"),
    (r"^SEAFOAM", "Seeschauminseln"), (r"^POKEMON_TOWER", "Pokémon-Turm"), (r"^VICTORY_ROAD", "Siegesstraße"),
    (r"^SAFARI_ZONE", "Safari-Zone"), (r"^ROCKET_HIDEOUT", "Rocket-Versteck"), (r"^DIGLETTS_CAVE", "Digda-Höhle"),
    (r"^SS_ANNE", "M.S. Anne"), (r"^UNDERGROUND_PATH", "Tunnelpfad"), (r"^MUSEUM", "Marmoria City"),
    (r"^BILLS_HOUSE", "Bills Haus"), (r"^DAYCARE", "Pension"), (r"^NAME_RATERS", "Lavandia"),
    (r"^BIKE_SHOP", "Azuria City"), (r"^MR_FUJIS", "Lavandia"), (r"^SUMMER_BEACH_HOUSE", "Strandhaus"),
]
FLOOR = {"1F": "EG", "2F": "1. OG", "3F": "2. OG", "4F": "3. OG", "5F": "4. OG", "6F": "5. OG", "7F": "6. OG",
         "8F": "7. OG", "9F": "8. OG", "10F": "9. OG", "11F": "10. OG", "B1F": "UG 1", "B2F": "UG 2", "B3F": "UG 3",
         "B4F": "UG 4", "ROOF": "Dach"}
PART_DE = {"GYM": "Arena", "POKECENTER": "Pokémon-Center", "MART": "Pokémon-Supermarkt", "GATE": "Tor",
           "HOUSE": "Haus", "TRADE": "Tausch", "DOCK": "Hafen", "SCHOOL": "Schule", "DEPT_STORE": "Kaufhaus",
           "MANSION": "Villa", "HOTEL": "Hotel", "DINER": "Restaurant", "LAB": "Labor", "EAST": "Ost",
           "WEST": "West", "NORTH": "Nord", "CENTER": "Mitte", "REST": "Rasthaus", "SECRET": "Geheimhaus",
           "ELEVATOR": "Aufzug", "BOW": "Bug", "ROOMS": "Kabinen", "KITCHEN": "Küche", "CAPTAINS_ROOM": "Kapitän",
           "GAME_CORNER": "Spielhalle", "PRIZE_ROOM": "Preisbörse", "FOSSIL_ROOM": "Fossilraum",
           "FISHING": "Angler", "GOOD_ROD": "Profiangel", "SUPER_ROD": "Superangel", "OLD_ROD": "Angel",
           "ENTRANCE": "Eingang", "TUNNEL": "Tunnel", "ROOF_ROOM": "Dachraum", "CHIEF": "Bürgermeister",
           "FAN_CLUB": "Fanclub", "BURNED": "verbrannt", "UNDERGROUND": "Tunnel", "NS": "Nord-Süd", "WE": "West-Ost"}


MAP_BASE_EN = {"Alabastia": "Pallet Town", "Vertania-Wald": "Viridian Forest", "Vertania City": "Viridian City",
               "Marmoria City": "Pewter City", "Azuria-Höhle": "Cerulean Cave", "Azuria City": "Cerulean City",
               "Lavandia": "Lavender Town", "Orania City": "Vermilion City", "Prismania City": "Celadon City",
               "Fuchsania City": "Fuchsia City", "Zinnoberinsel": "Cinnabar Island", "Indigo Plateau": "Indigo Plateau",
               "Saffronia City": "Saffron City", "Mondberg": "Mt. Moon", "Felstunnel": "Rock Tunnel", "Kraftwerk": "Power Plant",
               "Seeschauminseln": "Seafoam Islands", "Pokémon-Turm": "Pokémon Tower", "Siegesstraße": "Victory Road",
               "Safari-Zone": "Safari Zone", "Rocket-Versteck": "Rocket Hideout", "Digda-Höhle": "Diglett's Cave",
               "M.S. Anne": "S.S. Anne", "Tunnelpfad": "Underground Path", "Bills Haus": "Bill's House", "Pension": "Day Care",
               "Strandhaus": "Beach House", "Dein Haus": "Your House", "Haus von Blau": "Blue's House", "Eichs Labor": "Oak's Lab",
               "Museum": "Museum", "Fahrradladen": "Bike Shop", "Spielhalle": "Game Corner", "Namensbewerter": "Name Rater",
               "Mr. Fujis Haus": "Mr. Fuji's House", "Haus der Nachahmerin": "Copycat's House", "Kampf-Dojo": "Fighting Dojo",
               "Mr. Psychos Haus": "Mr. Psychic's House", "Silph Co.": "Silph Co.", "Loreleis Raum": "Lorelei's Room",
               "Brunos Raum": "Bruno's Room", "Agathes Raum": "Agatha's Room", "Siegfrieds Raum": "Lance's Room",
               "Raum des Champs": "Champion's Room", "Ruhmeshalle": "Hall of Fame", "Haus des Wärters": "Warden's House",
               "Pokémon-Haus": "Pokémon Mansion"}
PART_EN = {"EG": "1F", "1. OG": "2F", "2. OG": "3F", "3. OG": "4F", "4. OG": "5F", "5. OG": "6F", "6. OG": "7F", "7. OG": "8F",
           "8. OG": "9F", "9. OG": "10F", "10. OG": "11F", "UG 1": "B1F", "UG 2": "B2F", "UG 3": "B3F", "UG 4": "B4F", "Dach": "Roof",
           "Arena": "Gym", "Pokémon-Center": "Pokémon Center", "Pokémon-Supermarkt": "Poké Mart", "Tor": "Gate", "Haus": "House",
           "Tausch": "Trade", "Hafen": "Dock", "Schule": "School", "Kaufhaus": "Dept. Store", "Villa": "Mansion", "Labor": "Lab",
           "Ost": "East", "West": "West", "Nord": "North", "Mitte": "Center", "Rasthaus": "Rest House", "Geheimhaus": "Secret House",
           "Aufzug": "Elevator", "Bug": "Bow", "Kabinen": "Rooms", "Küche": "Kitchen", "Kapitän": "Captain", "Preisbörse": "Prize Room",
           "Fossilraum": "Fossil Room", "Angler": "Fisher", "Profiangel": "Good Rod", "Superangel": "Super Rod", "Angel": "Old Rod",
           "Eingang": "Entrance", "Bürgermeister": "Chief", "Fanclub": "Fan Club", "verbrannt": "burned", "Nord-Süd": "North-South",
           "West-Ost": "West-East", "Melanies": "Melanie's", "Restaurant": "Diner", "Hotel": "Hotel", "City": "City", "Island": "Island", "Islands": "Islands"}


def map_name(c):
    """The map's name in the language being built."""
    de = de_map(c)
    if LANG == "de":
        return de
    out = []
    for part in de.split(" · "):
        if part in MAP_BASE_EN:
            out.append(MAP_BASE_EN[part]); continue
        words, i, toks = [], 0, part.split(" ")
        while i < len(toks):
            two = " ".join(toks[i:i + 2])
            if two in PART_EN:
                words.append(PART_EN[two]); i += 2; continue
            words.append(PART_EN.get(toks[i], MAP_BASE_EN.get(toks[i], toks[i]))); i += 1
        out.append(" ".join(words))
    return " · ".join(out)


def de_map(c):
    m = re.match(r"^ROUTE_(\d+)(.*)$", c)
    if m:
        rest = m.group(2).strip("_")
        return f"Route {m.group(1)}" + (" · " + de_rest(rest) if rest else "")
    for pat, name in MAP_BASE:
        mm = re.match(pat, c)
        if mm:
            rest = c[mm.end():].strip("_")
            if c.startswith(("REDS_HOUSE", "BLUES_HOUSE", "OAKS_LAB", "MUSEUM", "BIKE_SHOP", "GAME_CORNER", "NAME_RATERS", "MR_FUJIS",
                             "COPYCATS", "FIGHTING_DOJO", "MR_PSYCHICS", "SILPH_CO", "LORELEIS", "BRUNOS", "AGATHAS",
                             "LANCES", "CHAMPIONS", "HALL_OF_FAME", "WARDENS_HOUSE", "POKEMON_MANSION")):
                special = {"REDS_HOUSE": "Dein Haus", "BLUES_HOUSE": "Haus von Blau", "OAKS_LAB": "Eichs Labor",
                           "MUSEUM": "Museum", "BIKE_SHOP": "Fahrradladen", "GAME_CORNER": "Spielhalle",
                           "NAME_RATERS": "Namensbewerter", "MR_FUJIS": "Mr. Fujis Haus", "COPYCATS": "Haus der Nachahmerin",
                           "FIGHTING_DOJO": "Kampf-Dojo", "MR_PSYCHICS": "Mr. Psychos Haus", "SILPH_CO": "Silph Co.",
                           "LORELEIS": "Loreleis Raum", "BRUNOS": "Brunos Raum", "AGATHAS": "Agathes Raum",
                           "LANCES": "Siegfrieds Raum", "CHAMPIONS": "Raum des Champs", "HALL_OF_FAME": "Ruhmeshalle",
                           "WARDENS_HOUSE": "Haus des Wärters", "POKEMON_MANSION": "Pokémon-Haus"}
                for k, v in special.items():
                    if c.startswith(k):
                        rest = c[len(k):].strip("_")
                        rest = re.sub(r"^(ROOM|HOUSE|LAB)_?", "", rest)
                        return f"{name} · {v}" + (" " + de_rest(rest) if rest else "")
            return name + (" · " + de_rest(rest) if rest else "")
    return c.replace("_", " ").title()


def de_rest(rest):
    if rest in FLOOR:
        return FLOOR[rest]
    words = []
    toks = rest.split("_")
    i = 0
    while i < len(toks):
        two = "_".join(toks[i:i + 2])
        if two in PART_DE:
            words.append(PART_DE[two]); i += 2; continue
        t = toks[i]
        words.append(FLOOR.get(t) or PART_DE.get(t) or (t if t.isdigit() else t.title()))
        i += 1
    return " ".join(words)


def main():
    global LANG
    for LANG in ("de", "en"):
        build()


def build():
    trees = {k: pret_tree(k) for k in PRET}
    rb, ye = trees["rb"], trees["y"]
    api = {n: pokeapi(n) for n in CSVS}
    L = DE if LANG == "de" else EN

    # ---------------------------------------------------------------- PokeAPI lookups
    sp_de = {r["pokemon_species_id"]: r for r in api["pokemon_species_names"] if r["local_language_id"] == DE}
    sp_en = {r["pokemon_species_id"]: r for r in api["pokemon_species_names"] if r["local_language_id"] == EN}
    size = {r["species_id"]: r for r in api["pokemon"] if r["id"] == r["species_id"]}
    flavor = {}
    for r in api["pokemon_species_flavor_text"]:
        if r["language_id"] == L and r["version_id"] in ("1", "2", "3"):
            flavor[(r["species_id"], r["version_id"])] = r["flavor_text"]
    move_en = {norm_en(r["name"]): r["move_id"] for r in api["move_names"] if r["local_language_id"] == EN}
    move_de = {r["move_id"]: r["name"] for r in api["move_names"] if r["local_language_id"] == DE}
    move_en_name = {r["move_id"]: r["name"] for r in api["move_names"] if r["local_language_id"] == EN}
    move_txt = {}
    for r in api["move_flavor_text"]:
        if r["language_id"] == L and not UNUSABLE.search(r["flavor_text"]):
            prev = move_txt.get(r["move_id"])
            if prev is None or int(r["version_group_id"]) > prev[0]:
                move_txt[r["move_id"]] = (int(r["version_group_id"]), r["flavor_text"])
    item_en = {norm_en(r["name"]): r["item_id"] for r in api["item_names"] if r["local_language_id"] == EN}
    item_de = {r["item_id"]: r["name"] for r in api["item_names"] if r["local_language_id"] == DE}
    item_en_name = {r["item_id"]: r["name"] for r in api["item_names"] if r["local_language_id"] == EN}

    # ---------------------------------------------------------------- moves
    move_consts, moves = [], []
    for l in lines(rb["data/moves/moves.asm"]):
        if l.strip().startswith("move "):
            a = args(l)
            move_consts.append(a[0])
            moves.append({"c": a[0], "effect": a[1], "power": num(a[2]), "type": a[3].replace("_TYPE", "").lower(),
                          "acc": num(a[4]), "pp": num(a[5])})
    move_names_en = re.findall(r'li "([^"]*)"', rb["data/moves/names.asm"])
    fix = {"hijumpkick": "highjumpkick", "vicegrip": "visegrip"}
    for i, m in enumerate(moves):
        en = move_names_en[i]
        mid = move_en.get(fix.get(norm_en(en), norm_en(en)))
        if mid is None:
            raise SystemExit("Attacke ohne PokeAPI-Gegenstück: " + en)
        m["id"] = i + 1
        m["en"] = en.title()
        m["name"] = move_de[mid] if LANG == "de" else move_en_name[mid]
        m["text"] = clean(move_txt.get(mid, (0, ""))[1])
        m["type"] = {"bird": "normal"}.get(m["type"], m["type"])
    move_by_const = {m["c"]: m for m in moves}

    tms = re.findall(r"^\s*add_tm\s+(\w+)", rb["constants/item_constants.asm"], re.M)
    hms = re.findall(r"^\s*add_hm\s+(\w+)", rb["constants/item_constants.asm"], re.M)
    tmhm = [("TM%02d" % (i + 1), c) for i, c in enumerate(tms)] + [(T("VM", "HM") + "%02d" % (i + 1), c) for i, c in enumerate(hms)]
    tm_of_move = {c: label for label, c in tmhm}

    # ---------------------------------------------------------------- items
    item_consts = []
    for l in lines(rb["constants/item_constants.asm"]):
        m = re.match(r"\s*const\s+(\w+)", l)
        if m and not m.group(1).startswith(("HM_", "TM_")):
            item_consts.append(m.group(1))
    item_names_en = re.findall(r'li "([^"]*)"', rb["data/items/names.asm"])
    items = {}
    for c, en in zip(item_consts[1:], item_names_en):
        if LANG == "en":
            iid = item_en.get(norm_en(en))
            items[c] = item_en_name[iid] if iid else en.title().replace("Poké", "Poké").replace("é", "é")
            continue
        de = ITEM_DE_EXTRA.get(c)
        if de is None:
            iid = item_en.get(norm_en(en))
            de = item_de.get(iid, en.title()) if iid else en.title()
        items[c] = de

    def item_name(c):
        if c.startswith("TM_") or c.startswith("HM_"):
            mv = c[3:]
            return f"{tm_of_move.get(mv, c)} {move_by_const[mv]['name']}" if mv in move_by_const else c
        return items.get(c, c.replace("_", " ").title())

    # ---------------------------------------------------------------- type chart (Gen 1, with its quirks)
    chart = {}
    for l in lines(rb["data/types/type_matchups.asm"]):
        a = args(l)
        if l.strip().startswith("db") and len(a) == 3:
            atk, dfn = [x.replace("_TYPE", "").lower() for x in a[:2]]
            eff = {"SUPER_EFFECTIVE": 2, "NOT_VERY_EFFECTIVE": 0.5, "NO_EFFECT": 0}[a[2]]
            chart.setdefault(atk, {})[dfn] = eff

    # ---------------------------------------------------------------- species
    def species_table(tree):
        order = re.findall(r"base_stats/(\w+)\.asm", tree["data/pokemon/base_stats.asm"])
        if "mew" not in order:   # Mew's base data lives in its own bank (data/pokemon/mew.asm)
            order.append("mew")
        out = []
        for stem in order:
            dbs, tm = [], []
            text = tree.get(f"data/pokemon/base_stats/{stem}.asm") or tree["data/pokemon/mew.asm"]
            text = text.replace("\\\n", " ")
            for l in lines(text):
                s = l.strip()
                if s.startswith("db "):
                    dbs.append(args(s))
                elif s.startswith("tmhm"):
                    tm = [x for x in args(s) if x]
            out.append({"stem": stem, "const": dbs[0][0].replace("DEX_", ""), "stats": [num(x) for x in dbs[1]],
                         "types": list(dict.fromkeys(x.replace("_TYPE", "").lower() for x in dbs[2])),
                         "catch": num(dbs[3][0]), "exp": num(dbs[4][0]),
                         "start": [x for x in dbs[5] if x != "NO_MOVE"], "growth": dbs[6][0], "tm": tm})
        return out

    def evos_moves(tree):
        res, cur, part = {}, None, None
        for l in lines(tree["data/pokemon/evos_moves.asm"]):
            m = re.match(r"^(\w+)EvosMoves:", l)
            if m:
                cur = res.setdefault(key(m.group(1)), {"evo": [], "learn": []}); part = "evo"; continue
            if cur is None or not l.strip().startswith("db"):
                continue
            a = args(l)
            if a == ["0"]:
                part = "learn" if part == "evo" else None
                continue
            if part == "evo":
                cur["evo"].append(a)
            elif part == "learn":
                cur["learn"].append([num(a[0]), a[1]])
        return res

    sp_rb, sp_y = species_table(rb), species_table(ye)
    em_rb, em_y = evos_moves(rb), evos_moves(ye)
    const_to_no = {s["const"]: i + 1 for i, s in enumerate(sp_rb)}

    def evo_list(raw):
        out = []
        for a in raw:
            if a[0] == "EVOLVE_LEVEL":
                out.append({"to": const_to_no[a[2]], "how": "level", "lv": num(a[1])})
            elif a[0] == "EVOLVE_ITEM":
                out.append({"to": const_to_no[a[3]], "how": "item", "item": items.get(a[1], a[1])})
            elif a[0] == "EVOLVE_TRADE":
                out.append({"to": const_to_no[a[2]], "how": "trade"})
        return out

    # ---------------------------------------------------------------- maps
    map_consts = {}
    order = []
    for l in lines(rb["constants/map_constants.asm"]):
        m = re.match(r"\s*map_const\s+(\w+),\s*(\d+),\s*(\d+)", l)
        if m:
            map_consts[m.group(1)] = (int(m.group(2)), int(m.group(3)))
            order.append(m.group(1))
    # Yellow renamed a few maps (CERULEAN_TRADE_HOUSE is CERULEAN_MELANIES_HOUSE there): they need names too
    names_order = order + [m.group(1) for l in lines(ye["constants/map_constants.asm"])
                           if (m := re.match(r"\s*map_const\s+(\w+),", l)) and m.group(1) not in map_consts]

    def maps_of(tree, version):
        tileset_consts = [m.group(1) for m in re.finditer(r"^\s*const\s+(\w+)", tree["constants/tileset_constants.asm"], re.M)]
        tileset_names = [args(l)[0] for l in lines(tree["data/tilesets/tileset_headers.asm"]) if l.strip().startswith("tileset ")]
        gfx, blk, pending = {}, {}, []
        for l in tree["gfx/tilesets.asm"].split("\n"):
            m = re.match(r"^(\w+)_(GFX|Block)::\s*(INCBIN\s+\"([^\"]+)\")?", l)
            if not m:
                continue
            pending.append((m.group(1), m.group(2)))
            if m.group(4):
                for n, kind in pending:
                    (gfx if kind == "GFX" else blk)[n] = m.group(4).replace(".2bpp", ".png")
                pending = []
        sprite_consts = [m.group(1) for m in re.finditer(r"^\s*const\s+(SPRITE_\w+)", tree["constants/sprite_constants.asm"], re.M)]
        sprite_labels = re.findall(r"overworld_sprite\s+(\w+),", tree["data/sprites/sprites.asm"])
        sprite_file = {m.group(1): m.group(2).replace(".2bpp", ".png") for m in re.finditer(r"^(\w+)::\s*INCBIN\s+\"([^\"]+)\"", tree["gfx/sprites.asm"], re.M)}
        sprite_png = {}
        for i, lab in enumerate(sprite_labels):
            if i + 1 < len(sprite_consts) and lab in sprite_file:
                sprite_png[sprite_consts[i + 1]] = sprite_file[lab]
        songs = [args(l)[0] for l in lines(tree["data/maps/songs.asm"]) if l.strip().startswith("db ")]
        music_label = {m.group(1): m.group(2) for m in re.finditer(r"music_const\s+(\w+),\s*(\w+)", tree["constants/music_constants.asm"])}
        hidden = {}
        cur = None
        for l in lines(tree["data/events/hidden_events.asm"]):
            m = re.match(r"\s*hidden_events_for\s+(\w+)", l)
            if m:
                cur = m.group(1); continue
            a = args(l)
            if cur and l.strip().startswith("hidden_event ") and len(a) >= 4 and a[2] in ("HiddenItems", "HiddenCoins"):
                v = item_name(a[3]) if a[2] == "HiddenItems" else f"{num(a[3]) if a[3][0].isdigit() else a[3]} " + T("Münzen", "coins")
                hidden.setdefault(cur, []).append([num(a[0]), num(a[1]), v])
        maps = {}
        for path, text in tree.items():
            if not path.startswith("data/maps/headers/"):
                continue
            m = re.search(r"map_header\s+(\w+),\s*(\w+),\s*(\w+)", text)
            if not m:
                continue
            label, const, ts = m.groups()
            if const not in map_consts:
                continue
            tsn = tileset_names[tileset_consts.index(ts)]
            objs = []
            otext = tree.get(f"data/maps/objects/{label}.asm", "")
            otext = ifdef_filter(otext, version)
            for l in lines(otext):
                s = l.strip()
                if s.startswith("object_event"):
                    a = args(s)
                    x, y, spr = num(a[0]), num(a[1]), a[2]
                    o = {"x": x, "y": y, "s": sprite_png.get(spr, "")}
                    if len(a) >= 8 and a[6].startswith("OPP_"):
                        o["t"] = [a[6][4:], num(a[7])]
                    elif len(a) >= 8 and a[6] in const_to_no:
                        o["mon"] = [const_to_no[a[6]], num(a[7])]
                    elif len(a) == 7 and (a[6] in items or a[6].startswith(("TM_", "HM_"))):
                        o["item"] = item_name(a[6])
                    objs.append(o)
            w, h = map_consts[const]
            idx = order.index(const)
            song = songs[idx] if idx < len(songs) else None
            maps[const] = {"label": label, "name": map_name(const), "w": w, "h": h,
                           "tiles": gfx.get(tsn, ""), "blocks": blk.get(tsn, ""), "blk": f"maps/{label}.blk",
                           "music": music_label.get(song, ""), "objs": objs, "hidden": hidden.get(const, [])}
        return maps

    maps_rb, maps_y = maps_of(rb, "RED"), maps_of(ye, "YELLOW")

    # ---------------------------------------------------------------- region map (the Town Map of the game)
    def region(tree):
        text = tree["data/maps/town_map_entries.asm"]
        outdoor = re.findall(r"^\s*outdoor_map\s+(\d+),\s*(\d+),\s*(\w+)", text, re.M)
        indoor = re.findall(r"^\s*indoor_map\s+(\w+),\s*(\d+),\s*(\d+),\s*(\w+)", text, re.M)
        groups, cur, seen_first = {}, [], False
        for l in lines(tree["constants/map_constants.asm"]):
            m = re.match(r"\s*map_const\s+(\w+)", l)
            if m:
                if m.group(1) == "REDS_HOUSE_1F":
                    seen_first = True
                if seen_first:
                    cur.append(m.group(1))
                continue
            m = re.match(r"\s*end_indoor_group\s+(\w+)", l)
            if m:
                groups[m.group(1)] = cur
                cur = []
        places = {}
        def put(label, x, y, maps, outside):
            pl = places.setdefault(label, {"id": label.replace("Name", ""), "x": x, "y": y, "maps": [], "outdoor": outside})
            if outside:
                pl["x"], pl["y"], pl["outdoor"] = x, y, True
            pl["maps"] += [c for c in maps if c not in pl["maps"]]
        for i, (x, y, label) in enumerate(outdoor):
            if i < len(order) and not order[i].startswith("UNUSED"):
                put(label, int(x), int(y), [order[i]], True)
        for grp, x, y, label in indoor:
            put(label, int(x), int(y), groups.get(grp, []), False)
        out = []
        special = {"PokemonMansionName": T("Pokémon-Haus", "Pokémon Mansion"), "SilphCoName": "Silph Co.",
                   "PokemonLeagueName": T("Pokémon-Liga", "Pokémon League"), "VictoryRoadName": T("Siegesstraße", "Victory Road")}
        for label, pl in places.items():
            pl["maps"] = [c for c in pl["maps"] if not c.startswith("UNUSED")]
            first = pl["maps"][0]
            pl["name"] = special.get(label) or map_name(first).split(" · ")[0]
            kind = "route" if first.startswith("ROUTE_") else "city" if first in order[:11] else "place"
            pl["kind"] = kind
            out.append(pl)
        return out

    # ---------------------------------------------------------------- trainers
    def trainers(tree, maps):
        classes = [m.group(1) for m in re.finditer(r"^\s*trainer_const\s+(\w+)", tree["constants/trainer_constants.asm"], re.M)]
        classes = [c for c in classes if c != "NOBODY"]
        labels = re.findall(r"^\s*dw\s+(\w+)Data", tree["data/trainers/parties.asm"], re.M)
        names_en = re.findall(r'li "([^"]*)"', tree["data/trainers/names.asm"])
        parties, cur, where = {}, None, ""
        for raw in tree["data/trainers/parties.asm"].split("\n"):
            m = re.match(r"^(\w+)Data:", raw)
            if m:
                cur = m.group(1); parties[cur] = []; where = ""; continue
            c = re.match(r"^\s*;\s*(.+)$", raw)
            if c and cur:
                where = c.group(1).strip(); continue
            s = raw.split(";", 1)[0].strip()
            if cur and s.startswith("db "):
                a = [x for x in args(s)]
                if a and a[-1] == "0":
                    a = a[:-1]
                if not a:
                    continue
                if a[0] == "$FF":
                    team = [[const_to_no[a[i + 1]], num(a[i])] for i in range(1, len(a) - 1, 2)]
                else:
                    lv = num(a[0])
                    team = [[const_to_no[x], lv] for x in a[1:]]
                parties[cur].append({"team": team, "where": where})
        out = {}
        for i, cls in enumerate(classes):
            if i >= len(labels):
                break
            lab = labels[i]
            for n, p in enumerate(parties.get(lab, []), 1):
                out[f"{cls}:{n}"] = {"cls": cls, "name": TRAINER_DE.get(cls, cls.title()) if LANG == "de" else trainer_en(cls, names_en, classes), "team": p["team"], "where": p["where"],
                                     "boss": cls in BOSSES}
        for const, mp in maps.items():
            for o in mp["objs"]:
                if "t" in o:
                    k = f"{o['t'][0]}:{o['t'][1]}"
                    if k in out:
                        out[k].setdefault("maps", []).append(const)
        return out

    tr_rb, tr_y = trainers(rb, maps_rb), trainers(ye, maps_y)

    # ---------------------------------------------------------------- wild Pokémon, fishing, statics, gifts, trades, prizes
    def wild(tree, version):
        labels = re.findall(r"^\s*dw\s+(\w+)WildMons", tree["data/wild/grass_water.asm"], re.M)
        ptr = list(zip(labels, order))   # the table is indexed by map id; its comments are not reliable
        files = {}
        for path, text in tree.items():
            if path.startswith("data/wild/maps/"):
                for m in re.finditer(r"^(\w+)WildMons:", text, re.M):
                    files[m.group(1)] = text
        chances = [51, 51, 39, 25, 25, 25, 13, 13, 11, 3]
        out = []
        for lab, const in ptr:
            text = files.get(lab)
            if not text:
                continue
            text = ifdef_filter(text, version)
            kind, rate, slot = None, 0, 0
            for l in lines(text):
                s = l.strip()
                m = re.match(r"def_(grass|water)_wildmons\s+(\d+)", s)
                if m:
                    kind, rate, slot = m.group(1), int(m.group(2)), 0; continue
                if s.startswith("end_"):
                    kind = None; continue
                if kind and rate and s.startswith("db "):
                    a = args(s)
                    out.append({"map": const, "how": kind, "no": const_to_no[a[1]], "lv": num(a[0]), "p": chances[slot] / 256})
                    slot += 1
        return out

    def super_rod(tree):
        text = tree["data/wild/super_rod.asm"]
        out = []
        if "SuperRodFishingSlots" in text:   # Yellow: map, then four species/level pairs
            for l in lines(text):
                a = args(l)
                if l.strip().startswith("db ") and len(a) == 9:
                    for i in range(1, 9, 2):
                        out.append({"map": a[0], "how": "super", "no": const_to_no[a[i]], "lv": num(a[i + 1]), "p": 0.25})
            return out
        groups, cur = {}, None
        maps_of_group = re.findall(r"dbw\s+(\w+),\s*\.(\w+)", text)
        for l in lines(text):
            m = re.match(r"^\.(\w+):", l.strip())
            if m:
                cur = groups.setdefault(m.group(1), []); continue
            a = args(l)
            if cur is not None and l.strip().startswith("db ") and len(a) == 2:
                cur.append((num(a[0]), a[1]))
        for mp, g in maps_of_group:
            for lv, mon in groups[g]:
                out.append({"map": mp, "how": "super", "no": const_to_no[mon], "lv": lv, "p": 1 / len(groups[g])})
        return out

    def prizes(tree, version):
        text = ifdef_filter(tree["data/events/prizes.asm"], version)
        mons = []
        for part in ("PrizeMenuMon1Entries", "PrizeMenuMon2Entries"):
            seg = text.split(part + ":", 1)[1].split('db "@"', 1)[0]
            mons += [a for l in lines(seg) for a in args(l) if a in const_to_no]
        costs = []
        for part in ("PrizeMenuMon1Cost", "PrizeMenuMon2Cost"):
            seg = text.split(part + ":", 1)[1].split('db "@"', 1)[0]
            costs += [num(args(l)[0]) for l in lines(seg) if l.strip().startswith("bcd2")]
        lv_text = ifdef_filter(tree["data/events/prize_mon_levels.asm"], version)
        lvs = {a[0]: num(a[1]) for l in lines(lv_text) for a in [args(l)] if len(a) == 2 and a[0] in const_to_no}
        return [{"no": const_to_no[m], "lv": lvs.get(m, 0), "coins": c} for m, c in zip(mons, costs)]

    def trades(tree):
        out = []
        for m in re.finditer(r'npctrade\s+(\w+),\s*(\w+),\s*\w+,\s*"(\w+)"\s*;\s*used in (\w+)', tree["data/events/trades.asm"]):
            out.append({"give": const_to_no[m.group(1)], "get": const_to_no[m.group(2)], "nick": m.group(3).title(), "map": m.group(4)})
        return out

    def statics(maps):
        return [{"map": c, "no": o["mon"][0], "lv": o["mon"][1]} for c, mp in maps.items() for o in mp["objs"] if "mon" in o]

    versions = {
        "red": {"wild": wild(rb, "RED"), "rod": super_rod(rb), "prizes": prizes(rb, "RED"), "trades": trades(rb), "static": statics(maps_rb)},
        "blue": {"wild": wild(rb, "BLUE"), "rod": super_rod(rb), "prizes": prizes(rb, "BLUE"), "trades": trades(rb), "static": statics(maps_rb)},
        "yellow": {"wild": wild(ye, "YELLOW"), "rod": super_rod(ye), "prizes": prizes(ye, "YELLOW"), "trades": trades(ye), "static": statics(maps_y)},
    }
    good_rod = {"red": [(10, "GOLDEEN"), (10, "POLIWAG")], "blue": [(10, "GOLDEEN"), (10, "POLIWAG")],
                "yellow": [(int(a[0]), a[1]) for a in (args(l) for l in lines(ye["data/wild/good_rod.asm"])) if len(a) == 2 and a[1] in const_to_no]}
    gifts = json.load(open(os.path.join(ROOT, "content/gen1/gifts.json"), encoding="utf-8"))
    gifts = {v: gifts[g] if isinstance(g, str) else g for v, g in gifts.items()}

    # ---------------------------------------------------------------- items: everything a game hands out
    def item_sources(tree, version, maps):
        """{item const: [{"how", "map", ...}]} for one version: item balls, hidden items, marts, gifts (scripts and
        Oak's aides), Game Corner prizes, the vending machines and the Safari Zone's balls."""
        src = {}
        const_of = {mp["label"]: c for c, mp in maps.items()}
        def add(c, how, mp, **kw):
            if (c in items or c.startswith(("TM_", "HM_"))) and not mp.startswith("UNUSED"):
                e = {"how": how, "map": mp} | kw
                if e not in src.setdefault(c, []):
                    src[c].append(e)
        for const, mp in maps.items():
            otext = ifdef_filter(tree.get(f"data/maps/objects/{mp['label']}.asm", ""), version)
            for l in lines(otext):
                a = args(l)
                if l.strip().startswith("object_event") and len(a) == 7:
                    add(a[6], "ball", const)
        cur = None
        for l in lines(tree["data/events/hidden_events.asm"]):
            m = re.match(r"\s*hidden_events_for\s+(\w+)", l)
            if m:
                cur = m.group(1); continue
            a = args(l)
            if cur and l.strip().startswith("hidden_event ") and len(a) >= 4 and a[2] == "HiddenItems":
                add(a[3], "hidden", cur)
        price = {}
        plist = [args(l)[0] for l in lines(tree["data/items/prices.asm"]) if l.strip().startswith("bcd3")]
        for c, pr in zip(item_consts[1:], plist):
            price[c] = num(pr)
        tmp = [num(args(l)[0]) * 1000 for l in lines(tree["data/items/tm_prices.asm"]) if l.strip().startswith("nybble ")]
        for i, mv in enumerate(tms):
            if i < len(tmp):
                price["TM_" + mv] = tmp[i]
        for m in re.finditer(r"^(\w+?)Clerk\d?Text::\s*\n\s*script_mart\s+([^\n]+)", ifdef_filter(tree["data/items/marts.asm"], version), re.M):
            mp = const_of.get(m.group(1))
            if mp:
                for c in [x.strip() for x in m.group(2).split(";")[0].split(",")]:
                    add(c, "mart", mp, price=price.get(c, 0))
        for path, text in tree.items():
            if not path.startswith("scripts/"):
                continue
            mp = const_of.get(re.sub(r"_\d+$", "", path[8:-4]))   # Yellow splits some scripts: Museum1F_2.asm
            if not mp:
                continue
            text = ifdef_filter(text, version)
            for m in re.finditer(r"lb bc,\s*(\w+),\s*\d+\s*\n\s*call GiveItem", text):
                add(m.group(1), "gift", mp)
            for m in re.finditer(r"ld a,\s*(\w+)\s*\n\s*ldh \[hOaksAideRewardItem\]", text):
                add(m.group(1), "gift", mp)
        ptext = ifdef_filter(tree["data/events/prizes.asm"], version)
        tm_prizes = [a[0] for l in lines(ptext.split("PrizeMenuTMsEntries:", 1)[1].split('db "@"', 1)[0]) for a in [args(l)] if a]
        tm_costs = [num(args(l)[0]) for l in lines(ptext.split("PrizeMenuTMsCost:", 1)[1].split('db "@"', 1)[0]) if l.strip().startswith("bcd2")]
        for c, coins in zip(tm_prizes, tm_costs):
            add(c, "prize", "GAME_CORNER_PRIZE_ROOM", coins=coins)
        for m in re.finditer(r"vend_item\s+(\w+),\s*(\d+)", tree["data/items/vending_prices.asm"]):
            add(m.group(1), "vending", "CELADON_MART_ROOF", price=int(m.group(2)))
        add("SAFARI_BALL", "safari", "SAFARI_ZONE_GATE", price=500)
        return src, price

    src_rb, price_rb = item_sources(rb, "RED", maps_rb)
    src_bl, _ = item_sources(rb, "BLUE", maps_of(rb, "BLUE"))
    src_y, _ = item_sources(ye, "YELLOW", maps_y)
    item_src = {"red": src_rb, "blue": src_bl, "yellow": src_y}
    key_flags = [a[0] == "TRUE" for a in (args(l) for l in lines(rb["data/items/key_items.asm"]) if l.strip().startswith("dbit"))]
    is_key = {c: f for c, f in zip(item_consts[1:], key_flags)}
    api_items = {r["id"]: r for r in api["items"]}
    item_txt = {}
    for r in api["item_flavor_text"]:
        if r["language_id"] == L:
            vg = int(r["version_group_id"])
            rank = 0 if vg == 7 else vg   # FireRed/LeafGreen first: the same items in the same world
            prev = item_txt.get(r["item_id"])
            if prev is None or rank < prev[0]:
                item_txt[r["item_id"]] = (rank, r["flavor_text"])
    hd = {t["path"][:-4] for t in json.load(open(fetch(f"https://api.github.com/repos/PokeAPI/sprites/git/trees/{SPRITES}:sprites/items/dream-world",
                                                        f"{CACHE}/sprites-{SPRITES[:8]}-dream-world.json"), encoding="utf-8"))["tree"]}
    ITEM_SLUG = {"PARLYZ_HEAL": "paralyze-heal", "X_DEFEND": "x-defense", "X_SPECIAL": "x-sp-atk", "EXP_ALL": "exp-share",
                 "S_S_TICKET": "ss-ticket", "ELIXER": "elixir", "MAX_ELIXER": "max-elixir", "ITEMFINDER": "dowsing-machine", "POKE_FLUTE": "poke-flute",
                 "OAKS_PARCEL": "oaks-parcel", "BIKE_VOUCHER": "bike-voucher", "GOLD_TEETH": "gold-teeth",
                 "COIN_CASE": "coin-case", "CARD_KEY": "card-key", "LIFT_KEY": "lift-key", "SECRET_KEY": "secret-key",
                 "SILPH_SCOPE": "silph-scope", "TOWN_MAP": "town-map", "GUARD_SPEC": "guard-spec", "POKE_DOLL": "poke-doll"}
    slug_id = {r["identifier"]: r["id"] for r in api["items"]}
    CATS = [("ball", ("POKE_BALL", "GREAT_BALL", "ULTRA_BALL", "MASTER_BALL", "SAFARI_BALL")),
            ("med", ("POTION", "SUPER_POTION", "HYPER_POTION", "MAX_POTION", "FULL_RESTORE", "ANTIDOTE", "BURN_HEAL", "ICE_HEAL",
                     "AWAKENING", "PARLYZ_HEAL", "FULL_HEAL", "REVIVE", "MAX_REVIVE", "ETHER", "MAX_ETHER", "ELIXER", "MAX_ELIXER",
                     "FRESH_WATER", "SODA_POP", "LEMONADE")),
            ("battle", ("X_ATTACK", "X_DEFEND", "X_SPEED", "X_SPECIAL", "X_ACCURACY", "GUARD_SPEC", "DIRE_HIT", "POKE_DOLL")),
            ("boost", ("HP_UP", "PROTEIN", "IRON", "CARBOS", "CALCIUM", "RARE_CANDY", "PP_UP")),
            ("evo", ("MOON_STONE", "FIRE_STONE", "THUNDER_STONE", "WATER_STONE", "LEAF_STONE")),
            ("field", ("ESCAPE_ROPE", "REPEL", "SUPER_REPEL", "MAX_REPEL", "NUGGET", "EXP_ALL"))]
    cat_of = {c: k for k, cs in CATS for c in cs}
    item_list = []
    every = [c for c in item_consts[1:]] + ["HM_" + c for c in hms] + ["TM_" + c for c in tms]
    for c in every:
        where = {v: item_src[v].get(c, []) for v in item_src}
        if not any(where.values()):
            continue   # not in the game without glitches
        if c.startswith(("TM_", "HM_")):
            mv = move_by_const[c[3:]]
            cat = "hm" if c.startswith("HM_") else "tm"
            e = {"c": c, "cat": cat, "tm": tm_of_move[c[3:]], "name": mv["name"], "move": mv["id"], "type": mv["type"], "text": mv["text"]}
        else:
            cat = "key" if is_key.get(c) else cat_of.get(c)
            if cat is None:
                raise SystemExit("Item ohne Kategorie: " + c)
            iid = item_en.get(norm_en(item_names_en[item_consts.index(c) - 1]))
            own = c.lower().replace("_", "-")
            slug = ITEM_SLUG.get(c) or (own if own in slug_id else api_items[iid]["identifier"] if iid else own)
            iid = iid or slug_id.get(slug)
            text = ITEM_TEXT[c][0 if LANG == "de" else 1] if c in ITEM_TEXT else clean(item_txt.get(iid, (0, ""))[1])
            text = re.sub(r"\b([A-ZÄÖÜ]{3,})(?=[a-zäöüß])", lambda m: m.group(1)[0] + m.group(1)[1:].lower(), text).replace("’S ", "’s ")   # WÄRTERs, ZONE’S
            e = {"c": c, "cat": cat, "name": item_name(c), "img": slug, "hd": slug in hd, "text": text}
            if not e["text"]:
                print("  Item ohne Beschreibung:", c)
        pr = price_rb.get(c, 0)
        if pr:
            e["price"] = pr
        e["where"] = {v: w for v, w in where.items() if w}
        item_list.append(e)
    order_cat = ["ball", "med", "battle", "boost", "evo", "field", "key", "hm", "tm"]
    item_list.sort(key=lambda e: order_cat.index(e["cat"]))
    for e in item_list:
        if not e.get("hd") and e["cat"] not in ("tm", "hm"):
            print("  Item ohne HD-Bild:", e["c"], e.get("img"))

    # ---------------------------------------------------------------- Pokémon entries
    names_de = {i + 1: (sp_de if LANG == "de" else sp_en)[str(i + 1)]["name"] for i in range(151)}
    pokemon = []
    for i, s in enumerate(sp_rb):
        no = i + 1
        sy = sp_y[i]
        e_rb, e_y = em_rb[s["stem"]], em_y[s["stem"]]
        sz = size[str(no)]

        def learn(e, start):
            return [[1, move_by_const[c]["id"]] for c in start] + [[lv, move_by_const[c]["id"]] for lv, c in e["learn"]]

        def tmset(lst):
            return [tm_of_move[c] for c in lst if c in tm_of_move]

        dex = {}
        for v, vid in (("red", "1"), ("blue", "2"), ("yellow", "3")):
            dex[v] = clean(flavor.get((str(no), vid), ""), names_de)
        p = {"no": no, "name": names_de[no], "en": sp_en[str(no)]["name"], "genus": genus((sp_de if LANG == "de" else sp_en)[str(no)]["genus"]),
             "types": s["types"], "stats": dict(zip(["hp", "atk", "def", "spd", "spc"], s["stats"])),
             "catch": s["catch"], "exp": s["exp"], "growth": (GROWTH_DE if LANG == "de" else GROWTH_EN).get(s["growth"], s["growth"]),
             "height": int(sz["height"]) / 10, "weight": int(sz["weight"]) / 10, "dex": dex,
             "learn": {"rb": learn(e_rb, s["start"])}, "tm": {"rb": tmset(s["tm"])}, "evo": evo_list(e_rb["evo"])}
        ly, ty = learn(e_y, sy["start"]), tmset(sy["tm"])
        if ly != p["learn"]["rb"]:
            p["learn"]["y"] = ly
        if ty != p["tm"]["rb"]:
            p["tm"]["y"] = ty
        if sy["stats"] != s["stats"] or sy["types"] != s["types"] or sy["catch"] != s["catch"]:
            p["yellow"] = {"stats": dict(zip(["hp", "atk", "def", "spd", "spc"], sy["stats"])), "types": sy["types"], "catch": sy["catch"]}
        pokemon.append(p)
    # cries: base cry, pitch and length; the table follows the internal species order, its comments name the species
    cries = re.findall(r"^\s*mon_cry\s+SFX_CRY_(\w+),\s*(\$?\w+),\s*(\$?\w+)\s*;\s*(.+)$", rb["data/pokemon/cries.asm"], re.M)
    by_en = {norm_en(p["en"].replace("♂", "m").replace("♀", "f")): p for p in pokemon}
    for base, pitch, length, name in cries:
        p = by_en.get(norm_en(name.replace("♂", "m").replace("♀", "f")))
        if p:
            p["cry"] = [int(base, 16), num(pitch), num(length)]
    if any("cry" not in p for p in pokemon):
        raise SystemExit("Schrei fehlt: " + ", ".join(p["name"] for p in pokemon if "cry" not in p))
    pre = {}
    for p in pokemon:
        for e in p["evo"]:
            pre[e["to"]] = p["no"]
    for p in pokemon:
        if p["no"] in pre:
            p["from"] = pre[p["no"]]

    # locations per Pokémon and version
    loc_maps = set()
    for v, d in versions.items():
        maps = maps_y if v == "yellow" else maps_rb
        acc = {}

        def add(no, entry):
            acc.setdefault(no, []).append(entry)
        for w in d["wild"] + d["rod"]:
            add(w["no"], {"map": w["map"], "how": w["how"], "lv": w["lv"], "p": w["p"]})
        for w in d["static"]:
            add(w["no"], {"map": w["map"], "how": "static", "lv": w["lv"]})
        for t in d["trades"]:
            add(t["get"], {"map": t["map"], "how": "trade", "give": t["give"], "nick": t["nick"]})
        for pz in d["prizes"]:
            add(pz["no"], {"map": "GAME_CORNER_PRIZE_ROOM", "how": "prize", "lv": pz["lv"], "coins": pz["coins"]})
        for lv, mon in good_rod[v]:
            add(const_to_no[mon], {"map": "*", "how": "good", "lv": lv, "p": 0.5})
        add(129, {"map": "*", "how": "old", "lv": 5, "p": 1})
        for g in gifts[v]:
            add(g["no"], {"map": g["map"], "how": g.get("how", "gift"), "lv": g.get("lv", 0), "note": g.get("note" if LANG == "de" else "note_en", g.get("note", ""))})
        for no, entries in acc.items():
            merged = {}
            for e in entries:
                k = (e["map"], e["how"], e.get("give"), e.get("coins"))
                if k not in merged:
                    merged[k] = dict(e, lv=[e["lv"], e["lv"]] if "lv" in e else None)
                    if "lv" not in e:
                        merged[k].pop("lv")
                else:
                    m = merged[k]
                    if "lv" in e:
                        m["lv"] = [min(m["lv"][0], e["lv"]), max(m["lv"][1], e["lv"])]
                    if "p" in e:
                        m["p"] = round(m.get("p", 0) + e["p"], 4)
            out = list(merged.values())
            for e in out:
                if "p" in e:
                    e["p"] = round(e["p"], 3)
                if e["map"] != "*":
                    loc_maps.add(e["map"])
            pokemon[no - 1].setdefault("loc", {})[v] = out

    # ---------------------------------------------------------------- hand-written content
    content = os.path.join(ROOT, "content/gen1")
    tips = parse_tips(open(os.path.join(content, "tips." + LANG + ".txt"), encoding="utf-8").read())
    games = localize(json.load(open(os.path.join(content, "games.json"), encoding="utf-8")))
    guide = parse_guide(open(os.path.join(content, "guide." + LANG + ".txt"), encoding="utf-8").read())

    for p in pokemon:
        p["tips"] = auto_tips(p, pokemon, moves, chart, tm_of_move) + tips.get(p["no"], [])

    # exclusives for the edition comparison
    def obtainable(v):
        have = set()
        for p in pokemon:
            if p.get("loc", {}).get(v):
                have.add(p["no"])
        changed = True
        while changed:
            changed = False
            for p in pokemon:
                if p["no"] in have:
                    for e in p["evo"]:
                        if e["to"] not in have:
                            have.add(e["to"]); changed = True
        return have
    have = {v: obtainable(v) for v in versions}
    have["yellow"].discard(26)   # the starter Pikachu refuses the Thunder Stone and there is no other one: Raichu only by trade
    for g in games["games"]:
        v = g["id"]
        others = [o for o in versions if o != v]
        g["missing"] = sorted(set(range(1, 152)) - have[v] - {151})
        g["only"] = sorted(n for n in have[v] if all(n not in have[o] for o in others))
        g["have"] = sorted(have[v])

    # maps used anywhere: guide chapters, locations, trainers
    used = set(loc_maps)
    for ch in guide:
        used.update(ch["maps"])
    for t in list(tr_rb.values()) + list(tr_y.values()):
        used.update(t.get("maps", []))
    def slim(maps):
        return {c: m for c, m in maps.items() if c in used}
    for ch in guide:
        for g, lst in ch["bosses"].items():
            for b in lst:
                if b not in (tr_rb if g == "rb" else tr_y):
                    raise SystemExit(f"Kapitel {ch['title']}: unbekannter Trainer {b} ({g})")
        for c in ch["maps"]:
            if c not in maps_rb and c not in maps_y:
                raise SystemExit(f"Kapitel {ch['title']}: unbekannte Karte {c}")

    data = {
        "gen": 1,
        "types": [{"id": t, "name": (TYPE_DE if LANG == "de" else TYPE_EN)[t], "color": TYPE_COLOR[t]} for t in TYPES],
        "chart": chart,
        "moves": [{k: m[k] for k in ("id", "name", "en", "type", "power", "acc", "pp", "text")} | {"tm": tm_of_move.get(m["c"], "")} for m in moves],
        "pokemon": pokemon,
        "trainers": {"rb": tr_rb, "y": tr_y},
        "maps": {"rb": slim(maps_rb), "y": slim(maps_y)},
        "mapNames": {c: map_name(c) for c in names_order},
        "games": games,
        "region": {"rb": region(rb), "y": region(ye), "gyms": gyms_data()},
        "guide": guide,
        "items": item_list,
        "pret": {k: {"repo": v[0], "sha": v[1]} for k, v in PRET.items()},
    }
    os.makedirs(os.path.join(ROOT, "assets/data"), exist_ok=True)
    out = os.path.join(ROOT, f"assets/data/gen1.{LANG}.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
    print(f"gen1.{LANG}.json: {len(pokemon)} Pokémon, {len(moves)} Attacken, {len(guide)} Kapitel, {len(item_list)} Items, "
          f"{len(data['maps']['rb'])}+{len(data['maps']['y'])} Karten, {os.path.getsize(out) // 1024} KB")


# Later games retired some moves and replaced their texts with this note; the text of an earlier game is kept.
UNUSABLE = re.compile(r"kann nicht eingesetzt werden|can.t be used|cannot be used", re.I)

# Items whose PokeAPI text is missing or describes a later game.
ITEM_TEXT = {
    "EXP_ALL": ("Teilt die Erfahrungspunkte eines Kampfes auf alle Pokémon im Team auf.",
                "Shares the experience points of a battle among every Pokémon in the party."),
    "ITEMFINDER": ("Zeigt an, ob in der Nähe ein Item versteckt ist.", "Tells you whether an item is hidden nearby."),
    "COIN_CASE": ("Bewahrt bis zu 9999 Münzen für die Spielhalle auf.", "Holds up to 9,999 coins for the Game Corner."),
    "BICYCLE": ("Ein faltbares Fahrrad: doppelt so schnell wie zu Fuß.", "A folding bicycle: twice as fast as walking."),
}


GYMS = [("PEWTER_CITY", "PEWTER_GYM", "BROCK:1", "rock", "Felsorden", "Boulder Badge"),
        ("CERULEAN_CITY", "CERULEAN_GYM", "MISTY:1", "water", "Quellorden", "Cascade Badge"),
        ("VERMILION_CITY", "VERMILION_GYM", "LT_SURGE:1", "electric", "Donnerorden", "Thunder Badge"),
        ("CELADON_CITY", "CELADON_GYM", "ERIKA:1", "grass", "Farborden", "Rainbow Badge"),
        ("FUCHSIA_CITY", "FUCHSIA_GYM", "KOGA:1", "poison", "Seelenorden", "Soul Badge"),
        ("SAFFRON_CITY", "SAFFRON_GYM", "SABRINA:1", "psychic", "Sumpforden", "Marsh Badge"),
        ("CINNABAR_ISLAND", "CINNABAR_GYM", "BLAINE:1", "fire", "Vulkanorden", "Volcano Badge"),
        ("VIRIDIAN_CITY", "VIRIDIAN_GYM", "GIOVANNI:3", "ground", "Erdorden", "Earth Badge")]


def gyms_data():
    return [{"n": i + 1, "city": c, "map": g, "leader": l, "type": t, "badge": T(de, en)} for i, (c, g, l, t, de, en) in enumerate(GYMS)]


def trainer_en(cls, names_en, classes):
    if cls in LEADER_EN:
        return LEADER_EN[cls]
    i = classes.index(cls)
    n = names_en[i] if i < len(names_en) else cls
    return n.title().replace("Pokémaniac", "PokéManiac")


def localize(o):
    """{"de": .., "en": ..} objects in hand-written JSON become the text of the language being built."""
    if isinstance(o, dict):
        if set(o.keys()) == {"de", "en"}:
            return o[LANG]
        return {k: localize(v) for k, v in o.items()}
    if isinstance(o, list):
        return [localize(x) for x in o]
    return o


def clean(t, names=None):
    t = re.sub(r"[\n\f­]+", " ", t)
    # a word split at the line end loses its hyphen, a real one stays: "DNA-\nengineering", "Pokémon-\nTrainer"
    t = re.sub(r"([a-zäöüß])- ([a-zäöüß])", r"\1\2", t)
    t = re.sub(r"(\w)- (?!(?:and|or|und|oder)\b)(\w)", r"\1-\2", t)   # "Water- and Bug-type" keeps its gap
    t = re.sub(r"\s+", " ", t).strip()
    t = t.replace("POKéMON", "Pokémon").replace("POKé", "Poké")
    t = re.sub(r"\b([A-ZÄÖÜ]{3,})\b", lambda m: m.group(1) if m.group(1) in ("DNA",) else m.group(1)[0] + m.group(1)[1:].lower(), t)
    return t


def parse_tips(text):
    out = {}
    for l in text.split("\n"):
        m = re.match(r"^#(\d+)\s+(.+)$", l.strip())
        if m:
            out.setdefault(int(m.group(1)), []).append(m.group(2).strip())
    return out


def parse_guide(text):
    """content/gen1/guide.txt: '## Title' starts a chapter, '@key value' lines set fields, other lines are the text.
    A line or paragraph may start with [rb] or [y] to show it only in those games."""
    chapters, cur = [], None
    for raw in text.split("\n"):
        l = raw.rstrip()
        if l.startswith("## "):
            cur = {"title": l[3:].strip(), "maps": [], "bosses": {}, "text": [], "music": "", "badge": "", "games": "rb y"}
            chapters.append(cur); continue
        if cur is None:
            continue
        m = re.match(r"^@(maps|boss)(?:\[(rb|y)\])?\s+(.*)$", l)
        if m:
            vals = [x.strip() for x in m.group(3).split(",") if x.strip()]
            if m.group(1) == "maps":
                cur["maps"] += vals
            else:
                for g in ([m.group(2)] if m.group(2) else ["rb", "y"]):
                    cur.setdefault("bosses", {}).setdefault(g, []).extend(vals)
        elif l.startswith("@music "):
            cur["music"] = l[7:].strip()
        elif l.startswith("@badge "):
            cur["badge"] = l[7:].strip()
        elif l.startswith("@games "):
            cur["games"] = l[7:].strip()
        else:
            cur["text"].append(l)
    for c in chapters:
        c["text"] = "\n".join(c["text"]).strip()
    return chapters


def eff(chart, atk, types):
    m = 1
    for t in types:
        m *= chart.get(atk, {}).get(t, 1)
    return m


def auto_tips(p, pokemon, moves, chart, tm_of_move):
    """Tips that follow from the data: weaknesses, the Gen 1 critical hit rule, a strong move set."""
    tips = []
    weak = [t for t in TYPES if eff(chart, t, p["types"]) >= 2]
    x4 = [t for t in TYPES if eff(chart, t, p["types"]) >= 4]
    immune = [t for t in TYPES if eff(chart, t, p["types"]) == 0]
    if x4:
        tn = TYPE_DE if LANG == "de" else TYPE_EN
        tips.append(T("Vierfach anfällig gegen ", "Takes four times damage from ") + ", ".join(tn[t] for t in x4) + T(": solche Attacken meiden.", " moves: keep it away from them."))
    if immune:
        tn = TYPE_DE if LANG == "de" else TYPE_EN
        tips.append(T("Immun gegen ", "Immune to ") + ", ".join(tn[t] for t in immune) + T("-Attacken: ideal zum Einwechseln.", " moves: a safe switch-in."))
    spd = p["stats"]["spd"]
    crit = min(255, spd // 2) / 256 * 100
    if spd >= 90:
        tips.append(T(f"Initiative {spd}: In Gen 1 hängen Volltreffer an der Initiative, normale Attacken treffen zu {crit:.0f} % kritisch, "
                      f"Attacken wie Schlitzer fast immer.",
                      f"Speed {spd}: in Gen 1 critical hits depend on Speed, so normal moves crit {crit:.0f} % of the time "
                      f"and moves like Slash almost always."))
    by_id = {m["id"]: m for m in moves}
    learn = {mid for _, mid in p["learn"]["rb"]}
    tmset = set(p["tm"]["rb"])
    pool = [m for m in moves if m["power"] > 1 and (m["id"] in learn or tm_of_move.get(m["c"]) in tmset)
            and m["effect"] not in ("CHARGE_EFFECT", "OHKO_EFFECT", "RECOIL_EFFECT", "EXPLODE_EFFECT", "SPECIAL_DAMAGE_EFFECT", "SUPER_FANG_EFFECT")]
    def score(m):
        stab = 1.5 if m["type"] in p["types"] else 1
        acc = m["acc"] / 100
        cov = sum(1 for t in TYPES if eff(chart, m["type"], [t]) >= 2)
        return m["power"] * stab * acc * (0.5 if m["effect"] == "HYPER_BEAM_EFFECT" else 1) + cov * 3
    pick, types_used = [], set()
    for m in sorted(pool, key=score, reverse=True):
        if m["type"] in types_used and len(pool) > 4:
            continue
        pick.append(m); types_used.add(m["type"])
        if len(pick) == 3:
            break
    status = {"THUNDER_WAVE": "Donnerwelle", "SLEEP_POWDER": "Schlafpuder", "HYPNOSIS": "Hypnose", "SPORE": "Pilzspore",
              "LOVELY_KISS": "Todeskuss", "SING": "Gesang", "STUN_SPORE": "Stachelspore", "GLARE": "Schlangenblick",
              "SWORDS_DANCE": "Schwerttanz", "AMNESIA": "Amnesie", "AGILITY": "Agilität", "RECOVER": "Genesung",
              "SOFTBOILED": "Weichei", "REST": "Erholung"}
    have = [c for c in status if c in {m["c"] for m in moves if m["id"] in learn or tm_of_move.get(m["c"]) in tmset}]
    extra = [by_id[[m for m in moves if m["c"] == have[0]][0]["id"]]] if have else []
    if pick:
        names = [m["name"] for m in pick + extra][:4]
        tips.append(T("Starkes Set für den Durchlauf: ", "A strong set for the playthrough: ") + ", ".join(names) + ".")
    return tips


if __name__ == "__main__":
    main()
