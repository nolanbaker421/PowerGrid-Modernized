#!/usr/bin/env python3
"""Generates the controls cabinet resources: block model, blockstate, textures, the module and
device item icons and models, loot and recipes. Geometry mirrors ControlsCabinetBlock.java.
Run from the repository root:  python tools/gen_controls_assets.py"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_breaker_panel_assets import ASSETS, DATA, FONT, MOD, canvas, dump, element, fill, shade, write_png, loot_table, recipe

NAME = "controls_cabinet"
BODY = (2, 1, 10, 14, 15, 16)
HUB_U = [3.5, 6.5, 9.5, 12.5]
HUB_Z1, HUB_Z2 = 12.5, 14.5
JACK = (14, 7, 12.5, 15, 9, 14.5)
MODULES = {"power_supply_module": (0x40, 0xC0, 0x50), "digital_in_module": (0x40, 0x80, 0xE0),
           "digital_out_module": (0xE0, 0x90, 0x30), "relay_module": (0xE0, 0xD0, 0x40), "vfd_control_module": (0xA0, 0x50, 0xE0),
           "plc_module": (0x30, 0xC0, 0xC0), "analog_in_module": (0x60, 0xB0, 0x70), "analog_out_module": (0xC0, 0x80, 0x40),
           "contactor": (0xE0, 0x50, 0x40), "control_relay": (0xF0, 0xC0, 0x50), "timer_relay": (0x50, 0xA0, 0xF0), "voltage_monitor": (0x80, 0xE0, 0xE0),
           "drive_module": (0x90, 0x40, 0xF0), "protective_relay": (0xE0, 0x40, 0xA0),
           "ship_instrument_module": (0x30, 0x90, 0xE0), "reactor_instrument_module": (0xC0, 0xE0, 0x30)}
DEVICES = ["estop_button", "toggle_button", "momentary_button", "selector_switch", "pilot_light", "number_display", "speed_dial",
           "up_button", "down_button", "buzzer",
           "slider", "rotary_knob", "rotary_switch", "key_switch", "round_gauge", "linear_gauge", "hooter", "panel_clock"]


# The console's finish: cream painted steel with a black trim stripe, an orange mounting plate
# behind grey rails and slotted ducts. ControlsCabinetRenderer and ControlsLayoutScreen draw the
# door and the editor in the same colours.
PAINT = (0xcb, 0xc7, 0xb4)
STRIPE = (0x22, 0x22, 0x24)
HANDLE = (0x3a, 0x3a, 0x3c)
PLATE = (0xc9, 0x63, 0x1e)
DUCT = (0xa6, 0xa8, 0xa2)
RAIL = (0xb4, 0xb8, 0xbc)


def grain(img, rgb, amount=4, seed=0):
    """A flat colour with a little pixel noise, so a painted face reads as a surface rather than a fill."""
    for y in range(len(img)):
        for x in range(len(img[0])):
            h = (x * 73856093 ^ y * 19349663 ^ seed * 83492791) & 0xffff
            d = (h % (2 * amount + 1)) - amount
            img[y][x] = tuple(max(0, min(255, c + d)) for c in rgb) + (255,)


# A 3x5 capital font for the modules' printed names; digits come from the breaker panel's FONT.
GLYPHS = {
    "A": ["010", "101", "111", "101", "101"], "B": ["110", "101", "110", "101", "110"], "C": ["011", "100", "100", "100", "011"],
    "D": ["110", "101", "101", "101", "110"], "E": ["111", "100", "110", "100", "111"], "F": ["111", "100", "110", "100", "100"],
    "I": ["111", "010", "010", "010", "111"], "K": ["101", "101", "110", "101", "101"], "L": ["100", "100", "100", "100", "111"],
    "M": ["101", "111", "111", "101", "101"], "N": ["110", "101", "101", "101", "101"], "O": ["111", "101", "101", "101", "111"],
    "P": ["111", "101", "111", "100", "100"], "R": ["110", "101", "110", "101", "101"], "S": ["011", "100", "010", "001", "110"],
    "T": ["111", "010", "010", "010", "010"], "U": ["101", "101", "101", "101", "111"], "V": ["101", "101", "101", "101", "010"],
    "X": ["101", "101", "010", "101", "101"], "Y": ["101", "101", "010", "010", "010"],
}


def glyph_text(img, x, y, s, rgb):
    for ch in s:
        glyph = GLYPHS.get(ch) or FONT[ch]
        for dy, row in enumerate(glyph):
            for dx, bit in enumerate(row):
                if bit == "1":
                    fill(img, x + dx, y + dy, x + dx + 1, y + dy + 1, rgb)
        x += 4


# What each module's face says, and which faces carry the status window the renderer lights.
MODULE_LABELS = {"power_supply_module": "PSU", "digital_in_module": "DI8", "digital_out_module": "DO8", "relay_module": "RLY",
                 "vfd_control_module": "VFD", "plc_module": "PLC", "analog_in_module": "AI4", "analog_out_module": "AO4",
                 "contactor": "K", "control_relay": "CR", "timer_relay": "TR", "voltage_monitor": "VM", "drive_module": "DRIVE",
                 "protective_relay": "PR", "ship_instrument_module": "NAV", "reactor_instrument_module": "RX"}
LIT_MODULES = {"power_supply_module", "plc_module", "vfd_control_module", "contactor", "control_relay", "timer_relay",
               "voltage_monitor", "drive_module", "protective_relay"}
# Mirrors ControlsCabinetRenderer: a module is 2.35 units wide a slot (the drive takes two), 4.5 tall,
# its status light 0.6..1.3 from its right edge and 1.6..2.3 up from its foot.
MODULE_W, SLOT_PITCH, MODULE_H = 2.35, 2.75, 4.5


def module_faces():
    """Each module's printed face, 16 px wide (32 for the drive) by 32 tall over the renderer's 2.35 by
    4.5 units, read as the viewer sees it: terminal strips top and bottom, the colour band, the name,
    the status window where the renderer puts the light, and a detail that says what it is."""
    folder = os.path.join(ASSETS, "textures", "block", "module_face")
    os.makedirs(folder, exist_ok=True)
    body = (0xc8, 0xca, 0xc6)
    strip = (0xa8, 0xaa, 0xa6)
    term = (0x3a, 0x3c, 0x40)
    slot = (0x9a, 0x9c, 0xa0)
    ink = (0x20, 0x22, 0x24)
    window = (0x16, 0x18, 0x1a)
    screen = (0x1c, 0x20, 0x24)
    green = (0x40, 0xd0, 0x60)
    for name, stripe in MODULES.items():
        wide = name == "drive_module"
        w = 32 if wide else 16
        units = MODULE_W + (SLOT_PITCH if wide else 0)
        img = canvas(w, 32)
        grain(img, body, 3, sum(map(ord, name)))
        fill(img, 0, 0, w, 6, strip)
        fill(img, 0, 26, w, 32, strip)
        for tx in range(1, w - 3, 5):
            for ty in (1, 27):
                fill(img, tx, ty, tx + 4, ty + 4, term)
                fill(img, tx + 1, ty + 1, tx + 3, ty + 2, slot)
        fill(img, 1, 7, w - 1, 10, stripe)
        label = MODULE_LABELS[name]
        glyph_text(img, (w - (len(label) * 4 - 1)) // 2, 11, label, ink)
        if name in LIT_MODULES:
            c1, c2 = round((units - 1.3) / units * w), round((units - 0.6) / units * w)
            fill(img, c1, 16, c2, 21, window)

        def leds(n, rgb, y=17):
            pitch = (w - 2) // n
            for i in range(n):
                fill(img, 1 + i * pitch + (pitch - 1) // 2, y, 2 + i * pitch + (pitch - 1) // 2, y + 2, rgb)

        def display(x1, y1, x2, y2, rgb=green):
            fill(img, x1, y1, x2, y2, screen)
            fill(img, x1 + 1, y1 + 1, x2 - 2, y1 + 2, rgb)

        if name == "power_supply_module":
            fill(img, 2, 22, 6, 26, term)                      # the voltage knob
            fill(img, 4, 22, 5, 23, slot)
            glyph_text(img, 8, 21, "24", ink)
        elif name in ("digital_in_module", "digital_out_module"):
            leds(8, (0x2a, 0x6a, 0x34) if name == "digital_in_module" else (0x9a, 0x5a, 0x20))
            leds(8, (0x2a, 0x6a, 0x34) if name == "digital_in_module" else (0x9a, 0x5a, 0x20), 22)
        elif name == "relay_module":
            leds(2, (0x9a, 0x7a, 0x20))
            fill(img, 2, 23, 6, 24, ink)                       # a contact: fixed blade, gap, the moving blade raised
            fill(img, 10, 23, 14, 24, ink)
            fill(img, 7, 21, 8, 22, ink)
            fill(img, 8, 22, 9, 23, ink)
        elif name == "vfd_control_module":
            display(2, 22, 14, 26)
        elif name == "plc_module":
            display(2, 22, 14, 26)
            fill(img, 2, 17, 4, 19, (0x30, 0x90, 0x40))         # RUN and ERR
            fill(img, 5, 17, 7, 19, (0x70, 0x28, 0x28))
        elif name in ("analog_in_module", "analog_out_module"):
            leds(4, (0x30, 0x60, 0x90))
            for x in range(2, 15, 4):                           # the trimmers
                fill(img, x, 22, x + 2, 24, term)
        elif name == "contactor":
            for x in (3, 7, 11):                                # three poles
                fill(img, x, 22, x + 2, 26, ink)
            fill(img, 2, 23, 14, 24, slot)
        elif name == "control_relay":
            fill(img, 2, 23, 6, 24, ink)
            fill(img, 10, 23, 14, 24, ink)
            fill(img, 7, 21, 8, 22, ink)
            fill(img, 8, 22, 9, 23, ink)
        elif name == "timer_relay":
            fill(img, 5, 21, 11, 26, term)                      # the time dial
            fill(img, 6, 22, 10, 25, body)
            fill(img, 8, 22, 9, 24, ink)
        elif name == "voltage_monitor":
            display(2, 22, 14, 26, (0xd0, 0xb0, 0x30))
        elif name == "drive_module":
            display(2, 16, 19, 21)
            for x in range(21, 31, 4):                          # the keypad
                for y in (17, 22):
                    fill(img, x, y, x + 2, y + 2, term)
            fill(img, 2, 22, 19, 26, screen)
        elif name == "protective_relay":
            display(2, 22, 14, 26)
            fill(img, 2, 17, 4, 19, (0x90, 0x28, 0x28))         # TRIP
        elif name == "ship_instrument_module":
            fill(img, 7, 17, 9, 25, ink)                        # a compass rose, north in red
            fill(img, 4, 20, 12, 22, ink)
            fill(img, 7, 17, 9, 19, (0xd0, 0x30, 0x30))
        elif name == "reactor_instrument_module":
            yellow = (0xe8, 0xc0, 0x20)
            fill(img, 4, 17, 12, 25, yellow)                    # a trefoil on yellow
            fill(img, 7, 18, 9, 20, ink)
            fill(img, 5, 22, 7, 24, ink)
            fill(img, 9, 22, 11, 24, ink)
            fill(img, 8, 21, 9, 22, ink)
        write_png(os.path.join(folder, name + ".png"), img)


def textures():
    tex = os.path.join(ASSETS, "textures", "block")
    # The painted shell, and the door face: the stripe a pixel in from the door's edge (the closed
    # model's north face maps the door, x 2..14 and y 1..15, onto the same texture pixels) and the
    # handle on the viewer's right, where the renderer hangs it.
    side = canvas(16, 16)
    grain(side, PAINT, 4, 1)
    write_png(os.path.join(tex, NAME + "_side.png"), side)

    def trimmed(seed):
        img = canvas(16, 16)
        grain(img, PAINT, 4, seed)
        fill(img, 3, 2, 13, 3, STRIPE)
        fill(img, 3, 13, 13, 14, STRIPE)
        fill(img, 3, 2, 4, 14, STRIPE)
        fill(img, 12, 2, 13, 14, STRIPE)
        return img
    front = trimmed(2)
    fill(front, 11, 7, 13, 10, HANDLE)
    write_png(os.path.join(tex, NAME + "_front.png"), front)
    write_png(os.path.join(tex, NAME + "_top.png"), trimmed(3))   # a desk's slab and a panel's plate: the trim without a handle
    # The mounting plate: orange, perforated on a four pixel grid.
    plate = canvas(16, 16)
    grain(plate, PLATE, 3, 4)
    for y in range(2, 16, 4):
        for x in range(2, 16, 4):
            fill(plate, x, y, x + 1, y + 1, shade(PLATE, 0.62))
    write_png(os.path.join(tex, "cabinet_plate.png"), plate)
    # A wiring duct's lid, slotted across its run, and a DIN rail with its slots along it. Both are
    # the same down every row: the model shows them a pixel or so tall, at whatever row that lands on.
    duct = canvas(16, 16, DUCT + (255,))
    for x in range(1, 16, 3):
        fill(duct, x, 0, x + 1, 16, shade(DUCT, 0.55))
    write_png(os.path.join(tex, "cabinet_duct.png"), duct)
    rail = canvas(16, 16, RAIL + (255,))
    for x in range(1, 16, 4):
        fill(rail, x, 0, x + 2, 16, shade(RAIL, 0.45))
        fill(rail, x + 2, 0, x + 3, 16, shade(RAIL, 1.08))
    write_png(os.path.join(tex, "cabinet_rail.png"), rail)


WALL = 0.6


def enclosure(x1, y1, z1, x2, y2, z2):
    """An open box: back plate and four walls, no front, so the rails inside show when the door is off or open."""
    return [element(x1, y1, z2 - 1, x2, y2, z2, "#side", cull_south=True),
            element(x1, y1, z1, x1 + WALL, y2, z2, "#side", cull_south=True),
            element(x2 - WALL, y1, z1, x2, y2, z2, "#side", cull_south=True),
            element(x1, y1, z1, x2, y1 + WALL, z2, "#side", cull_south=True),
            element(x1, y2 - WALL, z1, x2, y2, z2, "#side", cull_south=True)]


# Mirrors ControlsCabinetBlock: the rails' x run and the two rail heights; the renderer's modules stand on them.
RAIL_X1, RAIL_X2 = 2.5, 13.5
RAIL_YS = (9.5, 3.5)


def interior(x1, y1, x2, y2):
    """What a cabinet shows with the door open, inside the walls between x1..x2 and y1..y2: the orange
    mounting plate on the back wall, a DIN rail at each rail height, and a slotted wiring duct under
    each row of modules. The renderer draws the modules themselves, 12.4..14.6 deep, on the rails."""
    elements = [element(x1, y1, 14.8, x2, y2, 15, "#plate")]
    for rail_y in RAIL_YS:
        elements.append(element(max(x1, RAIL_X1), rail_y + 1.4, 14.6, min(x2, RAIL_X2), rail_y + 2.4, 15, "#rail"))
    for duct_y in (8.2, 1.8):
        elements.append(element(x1, duct_y, 13.2, x2, duct_y + 1.3, 14.8, "#duct"))
    return elements


def model():
    tex = {"front": "%s:block/%s_front" % (MOD, NAME), "side": "%s:block/%s_side" % (MOD, NAME),
           "plate": "%s:block/cabinet_plate" % MOD, "rail": "%s:block/cabinet_rail" % MOD, "duct": "%s:block/cabinet_duct" % MOD,
           "terminal": "%s:block/panel_terminal" % MOD, "knockout": "%s:block/knockout_one" % MOD, "jack": "%s:block/jack_pin" % MOD, "particle": "%s:block/%s_side" % (MOD, NAME)}
    # The item shows the closed cabinet; the block is the open enclosure, the renderer draws its door.
    closed = [element(*BODY, "#side", cull_south=True)]
    closed[0]["faces"]["north"]["texture"] = "#front"
    dump(os.path.join(ASSETS, "models", "block", NAME + "_closed.json"), {"parent": "block/block", "textures": tex, "elements": closed})
    elements = enclosure(*BODY) + interior(BODY[0] + WALL, BODY[1] + WALL, BODY[3] - WALL, BODY[4] - WALL)
    for u in HUB_U:
        x = 16 - u
        elements.append(element(x - 1, 15, HUB_Z1, x + 1, 16, HUB_Z2, "#knockout"))
        elements.append(element(x - 1, 0, HUB_Z1, x + 1, 1, HUB_Z2, "#knockout"))
    for y in (3, 11):
        elements.append(element(14, y, HUB_Z1, 15, y + 2, HUB_Z2, "#knockout"))
        elements.append(element(1, y, HUB_Z1, 2, y + 2, HUB_Z2, "#knockout"))
    elements.append(element(*JACK, "#jack"))
    elements.append(element(1, 7, 12.5, 2, 9, 14.5, "#jack"))   # the PLC's external port
    dump(os.path.join(ASSETS, "models", "block", NAME + ".json"), {"parent": "block/block", "textures": tex, "elements": elements})
    dump(os.path.join(ASSETS, "models", "item", NAME + ".json"), {"parent": "%s:block/%s_closed" % (MOD, NAME)})
    variants = {}
    for sections in (1, 2, 3):
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            variant = {"model": "%s:block/%s" % (MOD, NAME)}
            if y:
                variant["y"] = y
            variants["facing=%s,sections=%d" % (facing, sections)] = variant
    dump(os.path.join(ASSETS, "blockstates", NAME + ".json"), {"variants": variants})


def extension_assets():
    """The extension block: the enclosure with a door of six cells, knockouts along the bottom and sides only."""
    name = "controls_extension"
    tex = {"front": "%s:block/%s_front" % (MOD, NAME), "side": "%s:block/%s_side" % (MOD, NAME),
           "plate": "%s:block/cabinet_plate" % MOD, "rail": "%s:block/cabinet_rail" % MOD, "duct": "%s:block/cabinet_duct" % MOD,
           "terminal": "%s:block/panel_terminal" % MOD, "knockout": "%s:block/knockout_one" % MOD, "particle": "%s:block/%s_side" % (MOD, NAME)}
    # The body reaches a pixel into the head block above, closing the seam and covering the head's bottom knockouts.
    x1, y1, z1, x2, y2, z2 = BODY
    closed = [element(x1, y1, z1, x2, 17, z2, "#side", cull_south=True)]
    closed[0]["faces"]["north"]["texture"] = "#front"
    dump(os.path.join(ASSETS, "models", "block", name + "_closed.json"), {"parent": "block/block", "textures": tex, "elements": closed})
    elements = enclosure(x1, y1, z1, x2, 17, z2) + interior(x1 + WALL, y1 + WALL, x2 - WALL, 17 - WALL)
    for u in HUB_U:
        x = 16 - u
        elements.append(element(x - 1, 0, HUB_Z1, x + 1, 1, HUB_Z2, "#knockout"))
    for y in (3, 11):
        elements.append(element(14, y, HUB_Z1, 15, y + 2, HUB_Z2, "#knockout"))
        elements.append(element(1, y, HUB_Z1, 2, y + 2, HUB_Z2, "#knockout"))
    dump(os.path.join(ASSETS, "models", "block", name + ".json"), {"parent": "block/block", "textures": tex, "elements": elements})
    dump(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "%s:block/%s_closed" % (MOD, name)})
    dump(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": {
        "facing=north": {"model": "%s:block/%s" % (MOD, name)},
        "facing=east": {"model": "%s:block/%s" % (MOD, name), "y": 90},
        "facing=south": {"model": "%s:block/%s" % (MOD, name), "y": 180},
        "facing=west": {"model": "%s:block/%s" % (MOD, name), "y": 270},
    }})
    loot_table(name)
    recipe(name, ["III", "N N", "III"], {"I": {"tag": "c:plates/iron"}, "N": {"tag": "c:nuggets/iron"}}, 1, {"items": "%s:%s" % (MOD, NAME)})


def loot_other(name, item):
    """A block that drops another block's item: the extension drops its head."""
    dump(os.path.join(DATA, "loot_table", "blocks", name + ".json"), {
        "type": "minecraft:block",
        "pools": [{
            "bonus_rolls": 0.0,
            "conditions": [{"condition": "minecraft:survives_explosion"}],
            "entries": [{"type": "minecraft:item", "name": "%s:%s" % (MOD, item)}],
            "rolls": 1.0,
        }],
        "random_sequence": "%s:blocks/%s" % (MOD, name),
    })


