package com.nolanbaker.pgmodernized.util;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntityEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;

/**
 * Block positions on a Sable body are the body's own ("plot") coordinates, and so are the
 * terminal positions Power Grid derives from them, the paths the block tracer finds, and the
 * click locations. A laid run that {@link BodyRide} carries with the body stands at a world
 * position, but its legs stay in the body's frame: its start is the origin the ride keeps, in
 * the body's coordinates, and its end is that origin plus its legs. Its world position plus its
 * legs is neither, once the body has turned. Placement math happens in the body's frame, with
 * what is here.
 */
public final class BodySpace {
    private BodySpace() {}

    /** The body an entity rides: the one its ride remembers, else the one Sable has it tracking. */
    @Nullable
    public static SubLevelAccess bodyOf(Entity entity) {
        if(entity instanceof BodyRider rider && rider.ride().origin() != null) {
            var body = SableCompanion.INSTANCE.getContaining(entity.level(), rider.ride().origin());
            if(body != null)
                return body;
        }
        return SableCompanion.INSTANCE.getTrackingSubLevel(entity);
    }

    /** Whether two body handles name the same body, both null included. */
    public static boolean same(@Nullable SubLevelAccess a, @Nullable SubLevelAccess b) {
        if(a == b)
            return true;
        return a != null && b != null && a.getUniqueId().equals(b.getUniqueId());
    }

    /** {@code world} in the coordinates of the body carrying {@code entity}, or unchanged when none does. */
    public static Vec3 local(Entity entity, Vec3 world) {
        var body = bodyOf(entity);
        return body == null ? world : body.logicalPose().transformPositionInverse(world);
    }

    /** A point in the frame of {@code entity}'s run back in the world: where the body holds it now, or the point itself off a body. */
    public static Vec3 world(Entity entity, Vec3 local) {
        var body = bodyOf(entity);
        return body == null ? local : body.logicalPose().transformPosition(local);
    }

    /** Where a run's legs start, in the run's own frame: the body's coordinates when it rides one, the world's otherwise. */
    public static Vec3 start(BlockWireEntity entity) {
        if(entity instanceof BodyRider rider && rider.ride().origin() != null)
            return rider.ride().origin();
        return entity.position();
    }

    /** Where a run's legs end, in the same frame as {@link #start}. */
    public static Vec3 end(BlockWireEntity entity) {
        var p = start(entity);
        for(var segment : entity.segments)
            p = p.add(segment.vector());
        return p;
    }

    /**
     * A box Power Grid keeps relative to a run, in the world: moved to the run's position off a
     * body; on one, the axis-aligned hull of it turned and carried as the body holds the run, so
     * the entity's box covers the legs where they are seen.
     */
    public static AABB worldBox(BlockWireEntity entity, AABB relative) {
        var body = entity instanceof BodyRider rider && rider.ride().origin() != null ? bodyOf(entity) : null;
        if(body == null)
            return relative.move(entity.position());
        var pose = body.logicalPose();
        var local = relative.move(((BodyRider) entity).ride().origin());
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for(int corner = 0; corner < 8; ++corner) {
            var w = pose.transformPosition(new Vec3(
                    (corner & 1) == 0 ? local.minX : local.maxX,
                    (corner & 2) == 0 ? local.minY : local.maxY,
                    (corner & 4) == 0 ? local.minZ : local.maxZ));
            minX = Math.min(minX, w.x);
            minY = Math.min(minY, w.y);
            minZ = Math.min(minZ, w.z);
            maxX = Math.max(maxX, w.x);
            maxY = Math.max(maxY, w.y);
            maxZ = Math.max(maxZ, w.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /** Where a block's centre is in the world right now: on a Sable body, where the body holds it. */
    public static Vec3 live(Level level, BlockPos pos) {
        var center = pos.getCenter();
        var body = SableCompanion.INSTANCE.getContaining(level, pos);
        return body == null ? center : body.logicalPose().transformPosition(center);
    }

    /**
     * A box for finding entities near a block. On a Sable body the block's position is a plot
     * coordinate while the entities laid on it (runs, cords, pulled wires) stand at world positions,
     * so the box goes around where the body holds the block right now, not around the plot.
     */
    public static AABB liveBox(Level level, BlockPos pos, double inflate) {
        var centre = live(level, pos);
        return new AABB(centre, centre).inflate(0.5 + inflate);
    }

    /**
     * An endpoint's exact position in the frame placement works in: a run's start or end from
     * the run's own frame, anything else as Power Grid gives it, which on a body is already the
     * body's coordinates. Power Grid's own answer for a run's end is the entity's world position
     * plus its legs, which is wrong by the body's turn.
     */
    public static Vec3 local(Level level, IWireEndpoint endpoint) {
        if(endpoint instanceof BlockWireEntityEndpoint runEnd) {
            var entity = runEnd.getEntity(level);
            if(entity != null)
                return runEnd.getEnd() ? end(entity) : start(entity);
        }
        return endpoint.getExactPosition(level);
    }
}
