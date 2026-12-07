package com.nolanbaker.pgmodernized.conduit;

import com.nolanbaker.pgmodernized.client.ClientHooks;
import com.nolanbaker.pgmodernized.conduit.splice.DeviceHubs;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.nolanbaker.pgmodernized.util.Rotation4Frame;
import com.nolanbaker.pgmodernized.util.WireAcceptance;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/**
 * Power Grid's Wire Connector for the end of a conduit run: the RF connector's 6 x 6 x 3 px box
 * with one knockout on an edge and four studs, L1, L2, L3 and N, standing on its face for hanging
 * wire. The first four wires pulled through the run land on the studs by themselves, so a run
 * ends here and leaves as ordinary wire with nothing to splice; an empty hand opens the editor to
 * move them. Built like the conduit socket: FACING is the face it sits on, ROTATION turns it about
 * that face so the knockout can point any of four ways (wrench the face to cycle). Geometry in the
 * floor-mounted frame: body on y = 0, studs on top, knockout on the north edge.
 */
public class ConduitTerminalBlock extends Rotation4ElectricBlock implements IBE<ConduitTerminalBlockEntity> {
    public static final int L1 = 0, L2 = 1, L3 = 2, N = 3;
    public static final DeviceHubs.Layout LAYOUT = new DeviceHubs.Layout(4, 1, new int[] {L1, L2, L3, N});

    private static final AABB BODY = new AABB(5, 0, 5, 11, 3, 11);
    private static final AABB HUB = new AABB(7, 0.5, 4, 9, 2.5, 5);
    /** A 2 x 2 grid on the face: L1 and L2 in the far row, L3 and N in the near one. */
    public static final AABB[] STUDS = {
            new AABB(6, 3, 8.5, 7.5, 4.5, 10), new AABB(8.5, 3, 8.5, 10, 4.5, 10),
            new AABB(6, 3, 6, 7.5, 4.5, 7.5), new AABB(8.5, 3, 6, 10, 4.5, 7.5)};
    private static final AABB HIDDEN = new AABB(7.99, 1.49, 7.99, 8.01, 1.51, 8.01);   // a speck: a landing has no outline to show

    public ConduitTerminalBlock(Properties properties) {
        super(properties);
        var shape = Shapes.or(box(BODY), box(STUDS[0]), box(STUDS[1]), box(STUDS[2]), box(STUDS[3]));
        setTerminalCollection(Rotation4Frame.collection(this, DeviceHubs.withHubs(terminals(), HIDDEN, HUB), DeviceHubs.withHubs(shape, HUB)));
    }

    private static TerminalBoundingBox[] terminals() {
        return new TerminalBoundingBox[] {
                stud(ConductorColors.hotLabel("conduit_terminal.l1", 0), STUDS[L1]).withColor(ConductorColors.hotRgb(0)),
                stud(ConductorColors.hotLabel("conduit_terminal.l2", 1), STUDS[L2]).withColor(ConductorColors.hotRgb(1)),
                stud(ConductorColors.hotLabel("conduit_terminal.l3", 2), STUDS[L3]).withColor(ConductorColors.hotRgb(2)),
                stud(ConductorColors.neutralLabel("conduit_terminal.n"), STUDS[N]).withColor(ConductorColors.neutralRgb())};
    }

    private static TerminalBoundingBox stud(net.minecraft.network.chat.Component name, AABB px) {
        return new TerminalBoundingBox(name, px.minX, px.minY, px.minZ, px.maxX, px.maxY, px.maxZ);
    }

    private static VoxelShape box(AABB px) {
        return Block.box(px.minX, px.minY, px.minZ, px.maxX, px.maxY, px.maxZ);
    }

    /** The studs take any real conductor, THHN included; the knockout has its own rule. */
    @Override
    public boolean accepts(ItemStack wireStack) {
        return WireAcceptance.electrical(wireStack);
    }

    /** Conduit lands on the knockout and nowhere else; everything else is Power Grid's wire on the studs. */
    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        return DeviceHubs.onWire(this, LAYOUT, state, context, super::onWire);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    /** Empty hand opens the splice editor for the knockout and the studs. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown() || !player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        if(level.isClientSide)
            ClientHooks.openSplices(pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Class<ConduitTerminalBlockEntity> getBlockEntityClass() {
        return ConduitTerminalBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ConduitTerminalBlockEntity> getBlockEntityType() {
        return ModBlockEntities.CONDUIT_TERMINAL.get();
    }
}
