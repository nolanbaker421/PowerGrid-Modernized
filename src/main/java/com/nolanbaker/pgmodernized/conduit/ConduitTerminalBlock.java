package com.nolanbaker.pgmodernized.conduit;

import com.nolanbaker.pgmodernized.client.ClientHooks;
import com.nolanbaker.pgmodernized.conduit.splice.DeviceHubs;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.nolanbaker.pgmodernized.util.Rotation4Frame;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.utility.Lang;

/**
 * Power Grid's Device Connector for the end of a conduit run: the RF connector's 6 x 6 x 3 px box
 * with one knockout on an edge and a port on its face, mounted on the device it feeds. The first
 * two wires pulled through the run land on its line and neutral by themselves, and what they carry
 * goes out the back into the block the box sits on: a Power Grid device that takes a connector (a
 * battery, heater, light, pump, winding, electromagnet, contactor) is joined to line and neutral by
 * hidden bus bars, a Forge Energy machine is fed through the connector's converter. Nothing hangs
 * on the face. Built like the conduit socket: FACING is the face it sits on, ROTATION turns it
 * about that face so the knockout can point any of four ways (wrench the face to cycle). Geometry
 * in the floor-mounted frame: body on y = 0, port on top, knockout on the north edge.
 * <p>
 * Terminals 2 and 3 are unused spares: 0.119.0 had four studs, and keeping the count leaves the
 * knockout at index 4 so runs pulled into a block from that version stay attached.
 */
public class ConduitTerminalBlock extends Rotation4ElectricBlock implements IBE<ConduitTerminalBlockEntity> {
    public static final int LINE = 0, NEUTRAL = 1, SPARES = 2;
    public static final DeviceHubs.Layout LAYOUT = new DeviceHubs.Layout(2 + SPARES, 1, new int[] {LINE, NEUTRAL});
    public static final int HUB_TERMINAL = LAYOUT.hubTerminal(0);

    private static final AABB BODY = new AABB(5, 0, 5, 11, 3, 11);
    private static final AABB HUB = new AABB(7, 0.5, 4, 9, 2.5, 5);
    private static final AABB PLATE = new AABB(6, 3, 6, 10, 3.5, 10);
    private static final AABB PORT = new AABB(7, 3.5, 7, 9, 4.5, 9);
    private static final AABB HIDDEN = new AABB(7.99, 1.49, 7.99, 8.01, 1.51, 8.01);   // a speck: a landing has no outline to show

    public ConduitTerminalBlock(Properties properties) {
        super(properties);
        var shape = Shapes.or(box(BODY), box(PLATE), box(PORT));
        setTerminalCollection(Rotation4Frame.collection(this, DeviceHubs.withHubs(terminals(), HIDDEN, HUB), DeviceHubs.withHubs(shape, HUB)));
    }

    private static TerminalBoundingBox[] terminals() {
        return new TerminalBoundingBox[] {
                hidden(ConductorColors.hotLabel("conduit_terminal.line", 0)).withColor(ConductorColors.hotRgb(0)),
                hidden(ConductorColors.neutralLabel("conduit_terminal.neutral")).withColor(ConductorColors.neutralRgb()),
                hidden(Component.empty()), hidden(Component.empty())};
    }

    private static TerminalBoundingBox hidden(Component name) {
        return new TerminalBoundingBox(name, HIDDEN.minX, HIDDEN.minY, HIDDEN.minZ, HIDDEN.maxX, HIDDEN.maxY, HIDDEN.maxZ);
    }

    private static VoxelShape box(AABB px) {
        return Block.box(px.minX, px.minY, px.minZ, px.maxX, px.maxY, px.maxZ);
    }

    /** No wire hangs on the box: everything comes through the conduit. */
    @Override
    public boolean accepts(ItemStack wireStack) {
        return false;
    }

    /** No terminal is ever reported as clickable; the knockout is checked in onWire. */
    @Override
    public int terminalIndexAt(BlockState state, Vec3 pos) {
        return -1;
    }

    @Override
    public ITerminalPlacement terminalAt(BlockState state, Vec3 pos) {
        var hub = terminal(state, HUB_TERMINAL);
        return hub != null && hub.check(pos) ? hub : null;
    }

    /** Conduit lands on the knockout and nowhere else; any other wire is turned away. */
    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        var pos = context.getClickedPos();
        boolean conduit = ConduitItem.isConduit(context.getItemInHand());
        var local = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        var hub = terminal(state, HUB_TERMINAL);
        if(hub != null && hub.check(local)) {
            if(!conduit) {
                IElectric.sendMessage(context, Lang.builder().translate("message.conduit.hub_only").style(ChatFormatting.RED).component());
                return InteractionResult.FAIL;
            }
            return ConduitPlacement.click(context, new BlockWireEndpoint(pos, HUB_TERMINAL));
        }
        if(conduit)
            return InteractionResult.PASS;
        IElectric.sendMessage(context, Lang.builder().translate("message.conduit_terminal.conduit_only").style(ChatFormatting.RED).component());
        return InteractionResult.FAIL;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    /** Empty hand opens the splice editor for the knockout. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown() || !player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        if(level.isClientSide)
            ClientHooks.openSplices(pos);
        return InteractionResult.SUCCESS;
    }

    /** The block behind changed: the box looks again at what it feeds. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if(!level.isClientSide && level.getBlockEntity(pos) instanceof ConduitTerminalBlockEntity be)
            be.refreshTarget();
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
