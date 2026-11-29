package com.nolanbaker.pgmodernized.conduit.cord;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a cord lies between its two plugs. With a floor under both ends it drops to the floor,
 * snakes across it the way a cord does when it is thrown down, with a wander that is the same
 * every time for the same cord, and climbs to the far plug; with no floor it hangs between them.
 * The same points serve the renderer and the hit box, so the cord is where it is seen.
 */
public final class CordPath {
    /** How far below a plug a floor is looked for. */
    private static final int FLOOR_SEARCH = 4;
    /** Points per block along the floor. */
    private static final double DENSITY = 4;

    private CordPath() {}

    /** The level-space points of the cord from {@code a} to {@code b}, radius {@code r}, wandering by {@code seed}. */
    public static List<Vec3> points(BlockGetter level, Vec3 a, Vec3 b, long seed, double r) {
        double dist = a.distanceTo(b);
        var out = new ArrayList<Vec3>();
        if(dist < 1e-6) {
            out.add(a);
            out.add(b);
            return out;
        }
        Double floorA = floorBelow(level, a), floorB = floorBelow(level, b);
        if(floorA != null && floorB != null && Math.abs(floorA - floorB) < 1.01 && a.y - floorA > r && b.y - floorB > r && dist > 0.6) {
            double y = Math.max(floorA, floorB) + r;
            var pa = new Vec3(a.x, y, a.z);
            var pb = new Vec3(b.x, y, b.z);
            var flat = pb.subtract(pa);
            double run = flat.length();
            if(run > 0.3) {
                // Down from the first plug, out a little so it does not fold on itself.
                var dir = flat.scale(1 / run);
                out.add(a);
                out.add(a.add(dir.scale(Math.min(0.15, run / 4))).subtract(0, (a.y - y) * 0.5, 0));
                var start = pa.add(dir.scale(Math.min(0.25, run / 3)));
                var end = pb.subtract(dir.scale(Math.min(0.25, run / 3)));
                double across = end.distanceTo(start);
                var side = new Vec3(-dir.z, 0, dir.x);
                int n = Math.max(2, (int) Math.ceil(across * DENSITY));
                var rand = new java.util.Random(seed);
                // A lazy wander: a long wave or two across the span and a hand's width of swing at most.
                double phase = rand.nextDouble() * Math.PI * 2, waves = Math.max(0.75, across / 2.4) * (0.9 + 0.2 * rand.nextDouble());
                double amp = Math.min(0.14, 0.03 + 0.03 * across) * (0.8 + 0.4 * rand.nextDouble());
                for(int i = 0; i <= n; ++i) {
                    double t = i / (double) n;
                    double fade = Math.sin(Math.PI * t);   // straight at the ends, loose in the middle
                    double wander = Math.sin(phase + t * waves * Math.PI * 2) * amp * fade
                            + Math.sin(phase * 1.7 + t * waves * 0.37 * Math.PI * 2) * amp * 0.35 * fade;
                    out.add(start.lerp(end, t).add(side.scale(wander)));
                }
                out.add(b.subtract(dir.scale(Math.min(0.15, run / 4))).subtract(0, (b.y - y) * 0.5, 0));
                out.add(b);
                return out;
            }
        }
        // Hanging: a sag of a seventh of the span, up to a block, like a whip.
        double sag = Math.min(1, dist * 0.15);
        int n = 12;
        for(int i = 0; i <= n; ++i) {
            double t = i / (double) n;
            out.add(a.lerp(b, t).subtract(0, sag * 4 * t * (1 - t), 0));
        }
        return out;
    }

    /** The top of the first block with a collision shape under a point, within reach, or null. */
    private static Double floorBelow(BlockGetter level, Vec3 at) {
        var pos = BlockPos.containing(at);
        for(int i = 0; i <= FLOOR_SEARCH; ++i) {
            var p = pos.below(i);
            var shape = level.getBlockState(p).getCollisionShape(level, p);
            if(shape.isEmpty())
                continue;
            double top = p.getY() + shape.max(Direction.Axis.Y);
            if(top <= at.y)
                return top;
        }
        return null;
    }

    public static AABB bounds(List<Vec3> points, double r) {
        var box = new AABB(points.get(0), points.get(0));
        for(var p : points)
            box = box.minmax(new AABB(p, p));
        return box.inflate(r + 0.05);
    }
}
