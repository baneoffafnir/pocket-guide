#!/usr/bin/env python3
"""Builds assets/data/world.json: Kanto as it is in Red/Blue and Yellow, from the pret disassemblies. The outdoor
maps are stitched into one world by their connections (data/maps/headers), starting at Pallet Town; the dungeon
floors (caves, towers, Silph Co. ...) are listed as separate maps. Colours are the games' own Super Game Boy
palettes (data/sgb/sgb_palettes.asm), chosen per map the way SetPal_Overworld does it. Only facts go into the file:
positions, sizes, file paths inside the pret archives the app already downloads, palettes and tile animations.

usage: kanto.py CACHE_DIR ROOT
"""
import json
import os
import re
import sys
import tarfile

PRET = {"rb": ("pokered", "1982c0c7c5fee5ce28c6e3406cca1f4dc6b2b9c7"),
        "y": ("pokeyellow", "b452f2ab07185075140061c5084ab866d5e4a794")}
CACHE, ROOT = sys.argv[1], sys.argv[2]
ENTERED_FROM_ROUTE = ("VIRIDIAN_FOREST", "UNDERGROUND_PATH_NORTH_SOUTH", "UNDERGROUND_PATH_WEST_EAST", "POWER_PLANT")
SKIP = ("ROOMS", "REST_HOUSE", "GATE", "ELEVATOR", "POKECENTER", "TRADE_CENTER", "COLOSSEUM", "SECRET_HOUSE", "BILLS_HOUSE")


def tree(key):
    """The .asm files of a pret archive (gen1.py downloaded it into the cache)."""
    repo, sha = PRET[key]
    files = {}
    with tarfile.open(f"{CACHE}/{repo}-{sha}.tar.gz") as t:
        for m in t.getmembers():
            if m.isfile() and m.name.endswith(".asm"):
                files[m.name.split("/", 1)[1]] = t.extractfile(m).read().decode("utf-8")
    return files


