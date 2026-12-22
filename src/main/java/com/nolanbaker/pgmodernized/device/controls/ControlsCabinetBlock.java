package com.nolanbaker.pgmodernized.device.controls;

import com.nolanbaker.pgmodernized.util.StateTerminals;
import net.minecraft.world.level.block.Block;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import com.nolanbaker.pgmodernized.client.ClientHooks;
import com.nolanbaker.pgmodernized.conduit.splice.DeviceHubs;
import com.nolanbaker.pgmodernized.network.JackTerminals;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.nolanbaker.pgmodernized.registry.ModItems;
import com.nolanbaker.pgmodernized.util.WireAcceptance;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.collections.ModdedTags;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.Lang;
import com.nolanbaker.pgmodernized.conduit.ConductorColors;

/**
 * A wall cabinet with two DIN rails inside and a door of six cells outside. The door is an item,
 * fitted like a breaker panel's cover: without one, or with it swung open, the rails and the
 * modules on them are in view and a module goes onto the slot it is clicked on. Modules clip
 * onto the rails (power supply, inputs, outputs, relays, the relay-panel devices); buttons,
 * switches, lights and a display mount in the door's cells and are wired to the modules'
 * channels in the cabinet's screen. Line and neutral feed the power supply through the knockouts
 * and the splice editor; the relay modules' contacts are on the same terminals. Two Cat6 jacks,
 * lettered on the sides above them: PC, which puts the whole cabinet on the computer network,
 * and CONTROLS, the PLC's external port.
 * <p>
 * North frame like the CT cabinet: enclosure against the south wall, front facing north, +x on the
 * viewer's left. Twelve knockouts: four top, four bottom, two each side. Mirrored by
 * {@code tools/gen_controls_assets.py}.
 */
public class ControlsCabinetBlock extends HorizontalElectricBlock implements IBE<ControlsCabinetBlockEntity> {
    /** Eight slots a section, on two DIN rails of four, the upper rail first; six door cells. */
    public static final int RAIL = 8, RAIL_ROWS = 2, RAIL_COLS = 4, CELLS = 6, RELAY_CHANNELS = 2;
    /** The interior, in the north frame: the modules sit between these x's on rails at these heights. */
    public static final double RAIL_X1 = 2.5, RAIL_X2 = 13.5, RAIL_PITCH = (RAIL_X2 - RAIL_X1) / RAIL_COLS, UPPER_RAIL_Y = 9.5, LOWER_RAIL_Y = 3.5, MODULE_H = 4.5;
    /** Extension sections a cabinet can carry below its head, and the rail and door it has with all of them. */
    public static final int MAX_EXT = 2, MAX_SECTIONS = 1 + MAX_EXT;
    public static final int MAX_RAIL = RAIL * MAX_SECTIONS;
    /** Devices a console holds, wherever they sit on its face; the first LEGACY_CELLS were the six-a-section grid and keep their terminal numbers. */
    public static final int MAX_CELLS = 64, LEGACY_CELLS = CELLS * MAX_SECTIONS;
    /** The head plus its extensions below. */
    public static final IntegerProperty SECTIONS = IntegerProperty.create("sections", 1, MAX_SECTIONS);
    public static final int TERMINAL_LINE = 0, TERMINAL_NEUTRAL = 1, RELAY_BASE = 2;
    public static final int JACK = RELAY_BASE + RAIL * RELAY_CHANNELS * 2;
    /** The PLC's external port, on the other side; port 1 of the cabinet's jack. */
    public static final int PLC_JACK = JACK + 1;
    public static final int BASE_COUNT = PLC_JACK + 1;

