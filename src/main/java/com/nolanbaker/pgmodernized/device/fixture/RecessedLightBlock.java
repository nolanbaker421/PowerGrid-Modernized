package com.nolanbaker.pgmodernized.device.fixture;

import com.nolanbaker.pgmodernized.client.ClientHooks;
import com.nolanbaker.pgmodernized.conduit.ConduitItem;
import com.nolanbaker.pgmodernized.conduit.ConduitPlacement;
import com.nolanbaker.pgmodernized.conduit.InsetBlock;
import com.nolanbaker.pgmodernized.conduit.gang.GangFrame;
import com.nolanbaker.pgmodernized.conduit.splice.DeviceHubs;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.nolanbaker.pgmodernized.util.Rotation4Frame;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.light.bulb.ILightBulb;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.utility.Lang;

import java.util.function.IntPredicate;

/**
 * A recessed light: a can or a puck set into a ceiling, soffit or wall block, which becomes the
 * light and goes on looking like the block it was, with the trim and lens flush in the face. The
 * lamp and its three knockouts are inside the block, so conduit reaches it concealed through the
 * ceiling and a click on the trim stands for the knockout nearest it, as on a gang box in a wall.
 * Floor frame: the face is +y, the trim half a pixel proud of it, the knockouts four pixels in.
 */
public class RecessedLightBlock extends Rotation4ElectricBlock implements IBE<RecessedLightBlockEntity>, IAcceptCord, InsetBlock {
    public enum Kind {
        /** A slim downlight: a wide white trim ring round a glowing lens. */
        CAN("can", 28, 24),
        /** A small disc light: a narrow white ring round a small lens. */
        PUCK("puck", 20, 14);

        public final String id;
        /** Trim and lens widths in the design's half-pixel units, so a can is 14 pixels across and its lens 12. */
        public final int trim, lens;

        Kind(String id, int trim, int lens) {
            this.id = id;
            this.trim = trim;
            this.lens = lens;
        }

        /**
         * The light as a fixture design drawn at half scale with the design's mounting plane on the
         * block's face: the trim ring half a pixel proud, the lens half a pixel more, and the lamp
         * socket up inside the block behind them, pointing in, where it is never seen.
         */
        public FixtureDesign design() {
            var d = new FixtureDesign();
            d.name = this == CAN ? "Can Light" : "Puck Light";
            int t = 24 - trim / 2, l = 24 - lens / 2;
            d.parts.add(new FixturePart(FixturePart.Kind.CYLINDER, t, 32, t, trim, 1, trim, Direction.UP, 0xF2F2EE, FixturePart.Material.METAL));
            d.parts.add(new FixturePart(FixturePart.Kind.CYLINDER, l, 33, l, lens, 1, lens, Direction.UP, 0xFFF4D8, FixturePart.Material.GLOW));
            d.parts.add(new FixturePart(FixturePart.Kind.SOCKET, 22, 27, 22, 4, 4, 4, Direction.DOWN, 0x3A3C40, FixturePart.Material.MATTE));
            return d;
        }
    }

    public static final IntegerProperty LIGHT = CustomFixtureBlock.LIGHT;
    private static final AABB HIDDEN = new AABB(7.99, 7.99, 7.99, 8.01, 8.01, 8.01);
    /** The three knockouts inside the block, floor frame, pixels: one under the lamp and one to either side. */
    public static final AABB[] HUBS = {new AABB(7, 10, 7, 9, 12, 9), new AABB(2, 10, 7, 4, 12, 9), new AABB(12, 10, 7, 14, 12, 9)};

    private final Kind kind;

