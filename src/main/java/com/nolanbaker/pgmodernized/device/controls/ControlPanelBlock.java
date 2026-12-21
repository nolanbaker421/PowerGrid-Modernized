package com.nolanbaker.pgmodernized.device.controls;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A control panel: a shallow plate on the wall carrying door devices, four pixels deep where the
 * cabinet is six. The plate is fixed: no door to hang or swing; it extends along the wall. Its rail sits
 * behind the plate and is worked through the screen, as on a {@link ControlDeskBlock}.
 */
public class ControlPanelBlock extends ControlsCabinetBlock {
    /** The plate's face in the north frame; the door frame sits two pixels further forward. */
    public static final double PLATE_Z = 12;
    public static final net.minecraft.world.phys.shapes.VoxelShape BODY_SHAPE = box(2, 1, PLATE_Z, 14, 15, 16);
    /** The head of a row, run through to its right-hand neighbour; a section of the row, the full block wide. */
    public static final net.minecraft.world.phys.shapes.VoxelShape JOINED_SHAPE = box(0, 1, PLATE_Z, 14, 15, 16);
    public static final net.minecraft.world.phys.shapes.VoxelShape EXTENSION_SHAPE = box(0, 1, PLATE_Z, 16, 15, 16);

    public ControlPanelBlock(Properties properties) {
        super(properties, BODY_SHAPE, HUBS, CABINET_JACK_BOX, CABINET_PLC_JACK_BOX);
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
        return com.nolanbaker.pgmodernized.registry.ModBlocks.CONTROL_PANEL_EXTENSION.get();
    }

    @Override
    protected VoxelShape joinedBody() {
        return JOINED_SHAPE;
    }

    @Override
    public Vec3 doorFrame(BlockState state, Vec3 local) {
        var p = toNorthFrame(state, local);
        return new Vec3(p.x, p.y, p.z - (PLATE_Z - DOOR_Z));
    }

    @Override
    public void poseToDoor(PoseStack ms) {
        ms.translate(0, 0, (PLATE_Z - DOOR_Z) / 16);
    }
}
