package com.nolanbaker.pgmodernized.conduit.tray;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity.Point;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A path for Cat6 through joined tray blocks: the shortest chain of trays from the one it enters
 * to the one it leaves, then the cable's corners along their surfaces. On one surface the cable
 * runs from block centre to block centre; where the run turns onto another surface it follows the
 * first surface to the corner and the second from there. A lane then sets it beside the
 * centreline and up off the rungs, and the result becomes the axis-aligned legs a run is made of.
 */
public final class TrayRoute {
    private TrayRoute() {}

    /** The trays a route crosses, in order, its corners along the centreline, and the face each leg lies on (pointing out of the surface). */
    public record Route(List<BlockPos> trays, List<Vec3> corners, List<Direction> normals) {}

    /** The shortest chain of joined trays from one to another, or null when none joins them. */
    @Nullable
    public static List<BlockPos> chain(Level level, BlockPos from, BlockPos to) {
        if(from.equals(to))
            return List.of(from);
        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        cameFrom.put(from, from);
        var queue = new ArrayDeque<BlockPos>();
        queue.add(from);
        while(!queue.isEmpty()) {
            var pos = queue.poll();
            var state = level.getBlockState(pos);
            if(!(state.getBlock() instanceof CableTrayBlock))
                continue;
            for(var d : Direction.values()) {
                if(!CableTrayBlock.joined(state, d))
                    continue;
                var next = pos.relative(d);
                if(cameFrom.containsKey(next) || !(level.getBlockState(next).getBlock() instanceof CableTrayBlock))
                    continue;
                cameFrom.put(next, pos);
                if(next.equals(to)) {
                    var out = new ArrayList<BlockPos>();
                    for(var at = to; !at.equals(from); at = cameFrom.get(at))
                        out.add(0, at);
                    out.add(0, from);
                    return out;
                }
                queue.add(next);
            }
        }
        return null;
    }

    /** The route along a chain of trays: corners on each tray's surface and the face each leg lies on. */
    public static Route along(Level level, List<BlockPos> trays) {
        var corners = new ArrayList<Vec3>();
        var normals = new ArrayList<Direction>();
        Vec3 last = null;
        for(int i = 0; i < trays.size(); ++i) {
            var pos = trays.get(i);
            var facing = level.getBlockState(pos).getValue(CableTrayBlock.FACING);
            var here = surfaceCentre(pos, facing);
            if(i > 0) {
                var prevFacing = level.getBlockState(trays.get(i - 1)).getValue(CableTrayBlock.FACING);
                // Across a corner the cable keeps to the first surface as far as the second, then climbs it.
                var corner = corner(last, pos, facing);
                if(corner.distanceToSqr(last) > 1e-6 && corner.distanceToSqr(here) > 1e-6) {
                    add(corners, normals, last, corner, prevFacing.getOpposite());
                    last = corner;
                }
                add(corners, normals, last, here, (corner.distanceToSqr(last) > 1e-6 ? facing : prevFacing).getOpposite());
            } else {
                corners.add(here);
            }
            last = here;
        }
        return new Route(trays, corners, normals);
    }

