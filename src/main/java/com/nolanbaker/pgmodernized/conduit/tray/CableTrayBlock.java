package com.nolanbaker.pgmodernized.conduit.tray;

import com.nolanbaker.pgmodernized.network.Cat6CableItem;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.wire.IWire;
import org.patryk3211.powergrid.utility.Lang;

import java.util.Map;

/**
 * A block of galvanized ladder tray lying on one face of its block space, three pixels deep. It
 * joins its neighbours the way pipes do: a tray placed beside one on the same surface runs on
 * from it, and the two draw a continuous ladder. FACING is the face it is mounted on, so it goes
 * on floors, walls and ceilings alike, and a tray item clicked on a tray's end copies that tray's
 * mount so a run grows straight along its surface. Where a run turns from one surface onto
 * another, the two trays join across the corner: a tray whose outer side meets a tray on the
 * adjoining surface draws a riser up that surface to it ({@link #RISER}), and a tray hung off
 * another's edge joins through its own back. Round an outer corner, where a run on a ledge
 * carries on down the ledge's face, the two trays are diagonal to each other and share the mount
 * block; they join too, and one of them draws the bend across the edge ({@link #BEND}). It is not
 * electrical and only Cat6 goes in it; the cables lie in ten lanes kept by
 * {@link CableTrayBlockEntity}, and a tray broken drops them all.
 */
public class CableTrayBlock extends Block implements IBE<CableTrayBlockEntity> {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Joined to the tray that way: an arm of ladder for the four directions across the mount, flush for the two along it. */
    public static final Map<Direction, BooleanProperty> JOINED = PipeBlock.PROPERTY_BY_DIRECTION;
    /** The surface the riser climbs, when the tray on the outer side is mounted on an adjoining surface. */
    public static final EnumProperty<Riser> RISER = EnumProperty.create("riser", Riser.class);
    /**
     * The side on which this tray draws the bend round an outer corner: its arm carried three
     * pixels past the block's edge, with the wall of the diagonal tray's plate across its end.
     * Of the two trays round a corner, the one mounted on the lower-numbered face draws it.
     */
    public static final EnumProperty<Riser> BEND = EnumProperty.create("bend", Riser.class);

    public static final double DEPTH = 3, PLATE = 1, RAIL = 1, EDGE = 2;
    public static final int LANES = 10;
    /** Lateral pixel offsets of the five lanes in a layer, and the lift of the second layer. */
    public static final int[] LANE_PX = {0, -2, 2, -4, 4};
    /** The first layer's centre sits on the rungs; the second a cable's thickness above it. */
    public static final double BASE_LIFT_PX = 1.75, LAYER_LIFT_PX = 2;

    public enum Riser implements StringRepresentable {
        NONE(null), DOWN(Direction.DOWN), UP(Direction.UP), NORTH(Direction.NORTH), SOUTH(Direction.SOUTH), WEST(Direction.WEST), EAST(Direction.EAST);

        @Nullable
        private final Direction direction;

        Riser(@Nullable Direction direction) {
            this.direction = direction;
        }

        @Nullable
        public Direction direction() {
            return direction;
        }

