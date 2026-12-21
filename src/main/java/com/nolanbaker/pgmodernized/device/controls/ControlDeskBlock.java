package com.nolanbaker.pgmodernized.device.controls;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A control desk: a controls cabinet laid on its back on the floor, its devices on a top that
 * slopes up and away from the operator. The cabinet's door frame (x 2..14, y 1..15 at depth
 * {@link #DOOR_Z}) is turned onto the slope, so every device, line and click on a door works on
 * the desk unchanged. The rail lives in the pedestal and is worked through the screen: a module
 * right-clicked onto the desk takes the first free slot, sneaking wire cutters take the last off.
 * No door to swing; it extends along the floor into a row.
 */
public class ControlDeskBlock extends ControlsCabinetBlock {
    /** The pedestal's top edge at the front, where the slope starts, and the slope's angle from level. */
    public static final double FRONT_Y = 5, FRONT_Z = 2, SLOPE_DEG = 22.5;
    /** The door frame stood up on the slope: the frame's y axis makes this angle with the world's. */
    private static final double TILT = Math.toRadians(90 - SLOPE_DEG);
    private static final double COS = Math.cos(TILT), SIN = Math.sin(TILT);
    /** The slope's run and rise over the frame's 14 px of height. */
    public static final double RUN = 14 * Math.cos(Math.toRadians(SLOPE_DEG)), RISE = 14 * Math.sin(Math.toRadians(SLOPE_DEG));
    public static final int STEPS = 8;

    /** A desk alone, the head of a row run through to its right-hand neighbour, and a section of the row. */
    public static final VoxelShape BODY_SHAPE, JOINED_SHAPE, EXTENSION_SHAPE;
    public static final AABB[] DESK_HUBS = new AABB[HUB_COUNT];
    private static final AABB JACK_BOX = new AABB(14, 2, 8.5, 15, 4, 10.5);
    public static final AABB PLC_JACK_BOX = new AABB(1, 2, 8.5, 2, 4, 10.5);

    /** The pedestal and the slope between two x's. */
    private static VoxelShape deskShape(double x1, double x2) {
        var shape = box(x1, 0, FRONT_Z, x2, FRONT_Y, 16);
        double dz = RUN / STEPS, rise = RISE / STEPS;
        for(int i = 0; i < STEPS; ++i)
            shape = Shapes.or(shape, box(x1, 0, FRONT_Z + i * dz, x2, FRONT_Y + i * rise, FRONT_Z + (i + 1) * dz));
        return Shapes.or(shape, box(x1, 0, FRONT_Z + RUN, x2, FRONT_Y + RISE, 16));
    }

    static {
        BODY_SHAPE = deskShape(1, 15);
        JOINED_SHAPE = deskShape(0, 15);
        EXTENSION_SHAPE = deskShape(0, 16);
        double[] u = {3.5, 6.5, 9.5, 12.5};
        for(int i = 0; i < 4; ++i) {
            double x = 16 - u[i];
            DESK_HUBS[i] = new AABB(x - 1, 1.5, 15, x + 1, 3.5, 16);        // the back
            DESK_HUBS[4 + i] = new AABB(x - 1, 0, 12.5, x + 1, 1, 14.5);    // underneath
        }
        DESK_HUBS[8] = new AABB(14, 1, 12.5, 15, 3, 14.5);
        DESK_HUBS[9] = new AABB(14, 1, 5, 15, 3, 7);
        DESK_HUBS[10] = new AABB(1, 1, 12.5, 2, 3, 14.5);
        DESK_HUBS[11] = new AABB(1, 1, 5, 2, 3, 7);
    }

    public ControlDeskBlock(Properties properties) {
        super(properties, BODY_SHAPE, DESK_HUBS, JACK_BOX, PLC_JACK_BOX);
    }

    @Override
    public boolean fixedPanel() {
        return true;
    }

    @Override
    public boolean extendsSideways() {
        return true;
    }

    @Override
    public net.minecraft.world.level.block.Block sideExtension() {
        return com.nolanbaker.pgmodernized.registry.ModBlocks.CONTROL_DESK_EXTENSION.get();
    }

    @Override
    public boolean drawsPlate() {
        return false;
    }

    @Override
    protected VoxelShape joinedBody() {
        return JOINED_SHAPE;
    }

    @Override
    public double jackLabelY() {
        return 5;
    }

    /** The slope is hit from above as often as from the front. */
    @Override
    public boolean frontHit(BlockState state, BlockHitResult hit) {
        return hit.getDirection() == Direction.UP || hit.getDirection() == facing(state);
    }

    /** A block-local point laid back onto the door frame: the slope's foot is the frame's bottom edge. */
    @Override
    public Vec3 doorFrame(BlockState state, Vec3 local) {
        var p = toNorthFrame(state, local);
        double qy = p.y - FRONT_Y, qz = p.z - FRONT_Z;
        double y = qy * COS + qz * SIN;
        double z = -qy * SIN + qz * COS;
        return new Vec3(p.x, y + 1, z + DOOR_Z);
    }

    /** The slab's thickness above the slope's base line, as the model builds it: the face everything sits on. */
    public static final double SLAB = 0.6;

    @Override
    public void poseToDoor(PoseStack ms) {
        ms.translate(0, FRONT_Y / 16, FRONT_Z / 16);
        ms.mulPose(Axis.XP.rotationDegrees((float) (90 - SLOPE_DEG)));
        // The door frame's outer face (z = DOOR_Z) lands on the slab's top, so lettering, lines and
        // device labels drawn a fraction in front of it show rather than sitting inside the slab.
        ms.translate(0, -1 / 16.0, -(DOOR_Z + SLAB) / 16);
    }
}
