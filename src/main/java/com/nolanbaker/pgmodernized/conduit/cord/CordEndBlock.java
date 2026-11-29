package com.nolanbaker.pgmodernized.conduit.cord;

import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.utility.Lang;

/**
 * The female end of an extension cord, lying on the floor: a small block a NEMA cord laid there,
 * with that cord's configuration, into which the next cord of the same configuration plugs. Its
 * three terminals are both cords' poles at once, so the two are one cord electrically. It has no
 * item: a cord clicked on the ground makes one, and breaking it gives nothing back but takes the
 * cords with it.
 */
public class CordEndBlock extends HorizontalElectricBlock implements IBE<CordEndBlockEntity>, IAcceptCord {
    public static final EnumProperty<Nema> NEMA = EnumProperty.create("nema", Nema.class);
    public static final int TERMINALS = 3;
    private static final AABB BODY = new AABB(5, 0, 4, 11, 2.5, 12);
    private static final AABB HIDDEN = new AABB(7.99, 0.99, 7.99, 8.01, 1.01, 8.01);

    public CordEndBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(NEMA, Nema.N5_20));
        setTerminalCollection(horizontalNorthTerminals(this, terminals(), Block.box(BODY.minX, BODY.minY, BODY.minZ, BODY.maxX, BODY.maxY, BODY.maxZ)));
    }

    private static TerminalBoundingBox[] terminals() {
        var terminals = new TerminalBoundingBox[TERMINALS];
        for(int k = 0; k < TERMINALS; ++k)
            terminals[k] = new TerminalBoundingBox(poleName(k), HIDDEN.minX, HIDDEN.minY, HIDDEN.minZ, HIDDEN.maxX, HIDDEN.maxY, HIDDEN.maxZ);
        return terminals;
    }

    public static Component poleName(int k) {
        return Lang.builder().translate("nema.pole", k + 1).component();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(NEMA);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(BODY.minX, BODY.minY, BODY.minZ, BODY.maxX, BODY.maxY, BODY.maxZ);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected void neighborChanged(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, Block block, BlockPos fromPos, boolean moving) {
        super.neighborChanged(state, level, pos, block, fromPos, moving);
        if(!level.isClientSide && !state.canSurvive(level, pos))
            level.removeBlock(pos, false);
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return false;
    }

    @Override
    public boolean renderPlug() {
        return true;
    }

    /** A cord of the end's own configuration plugs in on top; the third pole only for a three-pole end. */
    @Override
    public @Nullable AutoCordEndpoint getEndpoint(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        var nema = state.getValue(NEMA);
        var plug = NemaCordItem.plugOf(context.getItemInHand());
        if(!nema.accepts(plug)) {
            IElectric.sendMessage(context, Lang.builder().translate("message.nema.wrong_plug", nema.label).style(ChatFormatting.RED).component());
            return null;
        }
        return endpointAt(pos, state);
    }

    /** The end's cord endpoint: its three poles (or two), the plug standing up out of its face. */
    public static NemaCordEndpoint endpointAt(BlockPos pos, BlockState state) {
        var nema = state.getValue(NEMA);
        var placement = Vec3.atLowerCornerOf(pos).add(0.5, BODY.maxY / 16 + 2 / 16.0, 0.5);
        return new NemaCordEndpoint(pos, 0, 1, nema.poles == 3 ? 2 : -1, placement, Direction.UP);
    }

    @Override
    public Class<CordEndBlockEntity> getBlockEntityClass() {
        return CordEndBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CordEndBlockEntity> getBlockEntityType() {
        return ModBlockEntities.CORD_END.get();
    }
}
