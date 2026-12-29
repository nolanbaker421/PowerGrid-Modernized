package com.nolanbaker.pgmodernized.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nolanbaker.pgmodernized.conduit.ConductorColors;
import com.nolanbaker.pgmodernized.conduit.splice.SpliceSupport;
import com.nolanbaker.pgmodernized.device.controls.CabinetLayout;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The wiring a controls cabinet shows for the splices it really has: from every spliced module
 * terminal a tail drops into the duct under its row (or up into the top wall from the upper
 * rail), from a spliced knockout a tail comes into the box, and a hand-wired door device runs a
 * wire across the back of the door to a loom on the hinge. The runs inside the ducts are not
 * drawn; the ducts hide them. Wires take the colour of the pulled conductor they splice to, or
 * of the terminal they leave. Built once per change of the splices or the fit-out and kept on
 * the block entity, in the head's north frame.
 */
public final class CabinetWiring {
    private CabinetWiring() {}

    /** One straight piece of wire, axis-aligned, between two points of the north frame, in 16ths. */
    public record Seg(double x1, double y1, double z1, double x2, double y2, double z2, int rgb) {}

    public static final class Cache {
        long key = Long.MIN_VALUE;
        final List<Seg> interior = new ArrayList<>();
        final List<Seg> door = new ArrayList<>();
    }

    private static final double THICK = 0.28;
    /** Where wires run in front of the module faces, and where a tail dives into a duct. */
    private static final double WIRE_Z = 12.2, DUCT_Z = 13.6;
    private static final double TOP_WALL = 14.4, BOTTOM_WALL = 1.6;
    /** How far into a duct a tail runs before it dives. */
    private static final double DUCT_IN = 0.4;
    /** On the door's back, how far behind the skin the wires lie, and the trunk down the hinge edge where they gather. */
    private static final double DOOR_WIRE_Z = ControlsCabinetBlock.DOOR_Z + 0.85, TRUNK_X = 12.9, LOOM_Y = 8;
    private static final int DEFAULT_RGB = 0x9A9A9A;

    /** The cabinet's wiring, rebuilt if its splices or fit-out changed since last time. */
    public static Cache of(ControlsCabinetBlockEntity be) {
        Cache cache;
        if(be.clientWires instanceof Cache have)
            cache = have;
        else
            be.clientWires = cache = new Cache();
        long key = key(be);
        if(key != cache.key) {
            cache.key = key;
            cache.interior.clear();
            cache.door.clear();
            try {
                build(be, cache);
            } catch(RuntimeException e) {
                // A terminal the layout does not know, or a run half-loaded: show what was built and try again next change.
            }
        }
        return cache;
    }

    public static boolean hasDoorWires(ControlsCabinetBlockEntity be) {
        return !of(be).door.isEmpty();
    }

    private static long key(ControlsCabinetBlockEntity be) {
        var splices = be.splices();
        long key = be.sections();
        if(splices != null)
            for(var splice : splices.list()) {
                key = key * 1_000_003L + splice[0] * 65_537L + splice[1];
                for(int end : splice) {
                    var conductor = SpliceSupport.conductorAt(be, end);
                    if(conductor != null)
                        key = key * 31 + conductor.colorIndex() + 1;
                }
            }
        for(int slot = 0; slot < be.sections() * ControlsCabinetBlock.RAIL; ++slot) {
            var module = be.module(slot);
            key = key * 31 + (module == null ? 0 : module.ordinal() + 1 + 32 * be.poles(slot));
            if(module != null)
                key = key * 31 + Double.hashCode(be.moduleX(slot)) + 7 * Double.hashCode(be.moduleY(slot));
        }
        for(int i = 0; i < be.railCount(); ++i)
            key = key * 31 + java.util.Arrays.hashCode(be.rail(i));
        for(int i = 0; i < be.ductCount(); ++i)
            key = key * 31 + java.util.Arrays.hashCode(be.duct(i));
        for(int cell = 0; cell < be.cells(); ++cell) {
            var device = be.device(cell);
            key = key * 31 + (device == null ? 0 : device.ordinal() + 1) * 5 + (be.wireOf(cell) == ControlsCabinetBlockEntity.MANUAL ? 1 : 0) + (be.backlightOf(cell) == ControlsCabinetBlockEntity.MANUAL ? 2 : 0);
            key = key * 31 + Double.hashCode(be.cellX(cell)) + Double.hashCode(be.cellY(cell)) * 7;
        }
        return key;
    }

