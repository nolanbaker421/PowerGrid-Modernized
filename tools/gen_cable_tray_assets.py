"""Cable tray: a block of ladder tray on any of the six faces that joins its neighbours like a
pipe. Models are built from the same boxes as CableTrayBlock.box: a plate with rails round it on
the mount face, an arm of rails and plate out to each joined edge, an end rail across each edge
that is not joined, a riser up an adjoining surface, and a bend past the block's edge round an
outer corner. One multipart blockstate names them all;
the item model is a straight piece; plus two textures, the recipe and the loot table.

Run from the repository root:  python tools/gen_cable_tray_assets.py
"""
import os
import random

from gen_breaker_panel_assets import ASSETS, DATA, MOD, canvas, dump, element, fill, recipe, write_png

AXES = {"x": 0, "y": 1, "z": 2}
DIRS = {"down": ("y", -1), "up": ("y", 1), "north": ("z", -1), "south": ("z", 1), "west": ("x", -1), "east": ("x", 1)}
DEPTH, PLATE, RAIL, EDGE = 3.0, 1.0, 1.0, 2.0   # mirrors CableTrayBlock
RAIL_RGB = (0xA9, 0xAD, 0xB2)
MESH_RGB = (0x8E, 0x92, 0x98)
GAP_RGB = (0x5A, 0x5E, 0x63)


def box(facing, d, depth_lo, depth_hi, along_lo, along_hi, across_lo, across_hi):
    """The same box CableTrayBlock.box makes: depth off the mount, along towards d, across the rest."""
    m = AXES[DIRS[facing][0]]
    a = AXES[DIRS[d][0]]
    c = 3 - m - a
    lo, hi = [0.0, 0.0, 0.0], [16.0, 16.0, 16.0]
    if DIRS[facing][1] < 0:
        lo[m], hi[m] = depth_lo, depth_hi
    else:
        lo[m], hi[m] = 16 - depth_hi, 16 - depth_lo
    if DIRS[d][1] > 0:
        lo[a], hi[a] = along_lo, along_hi
    else:
        lo[a], hi[a] = 16 - along_hi, 16 - along_lo
    lo[c], hi[c] = across_lo, across_hi
    return (lo[0], lo[1], lo[2], hi[0], hi[1], hi[2])


def across_dir(facing):
    return "south" if DIRS[facing][0] == "y" else "up"


def perpendicular(facing):
    return [d for d in DIRS if DIRS[d][0] != DIRS[facing][0]]


def centre(facing):
    """The plate, mesh on its open face."""
    return [plate_element(box(facing, across_dir(facing), 0, PLATE, EDGE, 16 - EDGE, EDGE, 16 - EDGE), facing)]


def end_rail(facing, d):
    """A rail across the plate's edge on d's side, for an edge nothing joins."""
    return [element(*box(facing, d, 0, DEPTH, 16 - EDGE - RAIL, 16 - EDGE, EDGE, 16 - EDGE), "#rail")]


def arm(facing, d):
    """Rails and plate from the plate's edge out to the block's edge on d's side."""
    return [
        element(*box(facing, d, 0, DEPTH, 16 - EDGE - RAIL, 16, EDGE, EDGE + RAIL), "#rail"),
        element(*box(facing, d, 0, DEPTH, 16 - EDGE - RAIL, 16, 16 - EDGE - RAIL, 16 - EDGE), "#rail"),
        plate_element(box(facing, d, 0, PLATE, 16 - EDGE, 16, EDGE + RAIL, 16 - EDGE - RAIL), facing),
    ]


def bend(facing, d):
    """Round an outer corner: the arm carried DEPTH past the block's edge on d's side, its rails at
    full depth (they are the diagonal tray's rails too), the plate with it, and the diagonal tray's
    plate across the end as the bend's inner wall."""
    return [
        element(*box(facing, d, 0, DEPTH, 16, 16 + DEPTH, EDGE, EDGE + RAIL), "#rail"),
        element(*box(facing, d, 0, DEPTH, 16, 16 + DEPTH, 16 - EDGE - RAIL, 16 - EDGE), "#rail"),
        plate_element(box(facing, d, 0, PLATE, 16, 16 + DEPTH, EDGE + RAIL, 16 - EDGE - RAIL), facing),
        plate_element(box(facing, d, PLATE, DEPTH, 16, 16 + PLATE, EDGE + RAIL, 16 - EDGE - RAIL), d),
    ]