    public static final int HUB_COUNT = 12;
    public static final AABB[] HUBS = new AABB[HUB_COUNT];
    /** One terminal per channel of every slot, for input and output modules; numbered after the knockouts. */
    public static final int IO_CHANNELS = ControlsCabinetBlockEntity.CHANNELS;
    public static final int IO_COUNT = RAIL * IO_CHANNELS;
    public static final int IO_BASE = BASE_COUNT + HUB_COUNT * (1 + DeviceHubs.PER_HUB);
    /** Analog input terminals, one per channel of every slot, after the digital ones. */
    public static final int ANALOG_CHANNELS = 4;
    public static final int AI_COUNT = RAIL * ANALOG_CHANNELS;
    public static final int AI_BASE = IO_BASE + IO_COUNT;
    static final AABB HIDDEN = new AABB(7.5, 7.5, 11, 8.5, 8.5, 12);
    static final AABB CABINET_JACK_BOX = new AABB(14, 7, 12.5, 15, 9, 14.5);
    public static final AABB CABINET_PLC_JACK_BOX = new AABB(1, 7, 12.5, 2, 9, 14.5);
    static final VoxelShape BODY = box(2, 1, 10, 14, 15, 16);
    private static final double[] HUB_U = {3.5, 6.5, 9.5, 12.5};
    /** Door cells: three columns across (viewer's left first) by two rows, in 16ths. */
    public static final double CELL_X0 = 12, CELL_W = 3, ROW_TOP_Y1 = 8.5, ROW_TOP_Y2 = 14, ROW_BOTTOM_Y1 = 2, ROW_BOTTOM_Y2 = 7.5;
    public static final double DOOR_Z = 10;

    static {
        for(int i = 0; i < 4; ++i) {
            double x = 16 - HUB_U[i];
            HUBS[i] = new AABB(x - 1, 15, 12.5, x + 1, 16, 14.5);
            HUBS[4 + i] = new AABB(x - 1, 0, 12.5, x + 1, 1, 14.5);
        }
        HUBS[8] = new AABB(14, 3, 12.5, 15, 5, 14.5);
        HUBS[9] = new AABB(14, 11, 12.5, 15, 13, 14.5);
        HUBS[10] = new AABB(1, 3, 12.5, 2, 5, 14.5);
        HUBS[11] = new AABB(1, 11, 12.5, 2, 13, 14.5);
    }

    public static final DeviceHubs.Layout LAYOUT = new DeviceHubs.Layout(BASE_COUNT, HUBS.length, points(), IO_COUNT + AI_COUNT);

    /** Terminal of an analog input module's channel. */
    public static int aiTerminal(int slot, int channel) {
        return AI_BASE + slot * ANALOG_CHANNELS + channel;
    }

    /** Terminal of an input or output module's channel. */
    public static int ioTerminal(int slot, int channel) {
        return IO_BASE + slot * IO_CHANNELS + channel;
    }

    /** Terminal of a relay contact: side 0 is COM, 1 is NO. */
    public static int relayTerminal(int slot, int channel, int side) {
        return RELAY_BASE + (slot * RELAY_CHANNELS + channel) * 2 + side;
    }

    private static int[] points() {
        var points = new int[JACK + IO_COUNT + AI_COUNT];
        for(int i = 0; i < JACK; ++i)
            points[i] = i;
        for(int i = 0; i < IO_COUNT + AI_COUNT; ++i)
            points[JACK + i] = IO_BASE + i;
        return points;
    }

    public ControlsCabinetBlock(Properties properties) {
        this(properties, BODY, HUBS, CABINET_JACK_BOX, CABINET_PLC_JACK_BOX);
    }

