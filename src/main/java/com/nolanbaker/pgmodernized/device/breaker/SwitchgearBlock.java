package com.nolanbaker.pgmodernized.device.breaker;

import com.nolanbaker.pgmodernized.client.ClientHooks;
import com.nolanbaker.pgmodernized.conduit.ConduitItem;
import com.nolanbaker.pgmodernized.conduit.ConduitPlacement;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.nolanbaker.pgmodernized.util.WireAcceptance;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import com.nolanbaker.pgmodernized.util.StateTerminals;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.utility.Lang;

/**
 * One section of a switchgear lineup: a floor-standing cabinet with a 2000 A three-phase bus and
 * one 3-pole breaker space in the door. Sections placed side by side facing the same way join
 * their buses. Wiring comes in through the knockouts on top and underneath and is spliced to the
 * bus (L1, L2, L3, N) or the breaker's load side (Load L1..L3) in the editor. The feed lands on any
 * section's bus, or on a section's load side to use its breaker as the main.
 */
public class SwitchgearBlock extends HorizontalElectricBlock implements IBE<SwitchgearBlockEntity> {
    /** Another compartment of the same vertical section stands on this one / under it: the knockouts between them are gone and the bus runs through. */
    public static final BooleanProperty ABOVE = BooleanProperty.create("above");
    public static final BooleanProperty BELOW = BooleanProperty.create("below");

    public SwitchgearBlock(Properties properties) {
        this(properties, false);
    }