    public RecessedLightBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(LIGHT, 0));
        setTerminalCollection(Rotation4Frame.collection(this, DeviceHubs.withHubs(terminals(), HIDDEN, HUBS), Shapes.block()));
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIGHT);
    }

    private static TerminalBoundingBox[] terminals() {
        return new TerminalBoundingBox[] {
                terminal("strip_light.l", HIDDEN).withColor(0x202020),
                terminal("strip_light.n", HIDDEN).withColor(0xE8E8E8)};
    }

    private static TerminalBoundingBox terminal(String key, AABB px) {
        Component name = Lang.builder().translate(key).component();
        return new TerminalBoundingBox(name, px.minX, px.minY, px.minZ, px.maxX, px.maxY, px.maxZ);
    }

    /** The world direction the trim faces: the floor frame's +y for this state. */
    public static Direction face(BlockState state) {
        var o = GangFrame.toWorld(state, Vec3.ZERO);
        var up = GangFrame.toWorld(state, new Vec3(0, 1, 0)).subtract(o);
        return Direction.getNearest(up.x, up.y, up.z);
    }

    // ---- set into the block ----

    @Override
    public boolean isInset(BlockState state) {
        return true;
    }

    /** The block the light replaced, or null. */
    @Nullable
    public static BlockState material(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof RecessedLightBlockEntity be ? be.material() : null;
    }

    @Override
    public BlockState getAppearance(BlockState state, BlockAndTintGetter level, BlockPos pos, Direction side, @Nullable BlockState queryState, @Nullable BlockPos queryPos) {
        var material = material(level, pos);
        return material != null ? material : state;
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        var material = material(level, pos);
        return material != null ? material.getSoundType(level, pos, entity) : super.getSoundType(state, level, pos, entity);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getMaxLightLevel();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    /** Broken, the light gives the block it was set into back as well as itself. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if(!level.isClientSide && !player.isCreative() && level.getBlockEntity(pos) instanceof RecessedLightBlockEntity be && be.material() != null)
            popResource(level, pos, new ItemStack(be.material().getBlock()));
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if(!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof RecessedLightBlockEntity be) {
            be.dropBulbs();
            be.removeGlow();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    // ---- the knockouts, from the face ----

    @Override
    public int conduitTerminalAt(BlockState state, Level level, BlockPos pos, Vec3 local) {
        if(!(level.getBlockEntity(pos) instanceof RecessedLightBlockEntity be))
            return -1;
        int best = hubNearest(state, local, h -> be.hubRun(h) == null);
        return best < 0 ? -1 : CustomFixtureBlock.LAYOUT.hubTerminal(best);
    }

    @Override
    public int hubNearest(BlockState state, Vec3 local, IntPredicate accept) {
        var frame = GangFrame.toFrame(state, local).scale(16);
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for(int h = 0; h < HUBS.length; ++h) {
            if(!accept.test(h))
                continue;
            var centre = HUBS[h].getCenter();
            double distance = Math.hypot(frame.x - centre.x, frame.z - centre.z);
            if(distance < bestDistance) {
                bestDistance = distance;
                best = h;
            }
        }
        return best;
    }

    // ---- wiring ----

    @Override
    public boolean accepts(ItemStack wireStack) {
        return false;
    }

    /** A power cord plugs in where it is clicked, onto L and N. */
    @Override
    public AutoCordEndpoint getEndpoint(UseOnContext context) {
        return new AutoCordEndpoint(context.getClickedPos(), CustomFixtureBlock.L, CustomFixtureBlock.N, context.getClickLocation(), context.getClickedFace());
    }

    /** Conduit on the trim lands on the nearest free knockout inside, concealed; wire pulls into the run on the nearest one that has a run. */
    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var local = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        if(ConduitItem.isConduit(context.getItemInHand())) {
            int terminal = conduitTerminalAt(state, level, pos, local);
            if(terminal < 0) {
                IElectric.sendMessage(context, Lang.builder().translate("message.recessed.hubs_full").style(ChatFormatting.RED).component());
                return InteractionResult.FAIL;
            }
            return ConduitPlacement.click(context, new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(pos, terminal));
        }
        if(org.patryk3211.powergrid.electricity.wire.IWire.isWire(level, context.getItemInHand().getItem())) {
            if(level.isClientSide)
                return InteractionResult.SUCCESS;
            if(context.getPlayer() == null || !(level.getBlockEntity(pos) instanceof RecessedLightBlockEntity be))
                return InteractionResult.FAIL;
            int hub = hubNearest(state, local, h -> be.hubRun(h) != null && !be.hubRun(h).isNipple());
            if(hub >= 0)
                return be.hubRun(hub).pull(context.getPlayer(), context.getItemInHand());
            IElectric.sendMessage(context, Lang.builder().translate("message.gang.no_run").style(ChatFormatting.RED).component());
            return InteractionResult.FAIL;
        }
        IElectric.sendMessage(context, Lang.builder().translate("message.fixture.conduit_only").style(ChatFormatting.RED).component());
        return InteractionResult.FAIL;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(stack.getItem() instanceof ILightBulb) {
            if(!level.isClientSide && level.getBlockEntity(pos) instanceof RecessedLightBlockEntity be)
                be.fitBulbs(player, stack);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    /** An empty hand opens the splice editor; sneaking, it takes the bulb out. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        if(player.isShiftKeyDown()) {
            if(!level.isClientSide && level.getBlockEntity(pos) instanceof RecessedLightBlockEntity be)
                be.takeBulbs(player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if(level.isClientSide)
            ClientHooks.openSplices(pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Class<RecessedLightBlockEntity> getBlockEntityClass() {
        return RecessedLightBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RecessedLightBlockEntity> getBlockEntityType() {
        return ModBlockEntities.RECESSED_LIGHT.get();
    }
}
