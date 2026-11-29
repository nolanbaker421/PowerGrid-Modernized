#!/usr/bin/env python3
"""Generates the rotary isolation switches' resources: textures, block and item models, blockstates,
loot tables and recipes, for the two-position isolator and the three-position changeover.

Run from the repository root:  python tools/gen_rotary_assets.py

Geometry mirrors RotaryIsolatorBlock.java; change both. North frame: the enclosure is against the
wall at z = 16 with the door facing north and the knob out of it at z = 11; a viewer at the front
has +x on their left, so the changeover's side lugs and knockouts at x = 15 are on their left.
"""
import os

from gen_breaker_panel_assets import ASSETS, MOD, canvas, dump, element, fill, loot_table, recipe, shade, write_png

BLOCK_TEX = os.path.join(ASSETS, "textures", "block")
POLES = 4
KINDS = {
    # id: (positions, lug groups, hubs, lug x, body)
    "rotary_isolator": (2, 2, 4, [4.5, 6.5, 9.5, 11.5], (3, 1, 11, 13, 15, 16)),
    "rotary_changeover": (3, 3, 6, [3, 6, 10, 13], (1, 1, 11, 15, 15, 16)),
}
KNOB = (6.75, 6.75, 9.8, 9.25, 9.25, 11)
LOCK = (6.5, 3.2, 9.9, 9.5, 4.8, 11)
# The lever bar on the knob, upright; turned by an element rotation about its centre for the other positions.
LEVER = (7.5, 5, 9.4, 8.5, 11, 9.9)


def lug(kind, g, k):
    positions, groups, hubs, lug_x, body = KINDS[kind]
    x = lug_x[k]
    if g == 0:
        return (x - 0.5, 15, 11.5, x + 0.5, 15.8, 12.5)
    if g == groups - 1:
        return (x - 0.5, 0.2, 11.5, x + 0.5, 1, 12.5)
    y = 4 + k * 2.5
    return (body[3], y - 0.5, 11.5, body[3] + 0.8, y + 0.5, 12.5)


def hub(kind, h):
    body = KINDS[kind][4]
    l, r = body[0] + 1, body[3] - 3
    return [(l, 15, 13.5, l + 2, 16, 15.5), (r, 15, 13.5, r + 2, 16, 15.5),
            (l, 0, 13.5, l + 2, 1, 15.5), (r, 0, 13.5, r + 2, 1, 15.5),
            (15, 3.5, 13.5, 16, 5.5, 15.5), (15, 10.5, 13.5, 16, 12.5, 15.5)][h]


def textures():
    grey = (0x80, 0x84, 0x8a)
    yellow = (0xe8, 0xc8, 0x10)
    for kind, (positions, groups, hubs, lug_x, body) in KINDS.items():
        # The door, drawn where the front face samples it: block x maps to u = 16 - x, block y to v = 16 - y.
        front = canvas(16, 16, grey + (255,))
        u1, u2 = 16 - body[3], 16 - body[0]
        fill(front, u1, 1, u2, 15, shade(grey, 1.0))
        fill(front, u1, 1, u2, 2, shade(grey, 1.15))
        fill(front, u1, 14, u2, 15, shade(grey, 0.6))
        fill(front, u1, 1, u1 + 1, 15, shade(grey, 0.75))
        fill(front, u2 - 1, 1, u2, 15, shade(grey, 0.8))
        fill(front, u1 + 1, 2, u2 - 1, 14, shade(grey, 1.04))
        # The yellow plate round the knob, and the position marks on it.
        fill(front, 5, 5, 11, 11, yellow)
        fill(front, 5, 5, 11, 6, shade(yellow, 1.1))
        fill(front, 5, 10, 11, 11, shade(yellow, 0.8))
        marks = ((7, 5), (5, 7)) if positions == 2 else ((5, 5), (7, 5), (9, 5))
        for mx, my in marks:
            fill(front, mx + 1, my, mx + 2, my + 1, (0x20, 0x20, 0x20))
        # Rating label above the plate.
        fill(front, 6, 2, 10, 4, (0xe8, 0xe8, 0xe4))
        fill(front, 7, 3, 9, 4, (0x50, 0x50, 0x58))
        write_png(os.path.join(BLOCK_TEX, kind + "_front.png"), front)
    red = (0xc8, 0x22, 0x22)
    knob = canvas(16, 16, red + (255,))
    fill(knob, 0, 0, 16, 1, shade(red, 1.2))
    fill(knob, 0, 15, 16, 16, shade(red, 0.7))
    fill(knob, 0, 0, 1, 16, shade(red, 1.1))
    fill(knob, 15, 0, 16, 16, shade(red, 0.75))
    write_png(os.path.join(BLOCK_TEX, "rotary_knob.png"), knob)
    plate = canvas(16, 16, yellow + (255,))
    fill(plate, 0, 0, 16, 1, shade(yellow, 1.1))
    fill(plate, 0, 15, 16, 16, shade(yellow, 0.8))
    write_png(os.path.join(BLOCK_TEX, "rotary_plate.png"), plate)
    lever = canvas(16, 16, (0xf2, 0xf2, 0xee, 255))
    fill(lever, 0, 15, 16, 16, (0xc0, 0xc0, 0xbc))
    write_png(os.path.join(BLOCK_TEX, "rotary_lever.png"), lever)


