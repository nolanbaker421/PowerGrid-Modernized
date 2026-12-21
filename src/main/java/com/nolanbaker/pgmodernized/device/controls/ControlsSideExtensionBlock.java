package com.nolanbaker.pgmodernized.device.controls;

import com.nolanbaker.pgmodernized.conduit.splice.DeviceHubs;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * More console beside a control desk or a control panel: a desk placed to the viewer's right
 * of a desk (or of its last extension), facing the same way, becomes one of these instead and
 * adds six device cells and six hidden rail slots to the head, up to three blocks wide. The
 * head keeps every module, device, line and splice; this block forwards clicks to it. It
 * carries the kind's top and bottom knockouts, which are the head's terminals moved along the
 * row, and the section that ends the row carries the head's right-hand knockouts and PLC port.
 * It has no item: breaking it drops the head's item.
 */
public class ControlsSideExtensionBlock extends Block implements IBE<ControlsExtensionBlockEntity> {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The last section of the row: nothing of the row beyond it, so the right-hand ports are here. */
    public static final BooleanProperty END = BooleanProperty.create("end");
    private final VoxelShaper shapes, endShapes;

    /**
     * {@code hubs} is the kind's twelve knockouts in the cabinet's order and {@code plcJackBox}
     * its PLC port, both in the head's frame; a section carries the first eight, the end section
     * the last two and the port as well.
     */
    public ControlsSideExtensionBlock(Properties properties, VoxelShape northShape, AABB[] hubs, AABB plcJackBox) {
        super(properties);
        var mid = DeviceHubs.withHubs(northShape, java.util.Arrays.copyOf(hubs, 8));
        var end = DeviceHubs.withHubs(mid, hubs[10], hubs[11], plcJackBox);
        shapes = VoxelShaper.forHorizontal(mid, Direction.NORTH);
        endShapes = VoxelShaper.forHorizontal(end, Direction.NORTH);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(END, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, END);
    }

    /** The end of the row until a section is placed beyond it, and again when that one goes. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if(direction == facing(state).getCounterClockWise())
            return state.setValue(END, !(neighborState.getBlock() == this && facing(neighborState) == facing(state)));
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    public static Direction facing(BlockState state) {
        return state.getValue(FACING);
    }

    /** The head to the viewer's left of this position, through any extensions in between, or null. */
    @Nullable
    public static BlockPos headPos(BlockGetter level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if(!(state.getBlock() instanceof ControlsSideExtensionBlock self))
            return null;
        var facing = facing(state);
        var at = pos;
        for(int i = 0; i <= ControlsCabinetBlock.MAX_EXT; ++i) {
            at = at.relative(facing.getClockWise());
            var next = level.getBlockState(at);
            if(next.getBlock() instanceof ControlsCabinetBlock head)
                return head.sideExtension() == self && ControlsCabinetBlock.facing(next) == facing ? at : null;
            if(next.getBlock() != self || facing(next) != facing)
                return null;
        }
        return null;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(END) ? endShapes : shapes).get(facing(state));
    }

    /** Never placed by its own hand: the head's item turns into this beside a head. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if(level.isClientSide)
            return;
        var headPos = headPos(level, pos);
        if(headPos == null || !(level.getBlockState(headPos).getBlock() instanceof ControlsCabinetBlock head))
            return;
        var headState = level.getBlockState(headPos);
        int sections = head.sectionAt(headState, headPos, pos) + 1;
        if(sections >= 2 && sections != ControlsCabinetBlock.sectionsOf(headState) && sections <= 1 + ControlsCabinetBlock.MAX_EXT)
            level.setBlock(headPos, headState.setValue(ControlsCabinetBlock.SECTIONS, sections), Block.UPDATE_ALL);
    }

    /** Taking an extension out shortens the console to the sections before it and drops the ones beyond. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if(!state.is(newState.getBlock()) && !level.isClientSide) {
            var headPos = headPos(level, pos);
            if(headPos != null && level.getBlockState(headPos).getBlock() instanceof ControlsCabinetBlock head) {
                var headState = level.getBlockState(headPos);
                int keep = head.sectionAt(headState, headPos, pos);
                if(keep >= 1 && keep < ControlsCabinetBlock.sectionsOf(headState))
                    level.setBlock(headPos, headState.setValue(ControlsCabinetBlock.SECTIONS, keep), Block.UPDATE_ALL);
            }
            var beyond = pos.relative(facing(state).getCounterClockWise());
            var next = level.getBlockState(beyond);
            if(next.getBlock() == this && facing(next) == facing(state))
                level.destroyBlock(beyond, true);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Orphaned when the block on its head side stops being a head or an extension facing its way. */
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean moving) {
        super.neighborChanged(state, level, pos, block, fromPos, moving);
        if(level.isClientSide || !fromPos.equals(pos.relative(facing(state).getClockWise())))
            return;
        if(headPos(level, pos) == null)
            level.destroyBlock(pos, true);
    }

    // ---- everything else goes to the head ----

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        var headPos = headPos(level, pos);
        if(headPos == null || !(level.getBlockState(headPos).getBlock() instanceof ControlsCabinetBlock head))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return head.interactItem(stack, level.getBlockState(headPos), level, headPos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var headPos = headPos(level, pos);
        if(headPos == null || !(level.getBlockState(headPos).getBlock() instanceof ControlsCabinetBlock head))
            return InteractionResult.PASS;
        return head.interact(level.getBlockState(headPos), level, headPos, player, hit);
    }

    @Override
    public Class<ControlsExtensionBlockEntity> getBlockEntityClass() {
        return ControlsExtensionBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ControlsExtensionBlockEntity> getBlockEntityType() {
        return ModBlockEntities.CONTROLS_EXTENSION.get();
    }
}
