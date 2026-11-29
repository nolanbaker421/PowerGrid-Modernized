#!/usr/bin/env python3
"""Assets for the NEMA cords, receptacle gang devices and the cord end: icons, item models, the cord end's
block model and blockstate, Power Grid wire types for the cords, loot and recipes.

Run from the repository root:  python tools/gen_nema_assets.py
"""
import os

from gen_breaker_panel_assets import ASSETS, DATA, MOD, canvas, dump, element, fill, recipe_shapeless, shade, write_png

ITEM_TEX = os.path.join(ASSETS, "textures", "item")
# id, poles, amps, thickness, cord colour
NEMA = (("5_20", 2, 20, 0.125, (0xe8, 0x80, 0x20)), ("6_20", 2, 20, 0.125, (0x20, 0x20, 0x24)), ("14_20", 3, 20, 0.14, (0x20, 0x20, 0x24)), ("14_50", 3, 50, 0.18, (0x30, 0x30, 0x34)))


def cord_icons():
    for nid, poles, amps, thickness, colour in NEMA:
        name = "nema_%s_cord" % nid
        img = canvas(16, 16)
        # A loose coil of cord with a plug hanging off it.
        ring = [(5, 3), (6, 2), (7, 2), (8, 2), (9, 2), (10, 3), (11, 4), (11, 5), (11, 6), (11, 7), (10, 8), (9, 9), (8, 9), (7, 9), (6, 9), (5, 8), (4, 7), (4, 6), (4, 5), (4, 4)]
        w = 2 if thickness >= 0.16 else 1
        for x, y in ring:
            fill(img, x, y, x + w, y + 1, colour)
            fill(img, x, y, x + 1, y + 1, shade(colour, 1.3))
        fill(img, 9, 9, 10, 13, colour)                     # the lead down to the plug
        fill(img, 8, 13, 12, 15, (0x50, 0x50, 0x56))        # the plug body
        fill(img, 9, 15, 10, 16, (0xd0, 0xb0, 0x30))        # the blades
        fill(img, 11, 15, 12, 16, (0xd0, 0xb0, 0x30))
        if poles == 3:
            fill(img, 10, 15, 11, 16, (0xc0, 0xc0, 0xc8))
        write_png(os.path.join(ITEM_TEX, name + ".png"), img)
        dump(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "%s:item/%s" % (MOD, name)}})


def receptacle_icons():
    plate = (0xd8, 0xd8, 0xd8)
    face = (0xe8, 0xe4, 0xda)
    dark = (0x2a, 0x2a, 0x2a)
    for nid, poles, amps, thickness, colour in NEMA:
        name = "gang_nema_%sr" % nid
        img = canvas(16, 16)
        fill(img, 3, 1, 13, 15, plate)
        fill(img, 3, 14, 13, 15, shade(plate, 0.7))
        fill(img, 12, 1, 13, 15, shade(plate, 0.8))
        fill(img, 5, 3, 11, 13, face)
        if nid == "5_20":
            for y in (4, 9):       # duplex T slots
                fill(img, 6, y, 7, y + 2, dark)
                fill(img, 9, y, 10, y + 2, dark)
                fill(img, 5, y + 1, 7, y + 2, dark)
                fill(img, 7, y + 3, 9, y + 4, dark)
        elif nid == "6_20":
            fill(img, 6, 6, 8, 7, dark)             # two flat slots across
            fill(img, 8, 8, 10, 9, dark)
            fill(img, 7, 10, 9, 11, dark)
        else:
            fill(img, 6, 5, 7, 7, dark)             # the two lines slanted, the L neutral, the round ground
            fill(img, 9, 5, 10, 7, dark)
            fill(img, 7, 9, 9, 10, dark)
            fill(img, 7, 10, 8, 11, dark)
            fill(img, 7, 7, 9, 8, (0x60, 0x60, 0x66))
            if nid == "14_50":
                fill(img, 4, 2, 12, 3, (0x50, 0x50, 0x56))
        write_png(os.path.join(ITEM_TEX, name + ".png"), img)
        dump(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "%s:item/%s" % (MOD, name)}})


def cord_end():
    tex = {"body": "%s:block/conduit_box" % MOD, "face": "%s:block/receptacle" % MOD, "particle": "%s:block/conduit_box" % MOD}
    body = element(5, 0, 4, 11, 2.5, 12, "#body")
    body["faces"]["up"]["texture"] = "#face"
    dump(os.path.join(ASSETS, "models", "block", "cord_end.json"), {"parent": "block/block", "textures": tex, "elements": [body]})
    variants = {}
    for facing, rot in (("north", {}), ("east", {"y": 90}), ("south", {"y": 180}), ("west", {"y": 270})):
        for nid, poles, amps, thickness, colour in NEMA:
            v = {"model": "%s:block/cord_end" % MOD}
            v.update(rot)
            variants["facing=%s,nema=%s" % (facing, nid)] = v
    dump(os.path.join(ASSETS, "blockstates", "cord_end.json"), {"variants": variants})


def data():
    for nid, poles, amps, thickness, colour in NEMA:
        name = "nema_%s_cord" % nid
        dump(os.path.join(DATA, "powergrid", "wire_types", name + ".json"), {
            "colorable": True, "cord": True, "horizontalCoefficient": 1.005, "insulated": True,
            "itemsPerMeter": 0.5, "maximumCurrent": float(amps), "maximumLength": 16.0,
            "resistancePerItem": 0.0015 if amps <= 20 else 0.0008, "texture": "powergrid:textures/special/insulated_wire.png",
            "thermalMass": 2.0 if amps <= 20 else 4.0, "verticalCoefficient": 1.005, "wireThickness": thickness,
        })
        # The cord: Power Grid's copper cord with a nugget of brass-coloured blade per pole, the 50 A with an ingot.
        extra = [{"tag": "c:nuggets/copper"}] * poles if amps <= 20 else [{"tag": "c:ingots/copper"}, {"tag": "c:nuggets/copper"}]
        recipe_shapeless(name, [{"item": "powergrid:copper_cord"}] + extra, 1, {"items": "powergrid:copper_cord"})
        # The receptacle: like the duplex, with a nugget more per extra pole and a plate for the 50 A.
        base = [{"tag": "c:ingots/copper"}, {"tag": "c:nuggets/iron"}, {"tag": "c:nuggets/iron"}]
        if poles == 3:
            base.append({"tag": "c:nuggets/copper"})
        if amps == 50:
            base.append({"tag": "c:plates/iron"})
        recipe_shapeless("gang_nema_%sr" % nid, base, 1, {"items": "%s:gang_box_1" % MOD})


def main():
    cord_icons()
    receptacle_icons()
    cord_end()
    data()
    print("NEMA assets written")


if __name__ == "__main__":
    main()
