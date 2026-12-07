#!/usr/bin/env python3
"""Generates the conduit terminal block's resources: models, textures, blockstate, loot and recipe.

Run from the repository root:  python tools/gen_terminal_block_assets.py

Geometry mirrors ConduitTerminalBlock.java in its floor-mounted frame: the conduit socket's body
and knockout with the RF connector's plate and a two-pin port on top, the Device Connector's look
for a box that feeds whatever it is mounted on; the wall model is the floor model turned the way
the other rotation-4 fittings are, and the blockstate is the shared rotation4 table.
"""
import os

from gen_breaker_panel_assets import ASSETS, MOD, canvas, dump, element, fill, loot_table, recipe, write_png
from gen_conduit_assets import ROTATION4, to_h, SOCKET_BODY, SOCKET_HUB

NAME = "conduit_terminal_block"
PLATE = (6, 3, 6, 10, 3.5, 10)
PORT = (7, 3.5, 7, 9, 4.5, 9)


def textures():
    """The port: a dark housing with two copper pins, line and neutral."""
    tex_dir = os.path.join(ASSETS, "textures", "block")
    port = canvas(16, 16, (0x3a, 0x3a, 0x40, 255))
    fill(port, 0, 0, 16, 1, (0x58, 0x58, 0x60))
    fill(port, 0, 15, 16, 16, (0x20, 0x20, 0x24))
    fill(port, 3, 5, 7, 11, (0xc8, 0x80, 0x40))
    fill(port, 9, 5, 13, 11, (0xc8, 0xc8, 0xc0))
    write_png(os.path.join(tex_dir, NAME + "_port.png"), port)


def models():
    tex = {"box": "%s:block/conduit_box" % MOD, "terminal": "%s:block/panel_terminal" % MOD,
           "port": "%s:block/%s_port" % (MOD, NAME), "particle": "%s:block/conduit_box" % MOD}
    boxes = [(SOCKET_BODY, "#box"), (SOCKET_HUB, "#terminal"), (PLATE, "#box"), (PORT, "#port")]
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
    recipe(NAME, ["NDN", " N "], {"N": {"item": "minecraft:iron_nugget"}, "D": {"item": "powergrid:device_connector"}}, 1,
           {"items": "powergrid:device_connector"})


def main():
    textures()
    models()
    recipes()
    print("conduit terminal block assets written")


if __name__ == "__main__":
    main()
