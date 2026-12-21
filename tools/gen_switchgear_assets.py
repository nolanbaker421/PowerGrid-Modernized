#!/usr/bin/env python3
"""Generates the switchgear section resources: model, blockstate, textures, loot, recipes, bus bar item.

Run from the repository root:  python tools/gen_switchgear_assets.py

Geometry mirrors SwitchgearLayout.java; change both. North frame: back against z = 16, door at
z = 2, +x on the viewer's left.
"""
import os

from gen_breaker_panel_assets import ASSETS, DATA, MOD, canvas, dump, element, fill, loot_table, recipe, shade, write_png

NAME = "switchgear"
BODY = (0, 1, 2, 16, 15, 16)
HUB_U = [3.5, 6.5, 9.5, 12.5]
COUPLER_Y = [3, 5.5, 8, 10.5]


def side_textures(name, grey, edge):
    """The side in four cuts: with a highlighted top row and a dark bottom row, or with either or both plain
    where another compartment of the vertical section meets this one."""
    tex = os.path.join(ASSETS, "textures", "block")
    for suffix, top, bottom in (("", True, True), ("_above", False, True), ("_below", True, False), ("_mid", False, False)):
        side = canvas(16, 16, grey + (255,))
        if top:
            fill(side, 0, 0, 16, 1, shade(grey, 1.15))
        if bottom:
            fill(side, 0, 15, 16, 16, edge)
        for y in COUPLER_Y:
            fill(side, 12, int(y), 13, int(y) + 1, (0xb8, 0x73, 0x33))   # bus bar stubs
        write_png(os.path.join(tex, name + "_side" + suffix + ".png"), side)
    top = canvas(16, 16, grey + (255,))
    fill(top, 0, 0, 16, 1, shade(grey, 1.15))
    fill(top, 0, 15, 16, 16, edge)
    fill(top, 0, 0, 1, 16, edge)
    fill(top, 15, 0, 16, 16, edge)
    write_png(os.path.join(tex, name + "_top.png"), top)


