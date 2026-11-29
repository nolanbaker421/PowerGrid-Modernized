package com.nolanbaker.pgmodernized.conduit;

import com.nolanbaker.pgmodernized.client.ClientHooks;
import com.nolanbaker.pgmodernized.device.breaker.BreakerLockItem;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.nolanbaker.pgmodernized.util.WireAcceptance;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.utility.Lang;

/**
 * Rotary isolation switches: the grey enclosure with the red knob on a yellow plate. Four poles,
 * L1, L2, L3 and N, thrown together by the knob. The <b>isolator</b> has two positions, OFF and
 * ON, a Line lug and a Load lug per pole, on the top and bottom edges. The <b>changeover</b> has
 * three, 1 - OFF - 2: a load on the bottom edge fed from source 1 on the top edge or source 2 on
 * the side, never both, the way a generator is brought in. Conduit lands on the knockouts (two
 * top, two bottom, and two on the changeover's side) and is spliced to the lugs in the editor;
 * hanging wire lands on the lugs. A breaker lockout freezes the knob at OFF.
 * <p>
 * North frame, pixels, the back on the wall at z = 16, the knob out of the front at z = 11; a
 * viewer at the front has +x on their left, so the changeover's side lugs at x = 15 are on their
 * left. Mirrored by {@code tools/gen_rotary_assets.py}; change both.
 */
public class RotaryIsolatorBlock extends HorizontalElectricBlock implements IBE<RotaryIsolatorBlockEntity> {
    public enum Kind {
        /** OFF and ON. Positions: 0 OFF, 1 ON. */
        ISOLATOR("rotary_isolator", 2, 2, 4, new double[] {4.5, 6.5, 9.5, 11.5}, new AABB(3, 1, 11, 13, 15, 16)),
        /** 1 - OFF - 2. Positions: 0 source 1, 1 OFF, 2 source 2. */
        CHANGEOVER("rotary_changeover", 3, 3, 6, new double[] {3, 6, 10, 13}, new AABB(1, 1, 11, 15, 15, 16));

        public final String id;
        public final int positions, lugGroups, hubs;
        public final double[] lugX;
        public final AABB body;

        Kind(String id, int positions, int lugGroups, int hubs, double[] lugX, AABB body) {
            this.id = id;
            this.positions = positions;
            this.lugGroups = lugGroups;
            this.hubs = hubs;
            this.lugX = lugX;
            this.body = body;
        }

        public int off() {
            return this == ISOLATOR ? 0 : 1;
        }

        public int hubBase() {
            return lugGroups * POLES;
        }

        public int conductorBase() {
            return hubBase() + hubs;
        }

        public int terminalCount() {
            return conductorBase() + hubs * ConductorColors.COUNT;
        }

        /** The load lugs' group: the last one. */
        public int loadBase() {
            return (lugGroups - 1) * POLES;
        }
    }

    public static final IntegerProperty POSITION = IntegerProperty.create("position", 0, 2);
    public static final BooleanProperty LOCKED = BooleanProperty.create("locked");
    public static final int POLES = 4;
    private static final AABB HIDDEN = new AABB(7.99, 7.99, 13.49, 8.01, 8.01, 13.51);
    /** The knob and its plate, out of the front. */
    private static final AABB KNOB = new AABB(5, 5, 9.4, 11, 11, 11);

    private final Kind kind;

