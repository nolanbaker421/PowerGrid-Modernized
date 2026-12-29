package com.nolanbaker.pgmodernized.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nolanbaker.pgmodernized.conduit.ConductorColors;
import com.nolanbaker.pgmodernized.conduit.splice.SpliceSupport;
import com.nolanbaker.pgmodernized.device.controls.CabinetLayout;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The wiring a controls cabinet shows for the splices it really has. From every spliced module
 * terminal a tail leaves its row for the nearest duct that way and dives in; from a spliced
 * knockout a tail comes into the box and into the duct it meets; and between two ends that both
 * reached a duct the wire runs on inside the ducts, along their centre lines and round their
 * junctions, through every duct on the way from the one to the other, in one of sixteen lanes
 * across and deep so a bundle reads as one. The ducts' lids hide the runs unless the viewer sees
 * through them. A hand-wired door device runs a wire across the back of its own door section to a
 * loom on the hinge, through the loom into the box and in to the duct beside the hinge, where it
 * joins the runs like any other end. Wires take the colour of the pulled conductor they splice to, or of the terminal they
 * leave. Built once per change of the splices, the fit-out or the plate and kept on the block
 * entity, in the head's north frame.
 */
public final class CabinetWiring {
    private CabinetWiring() {}

    /** One straight piece of wire, axis-aligned, between two points of the north frame, in 16ths. */
    public record Seg(double x1, double y1, double z1, double x2, double y2, double z2, int rgb) {}

    public static final class Cache {
        long key = Long.MIN_VALUE;
        final List<Seg> interior = new ArrayList<>();
        final List<Seg> door = new ArrayList<>();
        /** The sections whose door carries wires, each with a loom on its hinge. */
        final Set<Integer> looms = new HashSet<>();
    }

    private static final double THICK = 0.28;
    /** Where wires run in front of the module faces. */
    private static final double WIRE_Z = 12.2;
    private static final double TOP_WALL = 14.4, BOTTOM_WALL = 1.6;
    /** How far into a duct a tail runs before it dives. */
    private static final double DUCT_IN = 0.4;
    /** Inside a duct, the lanes a run can lie in: across its width from the centre line, and in depth within the trough. */
    private static final int LANES_ACROSS = 4, LANES_DEEP = 4;
    private static final double LANE_ACROSS_0 = -0.3, LANE_ACROSS_STEP = 0.2, LANE_Z0 = 13.55, LANE_Z_STEP = 0.3;
    /** How far a run keeps from a duct's end. */
    private static final double MARGIN = 0.3;
    /** On the door's back, how far behind the skin the wires lie, the trunk down the hinge edge where they gather, and where they turn into the loom. */
    private static final double DOOR_WIRE_Z = ControlsCabinetBlock.DOOR_Z + 0.85, TRUNK_X = 12.9, LOOM_X = 13.5;
    /** The loom's height on each section's hinge, the middle of the duct every section starts with, and where the wires run just inside the hinge wall. */
    static final double LOOM_Y = 8.875, WALL_X = 13.25;
    /** How deep in the door, from its face, the wires pass through the loom. */
    private static final double LOOM_Z = ControlsCabinetBlock.DOOR_Z + 0.3;
    private static final int DEFAULT_RGB = 0x9A9A9A;

    private static double laneAcross(int lane) {
        return LANE_ACROSS_0 + LANE_ACROSS_STEP * (lane % LANES_ACROSS);
    }

    private static double laneZ(int lane) {
        return LANE_Z0 + LANE_Z_STEP * ((lane / LANES_ACROSS) % LANES_DEEP);
    }