    /** A spliced module terminal: which slot and row it is on, and where along the row. */
    private record Pin(int slot, boolean top, int index, int count) {}

    private static void build(ControlsCabinetBlockEntity be, Cache cache) {
        var splices = be.splices();
        if(splices == null)
            return;
        var pins = new HashMap<Integer, Pin>();
        for(int slot = 0; slot < be.sections() * ControlsCabinetBlock.RAIL; ++slot) {
            if(be.module(slot) == null)
                continue;
            for(boolean top : new boolean[] {true, false}) {
                var row = SpliceScreen.railTerminals(be, slot, top);
                for(int i = 0; i < row.size(); ++i)
                    pins.put(row.get(i).terminal(), new Pin(slot, top, i, row.size()));
            }
        }
        var colours = new HashMap<Integer, Integer>();
        for(var point : be.points())
            colours.put(point.terminal(), point.rgb());
        int doorWires = 0;
        var doorPins = new HashMap<Integer, Integer>();   // cell -> wires drawn from it so far
        for(var splice : splices.list()) {
            int rgb = colourOf(be, colours, splice);
            for(int end : splice) {
                var pin = pins.get(end);
                if(pin != null) {
                    moduleTail(be, cache, pin, rgb);
                    continue;
                }
                int cell = CabinetLayout.cellOfTerminal(end);
                if(cell < 0)
                    cell = CabinetLayout.cellOfLamp(end);
                if(cell >= 0 && cell < be.cells() && be.device(cell) != null) {
                    int nth = doorPins.merge(cell, 1, Integer::sum) - 1;
                    doorWire(be, cache, cell, nth, doorWires++, rgb);
                    continue;
                }
                int hub = CabinetLayout.hubOf(end);
                if(hub < 0)
                    hub = CabinetLayout.hubAt(end);
                if(hub >= 0)
                    hubTail(be, cache, hub, rgb);
            }
        }
    }

    /** The colour of a splice's wire: the pulled conductor it lands on if either end is one, else the terminal it leaves. */
    private static int colourOf(ControlsCabinetBlockEntity be, Map<Integer, Integer> colours, int[] splice) {
        for(int end : splice) {
            var conductor = SpliceSupport.conductorAt(be, end);
            if(conductor != null)
                return ConductorColors.rgb(conductor.colorIndex());
        }
        for(int end : splice) {
            var rgb = colours.get(end);
            if(rgb != null)
                return rgb;
        }
        return DEFAULT_RGB;
    }

    /** From a module's terminal screw straight out of its row to the nearest duct that way and a little into it, then back into the duct; with no duct that way, to the wall. */
    private static void moduleTail(ControlsCabinetBlockEntity be, Cache cache, Pin pin, int rgb) {
        var box = be.moduleBox(pin.slot);
        if(box == null)
            return;
        double x1 = box[0], y1 = box[1], x2 = box[2], y2 = box[3];
        double dy = -16 * sectionOf((y1 + y2) / 2);
        double pitch = (x2 - x1) / pin.count;
        double cx = x2 - pitch * (pin.index + 0.5);   // the first terminal is at the viewer's left, which is +x
        if(pin.top) {
            double from = y2 - 0.5;
            var duct = ductAbove(be, cx, y2);
            if(duct == null) {
                cache.interior.add(new Seg(cx, from, WIRE_Z, cx, TOP_WALL + dy, WIRE_Z, rgb));
            } else {
                double to = duct[1] + DUCT_IN;
                cache.interior.add(new Seg(cx, from, WIRE_Z, cx, to, WIRE_Z, rgb));
                cache.interior.add(new Seg(cx, to, WIRE_Z, cx, to, DUCT_Z, rgb));
            }
        } else {
            double from = y1 + 0.5;
            var duct = ductBelow(be, cx, y1);
            if(duct == null) {
                cache.interior.add(new Seg(cx, from, WIRE_Z, cx, BOTTOM_WALL + dy, WIRE_Z, rgb));
            } else {
                double to = duct[3] - DUCT_IN;
                cache.interior.add(new Seg(cx, from, WIRE_Z, cx, to, WIRE_Z, rgb));
                cache.interior.add(new Seg(cx, to, WIRE_Z, cx, to, DUCT_Z, rgb));
            }
        }
    }

    /** Which section a height in the north frame is on, for a cabinet whose extensions hang below: 0 for the head's 1..15. */
    private static int sectionOf(double y) {
        return (int) Math.floor((16 - y) / 16);
    }