    public RotaryIsolatorBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(POSITION, kind.off()).setValue(LOCKED, false));
        var shape = Shapes.or(box(kind.body), box(KNOB));
        for(int h = 0; h < kind.hubs; ++h)
            shape = Shapes.or(shape, box(com.nolanbaker.pgmodernized.conduit.splice.DeviceHubs.flat(hub(kind, h))));
        for(int g = 0; g < kind.lugGroups; ++g)
            for(int k = 0; k < POLES; ++k)
                shape = Shapes.or(shape, box(lug(kind, g, k)));
        setTerminalCollection(horizontalNorthTerminals(this, terminals(kind), shape));
    }

    public Kind kind() {
        return kind;
    }

    /** Lug group g, pole k: group 0 on the top edge, the last group on the bottom, a middle group (the changeover's source 2) up the side. */
    public static AABB lug(Kind kind, int g, int k) {
        double x = kind.lugX[k];
        if(g == 0)
            return new AABB(x - 0.5, 15, 11.5, x + 0.5, 15.8, 12.5);
        if(g == kind.lugGroups - 1)
            return new AABB(x - 0.5, 0.2, 11.5, x + 0.5, 1, 12.5);
        double y = 4 + k * 2.5;
        return new AABB(kind.body.maxX, y - 0.5, 11.5, kind.body.maxX + 0.8, y + 0.5, 12.5);
    }

    /** Knockouts: two on the top edge, two on the bottom, and on the changeover two on the side, all near the wall. */
    public static AABB hub(Kind kind, int h) {
        double l = kind.body.minX + 1, r = kind.body.maxX - 3;
        return switch(h) {
            case 0 -> new AABB(l, 15, 13.5, l + 2, 16, 15.5);
            case 1 -> new AABB(r, 15, 13.5, r + 2, 16, 15.5);
            case 2 -> new AABB(l, 0, 13.5, l + 2, 1, 15.5);
            case 3 -> new AABB(r, 0, 13.5, r + 2, 1, 15.5);
            case 4 -> new AABB(15, 3.5, 13.5, 16, 5.5, 15.5);
            default -> new AABB(15, 10.5, 13.5, 16, 12.5, 15.5);
        };
    }

    /** Pole k's name, L1 to L3 and N, in the pole's colour, under the group's heading. */
    public static Component lugName(Kind kind, int g, int k) {
        String key = kind == Kind.ISOLATOR ? (g == 0 ? "rotary.line" : "rotary.load")
                : g == 0 ? "rotary.source1" : g == 1 ? "rotary.source2" : "rotary.load";
        return k < 3 ? ConductorColors.hotLabel(key, k, "L" + (k + 1)) : ConductorColors.neutralLabel(key, "N");
    }

    public static int lugColor(int k) {
        return k < 3 ? ConductorColors.hotRgb(k) : ConductorColors.neutralRgb();
    }

    public static Component hubName(int hub) {
        var key = hub < 2 ? "rotary.hub.top" : hub < 4 ? "rotary.hub.bottom" : "rotary.hub.side";
        return Lang.builder().translate(key, hub % 2 + 1).style(ChatFormatting.AQUA).component();
    }

    private static TerminalBoundingBox[] terminals(Kind kind) {
        var terminals = new TerminalBoundingBox[kind.terminalCount()];
        for(int g = 0; g < kind.lugGroups; ++g)
            for(int k = 0; k < POLES; ++k)
                terminals[g * POLES + k] = terminal(lugName(kind, g, k), lug(kind, g, k)).withColor(lugColor(k));
        for(int h = 0; h < kind.hubs; ++h) {
            terminals[kind.hubBase() + h] = terminal(hubName(h), hub(kind, h)).withColor(ConduitSize.TWO.bandColor());
            for(int k = 0; k < ConductorColors.COUNT; ++k) {
                var name = Lang.builder().add(hubName(h)).text(" ").add(ConductorColors.name(k)).component();
                terminals[kind.conductorBase() + h * ConductorColors.COUNT + k] = terminal(name, HIDDEN).withColor(ConductorColors.rgb(k));
            }
        }
        return terminals;
    }

    private static TerminalBoundingBox terminal(Component name, AABB px) {
        return new TerminalBoundingBox(name, px.minX, px.minY, px.minZ, px.maxX, px.maxY, px.maxZ);
    }

    private static VoxelShape box(AABB px) {
        return Block.box(px.minX, px.minY, px.minZ, px.maxX, px.maxY, px.maxZ);
    }

    public boolean isHub(int terminal) {
        return terminal >= kind.hubBase() && terminal < kind.conductorBase();
    }

    public boolean isLug(int terminal) {
        return terminal >= 0 && terminal < kind.hubBase();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POSITION, LOCKED);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var face = ctx.getClickedFace();
        var facing = face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
        if(ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown())
            facing = facing.getOpposite();
        return defaultBlockState().setValue(HORIZONTAL_FACING, facing);
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return WireAcceptance.electrical(wireStack);
    }

    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        var pos = context.getClickedPos();
        int terminal = terminalIndexAt(state, context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        boolean conduit = ConduitItem.isConduit(context.getItemInHand());
        if(isHub(terminal)) {
            if(!conduit) {
                IElectric.sendMessage(context, Lang.builder().translate("message.conduit.hub_only").style(ChatFormatting.RED).component());
                return InteractionResult.FAIL;
            }
            return ConduitPlacement.click(context, new BlockWireEndpoint(pos, terminal));
        }
        if(conduit) {
            if(terminal >= 0) {
                IElectric.sendMessage(context, Lang.builder().translate("message.conduit.needs_hub").style(ChatFormatting.RED).component());
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        }
        if(terminal >= 0 && !isLug(terminal))
            return InteractionResult.FAIL;
        return super.onWire(state, context);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(stack.getItem() instanceof BreakerLockItem)
            return onBlockEntityUseItemOn(level, pos, be -> be.lock(player, stack) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.FAIL);
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    /** Empty hand turns the knob; sneaking takes a lock off, or opens the splice editor when there is none. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        if(player.isShiftKeyDown()) {
            if(state.getValue(LOCKED)) {
                if(!level.isClientSide)
                    withBlockEntityDo(level, pos, be -> be.unlock(player));
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if(level.isClientSide)
                ClientHooks.openSplices(pos);
            return InteractionResult.SUCCESS;
        }
        if(!level.isClientSide)
            withBlockEntityDo(level, pos, be -> be.turn(player));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Class<RotaryIsolatorBlockEntity> getBlockEntityClass() {
        return RotaryIsolatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RotaryIsolatorBlockEntity> getBlockEntityType() {
        return ModBlockEntities.ROTARY_ISOLATOR.get();
    }
}