    /** The centre of a tray's mount face. */
    public static Vec3 surfaceCentre(BlockPos pos, Direction facing) {
        return Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5));
    }

    /** {@code from} moved onto the plane of the next tray's mount face: where the two surfaces meet. */
    private static Vec3 corner(Vec3 from, BlockPos next, Direction nextFacing) {
        var plane = surfaceCentre(next, nextFacing);
        return switch(nextFacing.getAxis()) {
            case X -> new Vec3(plane.x, from.y, from.z);
            case Y -> new Vec3(from.x, plane.y, from.z);
            case Z -> new Vec3(from.x, from.y, plane.z);
        };
    }

    /** Appends a leg, merging it into the last when the two are collinear on the same face. */
    private static void add(List<Vec3> corners, List<Direction> normals, Vec3 from, Vec3 to, Direction normal) {
        if(to.distanceToSqr(from) < 1e-6)
            return;
        if(corners.size() >= 2 && normals.get(normals.size() - 1) == normal) {
            var a = corners.get(corners.size() - 2);
            var b = corners.get(corners.size() - 1);
            if(b.subtract(a).normalize().subtract(to.subtract(b).normalize()).lengthSqr() < 1e-6) {
                corners.set(corners.size() - 1, to);
                return;
            }
        }
        corners.add(to);
        normals.add(normal);
    }

    // ---- lanes ----

    /** The first lane free on every tray of a route, or -1 when some tray is full. */
    public static int freeLane(Level level, List<BlockPos> trays) {
        for(int lane = 0; lane < CableTrayBlock.LANES; ++lane) {
            boolean free = true;
            for(var pos : trays)
                free &= level.getBlockEntity(pos) instanceof CableTrayBlockEntity be && be.laneFree(lane);
            if(free)
                return lane;
        }
        return -1;
    }

    /**
     * The route's corners moved sideways into a lane, and up a layer for the second five. Each leg
     * shifts within its own surface; where two legs meet, the corner takes the next leg's shift
     * and whatever of the last leg's shift still lies along the next leg.
     */
    public static List<Vec3> offset(Route route, int lane) {
        var corners = route.corners();
        int n = corners.size() - 1;
        if(n < 1)
            return corners;
        double lateral = CableTrayBlock.LANE_PX[lane % CableTrayBlock.LANE_PX.length] / 16.0;
        double lift = (CableTrayBlock.BASE_LIFT_PX + (lane / CableTrayBlock.LANE_PX.length) * CableTrayBlock.LAYER_LIFT_PX) / 16.0;
        var shift = new Vec3[n];
        var side = new Vec3[n];
        var normal = new Vec3[n];
        for(int i = 0; i < n; ++i) {
            var d = corners.get(i + 1).subtract(corners.get(i));
            var dir = Direction.getNearest(d.x, d.y, d.z);
            normal[i] = Vec3.atLowerCornerOf(route.normals().get(i).getNormal());
            side[i] = Vec3.atLowerCornerOf(dir.getNormal()).cross(normal[i]);
            shift[i] = side[i].scale(lateral).add(normal[i].scale(lift));
        }
        var out = new ArrayList<Vec3>();
        out.add(corners.get(0).add(shift[0]));
        for(int k = 1; k < n; ++k) {
            var carry = shift[k - 1];
            carry = carry.subtract(side[k].scale(carry.dot(side[k]))).subtract(normal[k].scale(carry.dot(normal[k])));
            out.add(corners.get(k).add(shift[k]).add(carry));
        }
        out.add(corners.get(n).add(shift[n - 1]));
        return out;
    }

    /** A lone tray: the lane's point on it, for a cable that enters and leaves the same block. */
    public static Vec3 lanePoint(Level level, BlockPos pos, int lane) {
        var facing = level.getBlockState(pos).getValue(CableTrayBlock.FACING);
        double lift = (CableTrayBlock.BASE_LIFT_PX + (lane / CableTrayBlock.LANE_PX.length) * CableTrayBlock.LAYER_LIFT_PX) / 16.0;
        return surfaceCentre(pos, facing).add(Vec3.atLowerCornerOf(facing.getOpposite().getNormal()).scale(lift));
    }

    // ---- legs ----

    /** Axis-aligned legs from corner to corner, the longest component of each step first. */
    public static List<Point> toPoints(List<Vec3> corners) {
        var out = new ArrayList<Point>();
        for(int i = 0; i + 1 < corners.size(); ++i) {
            var d = corners.get(i + 1).subtract(corners.get(i));
            int[] px = {(int) Math.round(d.x * 16), (int) Math.round(d.y * 16), (int) Math.round(d.z * 16)};
            Direction.Axis[] axes = {Direction.Axis.X, Direction.Axis.Y, Direction.Axis.Z};
            Integer[] order = {0, 1, 2};
            java.util.Arrays.sort(order, (a, b) -> Integer.compare(Math.abs(px[b]), Math.abs(px[a])));
            for(int k : order) {
                if(px[k] == 0)
                    continue;
                var dir = Direction.fromAxisAndDirection(axes[k], px[k] > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
                out.add(new Point(dir, Math.abs(px[k])));
            }
        }
        return out;
    }

    public static float length(List<Point> points) {
        float total = 0;
        for(var p : points)
            total += p.length();
        return total;
    }

    /** Where a list of legs ends, starting from {@code start}. */
    public static Vec3 end(Vec3 start, List<Point> points) {
        var pos = start;
        for(var p : points)
            pos = pos.add(p.vector());
        return pos;
    }

    /** Legs that take one from {@code from} to {@code to}, a straight jog in each axis that differs. */
    public static List<Point> jog(Vec3 from, Vec3 to) {
        return toPoints(List.of(from, to));
    }
}