    /**
     * A cabinet of another shape: a desk or a wall panel puts its knockouts and jacks where its
     * body is. {@code hubs} is the kind's twelve in the cabinet's order: four top, four bottom,
     * two on the viewer's left (+x), two on the right. A kind that extends sideways gives each
     * section the four top and four bottom ones, and moves the two right-hand knockouts and the
     * PLC port to the last section's outer side, where the row ends.
     */
    protected ControlsCabinetBlock(Properties properties, VoxelShape body, AABB[] hubs, AABB jackBox, AABB plcJackBox) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SECTIONS, 1));
        boolean sideways = extendsSideways();
        var shape = DeviceHubs.withHubs(DeviceHubs.withHubs(body, hubs), jackBox, plcJackBox);
        var head = DeviceHubs.withExtras(DeviceHubs.withHubs(terminals(jackBox, plcJackBox), HIDDEN, hubs), ioTerminals());
        // Per section count: the terminals of extensions the cabinet does not have are specks, so the wiring overlay never draws them.
        var all = CabinetLayout.terminals(head, sideways ? hubs : null);
        var bySections = new TerminalBoundingBox[2 + MAX_EXT][];
        if(!sideways) {
            setTerminalCollection(StateTerminals.horizontalNorth(this, shape, state -> {
                int sections = sectionsOf(state);
                if(bySections[sections] == null)
                    bySections[sections] = StateTerminals.present(all, index -> hasTerminal(false, sections, index));
                return bySections[sections];
            }));
            return;
        }
        // A row: the head runs through to its right-hand neighbour, so its own right-side ports go to the end of the row.
        var joined = DeviceHubs.withHubs(DeviceHubs.withHubs(joinedBody(), java.util.Arrays.copyOf(hubs, 10)), jackBox);
        setTerminalCollection(StateTerminals.horizontalNorth(this, state -> sectionsOf(state) == 1 ? shape : joined, state -> {
            int sections = sectionsOf(state);
            if(bySections[sections] == null) {
                var array = StateTerminals.present(all, index -> hasTerminal(true, sections, index));
                double dx = -16.0 * (sections - 1);
                for(int hub = 10; hub < HUB_COUNT; ++hub)
                    array[LAYOUT.hubTerminal(hub)] = moved(array[LAYOUT.hubTerminal(hub)], hubs[hub], dx);
                array[PLC_JACK] = moved(array[PLC_JACK], plcJackBox, dx);
                bySections[sections] = array;
            }
            return bySections[sections];
        }));
    }

    /** The terminal with the same name and colour at a box moved along x. */
    private static TerminalBoundingBox moved(TerminalBoundingBox like, AABB px, double dx) {
        return new TerminalBoundingBox(like.getName(), px.minX + dx, px.minY, px.minZ, px.maxX + dx, px.maxY, px.maxZ).withColor(like.getColor());
    }

    /**
     * Whether a cabinet of that many sections has the terminal: not one of a missing extension,
     * nor, when the sections hang below, a bottom knockout an extension covers.
     */
    private static boolean hasTerminal(boolean sideways, int sections, int index) {
        if(CabinetLayout.sectionOf(index) >= sections)
            return false;
        return sideways || !(sections > 1 && CabinetLayout.isHeadBottomHub(CabinetLayout.hubAt(index)));
    }

    /** The body of a head that runs on into the section to its right, for a kind that extends sideways. */
    protected VoxelShape joinedBody() {
        return BODY;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SECTIONS);
    }

    public static int sectionsOf(BlockState state) {
        return state.hasProperty(SECTIONS) ? state.getValue(SECTIONS) : 1;
    }

    /** Terminals of extensions the cabinet does not have, and the bottom knockouts an extension covers, do not exist. */
    @Override
    public ITerminalPlacement terminal(BlockState state, int index) {
        int sections = sectionsOf(state);
        if(CabinetLayout.sectionOf(index) >= sections)
            return null;
        if(!extendsSideways() && sections > 1 && CabinetLayout.isHeadBottomHub(CabinetLayout.hubAt(index)))
            return null;
        return super.terminal(state, index);
    }

    /** The head takes its extensions with it. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if(!state.is(newState.getBlock()) && !level.isClientSide) {
            var next = sectionPos(state, pos, 1);
            var nextBlock = level.getBlockState(next).getBlock();
            if(nextBlock instanceof ControlsExtensionBlock || (sideExtension() != null && nextBlock == sideExtension()))
                level.destroyBlock(next, true);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    private static TerminalBoundingBox[] terminals(AABB jackBox, AABB plcJackBox) {
        var terminals = new TerminalBoundingBox[BASE_COUNT];
        terminals[TERMINAL_LINE] = terminal(ConductorColors.hotLabel("controls.line", 0), HIDDEN).withColor(ConductorColors.hotRgb(0));
        terminals[TERMINAL_NEUTRAL] = terminal(ConductorColors.neutralLabel("controls.neutral"), HIDDEN).withColor(ConductorColors.neutralRgb());
        for(int slot = 0; slot < RAIL; ++slot) {
            for(int ch = 0; ch < RELAY_CHANNELS; ++ch) {
                terminals[relayTerminal(slot, ch, 0)] = terminal(Lang.builder().translate("controls.relay_com", slot + 1, ch + 1).style(ChatFormatting.GOLD).component(), HIDDEN)
                        .withColor(0xE0A030);
                terminals[relayTerminal(slot, ch, 1)] = terminal(Lang.builder().translate("controls.relay_no", slot + 1, ch + 1).style(ChatFormatting.YELLOW).component(), HIDDEN)
                        .withColor(0xF0E060);
            }
        }
        terminals[JACK] = JackTerminals.jack("controls.jack_pc", jackBox.minX, jackBox.minY, jackBox.minZ, jackBox.maxX, jackBox.maxY, jackBox.maxZ);
        terminals[PLC_JACK] = JackTerminals.jack("controls.jack_controls", plcJackBox.minX, plcJackBox.minY, plcJackBox.minZ, plcJackBox.maxX, plcJackBox.maxY, plcJackBox.maxZ);
        return terminals;
    }

    private static TerminalBoundingBox[] ioTerminals() {
        var terminals = new TerminalBoundingBox[IO_COUNT + AI_COUNT];
        for(int slot = 0; slot < RAIL; ++slot)
            for(int ch = 0; ch < IO_CHANNELS; ++ch)
                terminals[slot * IO_CHANNELS + ch] = terminal(Lang.builder().translate("controls.io", slot + 1, ch + 1).style(ChatFormatting.AQUA).component(), HIDDEN)
                        .withColor(0x70C8F0);
        for(int slot = 0; slot < RAIL; ++slot)
            for(int ch = 0; ch < ANALOG_CHANNELS; ++ch)
                terminals[IO_COUNT + slot * ANALOG_CHANNELS + ch] = terminal(Lang.builder().translate("controls.ai", slot + 1, ch + 1).style(ChatFormatting.GREEN).component(), HIDDEN)
                        .withColor(0x90E0A0);
        return terminals;
    }

    private static TerminalBoundingBox terminal(Component name, AABB px) {
        return new TerminalBoundingBox(name, px.minX, px.minY, px.minZ, px.maxX, px.maxY, px.maxZ);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var face = ctx.getClickedFace();
        var facing = face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
        if(ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown())
            facing = facing.getOpposite();
        var extension = sideExtension();
        if(extendsSideways() && extension != null) {
            // Beside a head of the same kind facing the same way, on its viewer's right: this becomes its next section.
            var level = ctx.getLevel();
            var pos = ctx.getClickedPos();
            var leftPos = pos.relative(facing.getClockWise());
            var left = level.getBlockState(leftPos);
            boolean joins = (left.getBlock() == this && facing(left) == facing)
                    || (left.getBlock() == extension && ControlsSideExtensionBlock.facing(left) == facing);
            if(joins) {
                var headPos = headOf(level, leftPos);
                if(headPos != null) {
                    var headState = level.getBlockState(headPos);
                    int section = sectionAt(headState, headPos, pos);
                    if(section >= 1 && section == sectionsOf(headState) && section <= MAX_EXT)
                        return extension.defaultBlockState().setValue(ControlsSideExtensionBlock.FACING, facing);
                }
            }
        }
        return defaultBlockState().setValue(HORIZONTAL_FACING, facing).setValue(SECTIONS, 1);
    }

    public static Direction facing(BlockState state) {
        return state.getValue(HORIZONTAL_FACING);
    }

    // ---- the shape of the thing: a desk or a wall panel answers differently ----

    /** Whether the device plate is part of the block: no door to hang, swing or take off. */
    public boolean fixedPanel() {
        return false;
    }

    /** Whether extension sections may hang under this block. */
    public boolean takesExtensions() {
        return true;
    }

    /** Whether the renderer draws the door's plate, or the block model already shows the surface. */
    public boolean drawsPlate() {
        return true;
    }

    /** Height of the jack names lettered on the sides, in 16ths. */
    public double jackLabelY() {
        return 10;
    }

    /** Whether a hit is on the device face. */
    public boolean frontHit(BlockState state, BlockHitResult hit) {
        return hit.getDirection() == facing(state);
    }

    /** A block-local point in the door frame: x 2..14, y 1..15 across the plate, z {@link #DOOR_Z} on it. */
    public Vec3 doorFrame(BlockState state, Vec3 local) {
        return toNorthFrame(state, local);
    }

    /** Moves a pose from the north frame onto the door frame, for drawing what is on the plate. */
    public void poseToDoor(com.mojang.blaze3d.vertex.PoseStack ms) {}

    // ---- sections: under the head for a cabinet, beside it to the viewer's right for a desk or a panel ----

    /** Whether extensions stand beside this block instead of under it. */
    public boolean extendsSideways() {
        return false;
    }

    /** The block a sideways cabinet's extensions are made of, or null. */
    @Nullable
    public Block sideExtension() {
        return null;
    }

    /** Where a section's frame sits relative to the head's, in 16ths: a block down, or a block to the viewer's right (-x). */
    public Vec3 sectionOffset(int section) {
        return extendsSideways() ? new Vec3(-16.0 * section, 0, 0) : new Vec3(0, -16.0 * section, 0);
    }

    /** Which section of the head at {@code headPos} a position is: 0 the head, 1.. its extensions in order, -1 for none. */
    public int sectionAt(BlockState headState, BlockPos headPos, BlockPos pos) {
        if(!extendsSideways())
            return pos.getX() == headPos.getX() && pos.getZ() == headPos.getZ() ? headPos.getY() - pos.getY() : -1;
        if(pos.getY() != headPos.getY())
            return -1;
        var d = facing(headState).getCounterClockWise();
        int dx = pos.getX() - headPos.getX(), dz = pos.getZ() - headPos.getZ();
        if(dx * d.getStepZ() - dz * d.getStepX() != 0)
            return -1;
        int along = dx * d.getStepX() + dz * d.getStepZ();
        return along >= 0 ? along : -1;
    }

    /** The position of the head's section {@code section}. */
    public BlockPos sectionPos(BlockState headState, BlockPos headPos, int section) {
        return extendsSideways() ? headPos.relative(facing(headState).getCounterClockWise(), section) : headPos.below(section);
    }

    /** The head for a position: the block itself, or the head its extension belongs to, or null. */
    @Nullable
    public static BlockPos headOf(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        var block = level.getBlockState(pos).getBlock();
        if(block instanceof ControlsCabinetBlock)
            return pos;
        if(block instanceof ControlsExtensionBlock)
            return ControlsExtensionBlock.headPos(level, pos);
        if(block instanceof ControlsSideExtensionBlock)
            return ControlsSideExtensionBlock.headPos(level, pos);
        return null;
    }

    // ---- the door ----

    /** A block-local point turned back into the north frame, in 16ths. */
    public static Vec3 toNorthFrame(BlockState state, Vec3 local) {
        double lx = local.x, ly = local.y, lz = local.z;
        double nx, nz;
        switch(facing(state)) {
            case SOUTH -> { nx = 1 - lx; nz = 1 - lz; }
            case EAST -> { nx = lz; nz = 1 - lx; }
            case WEST -> { nx = 1 - lz; nz = lx; }
            default -> { nx = lx; nz = lz; }
        }
        return new Vec3(nx * 16, ly * 16, nz * 16);
    }

    /** The door cell under a block-local point, 0..5 (viewer's top left first), or -1 off the door. */
    public static int cellAt(BlockState state, Vec3 local) {
        var p = toNorthFrame(state, local);
        if(p.z > DOOR_Z + 0.6 || p.x < CELL_X0 - CELL_W * 3 || p.x >= CELL_X0)
            return -1;
        int column = (int) ((CELL_X0 - p.x) / CELL_W);
        int row;
        if(p.y >= ROW_TOP_Y1 && p.y <= ROW_TOP_Y2)
            row = 0;
        else if(p.y >= ROW_BOTTOM_Y1 && p.y <= ROW_BOTTOM_Y2)
            row = 1;
        else
            return -1;
        return row * 3 + Math.min(2, column);
    }

    /** The rail slot under a block-local point on the front, 0..7 (upper rail, viewer's left first), or -1 off the rails. */
    public static int slotAt(BlockState state, Vec3 local) {
        var p = toNorthFrame(state, local);
        if(p.x < RAIL_X1 || p.x >= RAIL_X2)
            return -1;
        int column = Math.min(RAIL_COLS - 1, (int) ((RAIL_X2 - p.x) / RAIL_PITCH));
        int row;
        if(p.y >= UPPER_RAIL_Y - 0.5 && p.y <= UPPER_RAIL_Y + MODULE_H + 0.5)
            row = 0;
        else if(p.y >= LOWER_RAIL_Y - 0.5 && p.y <= LOWER_RAIL_Y + MODULE_H + 0.5)
            row = 1;
        else
            return -1;
        return row * RAIL_COLS + column;
    }

    /** The x of a slot's left edge in the north frame, 16ths (viewer's left is high x). */
    public static double slotX(int slot) {
        return RAIL_X2 - (slot % RAIL_COLS + 1) * RAIL_PITCH;
    }

    /** The y of a slot's bottom edge in the north frame, 16ths. */
    public static double slotY(int slot) {
        return (slot % RAIL) / RAIL_COLS == 0 ? UPPER_RAIL_Y : LOWER_RAIL_Y;
    }

    /** Centre of a door cell in the north frame, 16ths. */
    public static Vec3 cellCenter(int cell) {
        int column = cell % 3, row = cell / 3;
        double x = CELL_X0 - CELL_W * column - CELL_W / 2;
        double y = row == 0 ? (ROW_TOP_Y1 + ROW_TOP_Y2) / 2 : (ROW_BOTTOM_Y1 + ROW_BOTTOM_Y2) / 2;
        return new Vec3(x, y, DOOR_Z);
    }

    // ---- wiring ----

    @Override
    public boolean accepts(ItemStack wireStack) {
        return WireAcceptance.electrical(wireStack);
    }

    /** Conduit on the knockouts, Cat6 on either jack (port 0 internal, port 1 the PLC's), nothing else lands anywhere. */
    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        return DeviceHubs.onWire(this, LAYOUT, state, context, (s, c) -> {
            var pos = c.getClickedPos();
            var local = c.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            int terminal = terminalIndexAt(s, local);
            boolean cat6 = com.nolanbaker.pgmodernized.network.Cat6CableItem.isCat6(c.getItemInHand());
            if(terminal == JACK || terminal == PLC_JACK) {
                if(!cat6) {
                    IElectric.sendMessage(c, Lang.translate("message.cat6_only").style(ChatFormatting.RED).component());
                    return InteractionResult.FAIL;
                }
                return com.nolanbaker.pgmodernized.network.Cat6Placement.click(c, new com.nolanbaker.pgmodernized.network.JackEndpoint(pos, terminal == JACK ? 0 : 1));
            }
            if(cat6) {
                if(terminal >= 0) {
                    IElectric.sendMessage(c, Lang.translate("message.cat6_needs_jack").style(ChatFormatting.RED).component());
                    return InteractionResult.FAIL;
                }
                return InteractionResult.PASS;
            }
            if(WireAcceptance.electrical(c.getItemInHand())) {
                IElectric.sendMessage(c, Lang.builder().translate("message.controls.conduit_only").style(ChatFormatting.RED).component());
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }

    /** Modules and devices go in by hand; cutters take them out; everything else falls through. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return interactItem(stack, state, level, pos, player, hand, hit);
    }

    /** The rail slot under a hit on the head or on one of its extensions, numbered on from the head's eight, or -1. */
    private static int slotOf(BlockState headState, BlockPos headPos, BlockHitResult hit) {
        if(hit.getDirection() != facing(headState) || !(headState.getBlock() instanceof ControlsCabinetBlock block))
            return -1;
        var clicked = hit.getBlockPos();
        int section = block.sectionAt(headState, headPos, clicked);
        if(section < 0 || section > MAX_EXT)
            return -1;
        var local = hit.getLocation().subtract(clicked.getX(), clicked.getY(), clicked.getZ());
        int slot = slotAt(headState, local);
        return slot < 0 ? -1 : section * RAIL + slot;
    }

    /** The door cell under a hit on the head or on one of its extensions: whichever device the cabinet has laid out there, or -1. */
    public static int cellOf(ControlsCabinetBlockEntity cabinet, BlockState headState, BlockPos headPos, BlockHitResult hit) {
        var p = doorPoint(headState, headPos, hit);
        return p == null ? -1 : cabinet.cellAt(p.x, p.y);
    }

    /** Where a hit lands on the door, in 16ths of the north frame with the extensions' rows below y = 1, or null off the door. */
    @Nullable
    public static Vec3 doorPoint(BlockState headState, BlockPos headPos, BlockHitResult hit) {
        if(!(headState.getBlock() instanceof ControlsCabinetBlock block) || !block.frontHit(headState, hit))
            return null;
        var clicked = hit.getBlockPos();
        int section = block.sectionAt(headState, headPos, clicked);
        if(section < 0 || section > MAX_EXT)
            return null;
        var local = hit.getLocation().subtract(clicked.getX(), clicked.getY(), clicked.getZ());
        var p = block.doorFrame(headState, local);
        if(p.z > DOOR_Z + 1.5 || p.x < 2 || p.x > 14)
            return null;
        var off = block.sectionOffset(section);
        return new Vec3(p.x + off.x, p.y + off.y, p.z);
    }

    /** An item used on the head or an extension; {@code pos} is always the head's. */
    public ItemInteractionResult interactItem(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(stack.isEmpty())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(!(level.getBlockEntity(pos) instanceof ControlsCabinetBlockEntity cabinet))
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        boolean front = frontHit(state, hit);   // the door; a desk's slab counts too
        boolean inside = !cabinet.coverClosed();   // no door, or the door swung open: the rails are in reach
        if(stack.is(ModItems.CONTROLS_CABINET_DOOR.get())) {
            if(!front)
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            if(!level.isClientSide && cabinet.fitCover(player) && !player.isCreative())
                stack.shrink(1);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if(com.nolanbaker.pgmodernized.util.Labels.isTag(stack)) {
            if(!front || !cabinet.coverClosed())
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            if(player.isShiftKeyDown()) {
                // Sneaking, the tag's words go on the face where it was clicked, in the colour of a marker in the other hand.
                var p = doorPoint(state, pos, hit);
                if(p == null)
                    return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
                if(!level.isClientSide) {
                    var other = player.getOffhandItem();
                    int color = other.getItem() instanceof MimicMarkerItem ? MimicMarkerItem.colorIndex(other) : 0;
                    if(cabinet.addText(p.x, p.y, com.nolanbaker.pgmodernized.util.Labels.text(stack), color, 1, player))
                        com.nolanbaker.pgmodernized.util.Labels.consume(player, stack);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            cabinet.labelCabinet(player, stack);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if(stack.is(ModItems.CONTROL_KEY.get())) {
            int cell = inside ? -1 : cellOf(cabinet, state, pos, hit);
            if(cell < 0 || cabinet.device(cell) != PanelDevice.KEY)
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            if(!level.isClientSide)
                cabinet.turnKey(cell, player);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        var device = PanelDevice.DeviceItem.of(stack);
        if(device != null) {
            var at = inside ? null : doorPoint(state, pos, hit);
            if(at == null) {
                if(!level.isClientSide && front)
                    player.displayClientMessage(Lang.builder().translate(cabinet.hasCover() ? "message.controls.door_open" : "message.controls.needs_door").style(ChatFormatting.RED).component(), true);
                return ItemInteractionResult.FAIL;
            }
            if(!level.isClientSide && cabinet.installDeviceAt(device, at.x, at.y, player) && !player.isCreative())
                stack.shrink(1);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        var module = ControlModule.ModuleItem.of(stack);
        if(module != null) {
            int slot = inside ? slotOf(state, pos, hit) : -1;
            if(!level.isClientSide && cabinet.installModule(module, player, slot, stack) && !player.isCreative())
                stack.shrink(1);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        var accessory = ControlAccessory.AccessoryItem.of(stack);
        if(accessory != null) {
            int slot = inside ? slotOf(state, pos, hit) : -1;
            if(!level.isClientSide && cabinet.installAccessory(accessory, player, slot) && !player.isCreative())
                stack.shrink(1);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if(stack.is(ModdedTags.Item.WIRE_CUTTERS.tag) || stack.is(ModdedTags.Item.BAD_WIRE_CUTTERS.tag)) {
            if(!level.isClientSide) {
                if(inside) {
                    // The rails in reach: the module under the cutters comes off; sneaking takes the open door off.
                    int slot = slotOf(state, pos, hit);
                    if(player.isShiftKeyDown() && cabinet.hasCover())
                        cabinet.removeCover(player);
                    else if(slot >= 0 && cabinet.module(slot) != null)
                        cabinet.removeModule(slot, player);
                    else
                        cabinet.removeLastModule(player);
                } else {
                    int cell = cellOf(cabinet, state, pos, hit);
                    if(player.isShiftKeyDown() || cell < 0)
                        cabinet.removeLastModule(player);
                    else
                        cabinet.removeDevice(cell, player);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    /** Empty hand on a device works it; elsewhere on the front opens the cabinet's screen; sneaking swings the door open or shut. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        return interact(state, level, pos, player, hit);
    }

    /** An empty hand on the head or an extension; {@code pos} is always the head's. */
    public InteractionResult interact(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if(!player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        var cabinet = level.getBlockEntity(pos) instanceof ControlsCabinetBlockEntity be ? be : null;
        if(player.isShiftKeyDown()) {
            // Sneaking on a dial, slider, knob, selector or rotary switch steps it the other way; the screen is a sneak anywhere else.
            int back = cabinet != null && cabinet.coverClosed() ? cellOf(cabinet, state, pos, hit) : -1;
            if(back >= 0 && cabinet.device(back) != null && cabinet.device(back).isDraggable()) {
                if(!level.isClientSide)
                    cabinet.stepBack(back, player);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if(cabinet != null && cabinet.hasCover() && !fixedPanel() && hit.getDirection() == facing(state)) {
                if(!level.isClientSide)
                    cabinet.setCoverOpen(!cabinet.coverOpen());
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if(level.isClientSide)
                ClientHooks.openControls(pos);
            return InteractionResult.SUCCESS;
        }
        int cell = cabinet != null && cabinet.coverClosed() ? cellOf(cabinet, state, pos, hit) : -1;
        if(cell >= 0 && cabinet.device(cell) != null && cabinet.device(cell).isInput()) {
            var device = cabinet.device(cell);
            if(device.isDraggable()) {
                // Held and dragged on the client, which sends what the device should read; a quick click steps it.
                if(level.isClientSide)
                    ClientHooks.beginDeviceDrag(pos, hit, facing(state), cell, device, cabinet.deviceState(cell),
                            ControlsCabinetBlockEntity.positionsOf(device, cabinet.configOf(cell)));
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if(!level.isClientSide)
                cabinet.operate(cell, player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if(level.isClientSide && !ClientHooks.deviceDragActive())
            ClientHooks.openControls(pos);
        return InteractionResult.SUCCESS;
    }

    /** A wrench on a door device with a setting cycles it (sneaking flips a rotary switch's spring return); elsewhere it turns the cabinet. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        var player = context.getPlayer();
        var pos = context.getClickedPos();
        if(player != null && context.getLevel().getBlockEntity(pos) instanceof ControlsCabinetBlockEntity cabinet && cabinet.coverClosed()) {
            var hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), pos, context.isInside());
            int cell = cellOf(cabinet, state, pos, hit);
            if(cell >= 0 && cabinet.device(cell) != null && cabinet.device(cell).isConfigurable()) {
                if(!context.getLevel().isClientSide)
                    cabinet.configure(cell, player, player.isShiftKeyDown());
                return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
            }
        }
        return super.onWrenched(state, context);
    }

    @Override
    public Class<ControlsCabinetBlockEntity> getBlockEntityClass() {
        return ControlsCabinetBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ControlsCabinetBlockEntity> getBlockEntityType() {
        return ModBlockEntities.CONTROLS_CABINET.get();
    }
}