        public static Riser of(@Nullable Direction direction) {
            if(direction == null)
                return NONE;
            for(var r : values())
                if(r.direction == direction)
                    return r;
            return NONE;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public CableTrayBlock(Properties properties) {
        super(properties);
        var state = defaultBlockState().setValue(FACING, Direction.DOWN).setValue(RISER, Riser.NONE).setValue(BEND, Riser.NONE);
        for(var p : JOINED.values())
            state = state.setValue(p, false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RISER, BEND);
        for(var d : Direction.values())
            builder.add(JOINED.get(d));
    }

    // ---- joining ----

    public static boolean joined(BlockState state, Direction d) {
        return state.hasProperty(JOINED.get(d)) && state.getValue(JOINED.get(d));
    }

    /**
     * Whether a tray mounted on {@code facing} joins a neighbour {@code d} away mounted on
     * {@code other}: a straight run or a turn on one surface, a corner onto an adjoining surface
     * (the neighbour on the outer side, or beyond the far edge, or hung off this one's edge), or
     * the back of a tray hung off that neighbour's edge.
     */
    public static boolean joins(Direction facing, Direction d, Direction other) {
        boolean adjoining = other.getAxis() != facing.getAxis();
        if(d == facing || d == facing.getOpposite())
            return adjoining;
        return other == facing || other == d || other == d.getOpposite();
    }

    /**
     * Whether a tray mounted on {@code facing} joins the tray diagonally across its edge on side
     * {@code d}: the one in the block beyond that edge and one step towards the mount, hung on the
     * mount block's face, so mounted facing back towards this one. The block between them, beyond
     * the edge, must be open for the bend to pass.
     */
    public static boolean joinsRoundCorner(LevelReader level, BlockPos pos, Direction facing, Direction d) {
        if(d.getAxis() == facing.getAxis())
            return false;
        var between = pos.relative(d);
        var gap = level.getBlockState(between);
        if(gap.getBlock() instanceof CableTrayBlock || !gap.getCollisionShape(level, between).isEmpty())
            return false;
        var beyond = level.getBlockState(between.relative(facing));
        return beyond.getBlock() instanceof CableTrayBlock && beyond.getValue(FACING) == d.getOpposite();
    }

    /** The state with its joins, riser and bend read from the trays round it. */
    public static BlockState joinUp(LevelReader level, BlockPos pos, BlockState state) {
        var facing = state.getValue(FACING);
        Direction riser = null, bend = null;
        for(var d : Direction.values()) {
            var other = level.getBlockState(pos.relative(d));
            boolean joined;
            if(other.getBlock() instanceof CableTrayBlock) {
                joined = joins(facing, d, other.getValue(FACING));
                if(joined && d == facing.getOpposite())
                    riser = other.getValue(FACING);
            } else {
                joined = joinsRoundCorner(level, pos, facing, d);
                // Of the two trays round the corner, the one on the lower-numbered face draws the bend.
                if(joined && facing.ordinal() < d.getOpposite().ordinal())
                    bend = d;
            }
            state = state.setValue(JOINED.get(d), joined);
        }
        return state.setValue(RISER, Riser.of(riser)).setValue(BEND, Riser.of(bend));
    }

    /**
     * The tray this one is joined to on side {@code d}, as its state says: the neighbour there,
     * or the tray diagonally round the corner when the neighbouring block holds none; null when
     * neither is a tray any more.
     */
    @Nullable
    public static BlockPos joinedAt(LevelReader level, BlockPos pos, BlockState state, Direction d) {
        if(!joined(state, d))
            return null;
        var next = pos.relative(d);
        if(level.getBlockState(next).getBlock() instanceof CableTrayBlock)
            return next;
        var beyond = next.relative(state.getValue(FACING));
        return level.getBlockState(beyond).getBlock() instanceof CableTrayBlock ? beyond : null;
    }

    /**
     * The trays diagonally across this one's edges, which neighbour updates never reach, read
     * their joins again: a tray placed or broken on a ledge changes the corner for the one down
     * the ledge's face, and the other way round.
     */
    private static void refreshCorners(Level level, BlockPos pos, Direction facing) {
        for(var d : Direction.values()) {
            if(d.getAxis() == facing.getAxis())
                continue;
            var corner = pos.relative(d).relative(facing);
            var state = level.getBlockState(corner);
            if(state.getBlock() instanceof CableTrayBlock) {
                var next = joinUp(level, corner, state);
                if(next != state)
                    level.setBlock(corner, next, Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var level = ctx.getLevel();
        var pos = ctx.getClickedPos();
        var clicked = level.getBlockState(pos.relative(ctx.getClickedFace().getOpposite()));
        // On a tray, the new one takes its mount, so a click on a run's end carries it straight on.
        var facing = clicked.getBlock() instanceof CableTrayBlock ? clicked.getValue(FACING) : ctx.getClickedFace().getOpposite();
        return joinUp(level, pos, defaultBlockState().setValue(FACING, facing));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return joinUp(level, pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if(!oldState.is(this))
            refreshCorners(level, pos, state.getValue(FACING));
    }

    // ---- shape ----

    /**
     * A box in pixels: {@code depth} off the mount face, {@code along} measured towards
     * {@code d} from the far edge (so 13..16 is the last three pixels on d's side), and
     * {@code across} on the remaining axis.
     */
    public static AABB box(Direction facing, Direction d, double depthLo, double depthHi, double alongLo, double alongHi, double acrossLo, double acrossHi) {
        double[] lo = {0, 0, 0}, hi = {16, 16, 16};
        int m = facing.getAxis().ordinal(), a = d.getAxis().ordinal(), c = 3 - m - a;
        if(facing.getAxisDirection() == Direction.AxisDirection.NEGATIVE) {
            lo[m] = depthLo;
            hi[m] = depthHi;
        } else {
            lo[m] = 16 - depthHi;
            hi[m] = 16 - depthLo;
        }
        if(d.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
            lo[a] = alongLo;
            hi[a] = alongHi;
        } else {
            lo[a] = 16 - alongHi;
            hi[a] = 16 - alongLo;
        }
        lo[c] = acrossLo;
        hi[c] = acrossHi;
        return new AABB(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
    }

    private static VoxelShape box(AABB b) {
        return Block.box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
    }

    /** Some direction across the mount, for boxes that are symmetric about the centre. */
    private static Direction across(Direction facing) {
        return facing.getAxis() == Direction.Axis.Y ? Direction.SOUTH : Direction.UP;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Power Grid's tracer asks with no context; a cable laid to a tray must reach into it.
        if(context == CollisionContext.empty())
            return Shapes.empty();
        var facing = state.getValue(FACING);
        var shape = box(box(facing, across(facing), 0, DEPTH, EDGE, 16 - EDGE, EDGE, 16 - EDGE));
        for(var d : Direction.values()) {
            if(d.getAxis() == facing.getAxis() || !joined(state, d))
                continue;
            shape = Shapes.or(shape, box(box(facing, d, 0, DEPTH, 16 - EDGE, 16, EDGE, 16 - EDGE)));
        }
        var riser = state.getValue(RISER).direction();
        if(riser != null)
            shape = Shapes.or(shape, box(box(facing, riser, 0, 16, 16 - DEPTH, 16, EDGE, 16 - EDGE)));
        return shape;
    }

    // ---- clicks ----

    /** Cat6 in hand marks where a cable enters or leaves the tray; other wire is turned away. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(stack.getItem() == asItem())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(Cat6CableItem.isCat6(stack)) {
            if(level.isClientSide)
                return ItemInteractionResult.SUCCESS;
            var result = Cat6TrayRouting.click(level, pos, player, stack);
            // Never fall through to the cable item: it would lay the cable along the tray instead.
            return result == InteractionResult.SUCCESS ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
        }
        if(IWire.isWire(level, stack.getItem())) {
            if(level.isClientSide)
                player.displayClientMessage(Lang.translate("message.tray.cat6_only").style(ChatFormatting.RED).component(), true);
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** An empty hand says how many lanes are in use. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if(!player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        if(!level.isClientSide)
            withBlockEntityDo(level, pos, be -> player.displayClientMessage(
                    Lang.builder().translate("message.tray.lanes", be.lanesUsed(), LANES).style(ChatFormatting.GRAY).component(), true));
        return InteractionResult.SUCCESS;
    }

    /** Taking the tray down drops every cable lying in it, and lets the trays round its corners know. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        boolean gone = !state.is(newState.getBlock());
        if(gone && !level.isClientSide)
            withBlockEntityDo(level, pos, CableTrayBlockEntity::dropCables);
        super.onRemove(state, level, pos, newState, moved);
        if(gone)
            refreshCorners(level, pos, state.getValue(FACING));
    }

    // ---- block entity ----

    @Override
    public Class<CableTrayBlockEntity> getBlockEntityClass() {
        return CableTrayBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CableTrayBlockEntity> getBlockEntityType() {
        return ModBlockEntities.CABLE_TRAY.get();
    }
}