    /** The cabinet's wiring, rebuilt if its splices, fit-out or plate changed since last time. */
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
            cache.looms.clear();
            try {
                build(be, cache);
            } catch(RuntimeException e) {
                // A terminal the layout does not know, or a run half-loaded: show what was built and try again next change.
            }
        }
        return cache;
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

    /** Where a wire's end entered the ducts: which duct, and the point inside it where its tail dived, at its lane's depth. */
    private record Entry(int duct, double x, double y, double z) {}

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
        int doorWires = 0, wires = 0;
        var doorPins = new HashMap<Integer, Integer>();   // cell -> wires drawn from it so far
        for(var splice : splices.list()) {
            int rgb = colourOf(be, colours, splice), lane = wires++;
            var entries = new ArrayList<Entry>();
            for(int end : splice) {
                var pin = pins.get(end);
                if(pin != null) {
                    entries.add(moduleTail(be, cache, pin, rgb, lane));
                    continue;
                }
                int cell = CabinetLayout.cellOfTerminal(end);
                if(cell < 0)
                    cell = CabinetLayout.cellOfLamp(end);
                if(cell >= 0 && cell < be.cells() && be.device(cell) != null) {
                    int nth = doorPins.merge(cell, 1, Integer::sum) - 1;
                    entries.add(doorWire(be, cache, cell, nth, doorWires++, rgb, lane));
                    continue;
                }
                int hub = CabinetLayout.hubOf(end);
                if(hub < 0)
                    hub = CabinetLayout.hubAt(end);
                if(hub >= 0)
                    entries.add(hubTail(be, cache, hub, rgb, lane));
            }
            // Between ends that both reached a duct, the run through the ducts from the one to the other.
            for(int i = 0; i + 1 < entries.size(); ++i) {
                var a = entries.get(i);
                var b = entries.get(i + 1);
                if(a != null && b != null)
                    route(be, cache, a, b, lane, rgb);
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

    /** Which section a height in the north frame is on, for a cabinet whose extensions hang below: 0 for the head's 1..15. */
    private static int sectionOf(double y) {
        return (int) Math.floor((16 - y) / 16);
    }

    /**
     * From a module's terminal screw straight out of its row to the nearest duct that way, a
     * little into it, then down to its lane inside; with no duct that way, to the wall. Returns
     * where it entered the ducts, or null when it reached none.
     */
    @Nullable
    private static Entry moduleTail(ControlsCabinetBlockEntity be, Cache cache, Pin pin, int rgb, int lane) {
        var box = be.moduleBox(pin.slot);
        if(box == null)
            return null;
        double x1 = box[0], y1 = box[1], x2 = box[2], y2 = box[3];
        double dy = -16 * sectionOf((y1 + y2) / 2);
        double pitch = (x2 - x1) / pin.count;
        double cx = x2 - pitch * (pin.index + 0.5);   // the first terminal is at the viewer's left, which is +x
        double z = laneZ(lane);
        if(pin.top) {
            double from = y2 - 0.5;
            int duct = ductAbove(be, cx, y2);
            if(duct < 0) {
                cache.interior.add(new Seg(cx, from, WIRE_Z, cx, TOP_WALL + dy, WIRE_Z, rgb));
                return null;
            }
            double to = be.duct(duct)[1] + DUCT_IN;
            cache.interior.add(new Seg(cx, from, WIRE_Z, cx, to, WIRE_Z, rgb));
            cache.interior.add(new Seg(cx, to, WIRE_Z, cx, to, z, rgb));
            return new Entry(duct, cx, to, z);
        }
        double from = y1 + 0.5;
        int duct = ductBelow(be, cx, y1);
        if(duct < 0) {
            cache.interior.add(new Seg(cx, from, WIRE_Z, cx, BOTTOM_WALL + dy, WIRE_Z, rgb));
            return null;
        }
        double to = be.duct(duct)[3] - DUCT_IN;
        cache.interior.add(new Seg(cx, from, WIRE_Z, cx, to, WIRE_Z, rgb));
        cache.interior.add(new Seg(cx, to, WIRE_Z, cx, to, z, rgb));
        return new Entry(duct, cx, to, z);
    }

    /** The lowest duct whose span covers {@code x} and whose underside is at or above {@code y}, or -1. */
    private static int ductAbove(ControlsCabinetBlockEntity be, double x, double y) {
        int best = -1;
        for(int i = 0; i < be.ductCount(); ++i) {
            var d = be.duct(i);
            if(x < d[0] || x > d[2] || d[1] < y - 0.3)
                continue;
            if(best < 0 || d[1] < be.duct(best)[1])
                best = i;
        }
        return best;
    }

    /** The highest duct whose span covers {@code x} and whose top is at or below {@code y}, or -1. */
    private static int ductBelow(ControlsCabinetBlockEntity be, double x, double y) {
        int best = -1;
        for(int i = 0; i < be.ductCount(); ++i) {
            var d = be.duct(i);
            if(x < d[0] || x > d[2] || d[3] > y + 0.3)
                continue;
            if(best < 0 || d[3] > be.duct(best)[3])
                best = i;
        }
        return best;
    }

    /** The nearest duct whose height covers {@code y} lying from {@code x} toward -x ({@code towardMinus}) or +x, or -1. */
    private static int ductSideways(ControlsCabinetBlockEntity be, double y, double x, boolean towardMinus) {
        int best = -1;
        for(int i = 0; i < be.ductCount(); ++i) {
            var d = be.duct(i);
            if(y < d[1] || y > d[3])
                continue;
            if(towardMinus) {
                if(d[2] > x + 0.3)
                    continue;
                if(best < 0 || d[2] > be.duct(best)[2])
                    best = i;
            } else {
                if(d[0] < x - 0.3)
                    continue;
                if(best < 0 || d[0] < be.duct(best)[0])
                    best = i;
            }
        }
        return best;
    }

    /**
     * From a knockout's inner face into the box and into the duct it meets: down from the roof,
     * up out of the floor, in from a side; a short stub when no duct lies that way. Returns where
     * it entered the ducts, or null.
     */
    @Nullable
    private static Entry hubTail(ControlsCabinetBlockEntity be, Cache cache, int hub, int rgb, int lane) {
        int section = CabinetLayout.sectionOfHub(hub);
        AABB box;
        if(section == 0) {
            if(hub >= ControlsCabinetBlock.HUBS.length)
                return null;
            box = ControlsCabinetBlock.HUBS[hub];
        } else {
            var hubs = CabinetLayout.extHubs(-16 * section);
            int local = (hub - ControlsCabinetBlock.HUB_COUNT) % CabinetLayout.EXT_HUBS;
            if(local >= hubs.length)
                return null;
            box = hubs[local];
        }
        double dy = -16 * section;
        double cx = (box.minX + box.maxX) / 2, cy = (box.minY + box.maxY) / 2;
        double z = laneZ(lane);
        if(box.minY >= TOP_WALL + dy) {
            double from = TOP_WALL + dy;
            int duct = ductBelow(be, cx, from);
            if(duct < 0) {
                cache.interior.add(new Seg(cx, from, WIRE_Z, cx, from - 0.55, WIRE_Z, rgb));
                return null;
            }
            double to = be.duct(duct)[3] - DUCT_IN;
            cache.interior.add(new Seg(cx, from, WIRE_Z, cx, to, WIRE_Z, rgb));
            cache.interior.add(new Seg(cx, to, WIRE_Z, cx, to, z, rgb));
            return new Entry(duct, cx, to, z);
        }
        if(box.maxY <= BOTTOM_WALL + dy + 0.05) {
            // The floor knockouts sit deeper in the box than the rails, so their tails run deeper too.
            double from = BOTTOM_WALL + dy, wz = WIRE_Z + 0.7;
            int duct = ductAbove(be, cx, from);
            if(duct < 0) {
                cache.interior.add(new Seg(cx, from, wz, cx, from + 0.55, wz, rgb));
                return null;
            }
            double to = be.duct(duct)[1] + DUCT_IN;
            cache.interior.add(new Seg(cx, from, wz, cx, to, wz, rgb));
            cache.interior.add(new Seg(cx, to, wz, cx, to, z, rgb));
            return new Entry(duct, cx, to, z);
        }
        boolean left = box.minX >= 13;   // the viewer's left is +x
        double from = left ? 13.4 : 2.6;
        int duct = ductSideways(be, cy, from, left);
        if(duct < 0) {
            cache.interior.add(new Seg(from, cy, WIRE_Z, left ? from - 0.6 : from + 0.6, cy, WIRE_Z, rgb));
            return null;
        }
        var d = be.duct(duct);
        double to = left ? d[2] - DUCT_IN : d[0] + DUCT_IN;
        cache.interior.add(new Seg(from, cy, WIRE_Z, to, cy, WIRE_Z, rgb));
        cache.interior.add(new Seg(to, cy, WIRE_Z, to, cy, z, rgb));
        return new Entry(duct, to, cy, z);
    }

    // ---- the runs inside the ducts

    private static boolean across(double[] d) {
        return d[2] - d[0] >= d[3] - d[1];
    }

    /**
     * Whether two ducts join: they touch or all but touch, or one ends at the floor of a section
     * and the other starts at the roof of the one below with their spans overlapping, the wall
     * between them being where the cables pass.
     */
    private static boolean adjacent(double[] a, double[] b) {
        double tol = 0.1;
        if(a[0] <= b[2] + tol && b[0] <= a[2] + tol && a[1] <= b[3] + tol && b[1] <= a[3] + tol)
            return true;
        boolean spansOverlap = a[0] < b[2] && b[0] < a[2];
        double gap = Math.max(a[1] - b[3], b[1] - a[3]);
        return spansOverlap && gap > 3.0 && gap < 3.4 && sectionOf((a[1] + a[3]) / 2) != sectionOf((b[1] + b[3]) / 2);
    }

    /** The ducts from {@code from} to {@code to}, both ends included, by the fewest ducts; null when they do not join. */
    @Nullable
    private static List<Integer> path(ControlsCabinetBlockEntity be, int from, int to) {
        int n = be.ductCount();
        if(from < 0 || to < 0 || from >= n || to >= n)
            return null;
        var rects = new double[n][];
        for(int i = 0; i < n; ++i)
            rects[i] = be.duct(i);
        var before = new int[n];
        java.util.Arrays.fill(before, -2);
        before[from] = -1;
        var queue = new ArrayDeque<Integer>();
        queue.add(from);
        while(!queue.isEmpty() && before[to] == -2) {
            int at = queue.poll();
            for(int next = 0; next < n; ++next) {
                if(next == at || before[next] != -2 || !adjacent(rects[at], rects[next]))
                    continue;
                before[next] = at;
                queue.add(next);
            }
        }
        if(before[to] == -2)
            return null;
        var path = new ArrayList<Integer>();
        for(int at = to; at >= 0; at = before[at])
            path.add(0, at);
        return path;
    }

    /** The point on a duct's centre line, in this lane, nearest a point: the same way along, the lane's offset across. */
    private static double[] axisPoint(double[] d, double x, double y, int lane) {
        return across(d) ? new double[] {x, (d[1] + d[3]) / 2 + laneAcross(lane)} : new double[] {(d[0] + d[2]) / 2 + laneAcross(lane), y};
    }

    /** A point held within a duct, a margin from its ends. */
    private static double[] within(double[] d, double[] p) {
        return new double[] {Math.max(d[0] + MARGIN, Math.min(d[2] - MARGIN, p[0])), Math.max(d[1] + MARGIN, Math.min(d[3] - MARGIN, p[1]))};
    }

    /** The middle of where two ducts meet: of their overlap, or of the gap between them when a wall lies between. */
    private static double[] junction(double[] a, double[] b) {
        double xlo = Math.max(a[0], b[0]), xhi = Math.min(a[2], b[2]), ylo = Math.max(a[1], b[1]), yhi = Math.min(a[3], b[3]);
        return new double[] {(xlo + xhi) / 2, (ylo + yhi) / 2};
    }

    /**
     * The run from one entry to another through the ducts: into the first duct's centre line,
     * along it to where the next duct joins, across the junction onto that duct's line, and so on
     * to the last duct and out to the other entry, all in the wire's lane.
     */
    private static void route(ControlsCabinetBlockEntity be, Cache cache, Entry a, Entry b, int lane, int rgb) {
        var path = path(be, a.duct, b.duct);
        if(path == null)
            return;
        var pts = new ArrayList<double[]>();
        pts.add(new double[] {a.x, a.y});
        var first = be.duct(path.get(0));
        pts.add(axisPoint(first, a.x, a.y, lane));
        for(int i = 0; i + 1 < path.size(); ++i) {
            var here = be.duct(path.get(i));
            var next = be.duct(path.get(i + 1));
            var c = junction(here, next);
            var ch = within(here, c);
            var cn = within(next, c);
            var p = axisPoint(here, ch[0], ch[1], lane);
            var q = axisPoint(next, cn[0], cn[1], lane);
            pts.add(p);
            pts.add(across(here) ? new double[] {q[0], p[1]} : new double[] {p[0], q[1]});
            pts.add(q);
        }
        var last = be.duct(path.get(path.size() - 1));
        pts.add(axisPoint(last, b.x, b.y, lane));
        pts.add(new double[] {b.x, b.y});
        double z = a.z;
        for(int i = 0; i + 1 < pts.size(); ++i) {
            var p = pts.get(i);
            var q = pts.get(i + 1);
            if(Math.abs(p[0] - q[0]) < 1e-6 && Math.abs(p[1] - q[1]) < 1e-6)
                continue;
            cache.interior.add(new Seg(p[0], p[1], z, q[0], q[1], z, rgb));
        }
        if(Math.abs(a.z - b.z) > 1e-6)
            cache.interior.add(new Seg(b.x, b.y, a.z, b.x, b.y, b.z, rgb));
    }

    /**
     * A hand-wired door device's wire. On the back of the door, from the device out to a trunk
     * down the hinge edge, along it to the loom of the device's own section and into the loom;
     * then on the box's side of the hinge, out of the loom, just inside the hinge wall, and in to
     * the duct beside the hinge: the one at the loom's height, else the nearest duct of the
     * section that reaches the wall, by a run up or down the wall to it; a stub when there is
     * none. {@code nth} wire of this device sits a little below the one before, {@code index}
     * spreads the trunks so they do not all lie on one line. Returns where it entered the ducts,
     * or null.
     */
    @Nullable
    private static Entry doorWire(ControlsCabinetBlockEntity be, Cache cache, int cell, int nth, int index, int rgb, int lane) {
        double x = be.cellX(cell), y = be.cellY(cell) - 0.35 * nth;
        int section = sectionOf(be.cellY(cell));
        double ly = LOOM_Y - 16 * section + 0.3 * (index % 3) - 0.3;
        double trunk = TRUNK_X - 0.32 * (index % 3), z = DOOR_WIRE_Z + 0.3 * (index % 2);
        cache.looms.add(section);
        cache.door.add(new Seg(x, y, z, trunk, y, z, rgb));
        cache.door.add(new Seg(trunk, y, z, trunk, ly, z, rgb));
        cache.door.add(new Seg(trunk, ly, z, LOOM_X, ly, z, rgb));
        cache.door.add(new Seg(LOOM_X, ly, z, LOOM_X, ly, LOOM_Z, rgb));
        cache.interior.add(new Seg(WALL_X, ly, LOOM_Z, WALL_X, ly, WIRE_Z, rgb));
        int duct = ductSideways(be, ly, 13.4, true);
        if(duct < 0)
            for(int i = 0; i < be.ductCount(); ++i) {
                var d = be.duct(i);
                if(d[2] < 11.5 || sectionOf((d[1] + d[3]) / 2) != section)
                    continue;
                if(duct < 0 || Math.abs((d[1] + d[3]) / 2 - ly) < Math.abs((be.duct(duct)[1] + be.duct(duct)[3]) / 2 - ly))
                    duct = i;
            }
        if(duct < 0) {
            cache.interior.add(new Seg(WALL_X, ly, WIRE_Z, WALL_X - 0.6, ly, WIRE_Z, rgb));
            return null;
        }
        var d = be.duct(duct);
        double xin = Math.min(WALL_X, d[2] - DUCT_IN);
        double yin = ly > d[3] ? d[3] - DUCT_IN : ly < d[1] ? d[1] + DUCT_IN : ly;
        double zz = laneZ(lane);
        if(xin < WALL_X - 1e-6)
            cache.interior.add(new Seg(WALL_X, ly, WIRE_Z, xin, ly, WIRE_Z, rgb));
        if(Math.abs(yin - ly) > 1e-6)
            cache.interior.add(new Seg(xin, ly, WIRE_Z, xin, yin, WIRE_Z, rgb));
        cache.interior.add(new Seg(xin, yin, WIRE_Z, xin, yin, zz, rgb));
        return new Entry(duct, xin, yin, zz);
    }

    public static void draw(PoseStack ms, MultiBufferSource buffer, int light, List<Seg> segs) {
        double h = THICK / 2;
        for(var s : segs)
            DeviceDraw.box(ms, buffer, light,
                    Math.min(s.x1, s.x2) - h, Math.min(s.y1, s.y2) - h, Math.min(s.z1, s.z2) - h,
                    Math.max(s.x1, s.x2) + h, Math.max(s.y1, s.y2) + h, Math.max(s.z1, s.z2) + h, s.rgb);
    }
}
