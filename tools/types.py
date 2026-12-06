#!/usr/bin/env python3
"""Writes assets/data/types.json: the type charts of every generation era, for the battle helper.

Era "1" is Generation I (taken from gen1 data, i.e. pret's type_matchups.asm), "2" is Generation II-V (adds Dark
and Steel), "6" is Generation VI onwards (adds Fairy). Differences checked against pokemondb.net/type/old and
pokemondb.net/type (Dec 2026).

    python3 -I tools/types.py <project dir>
"""
import copy
import json
import os
import sys

ROOT = sys.argv[1]
NAMES = {
    "normal": ("Normal", "Normal", "#A8A77A"), "fire": ("Feuer", "Fire", "#EE8130"), "water": ("Wasser", "Water", "#6390F0"),
    "electric": ("Elektro", "Electric", "#F7D02C"), "grass": ("Pflanze", "Grass", "#7AC74C"), "ice": ("Eis", "Ice", "#96D9D6"),
    "fighting": ("Kampf", "Fighting", "#C22E28"), "poison": ("Gift", "Poison", "#A33EA1"), "ground": ("Boden", "Ground", "#E2BF65"),
    "flying": ("Flug", "Flying", "#A98FF3"), "psychic": ("Psycho", "Psychic", "#F95587"), "bug": ("Käfer", "Bug", "#A6B91A"),
    "rock": ("Gestein", "Rock", "#B6A136"), "ghost": ("Geist", "Ghost", "#735797"), "dragon": ("Drache", "Dragon", "#6F35FC"),
    "dark": ("Unlicht", "Dark", "#705746"), "steel": ("Stahl", "Steel", "#B7B7CE"), "fairy": ("Fee", "Fairy", "#D685AD"),
}
GEN1 = ["normal", "fire", "water", "electric", "grass", "ice", "fighting", "poison", "ground", "flying", "psychic", "bug",
        "rock", "ghost", "dragon"]


def main():
    g1 = json.load(open(os.path.join(ROOT, "assets/data/gen1.de.json"), encoding="utf-8"))["chart"]
    c1 = copy.deepcopy(g1)

    c2 = copy.deepcopy(g1)
    c2["ghost"]["psychic"] = 2
    c2["bug"]["poison"] = 0.5
    c2["poison"].pop("bug", None)
    c2["ice"]["fire"] = 0.5
    c2["dark"] = {"fighting": 0.5, "psychic": 2, "ghost": 2, "dark": 0.5, "steel": 0.5}
    c2["steel"] = {"fire": 0.5, "water": 0.5, "electric": 0.5, "ice": 2, "rock": 2, "steel": 0.5}
    c2["fighting"]["dark"] = 2
    c2["psychic"]["dark"] = 0
    c2["bug"]["dark"] = 2
    c2["ghost"]["dark"] = 0.5
    for atk, f in {"normal": 0.5, "fire": 2, "grass": 0.5, "ice": 0.5, "fighting": 2, "poison": 0, "ground": 2, "flying": 0.5,
                   "psychic": 0.5, "bug": 0.5, "rock": 0.5, "ghost": 0.5, "dragon": 0.5, "dark": 0.5, "steel": 0.5}.items():
        c2.setdefault(atk, {})["steel"] = f

    c6 = copy.deepcopy(c2)
    c6["ghost"].pop("steel")
    c6["dark"].pop("steel")
    c6["fairy"] = {"fighting": 2, "dragon": 2, "dark": 2, "fire": 0.5, "poison": 0.5, "steel": 0.5}
    for atk, f in {"poison": 2, "steel": 2, "fighting": 0.5, "bug": 0.5, "dark": 0.5, "dragon": 0}.items():
        c6[atk]["fairy"] = f

    order = GEN1 + ["dark", "steel", "fairy"]
    out = {
        # "mystery" is the ??? type of Curse in Gen 2 to 4: a move type only, in no chart
        "types": [{"id": t, "de": NAMES[t][0], "en": NAMES[t][1], "color": NAMES[t][2]} for t in order]
                 + [{"id": "mystery", "de": "???", "en": "???", "color": "#68A090"}],
        "eras": [
            {"id": "1", "gens": [1], "label": {"de": "Generation 1", "en": "Generation 1"}, "types": GEN1, "chart": c1,
             "notes": {"de": ["Geist-Attacken wirken nicht gegen Psycho (ein Fehler; betrifft nur Schlecker).",
                              "Käfer und Gift sind gegeneinander sehr effektiv.", "Eis gegen Feuer ist normal effektiv.",
                              "Ob eine Attacke physisch oder speziell ist, hängt vom Typ ab: Feuer, Wasser, Pflanze, Elektro, Eis, Psycho und Drache sind speziell."],
                       "en": ["Ghost moves have no effect on Psychic (a bug; it only matters for Lick).",
                              "Bug and Poison are super effective against each other.", "Ice against Fire is neutral.",
                              "Whether a move is physical or special depends on its type: Fire, Water, Grass, Electric, Ice, Psychic and Dragon are special."]}},
            {"id": "2", "gens": [2, 3, 4, 5], "label": {"de": "Generation 2 bis 5", "en": "Generations 2 to 5"},
             "types": GEN1 + ["dark", "steel"], "chart": c2,
             "notes": {"de": ["Neu: die Typen Unlicht und Stahl.", "Geist ist jetzt sehr effektiv gegen Psycho.",
                              "Käfer gegen Gift ist nicht sehr effektiv, Gift gegen Käfer normal, Eis gegen Feuer nicht sehr effektiv.",
                              "Ab Generation 4 hängt physisch oder speziell von der Attacke selbst ab, nicht vom Typ."],
                       "en": ["New: the Dark and Steel types.", "Ghost is now super effective against Psychic.",
                              "Bug against Poison is not very effective, Poison against Bug neutral, Ice against Fire not very effective.",
                              "From Generation 4, physical or special depends on the move itself, not its type."]}},
            {"id": "6", "gens": [6, 7, 8, 9], "label": {"de": "ab Generation 6", "en": "Generation 6 onwards"},
             "types": order, "chart": c6,
             "notes": {"de": ["Neu: der Typ Fee, immun gegen Drache.", "Geist und Unlicht sind gegen Stahl jetzt normal effektiv."],
                       "en": ["New: the Fairy type, immune to Dragon.", "Ghost and Dark are now neutral against Steel."]}},
        ],
    }
    with open(os.path.join(ROOT, "assets/data/types.json"), "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
    print("types.json: 3 Typentabellen")


if __name__ == "__main__":
    main()