def sections_blockstate(name, head_model, joined_model):
    """A head's blockstate: alone it ends on both sides; with sections it runs on to the viewer's right."""
    variants = {}
    for sections in (1, 2, 3):
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            variant = {"model": "%s:block/%s" % (MOD, head_model if sections == 1 else joined_model)}
            if y:
                variant["y"] = y
            variants["facing=%s,sections=%d" % (facing, sections)] = variant
    dump(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": variants})


def end_blockstate(name):
    """A sideways extension's blockstate: the section that ends the row carries the right-hand ports."""
    variants = {}
    for end in ("true", "false"):
        m = "%s:block/%s%s" % (MOD, name, "_end" if end == "true" else "")
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            variant = {"model": m}
            if y:
                variant["y"] = y
            variants["end=%s,facing=%s" % (end, facing)] = variant
    dump(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": variants})


def facing_blockstate(name):
    m = "%s:block/%s" % (MOD, name)
    dump(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": {
        "facing=north": {"model": m}, "facing=east": {"model": m, "y": 90},
        "facing=south": {"model": m, "y": 180}, "facing=west": {"model": m, "y": 270},
    }})


def desk_elements(x1, x2, left, right):
    """The control desk between two x's: a pedestal with a slab sloped 22.5 degrees on top, the renderer's
    devices on the slab. Geometry mirrors ControlDeskBlock.java: the slope starts at y 5, z 2 and runs 14 px.
    Every section has four knockouts on the back and four underneath; the head's left side has the PC jack and
    two knockouts, the row's last section's right side the PLC port and two more."""
    import math
    front_y, front_z, slope = 5.0, 2.0, 22.5
    run, rise = 14 * math.cos(math.radians(slope)), 14 * math.sin(math.radians(slope))
    elements = [element(x1, 0, front_z, x2, front_y, 16, "#side", cull_south=True)]
    steps = 8
    for i in range(steps):
        z1 = front_z + i * run / steps
        elements.append(element(x1, front_y - 0.01, z1, x2, front_y + i * rise / steps, z1 + run / steps, "#side", cull_south=True))
    elements.append(element(x1, front_y, front_z + run, x2, front_y + rise, 16, "#side", cull_south=True))
    slab = element(x1, front_y, front_z - 0.4, x2, front_y + 0.6, front_z + 14.6, "#top")
    slab["rotation"] = {"origin": [8, front_y, front_z], "axis": "x", "angle": -22.5, "rescale": False}
    elements.append(slab)
    for u in HUB_U:
        x = 16 - u
        elements.append(element(x - 1, 1.5, 15, x + 1, 3.5, 16, "#knockout"))
        elements.append(element(x - 1, 0, HUB_Z1, x + 1, 1, HUB_Z2, "#knockout"))
    if left:
        for z in (5, 12.5):
            elements.append(element(14, 1, z, 15, 3, z + 2, "#knockout"))
        elements.append(element(14, 2, 8.5, 15, 4, 10.5, "#jack"))
    if right:
        for z in (5, 12.5):
            elements.append(element(1, 1, z, 2, 3, z + 2, "#knockout"))
        elements.append(element(1, 2, 8.5, 2, 4, 10.5, "#jack"))
    return elements


