#!/usr/bin/env python3
"""Builds assets/data/world.json: the outdoor maps of Kanto from pret/pokefirered (FireRed/LeafGreen), stitched into
one world by their connections, and the floors of the dungeons (caves, towers, Silph Co. ...) as separate maps. Only facts go into the file: positions, sizes, which layout and tilesets each map
uses, and the file paths to fetch. The app downloads the graphics itself at runtime from the pinned commit.

usage: frlg.py CACHE_DIR ROOT
"""
import json
import os
import re
import sys
import urllib.request

SHA = "ce6406d8c2eaf46d543c8a2606de0c3cb1951982"
RAW = f"https://raw.githubusercontent.com/pret/pokefirered/{SHA}/"
CACHE, ROOT = sys.argv[1], sys.argv[2]
DIR = os.path.join(CACHE, f"pokefirered-{SHA[:8]}")


def get(path):
    dest = os.path.join(DIR, path)
    if not os.path.exists(dest):
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        req = urllib.request.Request(RAW + path, headers={"User-Agent": "pocketguide-build"})
        with urllib.request.urlopen(req, timeout=120) as r:
            data = r.read()
        with open(dest + ".part", "wb") as f:
            f.write(data)
        os.replace(dest + ".part", dest)
    with open(dest, encoding="utf-8") as f:
        return f.read()


def rby(map_id):
    """MAP_ROUTE21_NORTH -> ROUTE_21, MAP_PALLET_TOWN -> PALLET_TOWN: the constants the Gen 1 data uses."""
    c = map_id[4:]
    m = re.match(r"ROUTE(\d+)", c)
    if m:
        return f"ROUTE_{m.group(1)}"
    return {"INDIGO_PLATEAU_EXTERIOR": "INDIGO_PLATEAU", "SAFFRON_CITY_CONNECTION": "SAFFRON_CITY"}.get(c, c)


def tileset_dirs():
    """gTileset_PalletTown -> data/tilesets/secondary/pallet_town (from the metatiles includes)."""
    out = {}
    for m in re.finditer(r'gMetatiles_(\w+)\[\] = INCBIN_U16\("(data/tilesets/[^"]+)/metatiles\.bin"\)', get("src/data/tilesets/metatiles.h")):
        out["gTileset_" + m.group(1)] = m.group(2)
    return out