    protected SwitchgearBlock(Properties properties, boolean hv) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ABOVE, false).setValue(BELOW, false));
        var all = SwitchgearLayout.terminals(hv);
        var byNeighbours = new TerminalBoundingBox[4][];
        setTerminalCollection(StateTerminals.horizontalNorth(this,
                state -> SwitchgearLayout.shape(hv, state.getValue(ABOVE), state.getValue(BELOW)),
                state -> {
                    boolean above = state.getValue(ABOVE), below = state.getValue(BELOW);
                    int i = (above ? 1 : 0) + (below ? 2 : 0);
                    if(byNeighbours[i] == null)
                        byNeighbours[i] = StateTerminals.present(all, index -> SwitchgearLayout.present(index, above, below));
                    return byNeighbours[i];
                }));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ABOVE, BELOW);
    }

    /** Whether two states are compartments of one vertical section: the same class, facing the same way. */
    public static boolean stacks(BlockState a, BlockState b) {
        return a.getBlock() instanceof SwitchgearBlock blockA && b.getBlock() instanceof SwitchgearBlock blockB
                && blockA.hv() == blockB.hv() && facing(a) == facing(b);
    }

    /** A covered knockout cannot exist: a compartment above or below takes its terminals away. */
    @Override
    public ITerminalPlacement terminal(BlockState state, int index) {
        if(!SwitchgearLayout.present(index, state.getValue(ABOVE), state.getValue(BELOW)))
            return null;
        return super.terminal(state, index);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if(direction == Direction.UP)
            return state.setValue(ABOVE, stacks(state, neighborState));
        if(direction == Direction.DOWN)
            return state.setValue(BELOW, stacks(state, neighborState));
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    /** Whether this is the high-voltage section: draw-out breaker, no handle, a Cat6 jack. */
    public boolean hv() {
        return false;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        // Placed on the floor, the door faces the player; against a wall the back goes on the wall.
        var face = ctx.getClickedFace();
        var facing = face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
        if(ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown())
            facing = facing.getOpposite();
        var state = defaultBlockState().setValue(HORIZONTAL_FACING, facing);
        var level = ctx.getLevel();
        var pos = ctx.getClickedPos();
        // Compartments stack: a section on a section facing the same way shares its bus, up to MAX_STACK high.
        int height = 1;
        for(var dir : new Direction[] {Direction.UP, Direction.DOWN}) {
            var at = pos;
            while(height <= SwitchgearLayout.MAX_STACK) {
                at = at.relative(dir);
                if(!stacks(state, level.getBlockState(at)))
                    break;
                ++height;
            }
        }
        if(height > SwitchgearLayout.MAX_STACK) {
            var player = ctx.getPlayer();
            if(player != null && !level.isClientSide)
                player.displayClientMessage(Lang.builder().translate("message.switchgear.stack_limit", SwitchgearLayout.MAX_STACK).style(ChatFormatting.RED).component(), true);
            return null;
        }
        return state.setValue(ABOVE, stacks(state, level.getBlockState(pos.above()))).setValue(BELOW, stacks(state, level.getBlockState(pos.below())));
    }

    /** Direction the door faces. */
    public static Direction facing(BlockState state) {
        return state.getValue(HORIZONTAL_FACING);
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return WireAcceptance.electrical(wireStack);
    }

    /** Only conduit lands on a section, and only on a knockout; Cat6 on the HV section's jack. */
    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        if(hv())
            return com.nolanbaker.pgmodernized.network.JackTerminals.onWire(this, SwitchgearLayout.JACK, state, context, this::onConduit);
        return onConduit(state, context);
    }

    private InteractionResult onConduit(BlockState state, UseOnContext context) {
        var pos = context.getClickedPos();
        int terminal = terminalIndexAt(state, context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        boolean conduit = ConduitItem.isConduit(context.getItemInHand());
        if(SwitchgearLayout.hubAt(terminal) >= 0) {
            if(!conduit) {
                IElectric.sendMessage(context, Lang.builder().translate("message.conduit.hub_only").style(ChatFormatting.RED).component());
                return InteractionResult.FAIL;
            }
            return ConduitPlacement.click(context, new BlockWireEndpoint(pos, terminal));
        }
        if(conduit)
            return InteractionResult.PASS;
        if(WireAcceptance.electrical(context.getItemInHand())) {
            IElectric.sendMessage(context, Lang.builder().translate("message.breaker_panel.conduit_only").style(ChatFormatting.RED).component());
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    private static boolean onBreaker(BlockState state, BlockPos pos, BlockHitResult hit) {
        if(hit.getDirection() != facing(state))
            return false;
        var local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        var north = PanelLayout.toNorthFrame(local.scale(16), facing(state));
        return SwitchgearLayout.onBreaker(north);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(stack.getItem() instanceof BreakerItem breaker) {
            if(!onBreaker(state, pos, hit))
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            return onBlockEntityUseItemOn(level, pos, be -> be.install(breaker, player, stack) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.FAIL);
        }
        if(stack.getItem() instanceof BreakerLockItem) {
            if(!onBreaker(state, pos, hit))
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            return onBlockEntityUseItemOn(level, pos, be -> be.lock(player, stack) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.FAIL);
        }
        if(com.nolanbaker.pgmodernized.util.Labels.isTag(stack)) {
            if(!onBreaker(state, pos, hit))
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            return onBlockEntityUseItemOn(level, pos, be -> be.label(player, stack) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.FAIL);
        }
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    /** A wrench on the breaker face sets what its trip coil does; anywhere else it turns the section. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        var player = context.getPlayer();
        var pos = context.getClickedPos();
        if(player != null && !player.isShiftKeyDown() && context.getClickedFace() == facing(state)) {
            var local = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            if(SwitchgearLayout.onBreaker(PanelLayout.toNorthFrame(local.scale(16), facing(state)))) {
                var result = new InteractionResult[] {InteractionResult.PASS};
                withBlockEntityDo(context.getLevel(), pos, be -> {
                    if(be.cycleTrip(player))
                        result[0] = InteractionResult.sidedSuccess(context.getLevel().isClientSide);
                });
                if(result[0] != InteractionResult.PASS)
                    return result[0];
            }
        }
        return super.onWrenched(state, context);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(onBreaker(state, pos, hit)) {
            return onBlockEntityUse(level, pos, be -> {
                boolean handled = player.isShiftKeyDown() ? be.pull(player) : be.toggle(player);
                return handled ? InteractionResult.SUCCESS : InteractionResult.PASS;
            });
        }
        if(hit.getDirection() != facing(state) || player.isShiftKeyDown())
            return InteractionResult.PASS;
        if(level.isClientSide)
            ClientHooks.openSplices(pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Class<SwitchgearBlockEntity> getBlockEntityClass() {
        return SwitchgearBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SwitchgearBlockEntity> getBlockEntityType() {
        return ModBlockEntities.SWITCHGEAR.get();
    }
}