def desk_assets():
    """The desk alone, the desk as the head of a row (run through to the viewer's right, -x), its extension, and the extension that ends a row."""
    tex = {"side": "%s:block/%s_side" % (MOD, NAME), "top": "%s:block/%s_top" % (MOD, NAME),
           "knockout": "%s:block/knockout_one" % MOD, "jack": "%s:block/jack_pin" % MOD, "particle": "%s:block/%s_side" % (MOD, NAME)}
    for name, x1, x2, left, right in (("control_desk", 1, 15, True, True), ("control_desk_joined", 0, 15, True, False),
                                      ("control_desk_extension", 0, 16, False, False), ("control_desk_extension_end", 0, 16, False, True)):
        dump(os.path.join(ASSETS, "models", "block", name + ".json"), {"parent": "block/block", "textures": tex, "elements": desk_elements(x1, x2, left, right)})
    dump(os.path.join(ASSETS, "models", "item", "control_desk.json"), {"parent": "%s:block/control_desk" % MOD})
    sections_blockstate("control_desk", "control_desk", "control_desk_joined")
    end_blockstate("control_desk_extension")
    loot_table("control_desk")
    loot_other("control_desk_extension", "control_desk")
    recipe("control_desk", ["PPP", "PNP", "P P"], {"P": {"tag": "c:plates/iron"}, "N": {"tag": "c:nuggets/iron"}}, 1, {"items": "%s:%s" % (MOD, NAME)})