def riser(facing, g):
    """A ladder up the face g, from the mount to the outer side, meeting the tray there."""
    return [
        element(*box(facing, g, 0, 16, 16 - DEPTH, 16, EDGE, EDGE + RAIL), "#rail"),
        element(*box(facing, g, 0, 16, 16 - DEPTH, 16, 16 - EDGE - RAIL, 16 - EDGE), "#rail"),
        plate_element(box(facing, g, 0, 16, 16 - PLATE, 16, EDGE + RAIL, 16 - EDGE - RAIL), g),
    ]


def plate_element(b, mount):
    """A plate: mesh texture on both broad faces, rail steel on its thin edges."""
    e = element(*b, "#rail")
    axis = DIRS[mount][0]
    broad = {"x": ("east", "west"), "y": ("up", "down"), "z": ("north", "south")}[axis]
    for face in broad:
        e["faces"][face]["texture"] = "#mesh"
    return e


def textures():
    rnd = random.Random(1217)
    img = canvas(16, 16, RAIL_RGB + (255,))
    for y in range(16):
        for x in range(16):
            k = rnd.choice((-6, -3, 0, 0, 0, 3, 6))
            img[y][x] = tuple(max(0, min(255, c + k)) for c in RAIL_RGB) + (255,)
    write_png(os.path.join(ASSETS, "textures", "block", "cable_tray.png"), img)
    # Wire mesh: a grid of galvanized strands over the dark gap between them.
    mesh = canvas(16, 16, GAP_RGB + (255,))
    for u in (1, 5, 9, 13):
        fill(mesh, u, 0, u + 1, 16, MESH_RGB)
        fill(mesh, 0, u, 16, u + 1, MESH_RGB)
    for u in (1, 5, 9, 13):
        for v in (1, 5, 9, 13):
            fill(mesh, u, v, u + 1, v + 1, RAIL_RGB)
    write_png(os.path.join(ASSETS, "textures", "block", "cable_tray_mesh.png"), mesh)


def model(name, elements):
    dump(os.path.join(ASSETS, "models", "block", "cable_tray", name + ".json"), {
        "parent": "block/block",
        "textures": {"rail": "%s:block/cable_tray" % MOD, "mesh": "%s:block/cable_tray_mesh" % MOD, "particle": "%s:block/cable_tray" % MOD},
        "elements": elements,
    })
    return "%s:block/cable_tray/%s" % (MOD, name)


def main():
    textures()
    multipart = []
    for facing in DIRS:
        multipart.append({"when": {"facing": facing}, "apply": {"model": model("%s" % facing, centre(facing))}})
        for d in perpendicular(facing):
            multipart.append({"when": {"facing": facing, d: "true"}, "apply": {"model": model("%s_%s" % (facing, d), arm(facing, d))}})
            multipart.append({"when": {"facing": facing, d: "false"}, "apply": {"model": model("%s_end_%s" % (facing, d), end_rail(facing, d))}})
            multipart.append({"when": {"facing": facing, "riser": d}, "apply": {"model": model("%s_riser_%s" % (facing, d), riser(facing, d))}})
            multipart.append({"when": {"facing": facing, "bend": d}, "apply": {"model": model("%s_bend_%s" % (facing, d), bend(facing, d))}})
    dump(os.path.join(ASSETS, "blockstates", "cable_tray.json"), {"multipart": multipart})
    # The item: a straight piece on the floor, running north to south.
    item = centre("down") + arm("down", "north") + arm("down", "south") + end_rail("down", "east") + end_rail("down", "west")
    dump(os.path.join(ASSETS, "models", "item", "cable_tray.json"), {
        "parent": "block/block",
        "textures": {"rail": "%s:block/cable_tray" % MOD, "mesh": "%s:block/cable_tray_mesh" % MOD, "particle": "%s:block/cable_tray" % MOD},
        "elements": item,
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 3, 0], "scale": [0.625, 0.625, 0.625]},
            "ground": {"translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
            "fixed": {"rotation": [90, 0, 0], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4, 0.4, 0.4]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [0.4, 0.4, 0.4]},
        },
    })
    # Two rails of nuggets with ingots for rungs, eight blocks of tray.
    recipe("cable_tray", ["NNN", "I I", "NNN"], {"N": {"tag": "c:nuggets/iron"}, "I": {"tag": "c:ingots/iron"}}, 8, {"items": "%s:cat6_cable" % MOD})
    dump(os.path.join(DATA, "loot_table", "blocks", "cable_tray.json"), {
        "type": "minecraft:block",
        "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                   "entries": [{"type": "minecraft:item", "name": "%s:cable_tray" % MOD}], "rolls": 1.0}],
        "random_sequence": "%s:blocks/cable_tray" % MOD,
    })
    print("cable tray assets written")


if __name__ == "__main__":
    main()