def palettes(t):
    """PAL_ROUTE -> four ARGB colours (white, light, dark, black), from the 5-bit RGB values of the Super Game Boy."""
    out = {}
    for m in re.finditer(r"^\s*RGB\s+([\d,\s]+?)\s*;\s*(PAL_\w+)", t["data/sgb/sgb_palettes.asm"], re.M):
        v = [int(x) for x in m.group(1).replace(" ", "").split(",")]
        cols = []
        for i in range(4):
            r, g, b = (c * 255 // 31 for c in v[i * 3:i * 3 + 3])
            cols.append((0xFF << 24 | r << 16 | g << 8 | b) - (1 << 32))   # a signed Java int
        out.setdefault(m.group(2), cols)
    return out


def main():
    rb, ye = tree("rb"), tree("y")
    consts, order, cities = {}, [], 0
    for l in rb["constants/map_constants.asm"].splitlines():
        m = re.match(r"\s*map_const\s+(\w+),\s*(\d+),\s*(\d+)", l)
        if m:
            consts[m.group(1)] = (int(m.group(2)), int(m.group(3)))
            order.append(m.group(1))
        if "DEF NUM_CITY_MAPS" in l:
            cities = len(order)
    pal_names = re.findall(r"^\s*RGB\s+[\d,\s]+?;\s*(PAL_\w+)", rb["data/sgb/sgb_palettes.asm"], re.M)

    key = lambda n: n.upper().replace("_", "")   # REDS_HOUSE_1 and RedsHouse1 -> REDSHOUSE1
    gfx, blocks, pending = {}, {}, []
    for l in rb["gfx/tilesets.asm"].splitlines():   # several labels can share one INCBIN
        m = re.match(r"^(\w+)_(GFX|Block)::\s*(INCBIN\s+\"([^\"]+)\")?", l)
        if not m:
            continue
        pending.append((key(m.group(1)), m.group(2)))
        if m.group(4):
            for n, kind in pending:
                (gfx if kind == "GFX" else blocks)[n] = m.group(4).replace(".2bpp", ".png")
            pending = []
    anims = {}
    for m in re.finditer(r"^\s*tileset\s+(\w+),.*?(TILEANIM_\w+)", rb["data/tilesets/tileset_headers.asm"], re.M):
        anims[key(m.group(1))] = {"TILEANIM_NONE": 0, "TILEANIM_WATER": 1, "TILEANIM_WATER_FLOWER": 2}[m.group(2)]

    headers = {}
    for path, text in rb.items():
        if not path.startswith("data/maps/headers/"):
            continue
        h = re.search(r"map_header\s+(\w+),\s*(\w+),\s*(\w+)", text)
        if not h:
            continue
        conns = re.findall(r"connection\s+(north|south|west|east),\s*\w+,\s*(\w+),\s*(-?\d+)", text)
        headers[h.group(2)] = {"label": h.group(1), "tileset": h.group(3), "conns": [(d, o, int(off)) for d, o, off in conns]}

    def entry(mid):
        hd = headers[mid]
        ts = key(hd["tileset"])
        w, h = consts[mid]
        return {"id": mid, "w": w * 2, "h": h * 2, "blk": f"maps/{hd['label']}.blk", "tiles": gfx[ts], "blocks": blocks[ts],
                "anim": anims[ts], "tileset": hd["tileset"].lower()}

    # walk the connections from Pallet Town; positions are in steps (a block is 2×2 steps, a step 16×16 pixels)
    placed, todo = {"PALLET_TOWN": (0, 0)}, ["PALLET_TOWN"]
    i = 0
    while i < len(todo):
        mid = todo[i]
        i += 1
        x, y = placed[mid]
        w, h = consts[mid]
        for d, other, off in headers[mid]["conns"]:
            if other in placed:
                continue
            ow, oh = consts[other]
            # the offset is in blocks, along the shared edge
            pos = {"north": (x + off, y - oh), "south": (x + off, y + h), "west": (x - ow, y + off), "east": (x + w, y + off)}[d]
            placed[other] = pos
            todo.append(other)
    minx = min(p[0] for p in placed.values())
    miny = min(p[1] for p in placed.values())

    def outdoor_pal(mid):
        idx = order.index(mid)
        return pal_names[idx + 1] if idx < cities else "PAL_ROUTE"   # a town's palette is its map id + 1

    maps = []
    for mid in todo:
        e = entry(mid)
        e["x"], e["y"] = (placed[mid][0] - minx) * 2, (placed[mid][1] - miny) * 2
        e["pal"] = outdoor_pal(mid)
        maps.append(e)
    W = max(m["x"] + m["w"] for m in maps)
    H = max(m["y"] + m["h"] for m in maps)

    # the dungeon floors of the places on the Town Map, coloured like the town or route they belong to
    with open(os.path.join(ROOT, "assets/data/gen1.de.json"), encoding="utf-8") as f:
        region = json.load(f)["region"]
    first_indoor = order.index("REDS_HOUSE_1F")
    dungeons, seen = [], set()
    for ed in ("rb", "y"):
        outdoor = [p for p in region[ed] if p["outdoor"]]
        for pl in region[ed]:
            if pl["kind"] in ("city", "route"):
                continue
            near = min(outdoor, key=lambda o: (o["x"] - pl["x"]) ** 2 + (o["y"] - pl["y"]) ** 2)
            home = near["maps"][0]
            for mid in pl["maps"]:
                if mid in seen or any(k in mid for k in SKIP) or mid not in headers or order.index(mid) < first_indoor:
                    continue
                seen.add(mid)
                e = entry(mid)
                ts = e["tileset"]
                if mid in ENTERED_FROM_ROUTE:   # the game colours a floor like the last outdoor map: here a route gate
                    e["pal"] = "PAL_ROUTE"
                elif mid == "LORELEIS_ROOM":   # SetPal_Overworld .Lorelei
                    e["pal"] = "PAL_PALLET"
                elif ts == "cemetery":
                    e["pal"] = "PAL_GRAYMON"
                elif ts == "cavern" or mid.startswith("CERULEAN_CAVE") or mid == "BRUNOS_ROOM":
                    e["pal"] = "PAL_CAVE"
                else:
                    e["pal"] = outdoor_pal(home) if home in placed else "PAL_ROUTE"
                dungeons.append(e)

    world = {"w": W, "h": H, "maps": maps, "dungeons": dungeons,
             "pals": {"rb": palettes(rb), "y": palettes(ye)},
             "flowers": ["gfx/tilesets/flower/flower1.png", "gfx/tilesets/flower/flower2.png", "gfx/tilesets/flower/flower3.png"],
             "water": 0x14, "flower": 0x03}
    used = {m["pal"] for m in maps + dungeons}
    world["pals"] = {side: {k: v for k, v in p.items() if k in used} for side, p in world["pals"].items()}
    out = os.path.join(ROOT, "assets/data/world.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(world, f, separators=(",", ":"))
    print(f"world.json: {len(maps)} Karten, {len(dungeons)} Dungeon-Etagen, {W}x{H} Schritte")


if __name__ == "__main__":
    main()
