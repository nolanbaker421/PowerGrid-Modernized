#!/usr/bin/env python3
"""Generates the conduit terminal block's resources: models, blockstate, loot and recipe.

Run from the repository root:  python tools/gen_terminal_block_assets.py

Geometry mirrors ConduitTerminalBlock.java in its floor-mounted frame: the conduit socket's body
and knockout with four studs in a 2 x 2 grid on top; the wall model is the floor model turned the
way the other rotation-4 fittings are, and the blockstate is the shared rotation4 table.
"""
import os

from gen_breaker_panel_assets import ASSETS, MOD, dump, element, loot_table, recipe
from gen_conduit_assets import ROTATION4, to_h, SOCKET_BODY, SOCKET_HUB

NAME = "conduit_terminal_block"
STUDS = [(6, 3, 8.5, 7.5, 4.5, 10), (8.5, 3, 8.5, 10, 4.5, 10), (6, 3, 6, 7.5, 4.5, 7.5), (8.5, 3, 6, 10, 4.5, 7.5)]


def models():
    tex = {"box": "%s:block/conduit_box" % MOD, "terminal": "%s:block/panel_terminal" % MOD,
           "stud": "%s:block/panel_terminal" % MOD, "particle": "%s:block/conduit_box" % MOD}
    boxes = [(SOCKET_BODY, "#box"), (SOCKET_HUB, "#terminal")] + [(s, "#stud") for s in STUDS]
    for suffix, transform in (("v", lambda b: b), ("h", to_h)):
        elements = [element(*transform(box), texture) for box, texture in boxes]
        dump(os.path.join(ASSETS, "models", "block", NAME, "block_%s.json" % suffix),
             {"parent": "block/block", "textures": tex, "elements": elements})
    dump(os.path.join(ASSETS, "models", "item", NAME + ".json"), {"parent": "%s:block/%s/block_v" % (MOD, NAME)})
    variants = {}
    for key, (suffix, rot) in ROTATION4.items():
        v = {"model": "%s:block/%s/block_%s" % (MOD, NAME, suffix)}
        v.update(rot)
        variants[key] = v
    dump(os.path.join(ASSETS, "blockstates", NAME + ".json"), {"variants": variants})
    loot_table(NAME)


def recipes():
    recipe(NAME, ["NWN", " N "], {"N": {"item": "minecraft:iron_nugget"}, "W": {"item": "powergrid:wire_connector"}}, 1,
           {"items": "powergrid:wire_connector"})


def main():
    models()
    recipes()
    print("conduit terminal block assets written")


if __name__ == "__main__":
    main()
