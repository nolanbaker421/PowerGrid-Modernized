package com.nolanbaker.pgmodernized.device.controls;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the Ship Instrument Module reads off the physics body its cabinet rides: attitude,
 * heading, place and speeds, from the body's pose this tick and the tick before. Off a body the
 * console stands level and still at its own block, and says so with {@code SHIP} 0.
 */
public final class ShipInstrument {
    private ShipInstrument() {}

    /** Ticks a second: the two poses are a tick apart. */
    private static final double TPS = 20;

    /**
     * One reading. {@code what} is the tag's part after {@code SHIP.}: HDG the heading in
     * degrees, 0 north and 90 east; PITCH and ROLL in degrees, bow up and right side down
     * positive; HDGRATE (or YAWRATE), PITCHRATE and ROLLRATE in degrees a second; X, Y (or ALT)
     * and Z the console's place in the world; SPD the speed over the ground and VS the climb,
     * metres a second; the empty part 1 on a body and 0 off one. NaN for any other part.
     *
     * @param bow the way the body's bow lies when it is level and unturned: the console's back
     */
    public static double read(Level level, BlockPos pos, Direction bow, String what) {
        var body = SableCompanion.INSTANCE.getContaining(level, pos);
        if(what.isEmpty())
            return body == null ? 0 : 1;
        Pose3dc now = body == null ? null : body.logicalPose();
        Pose3dc last = body == null ? null : body.lastPose();
        var centre = Vec3.atCenterOf(pos);
        var here = place(now, centre);
        var before = place(last, centre);
        var forward = Vec3.atLowerCornerOf(bow.getNormal());
        var starboard = Vec3.atLowerCornerOf(bow.getClockWise().getNormal());
        return switch(what) {
            case "X" -> here.x;
            case "Y", "ALT" -> here.y;
            case "Z" -> here.z;
            case "SPD" -> here.subtract(before).multiply(1, 0, 1).length() * TPS;
            case "VS" -> (here.y - before.y) * TPS;
            case "HDG" -> heading(now, forward);
            case "PITCH" -> pitch(now, forward);
            case "ROLL" -> roll(now, starboard);
            case "HDGRATE", "YAWRATE" -> Mth.wrapDegrees(heading(now, forward) - heading(last, forward)) * TPS;
            case "PITCHRATE" -> Mth.wrapDegrees(pitch(now, forward) - pitch(last, forward)) * TPS;
            case "ROLLRATE" -> Mth.wrapDegrees(roll(now, starboard) - roll(last, starboard)) * TPS;
            default -> Double.NaN;
        };
    }

    private static Vec3 place(@Nullable Pose3dc pose, Vec3 local) {
        return pose == null ? local : pose.transformPosition(local);
    }

    private static Vec3 turn(@Nullable Pose3dc pose, Vec3 local) {
        return pose == null ? local : pose.transformNormal(local).normalize();
    }

    /** Compass heading of the bow, 0 north, 90 east, 180 south, 270 west. */
    private static double heading(@Nullable Pose3dc pose, Vec3 forward) {
        var f = turn(pose, forward);
        double degrees = Math.toDegrees(Math.atan2(f.x, -f.z));
        return degrees < 0 ? degrees + 360 : degrees;
    }

    private static double pitch(@Nullable Pose3dc pose, Vec3 forward) {
        var f = turn(pose, forward);
        return Math.toDegrees(Math.asin(Mth.clamp(f.y, -1, 1)));
    }

    private static double roll(@Nullable Pose3dc pose, Vec3 starboard) {
        var up = turn(pose, new Vec3(0, 1, 0));
        var right = turn(pose, starboard);
        return Math.toDegrees(Math.atan2(-right.y, up.y));
    }
}