    /** The lowest duct whose span covers {@code x} and whose underside is at or above {@code y}, or null. */
    private static double[] ductAbove(ControlsCabinetBlockEntity be, double x, double y) {
        double[] best = null;
        for(int i = 0; i < be.ductCount(); ++i) {
            var d = be.duct(i);
            if(x < d[0] || x > d[2] || d[1] < y - 0.3)
                continue;
            if(best == null || d[1] < best[1])
                best = d;
        }
        return best;
    }

    /** The highest duct whose span covers {@code x} and whose top is at or below {@code y}, or null. */
    private static double[] ductBelow(ControlsCabinetBlockEntity be, double x, double y) {
        double[] best = null;
        for(int i = 0; i < be.ductCount(); ++i) {
            var d = be.duct(i);
            if(x < d[0] || x > d[2] || d[3] > y + 0.3)
                continue;
            if(best == null || d[3] > best[3])
                best = d;
        }
        return best;
    }

    /** From a knockout's inner face a short way into the box: down from the roof, up out of the floor into the bottom duct, in from a side. */
    private static void hubTail(ControlsCabinetBlockEntity be, Cache cache, int hub, int rgb) {
        int section = CabinetLayout.sectionOfHub(hub);
        AABB box;
        if(section == 0) {
            if(hub >= ControlsCabinetBlock.HUBS.length)
                return;
            box = ControlsCabinetBlock.HUBS[hub];
        } else {
            var hubs = CabinetLayout.extHubs(-16 * section);
            int local = (hub - ControlsCabinetBlock.HUB_COUNT) % CabinetLayout.EXT_HUBS;
            if(local >= hubs.length)
                return;
            box = hubs[local];
        }
        double dy = -16 * section;
        double cx = (box.minX + box.maxX) / 2, cy = (box.minY + box.maxY) / 2;
        if(box.minY >= TOP_WALL + dy) {
            cache.interior.add(new Seg(cx, TOP_WALL + dy, WIRE_Z, cx, TOP_WALL + dy - 0.55, WIRE_Z, rgb));
        } else if(box.maxY <= BOTTOM_WALL + dy + 0.05) {
            // Up out of the floor into the duct over it, when the layout has one there; else a stub.
            double z = WIRE_Z + 0.7;
            var duct = ductAbove(be, cx, BOTTOM_WALL + dy);
            if(duct == null) {
                cache.interior.add(new Seg(cx, BOTTOM_WALL + dy, z, cx, BOTTOM_WALL + dy + 0.55, z, rgb));
            } else {
                double to = duct[1] + DUCT_IN;
                cache.interior.add(new Seg(cx, BOTTOM_WALL + dy, z, cx, to, z, rgb));
                cache.interior.add(new Seg(cx, to, z, cx, to, DUCT_Z, rgb));
            }
        } else if(box.minX >= 13) {
            cache.interior.add(new Seg(13.4, cy, WIRE_Z, 12.8, cy, WIRE_Z, rgb));
        } else {
            cache.interior.add(new Seg(2.6, cy, WIRE_Z, 3.2, cy, WIRE_Z, rgb));
        }
    }

    /**
     * On the back of the door, from a device out to a trunk down the hinge edge and along it to
     * the loom's height: {@code nth} wire of this device sits a little below the one before,
     * {@code index} spreads the trunks so they do not all lie on one line.
     */
    private static void doorWire(ControlsCabinetBlockEntity be, Cache cache, int cell, int nth, int index, int rgb) {
        double x = be.cellX(cell), y = be.cellY(cell) - 0.35 * nth;
        double trunk = TRUNK_X - 0.32 * (index % 3), z = DOOR_WIRE_Z + 0.3 * (index % 2);
        cache.door.add(new Seg(x, y, z, trunk, y, z, rgb));
        cache.door.add(new Seg(trunk, y, z, trunk, LOOM_Y + 0.35 * (index % 3) - 0.35, z, rgb));
    }

    public static void draw(PoseStack ms, MultiBufferSource buffer, int light, List<Seg> segs) {
        double h = THICK / 2;
        for(var s : segs)
            DeviceDraw.box(ms, buffer, light,
                    Math.min(s.x1, s.x2) - h, Math.min(s.y1, s.y2) - h, Math.min(s.z1, s.z2) - h,
                    Math.max(s.x1, s.x2) + h, Math.max(s.y1, s.y2) + h, Math.max(s.z1, s.z2) + h, s.rgb);
    }
}