def panel_elements(x1, x2, left, right):
    """The control panel between two x's: the cabinet's enclosure four pixels deep; the renderer draws the plate.
    Every section has the top and bottom knockouts; the head's left side the PC jack and two knockouts, the row's
    last section's right side the PLC port and two more."""
    elements = enclosure(x1, 1, 12, x2, 15, 16)
    for u in HUB_U:
        x = 16 - u
        elements.append(element(x - 1, 15, HUB_Z1, x + 1, 16, HUB_Z2, "#knockout"))
        elements.append(element(x - 1, 0, HUB_Z1, x + 1, 1, HUB_Z2, "#knockout"))
    if left:
        for y in (3, 11):
            elements.append(element(14, y, HUB_Z1, 15, y + 2, HUB_Z2, "#knockout"))
        elements.append(element(*JACK, "#jack"))
    if right:
        for y in (3, 11):
            elements.append(element(1, y, HUB_Z1, 2, y + 2, HUB_Z2, "#knockout"))
        elements.append(element(1, 7, 12.5, 2, 9, 14.5, "#jack"))
    return elements


def panel_assets():
    tex = {"front": "%s:block/%s_top" % (MOD, NAME), "side": "%s:block/%s_side" % (MOD, NAME),
           "knockout": "%s:block/knockout_one" % MOD, "jack": "%s:block/jack_pin" % MOD, "particle": "%s:block/%s_side" % (MOD, NAME)}
    closed = [element(2, 1, 12, 14, 15, 16, "#side", cull_south=True)]
    closed[0]["faces"]["north"]["texture"] = "#front"
    dump(os.path.join(ASSETS, "models", "block", "control_panel_closed.json"), {"parent": "block/block", "textures": tex, "elements": closed})
    for name, x1, x2, left, right in (("control_panel", 2, 14, True, True), ("control_panel_joined", 0, 14, True, False),
                                      ("control_panel_extension", 0, 16, False, False), ("control_panel_extension_end", 0, 16, False, True)):
        dump(os.path.join(ASSETS, "models", "block", name + ".json"), {"parent": "block/block", "textures": tex, "elements": panel_elements(x1, x2, left, right)})
    dump(os.path.join(ASSETS, "models", "item", "control_panel.json"), {"parent": "%s:block/control_panel_closed" % MOD})
    sections_blockstate("control_panel", "control_panel", "control_panel_joined")
    end_blockstate("control_panel_extension")
    loot_table("control_panel")
    loot_other("control_panel_extension", "control_panel")
    recipe("control_panel", ["NPN", "PPP"], {"P": {"tag": "c:plates/iron"}, "N": {"tag": "c:nuggets/iron"}}, 1, {"items": "%s:%s" % (MOD, NAME)})