def main():
    layouts = {l["id"]: l for l in json.loads(get("data/layouts/layouts.json"))["layouts"] if "id" in l}
    dirs = tileset_dirs()
    groups = json.loads(get("data/maps/map_groups.json"))
    names = {}   # MAP_PALLET_TOWN -> PalletTown, without fetching every map
    for g in groups["group_order"]:
        for name in groups[g]:
            names["MAP_" + re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "_", name).upper()] = name

    class Folder(dict):
        def __missing__(self, mid):
            name = names[mid]
            j = json.loads(get(f"data/maps/{name}/map.json"))
            self[j["id"]] = (name, j)
            return self[j["id"]]
    folder = Folder()

    # walk the connections from Pallet Town and place every map
    placed = {"MAP_PALLET_TOWN": (0, 0)}
    order = ["MAP_PALLET_TOWN"]
    i = 0
    while i < len(order):
        mid = order[i]
        i += 1
        name, j = folder[mid]
        lay = layouts[j["layout"]]
        x, y = placed[mid]
        for c in j.get("connections") or []:
            other = c["map"]
            if other in placed or other not in names:
                continue
            olay = layouts[folder[other][1]["layout"]]
            off, d = c["offset"], c["direction"]
            if d == "up":
                pos = (x + off, y - olay["height"])
            elif d == "down":
                pos = (x + off, y + lay["height"])
            elif d == "left":
                pos = (x - olay["width"], y + off)
            elif d == "right":
                pos = (x + lay["width"], y + off)
            else:
                continue
            placed[other] = pos
            order.append(other)

    minx = min(p[0] for p in placed.values())
    miny = min(p[1] for p in placed.values())
    maps, tilesets = [], set()
    for mid in order:
        name, j = folder[mid]
        lay = layouts[j["layout"]]
        x, y = placed[mid]
        prim, sec = dirs[lay["primary_tileset"]], dirs[lay["secondary_tileset"]]
        tilesets.update([prim, sec])
        maps.append({"id": rby(mid), "frlg": name, "type": j["map_type"][9:].lower(), "x": x - minx, "y": y - miny,
                     "w": lay["width"], "h": lay["height"], "blocks": lay["blockdata_filepath"], "primary": prim, "secondary": sec})
    w = max(m["x"] + m["w"] for m in maps)
    h = max(m["y"] + m["h"] for m in maps)

    # the dungeons: every floor of the caves, towers and buildings the region map lists as places (Gen 1 ids)
    norm = lambda s: re.sub(r"[^A-Z0-9]", "", s.upper())
    frlg = {norm(n): n for n in names.values()}
    alias = {"POKEMON_LEAGUE": "POKEMON_LEAGUE", "DIGLETTS_CAVE": "DiglettsCave_B1F", "SS_ANNE_BOW": "SSAnne_Deck",
             "SS_ANNE_CAPTAINS_ROOM": "SSAnne_CaptainsOffice", "UNDERGROUND_PATH_NORTH_SOUTH": "UndergroundPath_NorthSouthTunnel",
             "UNDERGROUND_PATH_WEST_EAST": "UndergroundPath_EastWestTunnel", "LORELEIS_ROOM": "PokemonLeague_LoreleisRoom",
             "BRUNOS_ROOM": "PokemonLeague_BrunosRoom", "AGATHAS_ROOM": "PokemonLeague_AgathasRoom", "LANCES_ROOM": "PokemonLeague_LancesRoom",
             "CHAMPIONS_ROOM": "PokemonLeague_ChampionsRoom", "HALL_OF_FAME": "PokemonLeague_HallOfFame"}
    skip = ("ROOMS", "REST_HOUSE", "GATE", "ELEVATOR", "POKECENTER", "TRADE_CENTER", "COLOSSEUM", "SECRET_HOUSE", "BILLS_HOUSE")
    with open(os.path.join(ROOT, "assets/data/gen1.de.json"), encoding="utf-8") as f:
        region = json.load(f)["region"]
    dungeons, seen = [], set()
    for ed in ("rb", "y"):
        for pl in region[ed]:
            if pl["kind"] in ("city", "route"):
                continue
            for mid in pl["maps"]:
                if mid in seen or any(k in mid for k in skip):
                    continue
                seen.add(mid)
                name = alias.get(mid) or frlg.get(norm(mid)) or frlg.get(norm(mid + "_CORRIDOR"))
                if not name:
                    continue
                j = json.loads(get(f"data/maps/{name}/map.json"))
                lay = layouts[j["layout"]]
                prim, sec = dirs[lay["primary_tileset"]], dirs[lay["secondary_tileset"]]   # fetched when the floor is opened
                dungeons.append({"id": mid, "frlg": name, "w": lay["width"], "h": lay["height"], "blocks": lay["blockdata_filepath"],
                                 "primary": prim, "secondary": sec})

    world = {"sha": SHA, "w": w, "h": h, "maps": maps, "dungeons": dungeons, "tilesets": sorted(tilesets),
             "anims": [{"dir": "data/tilesets/primary/general/anim/water_current_landwatersedge", "frames": 8, "tile": 416, "tiles": 48, "ticks": 2},
                       {"dir": "data/tilesets/primary/general/anim/sandwatersedge", "frames": 8, "tile": 464, "tiles": 18, "ticks": 1},
                       {"dir": "data/tilesets/primary/general/anim/flower", "frames": 5, "tile": 508, "tiles": 4, "ticks": 2}]}
    out = os.path.join(ROOT, "assets/data/world.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(world, f, separators=(",", ":"))
    print(f"world.json: {len(maps)} Karten, {len(dungeons)} Dungeon-Etagen, {w}x{h} Blöcke, {len(tilesets)} Tilesets")


if __name__ == "__main__":
    main()