LEVER_FLAT = (5, 7.5, 9.4, 11, 8.5, 9.9)


def lever(angle):
    """The lever: flat across at 90 (a box of its own, since a model element may only turn up to 45 degrees), else upright turned by the angle."""
    if angle == 90:
        return element(*LEVER_FLAT, "#knob")
    el = element(*LEVER, "#knob")
    if angle:
        el["rotation"] = {"origin": [8, 8, 9.65], "axis": "z", "angle": angle}
    return el


def models():
    for kind, (positions, groups, hubs, lug_x, body) in KINDS.items():
        tex = {"body": "%s:block/disconnect" % MOD, "front": "%s:block/%s_front" % (MOD, kind),
               "knob": "%s:block/rotary_knob" % MOD, "lock": "%s:block/disconnect_lock" % MOD,
               "terminal": "%s:block/panel_terminal" % MOD, "knockout": "%s:block/knockout_two" % MOD,
               "particle": "%s:block/disconnect" % MOD}
        # Lever angles per position: the isolator OFF lies flat and ON stands up; the changeover leans to 1, stands at OFF, leans to 2.
        angles = {0: 90, 1: 0} if positions == 2 else {0: -45, 1: 0, 2: 45}
        for position in range(positions):
            for locked in (False, True):
                name = "p%d%s" % (position, "_locked" if locked else "")
                front = element(*body, "#body", cull_south=True)
                front["faces"]["north"]["texture"] = "#front"
                elements = [front]
                for h in range(hubs):
                    elements.append(element(*hub(kind, h), "#knockout"))
                for g in range(groups):
                    for k in range(POLES):
                        elements.append(element(*lug(kind, g, k), "#terminal"))
                elements.append(element(*KNOB, "#knob"))
                elements.append(lever(angles[position]))
                if locked:
                    elements.append(element(*LOCK, "#lock"))
                dump(os.path.join(ASSETS, "models", "block", kind, name + ".json"),
                     {"parent": "block/block", "textures": tex, "elements": elements})
        dump(os.path.join(ASSETS, "models", "item", kind + ".json"), {"parent": "%s:block/%s/p%d" % (MOD, kind, 1 if positions == 3 else 0)})
        variants = {}
        for facing, rot in (("north", {}), ("east", {"y": 90}), ("south", {"y": 180}), ("west", {"y": 270})):
            for position in range(3):
                for locked in (False, True):
                    shown = min(position, positions - 1)
                    v = {"model": "%s:block/%s/p%d%s" % (MOD, kind, shown, "_locked" if locked else "")}
                    v.update(rot)
                    variants["facing=%s,locked=%s,position=%d" % (facing, str(locked).lower(), position)] = v
        dump(os.path.join(ASSETS, "blockstates", kind + ".json"), {"variants": variants})


def data():
    loot_table("rotary_isolator")
    loot_table("rotary_changeover")
    plate = {"tag": "c:plates/iron"}
    recipe("rotary_isolator", ["PPP", "PDP", "PCP"],
           {"P": plate, "D": {"tag": "c:dyes/red"}, "C": {"tag": "c:ingots/copper"}}, 1, {"items": "%s:disconnect" % MOD})
    recipe("rotary_changeover", ["PPP", "PDP", "CCC"],
           {"P": plate, "D": {"tag": "c:dyes/red"}, "C": {"tag": "c:ingots/copper"}}, 1, {"items": "%s:rotary_isolator" % MOD})


def main():
    textures()
    models()
    data()
    print("rotary isolator assets written")


if __name__ == "__main__":
    main()