def item_icon(name, draw):
    img = canvas(16, 16)
    draw(img)
    write_png(os.path.join(ASSETS, "textures", "item", name + ".png"), img)
    dump(os.path.join(ASSETS, "models", "item", name + ".json"),
         {"parent": "minecraft:item/generated", "textures": {"layer0": "%s:item/%s" % (MOD, name)}})


def icons():
    grey = (0xb0, 0xb4, 0xb8)
    dark = (0x30, 0x32, 0x36)
    for name, stripe in MODULES.items():
        def draw(img, stripe=stripe):
            fill(img, 4, 1, 12, 15, grey)                    # the module body
            fill(img, 4, 1, 12, 2, shade(grey, 1.15))
            fill(img, 4, 14, 12, 15, shade(grey, 0.6))
            fill(img, 5, 3, 11, 5, stripe)                   # its colour band
            for y in (7, 9, 11):                             # terminals
                fill(img, 5, y, 7, y + 1, dark)
                fill(img, 9, y, 11, y + 1, dark)
            fill(img, 2, 7, 4, 9, shade(grey, 0.5))          # the rail clip
            fill(img, 12, 7, 14, 9, shade(grey, 0.5))
        item_icon(name, draw)

    def pole(img):
        fill(img, 6, 1, 10, 15, grey)                        # a slim pole body
        fill(img, 6, 1, 10, 2, shade(grey, 1.15))
        fill(img, 6, 14, 10, 15, shade(grey, 0.6))
        fill(img, 7, 3, 9, 5, (0xE0, 0x50, 0x40))            # the contactor's red band
        fill(img, 7, 7, 9, 8, dark)                          # L terminal
        fill(img, 7, 11, 9, 12, dark)                        # T terminal
        fill(img, 4, 7, 6, 9, shade(grey, 0.5))              # the clip onto its neighbour
    item_icon("contactor_pole", pole)

    def overload(img):
        fill(img, 3, 4, 13, 14, grey)                        # a squat body
        fill(img, 3, 4, 13, 5, shade(grey, 1.15))
        fill(img, 3, 13, 13, 14, shade(grey, 0.6))
        fill(img, 4, 6, 8, 10, (0xF0, 0xF0, 0xF0))           # the amps dial
        fill(img, 6, 7, 7, 9, dark)
        fill(img, 9, 6, 12, 8, (0x30, 0x60, 0xE0))           # the blue reset button
        fill(img, 9, 10, 12, 12, (0xE0, 0x40, 0x40))         # the red trip flag
        for x in (4, 7, 10):                                 # the three poles' terminals above
            fill(img, x, 1, x + 2, 3, dark)
    item_icon("overload_relay", overload)

    def door(img):
        fill(img, 2, 1, 14, 15, PAINT)
        fill(img, 2, 1, 14, 2, shade(PAINT, 1.08))
        fill(img, 2, 14, 14, 15, shade(PAINT, 0.7))
        fill(img, 13, 1, 14, 15, shade(PAINT, 0.8))
        fill(img, 3, 2, 13, 3, STRIPE)                       # the trim stripe
        fill(img, 3, 13, 13, 14, STRIPE)
        fill(img, 3, 2, 4, 14, STRIPE)
        fill(img, 12, 2, 13, 14, STRIPE)
        fill(img, 10, 7, 12, 10, HANDLE)                     # the handle
    item_icon("controls_cabinet_door", door)

    def estop(img):
        fill(img, 2, 2, 14, 14, (0xe8, 0xd0, 0x20))
        fill(img, 4, 4, 12, 12, (0xd0, 0x20, 0x20))
        fill(img, 5, 5, 8, 7, (0xf0, 0x60, 0x60))

    def toggle(img):
        fill(img, 3, 3, 13, 13, dark)
        fill(img, 5, 4, 11, 8, (0x40, 0xd0, 0x50))
        fill(img, 5, 8, 11, 12, (0x80, 0x84, 0x88))

    def momentary(img):
        fill(img, 3, 3, 13, 13, dark)
        fill(img, 5, 5, 11, 11, (0x30, 0xc0, 0x40))
        fill(img, 6, 6, 8, 7, (0x80, 0xf0, 0x90))

    def selector(img):
        fill(img, 3, 3, 13, 13, dark)
        fill(img, 4, 4, 12, 12, (0x40, 0x44, 0x48))
        fill(img, 7, 4, 9, 12, (0xf0, 0xf0, 0xf0))

    def led(img):
        fill(img, 3, 3, 13, 13, dark)
        fill(img, 5, 5, 11, 11, (0x30, 0xe0, 0x40))
        fill(img, 6, 6, 8, 8, (0xa0, 0xff, 0xa0))

    def display(img):
        fill(img, 1, 4, 15, 12, (0x10, 0x12, 0x14))
        for x in (3, 6, 9, 12):
            fill(img, x, 6, x + 2, 10, (0x40, 0xff, 0x60))
            fill(img, x, 7, x + 1, 9, (0x10, 0x12, 0x14))

    def dial(img):
        fill(img, 3, 3, 13, 13, dark)
        fill(img, 4, 4, 12, 12, (0x40, 0x44, 0x48))
        fill(img, 7, 4, 9, 8, (0xf0, 0xf0, 0xf0))
        for x in (3, 7, 12):
            fill(img, x, 13, x + 1, 14, (0xa0, 0xa4, 0xa8))

    def arrow(img, up):
        fill(img, 3, 3, 13, 13, dark)
        fill(img, 4, 4, 12, 12, (0x30, 0x32, 0x36))
        white = (0xf0, 0xf0, 0xf0)
        fill(img, 7, 5, 9, 11, white)
        if up:
            fill(img, 5, 7, 11, 8, white)
            fill(img, 6, 6, 10, 7, white)
        else:
            fill(img, 5, 8, 11, 9, white)
            fill(img, 6, 9, 10, 10, white)

    def up(img):
        arrow(img, True)

    def down(img):
        arrow(img, False)

    def buzzer(img):
        fill(img, 2, 2, 14, 14, dark)
        fill(img, 3, 3, 13, 13, (0x40, 0x44, 0x48))
        for y in (5, 7, 9):
            fill(img, 5, y, 11, y + 1, (0xf0, 0x80, 0x30))

    def slider(img):
        fill(img, 5, 1, 11, 15, dark)
        fill(img, 7, 2, 9, 14, (0x10, 0x12, 0x14))
        fill(img, 5, 6, 11, 8, (0xd8, 0xd8, 0xd8))

    def knob(img):
        fill(img, 3, 3, 13, 13, dark)
        fill(img, 4, 4, 12, 12, (0x50, 0x54, 0x58))
        fill(img, 7, 4, 9, 8, (0xf0, 0xf0, 0xf0))

    def rotary(img):
        fill(img, 2, 2, 14, 14, dark)
        fill(img, 3, 3, 13, 13, (0x40, 0x44, 0x48))
        for x, y in ((4, 5), (7, 3), (10, 5)):
            fill(img, x, y, x + 1, y + 1, (0xa0, 0xa4, 0xa8))
        fill(img, 7, 6, 9, 12, (0xf0, 0xf0, 0xf0))

    def key(img):
        fill(img, 3, 3, 13, 13, dark)
        fill(img, 4, 4, 12, 12, (0x8a, 0x8d, 0x90))
        fill(img, 7, 5, 9, 11, (0x10, 0x12, 0x14))

    def gauge(img):
        fill(img, 1, 1, 15, 15, dark)
        fill(img, 2, 2, 14, 14, (0xf0, 0xed, 0xe4))
        fill(img, 7, 4, 9, 9, (0xd0, 0x20, 0x20))
        fill(img, 7, 7, 9, 9, (0x30, 0x32, 0x36))

    def bar_gauge(img):
        fill(img, 1, 5, 15, 11, dark)
        fill(img, 2, 6, 14, 10, (0x10, 0x12, 0x14))
        fill(img, 2, 6, 9, 10, (0x40, 0xd0, 0x50))

    def hooter(img):
        fill(img, 2, 2, 14, 14, (0x30, 0x32, 0x36))
        fill(img, 3, 3, 13, 13, dark)
        for x in (4, 7, 10):
            for y in (4, 7, 10):
                fill(img, x, y, x + 2, y + 2, (0xf0, 0xc0, 0x30))

    def clock(img):
        fill(img, 1, 1, 15, 15, (0x30, 0x32, 0x36))
        fill(img, 2, 2, 14, 14, (0xf0, 0xed, 0xe4))
        fill(img, 7, 3, 9, 8, (0x20, 0x22, 0x24))
        fill(img, 8, 7, 12, 9, (0x20, 0x22, 0x24))
        fill(img, 7, 7, 9, 9, (0xd0, 0x20, 0x20))

    def control_key(img):
        gold = (0xe0, 0xb0, 0x30)
        fill(img, 3, 2, 8, 7, gold)
        fill(img, 5, 4, 6, 5, (0x30, 0x32, 0x36))
        fill(img, 7, 4, 13, 6, gold)
        fill(img, 11, 6, 13, 8, gold)
        fill(img, 9, 6, 10, 7, gold)

    for name, draw in zip(DEVICES, (estop, toggle, momentary, selector, led, display, dial, up, down, buzzer,
                                    slider, knob, rotary, key, gauge, bar_gauge, hooter, clock)):
        item_icon(name, draw)
    item_icon("control_key", control_key)

    def mimic_marker(img):
        fill(img, 6, 1, 10, 11, (0x30, 0x32, 0x36))
        fill(img, 7, 2, 9, 10, (0xe0, 0xe4, 0xe8))
        fill(img, 6, 11, 10, 13, (0xe0, 0x30, 0x30))
        fill(img, 7, 13, 9, 15, (0xe0, 0x30, 0x30))
    item_icon("mimic_marker", mimic_marker)