def textures():
    tex = os.path.join(ASSETS, "textures", "block")
    grey = (0x74, 0x7a, 0x82)
    edge = (0x3e, 0x42, 0x48)
    # Door: a handle, a nameplate and the breaker window (the breaker itself is drawn by the renderer).
    front = canvas(16, 16, grey + (255,))
    fill(front, 0, 0, 16, 1, shade(grey, 1.15))
    fill(front, 0, 15, 16, 16, edge)
    fill(front, 0, 0, 1, 16, edge)
    fill(front, 15, 0, 16, 16, edge)
    fill(front, 4, 5, 12, 10, shade(grey, 0.55))               # breaker window
    fill(front, 13, 7, 14, 10, (0xd0, 0xd4, 0xd8))              # handle
    fill(front, 5, 2, 11, 3, (0xd8, 0xc0, 0x30))                # nameplate
    fill(front, 4, 12, 12, 13, (0xc8, 0x28, 0x28))              # arc-flash label
    write_png(os.path.join(tex, NAME + "_front.png"), front)
    side_textures(NAME, grey, edge)

    copper = (0xb8, 0x73, 0x33)
    bar = canvas(16, 16)
    fill(bar, 1, 6, 15, 10, copper)
    fill(bar, 1, 6, 15, 7, shade(copper, 1.3))
    fill(bar, 1, 9, 15, 10, shade(copper, 0.65))
    fill(bar, 4, 7, 5, 9, shade(copper, 0.5))
    fill(bar, 11, 7, 12, 9, shade(copper, 0.5))
    write_png(os.path.join(ASSETS, "textures", "item", "bus_bar.png"), bar)
    dump(os.path.join(ASSETS, "models", "item", "bus_bar.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "%s:item/bus_bar" % MOD}})


def section_models(name, jack):
    """The section alone and as a compartment with another above, below or both: the body runs out to the shared
    face, the knockouts there are gone, and the side texture loses its edge line at the joint. Mirrors
    SwitchgearLayout.shape(hv, above, below)."""
    for suffix, above, below in (("", False, False), ("_above", True, False), ("_below", False, True), ("_stacked", True, True)):
        y1 = 0 if below else 1
        y2 = 16 if above else 15
        elements = [element(0, y1, 2, 16, y2, 16, "#side", cull_south=True)]
        elements[0]["faces"]["north"]["texture"] = "#front"
        elements[0]["faces"]["up"]["texture"] = "#top"
        for u in HUB_U:
            x = 16 - u
            if not above:
                elements.append(element(x - 1, 15, 8, x + 1, 16, 10, "#knockout"))
            if not below:
                elements.append(element(x - 1, 0, 8, x + 1, 1, 10, "#knockout"))
        if jack:
            elements.append(element(1, 12, 1, 3, 14, 2, "#jack"))
        side = {"": "_side", "_above": "_side_above", "_below": "_side_below", "_stacked": "_side_mid"}[suffix]
        tex = {
            "front": "%s:block/%s_front" % (MOD, name),
            "side": "%s:block/%s%s" % (MOD, name, side),
            "top": "%s:block/%s_top" % (MOD, name),
            "terminal": "%s:block/panel_terminal" % MOD, "knockout": "%s:block/knockout_four" % MOD, "jack": "%s:block/jack_pin" % MOD,
            "particle": "%s:block/%s_side" % (MOD, name),
        }
        dump(os.path.join(ASSETS, "models", "block", name + suffix + ".json"), {"parent": "block/block", "textures": tex, "elements": elements})
    dump(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "%s:block/%s" % (MOD, name)})
    variants = {}
    for above in ("false", "true"):
        for below in ("false", "true"):
            suffix = {("false", "false"): "", ("true", "false"): "_above", ("false", "true"): "_below", ("true", "true"): "_stacked"}[(above, below)]
            for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                variant = {"model": "%s:block/%s%s" % (MOD, name, suffix)}
                if y:
                    variant["y"] = y
                variants["above=%s,below=%s,facing=%s" % (above, below, facing)] = variant
    dump(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": variants})


def hv_assets():
    """The HV section: the same cabinet in a darker grey with a red class band, no handle, and a Cat6 jack low on the door."""
    name = "hv_switchgear"
    tex_dir = os.path.join(ASSETS, "textures", "block")
    grey = (0x56, 0x5c, 0x68)
    edge = (0x2c, 0x30, 0x38)
    front = canvas(16, 16, grey + (255,))
    fill(front, 0, 0, 16, 1, shade(grey, 1.15))
    fill(front, 0, 15, 16, 16, edge)
    fill(front, 0, 0, 1, 16, edge)
    fill(front, 15, 0, 16, 16, edge)
    fill(front, 4, 5, 12, 10, shade(grey, 0.5))                 # breaker cubicle
    fill(front, 5, 2, 11, 3, (0xd8, 0xc0, 0x30))                # nameplate
    fill(front, 2, 12, 14, 13, (0xc8, 0x28, 0x28))              # HV class band
    fill(front, 3, 13, 13, 14, (0xc8, 0x28, 0x28))
    write_png(os.path.join(tex_dir, name + "_front.png"), front)
    side_textures(name, grey, edge)
    section_models(name, True)
    loot_table(name)
    bar = {"item": "%s:bus_bar" % MOD}
    recipe(name, ["IBI", "BSB", "IJI"], {"I": {"tag": "c:plates/iron"}, "B": bar, "S": {"item": "%s:%s" % (MOD, NAME)}, "J": {"item": "%s:network_jack" % MOD}}, 1,
           {"items": "%s:%s" % (MOD, NAME)})


def model():
    section_models(NAME, True)
    loot_table(NAME)


def recipes():
    bar = {"item": "%s:bus_bar" % MOD}
    recipe("bus_bar", ["CCC"], {"C": {"tag": "c:storage_blocks/copper"}}, 4, {"items": "minecraft:copper_block"})
    recipe(NAME, ["IBI", "BPB", "IJI"], {"I": {"tag": "c:plates/iron"}, "B": bar, "P": {"item": "%s:breaker_panel_400_3p" % MOD}, "J": {"item": "%s:network_jack" % MOD}}, 1,
           {"items": "%s:bus_bar" % MOD})


def main():
    textures()
    model()
    hv_assets()
    recipes()
    print("switchgear assets written")


if __name__ == "__main__":
    main()