def data():
    loot_table(NAME)
    plate = {"tag": "c:plates/iron"}
    nugget = {"tag": "c:nuggets/iron"}
    jack = {"item": "%s:network_jack" % MOD}
    recipe(NAME, ["III", "IJI", "III"], {"I": plate, "J": jack}, 1, {"items": "%s:network_jack" % MOD})
    coil = {"item": "powergrid:copper_coil"}
    pins = {"item": "powergrid:pins"}
    recipe("power_supply_module", ["NCN", "NRN"], {"N": nugget, "C": coil, "R": {"item": "minecraft:redstone"}}, 1, {"items": "powergrid:copper_coil"})
    recipe("digital_in_module", ["NPN", "NRN"], {"N": nugget, "P": pins, "R": {"item": "minecraft:redstone"}}, 1, {"items": "powergrid:pins"})
    recipe("digital_out_module", ["NPN", "NTN"], {"N": nugget, "P": pins, "T": {"item": "minecraft:redstone_torch"}}, 1, {"items": "powergrid:pins"})
    recipe("relay_module", ["NPN", "NLN"], {"N": nugget, "P": pins, "L": {"item": "minecraft:lever"}}, 1, {"items": "powergrid:pins"})
    recipe("vfd_control_module", ["NPN", "NCN"], {"N": nugget, "P": pins, "C": {"item": "minecraft:comparator"}}, 1, {"items": "powergrid:pins"})
    recipe("plc_module", ["PCP", "NJN"], {"N": nugget, "P": pins, "C": {"item": "minecraft:comparator"}, "J": jack}, 1, {"items": "%s:network_jack" % MOD})
    recipe("analog_in_module", ["NPN", "NDN"], {"N": nugget, "P": pins, "D": {"item": "minecraft:daylight_detector"}}, 1, {"items": "powergrid:pins"})
    recipe("analog_out_module", ["NPN", "NRN"], {"N": nugget, "P": pins, "R": {"item": "minecraft:repeater"}}, 1, {"items": "powergrid:pins"})
    recipe("controls_cabinet_door", ["II", "IN"], {"I": plate, "N": nugget}, 1, {"items": "%s:%s" % (MOD, NAME)})
    recipe("contactor", ["NCN", "ILI"], {"N": nugget, "C": coil, "I": plate, "L": {"item": "minecraft:lever"}}, 1, {"items": "powergrid:copper_coil"})
    recipe("contactor_pole", ["N", "I", "N"], {"N": nugget, "I": plate}, 2, {"items": "%s:contactor" % MOD})
    recipe("overload_relay", ["NIN", "NRN"], {"N": nugget, "I": plate, "R": {"item": "minecraft:redstone"}}, 1, {"items": "%s:contactor" % MOD})
    recipe("control_relay", ["CNC", "NLN"], {"N": nugget, "C": coil, "L": {"item": "minecraft:lever"}}, 2, {"items": "powergrid:copper_coil"})
    recipe("timer_relay", ["NCN", "NKN"], {"N": nugget, "C": coil, "K": {"item": "minecraft:clock"}}, 1, {"items": "powergrid:copper_coil"})
    recipe("drive_module", ["CNC", "III"], {"N": nugget, "C": coil, "I": plate}, 1, {"items": "powergrid:copper_coil"})
    recipe("voltage_monitor", ["NCN", "NGN"], {"N": nugget, "C": coil, "G": {"item": "powergrid:voltage_gauge"}}, 1, {"items": "powergrid:voltage_gauge"})
    recipe("protective_relay", ["NCN", "NQN", " J "], {"N": nugget, "C": coil, "Q": {"item": "minecraft:comparator"}, "J": {"item": "%s:network_jack" % MOD}}, 1, {"items": "%s:hv_switchgear" % MOD})
    recipe("ship_instrument_module", ["NCN", "NKN", " J "], {"N": nugget, "C": coil, "K": {"item": "minecraft:compass"}, "J": {"item": "%s:network_jack" % MOD}}, 1, {"items": "%s:plc_module" % MOD})
    recipe("reactor_instrument_module", ["NCN", "NGN", " J "], {"N": nugget, "C": coil, "G": {"item": "minecraft:glowstone_dust"}, "J": {"item": "%s:network_jack" % MOD}}, 1, {"items": "%s:plc_module" % MOD})
    recipe("speed_dial", [" R ", "NNN"], {"R": {"item": "minecraft:repeater"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("estop_button", [" R ", "YNY"], {"R": {"item": "minecraft:red_dye"}, "Y": {"item": "minecraft:yellow_dye"}, "N": nugget}, 1, {"items": "%s:network_jack" % MOD})
    recipe("toggle_button", [" L ", "NNN"], {"L": {"item": "minecraft:lever"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("momentary_button", [" B ", "NNN"], {"B": {"item": "minecraft:stone_button"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("up_button", [" B ", "NNN", " W "], {"B": {"item": "minecraft:stone_button"}, "N": nugget, "W": {"item": "minecraft:white_dye"}}, 2, {"items": "%s:network_jack" % MOD})
    recipe("down_button", [" W ", "NNN", " B "], {"B": {"item": "minecraft:stone_button"}, "N": nugget, "W": {"item": "minecraft:white_dye"}}, 2, {"items": "%s:network_jack" % MOD})
    recipe("buzzer", [" O ", "NNN"], {"O": {"item": "minecraft:note_block"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("selector_switch", [" C ", "NNN"], {"C": {"item": "minecraft:comparator"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("pilot_light", [" G ", "NNN"], {"G": {"item": "minecraft:glowstone_dust"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("number_display", ["GGG", "NRN"], {"G": {"tag": "c:glass_panes"}, "N": nugget, "R": {"item": "minecraft:redstone"}}, 1, {"items": "%s:network_jack" % MOD})
    recipe("slider", [" R ", " N ", "NNN"], {"R": {"item": "minecraft:repeater"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("rotary_knob", ["NRN", "NNN"], {"R": {"item": "minecraft:repeater"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("rotary_switch", ["NCN", "NLN"], {"C": {"item": "minecraft:comparator"}, "L": {"item": "minecraft:lever"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("key_switch", [" T ", "NNN"], {"T": {"item": "minecraft:tripwire_hook"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("control_key", ["G ", " N"], {"G": {"tag": "c:nuggets/gold"}, "N": nugget}, 1, {"items": "%s:key_switch" % MOD})
    recipe("mimic_marker", ["D", "N", "P"], {"D": {"tag": "c:dyes"}, "N": nugget, "P": {"item": "minecraft:paper"}}, 1, {"items": "%s:controls_cabinet_door" % MOD})
    recipe("round_gauge", [" G ", "NCN", " N "], {"G": {"tag": "c:glass_panes"}, "C": {"item": "minecraft:compass"}, "N": nugget}, 1, {"items": "%s:network_jack" % MOD})
    recipe("linear_gauge", ["GGG", "NRN"], {"G": {"tag": "c:glass_panes"}, "R": {"item": "minecraft:redstone_torch"}, "N": nugget}, 1, {"items": "%s:network_jack" % MOD})
    recipe("hooter", ["OO ", "NNN"], {"O": {"item": "minecraft:note_block"}, "N": nugget}, 2, {"items": "%s:network_jack" % MOD})
    recipe("panel_clock", [" G ", "NKN", " N "], {"G": {"tag": "c:glass_panes"}, "K": {"item": "minecraft:clock"}, "N": nugget}, 1, {"items": "%s:network_jack" % MOD})


def main():
    textures()
    module_faces()
    model()
    extension_assets()
    desk_assets()
    panel_assets()
    icons()
    data()
    print("controls cabinet assets written")


if __name__ == "__main__":
    main()
