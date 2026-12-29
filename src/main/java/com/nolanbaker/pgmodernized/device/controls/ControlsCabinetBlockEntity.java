package com.nolanbaker.pgmodernized.device.controls;

import com.nolanbaker.pgmodernized.conduit.ConduitSize;
import com.nolanbaker.pgmodernized.device.controls.plc.DeviceBridge;
import com.nolanbaker.pgmodernized.device.controls.plc.NodeType;
import com.nolanbaker.pgmodernized.device.controls.plc.PlcGraph;
import com.nolanbaker.pgmodernized.device.controls.plc.PlcProgram;
import com.nolanbaker.pgmodernized.device.controls.plc.PlcRunner;
import com.nolanbaker.pgmodernized.conduit.ConduitRunEntity;
import com.nolanbaker.pgmodernized.conduit.splice.DeviceHubs;
import com.nolanbaker.pgmodernized.conduit.splice.ISpliceHost;
import com.nolanbaker.pgmodernized.conduit.splice.SplicePoint;
import com.nolanbaker.pgmodernized.conduit.splice.SpliceSupport;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import net.minecraft.world.phys.AABB;
import com.nolanbaker.pgmodernized.device.controls.plc.DeviceScan;
import com.nolanbaker.pgmodernized.network.INetworkJack;
import com.nolanbaker.pgmodernized.network.JackSupport;
import com.nolanbaker.pgmodernized.compat.sta.StaCompat;
import com.nolanbaker.pgmodernized.registry.ModItems;
import com.nolanbaker.pgmodernized.util.AcReadings;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.tterrag.registrate.builders.BlockEntityBuilder.BlockEntityFactory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import com.nolanbaker.pgmodernized.PowerGridModernized;
import com.nolanbaker.pgmodernized.conduit.ConductorColors;
import com.nolanbaker.pgmodernized.device.controls.plc.PlcProgram;
import com.nolanbaker.pgmodernized.fork.ForkHooks;
import net.minecraft.util.Mth;
import org.patryk3211.powergrid.electricity.sim.node.ProvidedVoltageSourceCoupling;
import org.patryk3211.powergrid.utility.Lang;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.List;

import static com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock.*;

/**
 * The cabinet's insides. Six rail slots hold modules; six door cells hold devices; each device is
 * wired to one channel of one module (an input device to an input or VFD module, a light to an
 * output module, a dial to a VFD module's speed). The power supply module draws from line and
 * neutral and the bus is live while it sees at least fifty volts; without power the inputs read
 * nothing, the lights are dark, the relays open and the drives stop, though a pressed E-stop stays
 * pressed. Every relay contact exists on the terminals whether or not a relay module is there;
 * only a module can close one. A VFD module runs one drive found over the cabinet's Cat6 from
 * its Start, Stop and Reverse inputs and its speed dial, between the minimum and maximum set in
 * the cabinet's screen; a pressed E-stop stops every drive. The computer bindings listen through
 * {@link Listener}.
 * <p>
 * The relay-panel devices (contactor, control relay, timer relay, voltage monitor) need neither a
 * computer nor a PLC: each coil is closed by one rung of ladder text, scanned every tick in slot
 * order against the same names the PLC sees, plus the devices' own tags (K3, K3.13, CR2.NC,
 * TR1, VM4). Their poles and contacts are real switched wires on the slot's I/O terminals, so
 * a motor circuit runs through a contactor's poles and an overload relay under it reads the
 * current. A coil wants its supply: the 24 V bus, or Line within its rating's window.
 */
public class ControlsCabinetBlockEntity extends ElectricBlockEntity implements ISpliceHost, INetworkJack, IHaveGoggleInformation {
    /** Replaced by the computer bridges with their network-node subclasses. */
    public static BlockEntityFactory<ControlsCabinetBlockEntity> FACTORY = ControlsCabinetBlockEntity::new;

    public static final int CHANNELS = 8;
    public static final float SENSE = 1_000_000f;
    public static final float OPEN = 1_000_000f;
    public static final float MIN_VOLTS = 50;
    /** An input turns on above this many volts against its module's COM; the PLC runs above this across its + and -. */
    public static final float INPUT_VOLTS = 12, PLC_VOLTS = 10, INDICATOR_VOLTS = 5;
    public static final float LINE_VOLTS = 120;
    private static final float CONTROL_WINDING = 0.02f, BOND = 0.5f, INDICATOR_OHMS = 5000;
    /** The power supply's DC output settings, volts. */
    public static final int[] PSU_VOLTS = {12, 24, 48};
    /** A door cell wired by hand: its device's contacts or lamp are on the cell's own terminals instead of a module channel. */
    public static final int MANUAL = -2;
    /** A speed dial as a potentiometer across its + and -, the wiper W between. */
    public static final float POT_OHMS = 10_000f;
    /** A drive's control pins on its second slot (a VFD module's on its own): +24 and three inputs above, +10, the speed input and COM below. */
    public static final int CTL_P24 = 0, CTL_DI1 = 1, CTL_DI2 = 2, CTL_DI3 = 3, CTL_P10 = 4, CTL_AI = 5, CTL_COM = 6;
    /** Full speed on a drive's AI pin, volts. */
    public static final float SPEED_REF = 10;
    public static final int PULSE_TICKS = 10;
    public static final int DIAL_STEP = 10;
    public static final int[] LED_COLORS = {0x30E040, 0xE03030, 0xF0B020, 0x3070F0, 0xF0F0F0};

    /** Client side: the renderer's wiring, built from the splices and kept here between frames (see CabinetWiring). Not saved. */
    public transient Object clientWires;

    /** What the computer bindings subscribe to. */
    public interface Listener {
        void input(int slot, int channel, boolean state);

        void estop(boolean active);

        void device(int cell, PanelDevice type, int state);
    }

    private SpliceSupport splices;
    /** The rail read differs from what the circuit was built for; rebuilt on the next tick, once the behaviour exists. */
    private boolean railDirty;
    /** The head plus the extensions below it, from the block state. */
    private int sections = 1;
    private final JackSupport jack = new JackSupport(this, false);
    private final List<Listener> listeners = new ArrayList<>();

    // No initialisers below are read by buildCircuit.
    private ElectricWire sense;
    private ElectricWire psuLoad;
    private SwitchedWire[] contacts;
    private AcReadings.Filter reading;
    // Input and output module terminals: a sense to neutral per channel, and a contact from line per channel.
    private ElectricWire[] ioSense;
    private SwitchedWire[] ioOut;
    private AcReadings.Filter[] ioReading;
    private ElectricWire[] aiSense;
    private AcReadings.Filter[] aiReading;

    private final ControlModule[] rail = new ControlModule[MAX_RAIL];
    /** The mounting plate: DIN rails {x1, x2, y} and wiring ducts {x1, y1, x2, y2}, in eighths of a 16th of the north frame (see {@link PlateLayout}). */
    private final List<int[]> plateRails = new ArrayList<>(), plateDucts = new ArrayList<>();
    /** Where each slot's module stands: the centre of its body along x and its foot, eighths; meaningful while the slot holds a module. */
    private final int[] slotX = new int[MAX_RAIL], slotY = new int[MAX_RAIL];
    private final PanelDevice[] panel = new PanelDevice[MAX_CELLS];
    private final int[] wire = new int[MAX_CELLS];
    private final int[] color = new int[MAX_CELLS];
    /** Text under each device, and the output channel index (slot * 8 + channel) that lights a button's cap, or -1. */
    private final String[] labels = new String[MAX_CELLS];
    private final int[] backlight = new int[MAX_CELLS];
    private final boolean[] latched = new boolean[MAX_CELLS];
    private final int[] selector = new int[MAX_CELLS];
    private final int[] pulse = new int[MAX_CELLS];
    private final int[] display = new int[MAX_CELLS];
    private final int[] dial = new int[MAX_CELLS];
    /** A device's setting: a rotary switch's positions (bits 0-3) and spring return (bit 4), a hooter's tone, a gauge's full scale. */
    private final int[] config = new int[MAX_CELLS];
    /** Where each cell's device sits on the door, in half-16ths of the north frame; y runs down into the extensions. */
    private final int[] cellX = new int[MAX_CELLS], cellY = new int[MAX_CELLS];
    /** Quarter turns clockwise, as the viewer sees it, and an index into {@link #DEVICE_SCALES}, per cell. */
    private final int[] rot = new int[MAX_CELLS], size = new int[MAX_CELLS];
    /** The sizes a device is drawn at, as factors of its usual three pixels; {@link #DEFAULT_SIZE} indexes the usual. */
    public static final double[] DEVICE_SCALES = {0.6, 1, 1.5, 2};
    public static final int DEFAULT_SIZE = 1;
    /** Mimic lines on the door: x1, y1, x2, y2 in half-16ths and a colour index, five ints a line. */
    private int[] mimic = new int[0];
    /** The marker's work in progress: a device picked up, or the first end of a line (NaN for none). */
    private int movingCell = -1;
    private double lineX = Double.NaN, lineY = Double.NaN;
    public static final int MAX_MIMIC = 96;
    private final boolean[] outputs = new boolean[MAX_RAIL * CHANNELS];
    private final boolean[] relays = new boolean[MAX_RAIL * RELAY_CHANNELS];
    private final boolean[] inputs = new boolean[MAX_RAIL * CHANNELS];
    /** Input channels driven from their terminal, by voltage against neutral. */
    private final boolean[] external = new boolean[MAX_RAIL * CHANNELS];
    // Relay-panel devices by slot: their settings, their state machines and the rung that closes each coil.
    private final int[] poles = new int[MAX_RAIL];
    private final ControlLogic.Coil[] coils = new ControlLogic.Coil[MAX_RAIL];
    private final String[] rungs = new String[MAX_RAIL];
    private final String[] rungErrors = new String[MAX_RAIL];
    private final PlcProgram[] rungPrograms = new PlcProgram[MAX_RAIL];
    private final boolean[] rungCompiled = new boolean[MAX_RAIL];
    /** The coil is energised: its rung true or the PLC driving it, its supply right, no E-stop and no tripped overload. */
    private final boolean[] energised = new boolean[MAX_RAIL];
    /** The PLC or a computer wrote the coil's tag; it is OR'd with the rung. */
    private final boolean[] driven = new boolean[MAX_RAIL];
    private final boolean[] overloadFitted = new boolean[MAX_RAIL];
    private final ControlLogic.Overload[] overloads = new ControlLogic.Overload[MAX_RAIL];
    private final ControlLogic.Timer[] timers = new ControlLogic.Timer[MAX_RAIL];
    private final ControlLogic.Monitor[] monitors = new ControlLogic.Monitor[MAX_RAIL];
    /** How a monitor reads the phase order on its three senses: 0 does not, 1 wants L1, L2, L3 rising in turn, 2 wants L1, L3, L2. */
    private final int[] vmSequenceMode = new int[MAX_RAIL];
    private final boolean[] vmSequence = new boolean[MAX_RAIL];
    private final double[] vmVolts = new double[MAX_RAIL * 3];
    /** A monitor's line frequency from its senses, 0 when none reads one. Server side, not saved. */
    private final double[] vmHz = new double[MAX_RAIL];
    private final double[] poleAmps = new double[MAX_RAIL];
    // Their wires: up to four poles or contacts on the slot's I/O terminals, a monitor's three phase senses on its analog terminals.
    public static final int SLOT_CONTACTS = 4;
    private SwitchedWire[] slotContacts;
    private AcReadings.Filter[] poleReading;
    private ElectricWire[] vmSense;
    private AcReadings.Filter[] vmReading;
    // The power supply on the rail: its slot, its regulated output, the sense across its DC bus.
    private int psuSlot = -1;
    private org.patryk3211.powergrid.electricity.sim.node.TransformerCoupling psuCoupling;
    private float appliedPsuRatio = -1;
    private final int[] psuVolts = new int[MAX_RAIL];
    private ElectricWire busSense;
    // Coils as loads across A1 and A2, a contactor's auxiliary contact, a monitor's line-to-line senses.
    private ElectricWire[] coilWires;
    private AcReadings.Filter[] coilReading;
    private final double[] coilVolts = new double[MAX_RAIL];
    private SwitchedWire[] auxContacts;
    private ElectricWire[] vmSenseLL;
    private AcReadings.Filter[] vmReadingLL;
    private final double[] vmVoltsLL = new double[MAX_RAIL * 3];
    /** 0 reads each phase against N, 1 reads line to line. */
    private final int[] vmMode = new int[MAX_RAIL];
    private final int[] vmCriteria = new int[MAX_RAIL];
    /** Protective relays on the rail, each watching one Q breaker over the network. */
    private final ControlLogic.Protection[] protections = new ControlLogic.Protection[MAX_RAIL];
    /** The PLC or a computer took a coil over by writing its tag; until the rung is edited or the module changed, the coil follows that. */
    private final boolean[] plcHolds = new boolean[MAX_RAIL];
    // Door devices wired by hand: their contacts and lamps on the cells' own terminals.
    private SwitchedWire[] cellSwitch;
    private ElectricWire[] cellLoad;
    private AcReadings.Filter[] cellReading;
    private final boolean[] manualLit = new boolean[MAX_CELLS];
    private ElectricWire[] lampLoad;
    private AcReadings.Filter[] lampReading;
    private final boolean[] manualBacklit = new boolean[MAX_CELLS];
    private ElectricWire[] cellPot;
    private final int[] appliedDial = new int[MAX_CELLS];
    // Drive control pins: 0 run from the pins, 1 from the PLC or a computer; the +24 and +10 references, the input senses.
    private final int[] driveMode = new int[MAX_RAIL];
    private org.patryk3211.powergrid.electricity.sim.node.TransformerCoupling[] ctlRef24, ctlRef10;
    private ElectricWire[] ctlInSense;
    private AcReadings.Filter[] ctlInReading;
    private final float[] ctlApplied24 = new float[MAX_RAIL], ctlApplied10 = new float[MAX_RAIL];
    /** DI1, DI2, DI3 and AI of each drive against its COM. */
    private ElectricWire[] ctlSense;
    private AcReadings.Filter[] ctlReading;
    private final float[] ctlVolts = new float[MAX_RAIL * 4];
    /** Analog inputs: volts on the terminal, or a dial's percent; analog outputs as set. */
    private final float[] aiVolts = new float[MAX_RAIL * ANALOG_CHANNELS];
    private final float[] analogIn = new float[MAX_RAIL * ANALOG_CHANNELS];
    private final float[] analogOut = new float[MAX_RAIL * ANALOG_CHANNELS];
    // VFD modules: the drive each commands, its range, and its run latch.
    private final BlockPos[] vfdTarget = new BlockPos[MAX_RAIL];
    /** The plant block a Reactor Instrument Module reads, per slot, and the probe memory {@link StaCompat} keeps for it. */
    private final BlockPos[] linkTarget = new BlockPos[MAX_RAIL];
    private final Object[] plantProbe = new Object[MAX_RAIL];
    private final float[] vfdMin = new float[MAX_RAIL];
    private final float[] vfdMax = new float[MAX_RAIL];
    private final boolean[] vfdRun = new boolean[MAX_RAIL];
    // Drive modules: their power stage, the setting as ramped, what the control asks for, and their ratings.
    private DriveCore[] driveCores;
    private final float[] driveSetting = new float[MAX_RAIL];
    private final float[] driveTarget = new float[MAX_RAIL];
    private final boolean[] driveReverse = new boolean[MAX_RAIL];
    private final float[] driveRatedVolts = new float[MAX_RAIL];
    private final float[] driveRatedHz = new float[MAX_RAIL];
    private final float[] driveRamp = new float[MAX_RAIL];
    /** The client's copy of a drive's readings: input volts, output volts, amps, hertz. */
    private final float[] driveIn = new float[MAX_RAIL], driveOut = new float[MAX_RAIL], driveAmps = new float[MAX_RAIL], driveHz = new float[MAX_RAIL];
    private final boolean[] startWas = new boolean[MAX_RAIL];
    private final boolean[] stopWas = new boolean[MAX_RAIL];
    private final int[] lastCommand = new int[MAX_RAIL];
    /** Drives found over the Cat6, for the screen to choose from; refreshed on the server, synced to the client. */
    private List<BlockPos> drives = new ArrayList<>();
    /** Control stations found over the Cat6, by position; their devices count like door devices. */
    private List<BlockPos> stations = new ArrayList<>();
    /** Redstone ports found over the Cat6, by position; the PLC writes their levels as RS<n>. */
    private List<BlockPos> ports = new ArrayList<>();
    /** Fire alarm panels found over the Cat6, by position; the first loaded one answers the FA tags. */
    private List<BlockPos> firePanels = new ArrayList<>();
    /** Switchgear sections found over the Cat6, in position order: Q1, Q2.. for the PLC. */
    private List<BlockPos> breakers = new ArrayList<>();
    private boolean[] drivesHertz = new boolean[0];
    // The PLCs: each module's program and compiled form by slot, what they told the VFD modules, and the devices they can see.
    private final java.util.TreeMap<Integer, Plc> plcs = new java.util.TreeMap<>();
    /** The key of a program whose PLC module came off the rail, kept for the next one fitted. */
    private static final int ORPHAN = -1;
    /** Each slot's ID, the number in its module's tags; 0 for the slot number. */
    private final int[] stationId = new int[MAX_RAIL];
    /** Which bus wire each slot's module hangs on, by the splices between IN and OUT terminals; worked out again when they change. */
    private final int[] busGroup = new int[MAX_RAIL];
    private boolean busWired, busDirty = true;
    @Nullable
    private DeviceBridge bridge;
    private final boolean[] plcVfd = new boolean[MAX_RAIL * 3];
    private final float[] plcSpeed = new float[MAX_RAIL];
    private List<List<String>> plcDevices = new ArrayList<>();
    private final PlcIo plcIo = new PlcIo();
    /** The N and C tags: the cabinet's own, shared with the program, the external port and any HMI; saved. */
    private final Map<String, Double> plcBits = new java.util.HashMap<>();
    /** The S tags: text the program, a computer or an HMI can read; saved. */
    private final Map<String, String> plcText = new java.util.HashMap<>();
    private boolean powered;
    private boolean estopWas;
    private float volts;
    private float appliedLoad = -1;
    private boolean dirty;
    private int syncTimer;
    private int commandTimer;

    public ControlsCabinetBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        Arrays.fill(size, DEFAULT_SIZE);
        sections = ControlsCabinetBlock.sectionsOf(state);
        cover = fixedPanel(state);
        for(int s = 0; s < sections; ++s)
            defaultPlate(s);
        Arrays.fill(wire, -1);
        Arrays.fill(vfdMin, 5);
        Arrays.fill(vfdMax, 30);
        Arrays.fill(lastCommand, Integer.MIN_VALUE);
        Arrays.fill(plcSpeed, -1);
        Arrays.fill(labels, "");
        Arrays.fill(backlight, -1);
        Arrays.fill(psuVolts, 24);
        Arrays.fill(vmCriteria, ControlLogic.Monitor.ALL);
        Arrays.fill(driveRatedVolts, 120);
        Arrays.fill(driveRatedHz, 10);
        Arrays.fill(driveRamp, 5);
        Arrays.fill(poles, 1);
        Arrays.fill(coils, ControlLogic.Coil.V120);
        Arrays.fill(rungs, "");
        Arrays.fill(rungErrors, "");
        Arrays.fill(vmSequence, true);
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            overloads[slot] = new ControlLogic.Overload();
            timers[slot] = new ControlLogic.Timer();
            monitors[slot] = new ControlLogic.Monitor();
            protections[slot] = new ControlLogic.Protection();
        }
        setLazyTickRate(10);
    }

    // ---- sections ----

    public int sections() {
        return sections;
    }

    /** Rail slots the cabinet has with its present extensions. */
    public int slots() {
        return RAIL * sections;
    }

    /** Door cells the cabinet has with its present extensions. */
    /** Devices the console holds, wherever they sit on it. */
    public int cells() {
        return MAX_CELLS;
    }

    /** Whether any of the head's bottom knockouts carries a run, which an extension would cover. */
    public boolean bottomHubsUsed() {
        for(int h = 4; h < 8; ++h)
            if(SpliceSupport.runAt(this, CabinetLayout.hubTerminal(h)) != null)
                return true;
        return false;
    }

    /** An extension came or went: what sat beyond the new end comes out, and the circuit gains or loses its terminals. */
    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        int now = ControlsCabinetBlock.sectionsOf(state);
        if(now == sections)
            return;
        sections = now;
        if(level != null && !level.isClientSide) {
            // Modules past the new count of slots, or standing on a section that is gone, come off; so do that section's rails and ducts.
            for(int slot = MAX_RAIL - 1; slot >= 0; --slot)
                if(rail[slot] != null && (slot >= slots() || sectionOfRect(moduleBox(slot)) < 0))
                    removeModule(slot, null);
            plateRails.removeIf(r -> sectionOfRect(PlateLayout.railRect(r)) < 0);
            plateDucts.removeIf(d -> sectionOfRect(PlateLayout.ductRect(d)) < 0);
            for(int s = 0; s < sections; ++s)
                if(plateEmpty(s))
                    defaultPlate(s);
            // Whatever sat on a section that is gone comes off: a device or text now outside the face.
            for(int cell = MAX_CELLS - 1; cell >= 0; --cell)
                if(panel[cell] != null && (clampX(cellX(cell)) != cellX(cell) || clampY(cellY(cell)) != cellY(cell)))
                    removeDevice(cell, null);
            texts.removeIf(t -> clampX(t.x / 2.0) != t.x / 2.0 || clampY(t.y / 2.0) != t.y / 2.0);
            if(movingText >= texts.size())
                movingText = -1;
            var behaviour = getBehaviour(ElectricBehaviour.TYPE);
            if(behaviour != null)
                behaviour.rebuildCircuit(false);
            for(var p : plcs.values())
                p.compiled = false;
            recompileRungs();
            dirty = true;
            syncTimer = 2;
            notifyUpdate();
        }
    }

    /** The extensions' devices are drawn by this block entity, a block or two below it. */
    @Override
    public AABB getRenderBoundingBox() {
        var end = getBlockState().getBlock() instanceof ControlsCabinetBlock block ? block.sectionPos(getBlockState(), worldPosition, sections - 1) : worldPosition.below(sections - 1);
        return new AABB(Math.min(worldPosition.getX(), end.getX()), Math.min(worldPosition.getY(), end.getY()), Math.min(worldPosition.getZ(), end.getZ()),
                Math.max(worldPosition.getX(), end.getX()) + 1, Math.max(worldPosition.getY(), end.getY()) + 1, Math.max(worldPosition.getZ(), end.getZ()) + 1);
    }

    // ---- splice host over the head and its extensions ----

    @Override
    public SpliceSupport splices() {
        if(splices == null)
            splices = new SpliceSupport(this);
        return splices;
    }

    @Override
    public boolean isPoint(int terminal) {
        return CabinetLayout.isPoint(terminal) && CabinetLayout.sectionOf(terminal) < sections;
    }

    @Override
    public int hubCount() {
        return CabinetLayout.hubCount(sections);
    }

    @Override
    public Component hubName(int hub) {
        return DeviceHubs.hubName(hub);
    }

    @Override
    public int hubTerminal(int hub) {
        return CabinetLayout.hubTerminal(hub);
    }

    @Override
    public int hubAt(int terminal) {
        return CabinetLayout.hubAt(terminal);
    }

    @Override
    public int conductorTerminal(int hub, int conductor) {
        return CabinetLayout.conductorTerminal(hub, conductor);
    }

    @Override
    public int hubOf(int terminal) {
        return CabinetLayout.hubOf(terminal);
    }

    @Override
    public int conductorOf(int terminal) {
        return CabinetLayout.conductorOf(terminal);
    }

    @Override
    public @Nullable ConduitRunEntity hubRun(int hub) {
        return hub < 0 || hub >= hubCount() ? null : SpliceSupport.runAt(this, CabinetLayout.hubTerminal(hub));
    }

    /**
     * Line, neutral, the contacts of the slots that hold a relay module, and the channel terminals
     * of input and output modules that no door device is wired to, over the head and its extensions.
     */
    @Override
    public List<SplicePoint> points() {
        var shown = new ArrayList<SplicePoint>();
        var state = getBlockState();
        if(!(state.getBlock() instanceof ControlsCabinetBlock block))
            return shown;
        for(int terminal : CabinetLayout.points(sections)) {
            if(terminal < RELAY_BASE)
                continue;   // the cabinet's old Line and Neutral: the supply's own terminals took their place
            int busSlot = CabinetLayout.busSlot(terminal);
            if(busSlot >= 0) {
                var module = rail[busSlot];
                if(module != null && module.onBus())
                    shown.add(new SplicePoint(terminal, Lang.builder().translate("controls.device_terminal", slotTitle(busSlot), CabinetLayout.busPin(terminal) == 0 ? "IN" : "OUT")
                            .style(ChatFormatting.DARK_AQUA).component(), CabinetLayout.BUS_RGB));
                continue;
            }
            int relaySlot = CabinetLayout.relaySlot(terminal);
            if(relaySlot >= 0 && rail[relaySlot] != ControlModule.RELAY)
                continue;
            int lampCell = CabinetLayout.cellOfLamp(terminal);
            if(lampCell >= 0) {
                var device = panel[lampCell];
                if(device != null && hasLamp(device) && backlight[lampCell] == MANUAL)
                    shown.add(new SplicePoint(terminal, Lang.builder().translate("controls.device_terminal", "D" + (lampCell + 1), "X" + (CabinetLayout.lampPin(terminal) + 1)).style(ChatFormatting.YELLOW).component(), 0xF0D060));
                continue;
            }
            int cell = CabinetLayout.cellOfTerminal(terminal);
            if(cell >= 0) {
                var device = panel[cell];
                var label = device == null || wire[cell] != MANUAL ? null : cellPinLabel(device, CabinetLayout.cellPin(terminal));
                if(label != null)
                    shown.add(new SplicePoint(terminal, Lang.builder().translate("controls.device_terminal", "D" + (cell + 1), label).style(ChatFormatting.LIGHT_PURPLE).component(), 0xD080E0));
                continue;
            }
            int channel = CabinetLayout.ioChannel(terminal);
            if(channel >= 0) {
                int slot = channel / CHANNELS, ch = channel % CHANNELS;
                var module = rail[slot];
                if(module == null) {
                    if(isTail(slot)) {
                        var label = controlPinLabel(ch);
                        if(label != null)
                            shown.add(new SplicePoint(terminal, Lang.builder().translate("controls.device_terminal", "Drive " + slot, label).style(ChatFormatting.AQUA).component(), controlPinColor(ch)));
                    }
                    continue;
                }
                if((module == ControlModule.DIGITAL_IN || module == ControlModule.DIGITAL_OUT) && channelWired(channel))
                    continue;
                var name = relayTerminalName(slot, ch);
                if(name != null)
                    shown.add(new SplicePoint(terminal, name, relayTerminalColor(module, ch)));
                continue;
            }
            int analog = CabinetLayout.aiIndex(terminal);
            if(analog >= 0) {
                int slot = analog / ANALOG_CHANNELS, ch = analog % ANALOG_CHANNELS;
                var module = rail[slot];
                if(module == null || (module == ControlModule.ANALOG_IN && channelWired(slot * CHANNELS + ch)))
                    continue;
                var label = analogTerminalLabel(slot, ch);
                if(label != null)
                    shown.add(new SplicePoint(terminal, Lang.builder().translate("controls.device_terminal", module.isRelayDevice() ? tagOf(slot) : "Slot " + (slot + 1), label)
                            .style(module == ControlModule.VOLTAGE_MONITOR ? ChatFormatting.GREEN : ChatFormatting.GOLD).component(), analogTerminalColor(module, ch)));
                continue;
            }
            var placement = block.terminal(state, terminal);
            Component name = placement instanceof IDecoratedTerminal decorated && decorated.getName() != null
                    ? decorated.getName() : Component.literal("#" + terminal);
            int rgb = placement instanceof IDecoratedTerminal decorated ? decorated.getColor() : 0xAAAAAA;
            shown.add(new SplicePoint(terminal, name, rgb));
        }
        return shown;
    }

    /** K3, CR2, TR1, VM4: the tag a relay device in that slot answers to, by the slot's ID. */
    public String tagOf(int slot) {
        var module = slot >= 0 && slot < MAX_RAIL ? rail[slot] : null;
        return module == null ? "" : module.prefix() + stationId(slot);
    }

    /** How a slot's module is named on its terminals: its tag, or "PLC 3", "Drive 4", "PSU 1", "Slot 2". */
    private String slotTitle(int slot) {
        var module = rail[slot];
        return module.isRelayDevice() ? tagOf(slot) : module == ControlModule.DRIVE ? "Drive " + (slot + 1) : module == ControlModule.VFD ? "VFD " + (slot + 1) : module == ControlModule.POWER_SUPPLY ? "PSU " + (slot + 1) : module == ControlModule.PLC ? "PLC " + (slot + 1) : "Slot " + (slot + 1);
    }

    // ---- IDs and the bus wire ----

    /** A module's ID, the number in its tags (X3.1, K3, V3.RUN): its slot number unless set otherwise. */
    public int stationId(int slot) {
        return slot < 0 || slot >= MAX_RAIL ? 0 : stationId[slot] > 0 ? stationId[slot] : slot + 1;
    }

    /** Server side, from the screen: a module's ID, 1 to 99. Every program and rung is compiled again, since the names moved. */
    public void setStationId(int slot, int id) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] == null)
            return;
        id = Math.max(1, Math.min(99, id));
        stationId[slot] = id == slot + 1 ? 0 : id;
        recompileRungs();
        for(var p : plcs.values())
            p.compiled = false;
        dirty = true;
        syncTimer = 2;
        setChanged();
    }

    /** The family of tags a module answers to by ID, so two modules clash only when both would answer the same name. */
    private static String idFamily(ControlModule module) {
        return switch(module) {
            case DIGITAL_IN, VFD, DRIVE -> "X";
            case DIGITAL_OUT -> "Y";
            case RELAY -> "R";
            case ANALOG_IN -> "AI";
            case ANALOG_OUT -> "AO";
            default -> module.prefix();
        };
    }

    /** Another slot whose module answers to the same tags as this one's, the lower slot winning, or -1. */
    public int idClash(int slot) {
        var module = slot >= 0 && slot < MAX_RAIL ? rail[slot] : null;
        if(module == null || idFamily(module).isEmpty())
            return -1;
        for(int other = 0; other < MAX_RAIL; ++other)
            if(other != slot && rail[other] != null && idFamily(rail[other]).equals(idFamily(module)) && stationId(other) == stationId(slot))
                return other;
        return -1;
    }

    private static int busFind(int[] parent, int i) {
        while(parent[i] != i)
            i = parent[i] = parent[parent[i]];
        return i;
    }

    /** Groups the slots by the splices between their IN and OUT terminals. */
    private void computeBus() {
        busDirty = false;
        busWired = false;
        var parent = new int[MAX_RAIL];
        for(int i = 0; i < MAX_RAIL; ++i)
            parent[i] = i;
        var splices = splices();
        if(splices != null)
            for(var s : splices.list()) {
                int a = CabinetLayout.busSlot(s[0]), b = CabinetLayout.busSlot(s[1]);
                if(a < 0 && b < 0)
                    continue;
                busWired = true;
                if(a >= 0 && b >= 0)
                    parent[busFind(parent, a)] = busFind(parent, b);
            }
        for(int i = 0; i < MAX_RAIL; ++i)
            busGroup[i] = busFind(parent, i);
    }

    /** Whether any bus wire is spliced in the cabinet; until one is, every PLC runs every module. */
    public boolean busWired() {
        if(busDirty)
            computeBus();
        return busWired;
    }

    /**
     * Whether the PLC in one slot runs the module in another: anyone (-1) and a module off the
     * bus (a contactor, a relay, a monitor) always; a bus module while no bus wire is spliced
     * anywhere, else only when its IN or OUT chains to the PLC's.
     */
    public boolean busSees(int plc, int slot) {
        if(plc < 0 || slot < 0 || slot >= MAX_RAIL || rail[slot] == null || !rail[slot].onBus())
            return true;
        if(busDirty)
            computeBus();
        return !busWired || busGroup[plc] == busGroup[slot];
    }

    /** How many bus modules a PLC in that slot runs. */
    public int busCount(int plc) {
        int n = 0;
        for(int slot = 0; slot < MAX_RAIL; ++slot)
            if(slot != plc && rail[slot] != null && rail[slot].onBus() && busSees(plc, slot))
                ++n;
        return n;
    }

    /** The lowest slot whose module is of that kind, answers to that ID and is on that PLC's bus (-1 for anyone), or -1. */
    private int slotWithId(int id, java.util.function.Predicate<ControlModule> kind, int plc) {
        for(int slot = 0; slot < MAX_RAIL; ++slot)
            if(rail[slot] != null && kind.test(rail[slot]) && stationId(slot) == id && busSees(plc, slot))
                return slot;
        return -1;
    }

    /** The slot an X, Y or R tag with that ID names for that PLC, or -1. */
    private int ioSlot(char kind, int id, int plc) {
        return switch(kind) {
            case 'X' -> slotWithId(id, m -> m == ControlModule.DIGITAL_IN || m.commandsDrive(), plc);
            case 'Y' -> slotWithId(id, m -> m == ControlModule.DIGITAL_OUT, plc);
            case 'R' -> slotWithId(id, m -> m == ControlModule.RELAY, plc);
            default -> -1;
        };
    }

    /** Whether that PLC has a module of that kind on its bus. */
    private boolean seesAny(ControlModule module, int plc) {
        for(int slot = 0; slot < MAX_RAIL; ++slot)
            if(rail[slot] == module && busSees(plc, slot))
                return true;
        return false;
    }

    /**
     * What a module's I/O terminal is: the supply's L, N, + and -; an I/O module's channel
     * numbers; the PLC's + and -; a contactor's L1..L4 in and T1..T4 out; a control relay's
     * 13-14, 23-24 (NO) and 31-32, 41-42 (NC); a timer's 15-18 and 25-26; a monitor's 11-14 and
     * 21-22; a drive's lines and motor; null for a terminal the module does not use.
     */
    @Nullable
    public Component relayTerminalName(int slot, int channel) {
        var module = rail[slot];
        if(module == null)
            return null;
        String label = switch(module) {
            case POWER_SUPPLY -> channel == 0 ? "L" : channel == 1 ? "N" : channel == SLOT_CONTACTS ? "+" : channel == SLOT_CONTACTS + 1 ? "-" : null;
            case VFD -> controlPinLabel(channel);
            case DIGITAL_IN, DIGITAL_OUT -> String.valueOf(channel + 1);
            case ANALOG_IN, ANALOG_OUT -> channel == 0 ? "COM" : null;
            case PLC -> channel == 0 ? "+" : channel == 1 ? "-" : null;
            case CONTACTOR -> channel < poles[slot] ? "L" + (channel + 1) : channel >= SLOT_CONTACTS && channel < SLOT_CONTACTS + poles[slot] ? "T" + (channel - SLOT_CONTACTS + 1) : null;
            case CONTROL_RELAY -> new String[] {"13", "14", "23", "24", "31", "32", "41", "42"}[channel];
            case TIMER_RELAY -> channel < 4 ? new String[] {"15", "18", "25", "26"}[channel] : null;
            case VOLTAGE_MONITOR -> channel < 4 ? new String[] {"11", "14", "21", "22"}[channel] : null;
            case DRIVE -> driveTerminalLabel(slot, channel);
            default -> null;
        };
        if(label == null)
            return null;
        var tag = slotTitle(slot);
        var style = module == ControlModule.CONTACTOR || module == ControlModule.DRIVE || module == ControlModule.POWER_SUPPLY ? ChatFormatting.RED
                : module == ControlModule.DIGITAL_IN || module == ControlModule.DIGITAL_OUT ? ChatFormatting.AQUA : ChatFormatting.YELLOW;
        return Lang.builder().translate("controls.device_terminal", tag, label).style(style).component();
    }

    /** What a module's analog terminal is: an input module's COM, an analog in or out module's channels, a coil's A1 and A2 and a contactor's auxiliary 13-14, a monitor's L1, L2, L3 and N. */
    @Nullable
    public String analogTerminalLabel(int slot, int channel) {
        var module = rail[slot];
        if(module == null)
            return null;
        return switch(module) {
            case DIGITAL_IN -> channel == 0 ? "COM" : null;
            case ANALOG_IN, ANALOG_OUT -> String.valueOf(channel + 1);
            case CONTACTOR -> new String[] {"A1", "A2", "13", "14"}[channel];
            case CONTROL_RELAY, TIMER_RELAY -> channel < 2 ? "A" + (channel + 1) : null;
            case VOLTAGE_MONITOR -> channel < 3 ? "L" + (channel + 1) : "N";
            default -> null;
        };
    }

    private int analogTerminalColor(ControlModule module, int channel) {
        return switch(module) {
            case VOLTAGE_MONITOR -> channel < 3 ? ConductorColors.hotRgb(channel) : ConductorColors.neutralRgb();
            case DIGITAL_IN -> ConductorColors.neutralRgb();
            case ANALOG_IN -> 0x90E0A0;
            case ANALOG_OUT -> 0xE08888;
            default -> channel < 2 ? 0xE0A030 : 0xF0E060;
        };
    }

    /** A drive module's terminals: L1, L2, L3 in and U, V, W out on three phases; L+, L- in and M+, M- out on DC. */
    @Nullable
    public String driveTerminalLabel(int slot, int channel) {
        boolean ac = driveAlternating(slot);
        if(channel < SLOT_CONTACTS)
            return ac ? channel < 3 ? "L" + (channel + 1) : null : channel == 0 ? "L+" : channel == 1 ? "L-" : null;
        int k = channel - SLOT_CONTACTS;
        return ac ? k < 3 ? new String[] {"U", "V", "W"}[k] : null : k == 0 ? "M+" : k == 1 ? "M-" : null;
    }

    private static int controlPinColor(int channel) {
        return channel == CTL_P24 ? 0xE04040 : channel == CTL_P10 ? 0xE08040 : channel == CTL_COM ? 0x202020 : channel == CTL_AI ? 0x90E0A0 : 0x70C8F0;
    }

    private int relayTerminalColor(ControlModule module, int channel) {
        if(module == ControlModule.VFD)
            return controlPinColor(channel);
        if(module == ControlModule.POWER_SUPPLY)
            return channel == 0 ? ConductorColors.hotRgb(0) : channel == 1 ? ConductorColors.neutralRgb() : channel == SLOT_CONTACTS ? 0xE04040 : 0x202020;
        if(module == ControlModule.PLC)
            return channel == 0 ? 0xE04040 : 0x202020;
        if(module == ControlModule.DIGITAL_IN || module == ControlModule.DIGITAL_OUT)
            return 0x70C8F0;
        if(module == ControlModule.ANALOG_IN)
            return ConductorColors.neutralRgb();
        if(module == ControlModule.CONTACTOR || module == ControlModule.DRIVE)
            return ConductorColors.hotRgb(channel % SLOT_CONTACTS);
        return channel < 2 || (module == ControlModule.CONTROL_RELAY && channel < 4) ? 0xF0E060 : 0xE0A030;
    }

    /** Whether a door device is wired to that channel index (a selector takes the next channel too). */
    private boolean channelWired(int channel) {
        for(int cell = 0; cell < MAX_CELLS; ++cell) {
            if(panel[cell] == null || wire[cell] < 0)
                continue;
            if(wire[cell] == channel)
                return true;
            if(panel[cell] == PanelDevice.SELECTOR && wire[cell] + 1 == channel && wire[cell] % CHANNELS < CHANNELS - 1)
                return true;
        }
        return false;
    }

    @Override
    public ConduitSize maxConduit() {
        return ConduitSize.ONE;
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    // ---- circuit ----

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(CabinetLayout.TERMINAL_COUNT);
        splices().buildCircuit(builder);
        var modules = rail == null ? new ControlModule[MAX_RAIL] : rail;
        // The power supply: Line and Neutral on its top terminals, the regulated DC bus on its bottom
        // ones (the bus's - bonded to N), feeding the backplane the I/O modules run on. The first on the rail is the one.
        IElectricNode control = null, controlNeg = null;
        sense = null;
        psuLoad = null;
        psuCoupling = null;
        busSense = null;
        if(plcs != null)   // the first build runs from the superclass constructor, before the fields are set
            for(var p : plcs.values())
                p.sense = null;
        busDirty = true;
        psuSlot = -1;
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            if(modules[slot] != ControlModule.POWER_SUPPLY)
                continue;
            psuSlot = slot;
            var l = builder.terminalNode(CabinetLayout.ioTerminal(slot, 0));
            var n = builder.terminalNode(CabinetLayout.ioTerminal(slot, 1));
            control = builder.terminalNode(CabinetLayout.ioTerminal(slot, SLOT_CONTACTS));
            controlNeg = builder.terminalNode(CabinetLayout.ioTerminal(slot, SLOT_CONTACTS + 1));
            sense = builder.connect(SENSE, l, n);
            psuLoad = builder.connect(OPEN, l, n);
            float ratio = psuVolts[slot] / LINE_VOLTS;
            psuCoupling = builder.couple(ratio, CONTROL_WINDING, l, n, control, controlNeg);
            appliedPsuRatio = ratio;
            busSense = builder.connect(SENSE, control, controlNeg);
            builder.connect(BOND, controlNeg, n);
            break;
        }
        // Only a fitted module puts wires in the circuit: a slot's contacts, channel senses and
        // output contacts exist while its module does, and the circuit is rebuilt when the rail
        // changes. (Wiring every possible slot made some four hundred wires, and the client's
        // network builder froze the game over them.) The rail is still null from the constructor.
        contacts = new SwitchedWire[MAX_RAIL * RELAY_CHANNELS];
        ioSense = new ElectricWire[MAX_RAIL * CHANNELS];
        ioOut = new SwitchedWire[MAX_RAIL * CHANNELS];
        ioReading = new AcReadings.Filter[MAX_RAIL * CHANNELS];
        aiSense = new ElectricWire[MAX_RAIL * ANALOG_CHANNELS];
        aiReading = new AcReadings.Filter[MAX_RAIL * ANALOG_CHANNELS];
        slotContacts = new SwitchedWire[MAX_RAIL * SLOT_CONTACTS];
        poleReading = new AcReadings.Filter[MAX_RAIL * SLOT_CONTACTS];
        vmSense = new ElectricWire[MAX_RAIL * 3];
        vmReading = new AcReadings.Filter[MAX_RAIL * 3];
        vmSenseLL = new ElectricWire[MAX_RAIL * 3];
        vmReadingLL = new AcReadings.Filter[MAX_RAIL * 3];
        coilWires = new ElectricWire[MAX_RAIL];
        coilReading = new AcReadings.Filter[MAX_RAIL];
        auxContacts = new SwitchedWire[MAX_RAIL];
        cellSwitch = new SwitchedWire[MAX_CELLS * 2];
        cellLoad = new ElectricWire[MAX_CELLS];
        cellReading = new AcReadings.Filter[MAX_CELLS];
        lampLoad = new ElectricWire[MAX_CELLS];
        lampReading = new AcReadings.Filter[MAX_CELLS];
        cellPot = new ElectricWire[MAX_CELLS * 2];
        if(appliedDial != null)   // null on the first build, which runs from the superclass constructor before field initialisers
            Arrays.fill(appliedDial, -1);
        ctlRef24 = new org.patryk3211.powergrid.electricity.sim.node.TransformerCoupling[MAX_RAIL];
        ctlRef10 = new org.patryk3211.powergrid.electricity.sim.node.TransformerCoupling[MAX_RAIL];
        ctlInSense = new ElectricWire[MAX_RAIL];
        ctlInReading = new AcReadings.Filter[MAX_RAIL];
        ctlSense = new ElectricWire[MAX_RAIL * 4];
        ctlReading = new AcReadings.Filter[MAX_RAIL * 4];
        driveCores = new DriveCore[MAX_RAIL];
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            var module = modules[slot];
            if(module == ControlModule.DRIVE) {
                // Lines in on the first slot's top terminals, the motor out on its bottom ones.
                var in = new IElectricNode[3];
                var out = new IElectricNode[3];
                for(int k = 0; k < 3; ++k) {
                    in[k] = builder.terminalNode(CabinetLayout.ioTerminal(slot, k));
                    out[k] = builder.terminalNode(CabinetLayout.ioTerminal(slot, SLOT_CONTACTS + k));
                }
                driveCores[slot] = ForkHooks.get().buildDriveCore(builder, in, out);
                if(driveCores[slot] == null)
                    driveCores[slot] = new DcDriveCore(builder, in[0], in[1], out[0], out[1]);
                // Its control pins on its second slot: +24 and +10 made from its own line input, so a dead drive has dead controls.
                int tail = slot + 1;
                var com = builder.terminalNode(CabinetLayout.ioTerminal(tail, CTL_COM));
                ctlInSense[slot] = builder.connect(SENSE, in[0], in[1]);
                ctlInReading[slot] = new AcReadings.Filter();
                ctlRef24[slot] = builder.couple(24 / LINE_VOLTS, CONTROL_WINDING, in[0], in[1], builder.terminalNode(CabinetLayout.ioTerminal(tail, CTL_P24)), com);
                ctlRef10[slot] = builder.couple(SPEED_REF / LINE_VOLTS, CONTROL_WINDING, in[0], in[1], builder.terminalNode(CabinetLayout.ioTerminal(tail, CTL_P10)), com);
                ctlApplied24[slot] = 24 / LINE_VOLTS;
                ctlApplied10[slot] = SPEED_REF / LINE_VOLTS;
                builder.connect(BOND, com, in[1]);
                controlSenses(builder, slot, tail, com);
            } else if(module == ControlModule.VFD) {
                // The same seven pins, fed from the cabinet's bus.
                var com = builder.terminalNode(CabinetLayout.ioTerminal(slot, CTL_COM));
                if(control != null) {
                    builder.connect(0.01f, control, builder.terminalNode(CabinetLayout.ioTerminal(slot, CTL_P24)));
                    builder.connect(0.01f, controlNeg, com);
                    ctlRef10[slot] = builder.couple(SPEED_REF / 24, CONTROL_WINDING, control, controlNeg, builder.terminalNode(CabinetLayout.ioTerminal(slot, CTL_P10)), com);
                    ctlApplied10[slot] = SPEED_REF / 24;
                }
                controlSenses(builder, slot, slot, com);
            } else if(module == ControlModule.CONTACTOR) {
                // Pole p runs from L(p + 1) on channel p to T(p + 1) on channel 4 + p.
                for(int p = 0; p < Math.max(1, Math.min(SLOT_CONTACTS, poles[slot])); ++p) {
                    slotContacts[slot * SLOT_CONTACTS + p] = builder.connectSwitch(resistance("contact"),
                            builder.terminalNode(CabinetLayout.ioTerminal(slot, p)), builder.terminalNode(CabinetLayout.ioTerminal(slot, SLOT_CONTACTS + p)), false);
                    poleReading[slot * SLOT_CONTACTS + p] = new AcReadings.Filter();
                }
            } else if(module == ControlModule.CONTROL_RELAY || module == ControlModule.TIMER_RELAY || module == ControlModule.VOLTAGE_MONITOR) {
                // Contact k is the pair of channels 2k and 2k + 1; the NC ones start closed.
                int count = module == ControlModule.CONTROL_RELAY ? 4 : 2;
                for(int k = 0; k < count; ++k)
                    slotContacts[slot * SLOT_CONTACTS + k] = builder.connectSwitch(resistance("contact"),
                            builder.terminalNode(CabinetLayout.ioTerminal(slot, 2 * k)), builder.terminalNode(CabinetLayout.ioTerminal(slot, 2 * k + 1)), !contactClosesWhenOn(module, k));
                if(module == ControlModule.VOLTAGE_MONITOR) {
                    // Each phase against the N terminal, and line to line between them; the mode picks which is read.
                    var n = builder.terminalNode(CabinetLayout.aiTerminal(slot, 3));
                    for(int ph = 0; ph < 3; ++ph) {
                        vmSense[slot * 3 + ph] = ForkHooks.get().phaseSense(builder, SENSE, builder.terminalNode(CabinetLayout.aiTerminal(slot, ph)), n);
                        vmReading[slot * 3 + ph] = new AcReadings.Filter();
                        vmSenseLL[slot * 3 + ph] = builder.connect(SENSE, builder.terminalNode(CabinetLayout.aiTerminal(slot, ph)), builder.terminalNode(CabinetLayout.aiTerminal(slot, (ph + 1) % 3)));
                        vmReadingLL[slot * 3 + ph] = new AcReadings.Filter();
                    }
                }
            } else if(module == ControlModule.RELAY) {
                for(int ch = 0; ch < RELAY_CHANNELS; ++ch) {
                    contacts[slot * RELAY_CHANNELS + ch] = builder.connectSwitch(resistance("contact"),
                            builder.terminalNode(CabinetLayout.relayTerminal(slot, ch, 0)), builder.terminalNode(CabinetLayout.relayTerminal(slot, ch, 1)), false);
                }
            } else if(module == ControlModule.DIGITAL_IN) {
                // Inputs read against the module's own COM, its first analog terminal.
                var com = builder.terminalNode(CabinetLayout.aiTerminal(slot, 0));
                for(int ch = 0; ch < CHANNELS; ++ch) {
                    int i = slot * CHANNELS + ch;
                    ioSense[i] = builder.connect(SENSE, builder.terminalNode(CabinetLayout.ioTerminal(slot, ch)), com);
                    ioReading[i] = new AcReadings.Filter();
                }
            } else if(module == ControlModule.DIGITAL_OUT) {
                if(control != null)
                    for(int ch = 0; ch < CHANNELS; ++ch)
                        ioOut[slot * CHANNELS + ch] = builder.connectSwitch(resistance("contact"), control, builder.terminalNode(CabinetLayout.ioTerminal(slot, ch)), false);
            } else if(module == ControlModule.ANALOG_IN) {
                var com = builder.terminalNode(CabinetLayout.ioTerminal(slot, 0));
                for(int ch = 0; ch < ANALOG_CHANNELS; ++ch) {
                    int i = slot * ANALOG_CHANNELS + ch;
                    aiSense[i] = builder.connect(SENSE, builder.terminalNode(CabinetLayout.aiTerminal(slot, ch)), com);
                    aiReading[i] = new AcReadings.Filter();
                }
            } else if(module == ControlModule.ANALOG_OUT) {
                // Each channel a voltage source against the module's COM, holding the value the PLC
                // wrote as volts within the control bus's 24, and nothing while the bus is dead: a
                // number leaves the cabinet into another cabinet's analog input or a meter.
                var com = builder.terminalNode(CabinetLayout.ioTerminal(slot, 0));
                for(int ch = 0; ch < ANALOG_CHANNELS; ++ch) {
                    int i = slot * ANALOG_CHANNELS + ch;
                    var source = new ProvidedVoltageSourceCoupling(builder.terminalNode(CabinetLayout.aiTerminal(slot, ch)), com, 1f);
                    source.setVoltageProvider(() -> powered ? Mth.clamp(analogOut[i], -24f, 24f) : 0f);
                    builder.add(source);
                }
            } else if(module == ControlModule.PLC) {
                var p = plc(slot);
                p.sense = builder.connect(SENSE, builder.terminalNode(CabinetLayout.ioTerminal(slot, 0)), builder.terminalNode(CabinetLayout.ioTerminal(slot, 1)));
                p.reading = new AcReadings.Filter();
            }
            if(module != null && module.hasRung()) {
                // The coil as a load across A1 and A2, the slot's first two analog terminals; a contactor's auxiliary 13-14 on the next two.
                coilWires[slot] = builder.connect(coils[slot].ohms(module == ControlModule.CONTACTOR),
                        builder.terminalNode(CabinetLayout.aiTerminal(slot, 0)), builder.terminalNode(CabinetLayout.aiTerminal(slot, 1)));
                coilReading[slot] = new AcReadings.Filter();
                if(module == ControlModule.CONTACTOR)
                    auxContacts[slot] = builder.connectSwitch(resistance("contact"),
                            builder.terminalNode(CabinetLayout.aiTerminal(slot, 2)), builder.terminalNode(CabinetLayout.aiTerminal(slot, 3)), false);
            }
        }
        // Door devices wired by hand: contacts and lamps on the cells' own terminals.
        var cells = panel == null ? new PanelDevice[MAX_CELLS] : panel;
        for(int cell = 0; cell < MAX_CELLS; ++cell) {
            var device = cells[cell];
            if(device != null && hasLamp(device) && backlight[cell] == MANUAL) {
                lampLoad[cell] = builder.connect(INDICATOR_OHMS, builder.terminalNode(CabinetLayout.lampTerminal(cell, 0)), builder.terminalNode(CabinetLayout.lampTerminal(cell, 1)));
                lampReading[cell] = new AcReadings.Filter();
            }
            if(device == null || wire[cell] != MANUAL)
                continue;
            var t0 = builder.terminalNode(CabinetLayout.cellTerminal(cell, 0));
            var t1 = builder.terminalNode(CabinetLayout.cellTerminal(cell, 1));
            switch(device) {
                case E_STOP -> cellSwitch[cell * 2] = builder.connectSwitch(resistance("contact"), t0, t1, true);
                case TOGGLE, MOMENTARY, UP, DOWN, KEY -> cellSwitch[cell * 2] = builder.connectSwitch(resistance("contact"), t0, t1, false);
                case SELECTOR, ROTARY -> {
                    cellSwitch[cell * 2] = builder.connectSwitch(resistance("contact"), t0, t1, false);
                    cellSwitch[cell * 2 + 1] = builder.connectSwitch(resistance("contact"), t0, builder.terminalNode(CabinetLayout.cellTerminal(cell, 2)), false);
                }
                case LED, BUZZER, HOOTER -> {
                    cellLoad[cell] = builder.connect(INDICATOR_OHMS, t0, t1);
                    cellReading[cell] = new AcReadings.Filter();
                }
                case DISPLAY, GAUGE, BAR_GAUGE -> {
                    // A voltmeter across + and -: it shows the volts, scaled so its full scale is 10 V.
                    cellLoad[cell] = builder.connect(SENSE, t0, t1);
                    cellReading[cell] = new AcReadings.Filter();
                }
                case DIAL, SLIDER, KNOB -> {
                    // A potentiometer: + to W and W to - share ten kilohms as the knob is turned.
                    float p = Math.max(0, Math.min(100, dial[cell])) / 100f;
                    cellPot[cell * 2] = builder.connect(Math.max(1, POT_OHMS * (1 - p)), t0, t1);
                    cellPot[cell * 2 + 1] = builder.connect(Math.max(1, POT_OHMS * p), t1, builder.terminalNode(CabinetLayout.cellTerminal(cell, 2)));
                    appliedDial[cell] = dial[cell];
                }
                default -> {}
            }
        }
        reading = new AcReadings.Filter();
        appliedLoad = OPEN;
    }

    /** The senses of a drive's or VFD module's control inputs, DI1 to DI3 and AI, each against its COM. */
    private void controlSenses(CircuitBuilder builder, int slot, int pinSlot, IElectricNode com) {
        int[] pins = {CTL_DI1, CTL_DI2, CTL_DI3, CTL_AI};
        for(int k = 0; k < 4; ++k) {
            ctlSense[slot * 4 + k] = builder.connect(SENSE, builder.terminalNode(CabinetLayout.ioTerminal(pinSlot, pins[k])), com);
            ctlReading[slot * 4 + k] = new AcReadings.Filter();
        }
    }

    /** What a drive's or VFD module's control pin is, by channel: +24, DI1, DI2, DI3 above; +10, AI, COM below. */
    @Nullable
    public static String controlPinLabel(int channel) {
        return switch(channel) {
            case CTL_P24 -> "+24";
            case CTL_DI1 -> "DI1";
            case CTL_DI2 -> "DI2";
            case CTL_DI3 -> "DI3";
            case CTL_P10 -> "+10";
            case CTL_AI -> "AI";
            case CTL_COM -> "COM";
            default -> null;
        };
    }

    /** What a door cell's own terminal is for the device in it, wired by hand: 1 and 2 of a contact (C, L, R of a selector), A1 and A2 of a lamp; null for a pin it has not got. */
    @Nullable
    public static String cellPinLabel(PanelDevice device, int pin) {
        return switch(device) {
            case E_STOP, TOGGLE, MOMENTARY, UP, DOWN, KEY -> pin < 2 ? String.valueOf(pin + 1) : null;
            case SELECTOR -> new String[] {"C", "L", "R"}[pin];
            case ROTARY -> new String[] {"C", "1", "2"}[pin];
            case LED, BUZZER, HOOTER -> pin < 2 ? "A" + (pin + 1) : null;
            case DIAL, SLIDER, KNOB -> new String[] {"+", "W", "-"}[pin];
            case DISPLAY, GAUGE, BAR_GAUGE -> pin == 0 ? "+" : pin == 1 ? "-" : null;
            default -> null;
        };
    }

    /** Whether a device may be wired by hand onto its cell's terminals: everything but the clock; a display may take an analog output channel instead. */
    public static boolean canWireManually(PanelDevice device) {
        return device != PanelDevice.CLOCK;
    }

    // ---- device settings ----

    public static final int ROTARY_MOMENTARY = 16;
    private static final int[] GAUGE_SCALES = {10, 100, 1000, 10000};

    public static int rotaryPositions(int config) {
        int n = config & 15;
        return n < 2 ? 3 : Math.min(8, n);
    }

    public static boolean rotaryMomentary(int config) {
        return (config & ROTARY_MOMENTARY) != 0;
    }

    public static int gaugeFullScale(int config) {
        return GAUGE_SCALES[Math.floorMod(config, GAUGE_SCALES.length)];
    }

    public static int defaultConfig(PanelDevice device) {
        return switch(device) {
            case ROTARY -> 3;
            case GAUGE, BAR_GAUGE -> 1;
            default -> 0;
        };
    }

    /** The positions of a cell's switch: 3 for a selector, a rotary switch's setting, 2 otherwise. */
    public static int positionsOf(PanelDevice device, int config) {
        return device == PanelDevice.ROTARY ? rotaryPositions(config) : device == PanelDevice.SELECTOR ? 3 : 2;
    }

    /** What a wrench on a device says: the rotary switch's positions and spring, the hooter's tone, the gauge's full scale. */
    public static Component configText(PanelDevice device, int config) {
        return switch(device) {
            case ROTARY -> Lang.builder().translate("message.controls.rotary_set", rotaryPositions(config),
                    Lang.builder().translate(rotaryMomentary(config) ? "gui.controls.spring_return" : "gui.controls.latching").component()).component();
            case HOOTER -> Lang.builder().translate("message.controls.hooter_set", (config & 3) + 1).component();
            case GAUGE, BAR_GAUGE -> Lang.builder().translate("message.controls.gauge_set", gaugeFullScale(config)).component();
            case DISPLAY -> Lang.builder().translate("message.controls.display_set", gaugeFullScale(config)).component();
            default -> Component.empty();
        };
    }

    /** The next setting after a wrench: positions 2 to 8 round (sneaking flips the spring return), tone 1 to 4, full scale 10 to 10000. */
    public static int nextConfig(PanelDevice device, int config, boolean sneaking) {
        return switch(device) {
            case ROTARY -> sneaking ? config ^ ROTARY_MOMENTARY : (config & ~15) | (rotaryPositions(config) >= 8 ? 2 : rotaryPositions(config) + 1);
            case HOOTER -> (config + 1) & 3;
            case GAUGE, BAR_GAUGE, DISPLAY -> Math.floorMod(config + 1, GAUGE_SCALES.length);
            default -> config;
        };
    }

    /** The hooter's sound this tick, for a tone: two pitches a warble apart. */
    public static void hooterSound(net.minecraft.world.level.Level level, BlockPos at, int tone) {
        boolean alt = (level.getGameTime() / 8) % 2 == 0;
        switch(tone & 3) {
            case 0 -> level.playSound(null, at, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.BLOCKS, 0.8f, alt ? 0.8f : 1.0f);
            case 1 -> level.playSound(null, at, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, 0.7f, alt ? 0.6f : 0.9f);
            case 2 -> level.playSound(null, at, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.6f, alt ? 1.2f : 1.5f);
            default -> level.playSound(null, at, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.9f, alt ? 0.5f : 0.55f);
        }
    }

    public int configOf(int cell) {
        return cell >= 0 && cell < MAX_CELLS ? config[cell] : 0;
    }

    // ---- the door's layout ----

    /** Where a section's frame sits relative to the head's, in 16ths: below for a cabinet, to the viewer's right for a desk. */
    private Vec3 sectionOffset(int section) {
        return getBlockState().getBlock() instanceof ControlsCabinetBlock block ? block.sectionOffset(section) : new Vec3(0, -16.0 * section, 0);
    }

    /** The grid spot a cell had before doors were free: three columns by two rows a section. */
    public Vec3 defaultCellPos(int cell) {
        var c = ControlsCabinetBlock.cellCenter(cell % ControlsCabinetBlock.CELLS);
        var off = sectionOffset(Math.min(sections - 1, cell / ControlsCabinetBlock.CELLS));
        return new Vec3(c.x + off.x, c.y + off.y, c.z);
    }

    // ---- free text on the face ----

    /** A line of lettering on the face: its centre in half-16ths of the north frame, a marker colour index, a size 0..2 and the words. */
    public record PlateText(int x, int y, int color, int size, String text) {
        public static final int MAX_LENGTH = 32;

        CompoundTag write() {
            var tag = new CompoundTag();
            tag.putInt("X", x);
            tag.putInt("Y", y);
            tag.putInt("C", color);
            tag.putInt("S", size);
            tag.putString("T", text);
            return tag;
        }

        static PlateText read(CompoundTag tag) {
            var text = tag.getString("T");
            return new PlateText(tag.getInt("X"), tag.getInt("Y"), tag.getInt("C"), Math.max(0, Math.min(2, tag.getInt("S"))),
                    text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) : text);
        }
    }

    public static final int MAX_TEXTS = 64;
    private final List<PlateText> texts = new ArrayList<>();
    /** The marker's other work in progress: a text picked up. */
    private int movingText = -1;

    public int textCount() {
        return texts.size();
    }

    public PlateText text(int i) {
        return texts.get(i);
    }

    public double textX(int i) {
        return texts.get(i).x / 2.0;
    }

    public double textY(int i) {
        return texts.get(i).y / 2.0;
    }

    public int textRgb(int i) {
        return MimicMarkerItem.COLORS[Math.floorMod(texts.get(i).color, MimicMarkerItem.COLORS.length)];
    }

    public int movingText() {
        return movingText;
    }

    /** Server side: lettering goes on the face at a point, from a name tag; a marker in the other hand gives it its colour. */
    public boolean addText(double x, double y, String text, int color, int size, Player player) {
        if(level == null || text == null || text.isBlank())
            return false;
        if(texts.size() >= MAX_TEXTS) {
            player.displayClientMessage(Lang.builder().translate("message.controls.texts_full", MAX_TEXTS).style(ChatFormatting.RED).component(), true);
            return false;
        }
        var words = text.strip();
        if(words.length() > PlateText.MAX_LENGTH)
            words = words.substring(0, PlateText.MAX_LENGTH);
        texts.add(new PlateText(half(clampTextX(x)), half(clampTextY(y)), color, size, words));
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6f, 1.4f);
        player.displayClientMessage(Lang.builder().translate("message.controls.text_added", words).style(ChatFormatting.GRAY).component(), true);
        notifyUpdate();
        return true;
    }

    /** Server side, from the layout screen: a text's words, colour and size; a blank takes it off. */
    public void setText(int i, String words, int color, int size) {
        if(i < 0 || i >= texts.size())
            return;
        if(words == null || words.isBlank()) {
            texts.remove(i);
            if(movingText == i)
                movingText = -1;
        } else {
            var old = texts.get(i);
            texts.set(i, new PlateText(old.x, old.y, color, Math.max(0, Math.min(2, size)), words.length() > PlateText.MAX_LENGTH ? words.substring(0, PlateText.MAX_LENGTH) : words));
        }
        notifyUpdate();
    }

    /** Server side, from the layout screen: a text moves. */
    public void moveText(int i, double x, double y) {
        if(i < 0 || i >= texts.size())
            return;
        var old = texts.get(i);
        texts.set(i, new PlateText(half(clampTextX(x)), half(clampTextY(y)), old.color, old.size, old.text));
        notifyUpdate();
    }

    /** Server side, from the layout screen: a mimic line between two points in half-16ths, in a marker colour. */
    public void addLine(int x1, int y1, int x2, int y2, int color) {
        if(mimicCount() >= MAX_MIMIC || (x1 == x2 && y1 == y2))
            return;
        var next = java.util.Arrays.copyOf(mimic, mimic.length + 5);
        next[mimic.length] = half(clampTextX(x1 / 2.0));
        next[mimic.length + 1] = half(clampTextY(y1 / 2.0));
        next[mimic.length + 2] = half(clampTextX(x2 / 2.0));
        next[mimic.length + 3] = half(clampTextY(y2 / 2.0));
        next[mimic.length + 4] = Math.floorMod(color, MimicMarkerItem.COLORS.length);
        mimic = next;
        notifyUpdate();
    }

    /** Server side, from the layout screen: the line with exactly these ends (either way round) comes off. */
    public void removeLineAt(int x1, int y1, int x2, int y2) {
        for(int i = mimicCount() - 1; i >= 0; --i) {
            int ax = mimic[i * 5], ay = mimic[i * 5 + 1], bx = mimic[i * 5 + 2], by = mimic[i * 5 + 3];
            if((ax == x1 && ay == y1 && bx == x2 && by == y2) || (ax == x2 && ay == y2 && bx == x1 && by == y1)) {
                var next = new int[mimic.length - 5];
                System.arraycopy(mimic, 0, next, 0, i * 5);
                System.arraycopy(mimic, i * 5 + 5, next, i * 5, mimic.length - i * 5 - 5);
                mimic = next;
                notifyUpdate();
                return;
            }
        }
    }

    public int mimicColorIndex(int i) {
        return Math.floorMod(mimic[i * 5 + 4], MimicMarkerItem.COLORS.length);
    }

    /** Server side, from the layout screen: a device item of that kind leaves the player's inventory and goes on the face. */
    public boolean placeFromInventory(PanelDevice device, double x, double y, Player player) {
        var inventory = player.getInventory();
        for(int i = 0; i < inventory.getContainerSize(); ++i) {
            var stack = inventory.getItem(i);
            if(PanelDevice.DeviceItem.of(stack) != device)
                continue;
            if(!installDeviceAt(device, x, y, player))
                return false;
            if(!player.isCreative())
                stack.shrink(1);
            return true;
        }
        player.displayClientMessage(Lang.builder().translate("message.controls.no_device_item", Lang.builder().translate("item.powergrid_modernized." + device.id()).component()).style(ChatFormatting.RED).component(), true);
        return false;
    }

    /** Server side, from the layout screen: a device moves. */
    public void moveDevice(int cell, double x, double y) {
        if(cell < 0 || cell >= MAX_CELLS || panel[cell] == null)
            return;
        cellX[cell] = half(clampX(x, scaleOf(cell)));
        cellY[cell] = half(clampY(y, scaleOf(cell)));
        if(movingCell == cell)
            movingCell = -1;
        notifyUpdate();
    }

    /** Quarter turns clockwise, as the viewer sees it, a device is drawn at: 0 to 3. */
    public int rotationOf(int cell) {
        return rot[cell] & 3;
    }

    /** The size a device is drawn at, an index into {@link #DEVICE_SCALES}. */
    public int sizeOf(int cell) {
        return Math.max(0, Math.min(DEVICE_SCALES.length - 1, size[cell]));
    }

    /** The factor a device is drawn at, from its size. */
    public double scaleOf(int cell) {
        return DEVICE_SCALES[sizeOf(cell)];
    }

    /** Server side, from the layout screen: a device turns to that many quarter turns clockwise. */
    public void setDeviceRotation(int cell, int quarterTurns) {
        if(cell < 0 || cell >= MAX_CELLS || panel[cell] == null)
            return;
        rot[cell] = Math.floorMod(quarterTurns, 4);
        notifyUpdate();
    }

    /** Server side, from the layout screen: a device takes a size, and moves in from the edge if it no longer fits there. */
    public void setDeviceSize(int cell, int index) {
        if(cell < 0 || cell >= MAX_CELLS || panel[cell] == null)
            return;
        size[cell] = Math.max(0, Math.min(DEVICE_SCALES.length - 1, index));
        cellX[cell] = half(clampX(cellX(cell), scaleOf(cell)));
        cellY[cell] = half(clampY(cellY(cell), scaleOf(cell)));
        notifyUpdate();
    }

    /**
     * Server side, from the layout screen: a layout copied off a console (see the screen for what
     * it holds) is laid over this one. The lettering and the lines replace what is here. Each
     * copied device goes to its copied place, turn and size: the device of that kind already on
     * the face in the same cell, else any device of that kind not yet placed, else one taken from
     * the player's inventory; a copied device the player has none of is left out, as is one whose
     * place is already under another device. A copied label or colour is kept on a device that is
     * fitted fresh, and on a moved device that had no label of its own.
     */
    public void pasteLayout(CompoundTag tag, Player player) {
        texts.clear();
        movingText = -1;
        var textList = tag.getList("Texts", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for(int i = 0; i < Math.min(textList.size(), MAX_TEXTS); ++i) {
            var t = PlateText.read(textList.getCompound(i));
            if(!t.text.isEmpty())
                texts.add(new PlateText(half(clampTextX(t.x / 2.0)), half(clampTextY(t.y / 2.0)), t.color, t.size, t.text));
        }
        var copied = tag.getIntArray("Mimic");
        int lines = Math.min(copied.length / 5, MAX_MIMIC);
        var next = new int[lines * 5];
        for(int i = 0; i < lines; ++i) {
            next[i * 5] = half(clampTextX(copied[i * 5] / 2.0));
            next[i * 5 + 1] = half(clampTextY(copied[i * 5 + 1] / 2.0));
            next[i * 5 + 2] = half(clampTextX(copied[i * 5 + 2] / 2.0));
            next[i * 5 + 3] = half(clampTextY(copied[i * 5 + 3] / 2.0));
            next[i * 5 + 4] = copied[i * 5 + 4];
        }
        mimic = next;
        lineX = Double.NaN;
        var taken = new boolean[MAX_CELLS];
        int moved = 0, fitted = 0, leftOut = 0;
        var devices = tag.getList("Devices", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for(int i = 0; i < devices.size(); ++i) {
            var c = devices.getCompound(i);
            var kind = PanelDevice.fromOrdinal(c.getInt("Kind"));
            if(kind == null)
                continue;
            double x = c.getInt("X") / 2.0, y = c.getInt("Y") / 2.0;
            int turn = c.getInt("Rot") & 3, sizeIndex = Math.max(0, Math.min(DEVICE_SCALES.length - 1, c.getInt("Size")));
            String label = c.getString("Label");
            int cell = -1, want = c.getInt("Cell");
            if(want >= 0 && want < cells() && !taken[want] && panel[want] == kind)
                cell = want;
            for(int k = 0; cell < 0 && k < cells(); ++k)
                if(!taken[k] && panel[k] == kind)
                    cell = k;
            if(cell >= 0) {
                taken[cell] = true;
                rot[cell] = turn;
                size[cell] = sizeIndex;
                cellX[cell] = half(clampX(x, scaleOf(cell)));
                cellY[cell] = half(clampY(y, scaleOf(cell)));
                if(labels[cell].isEmpty() && !label.isEmpty())
                    labels[cell] = label;
                if(movingCell == cell)
                    movingCell = -1;
                ++moved;
                continue;
            }
            int free = freeCell();
            if(free < 0 || cellAt(x, y) >= 0 || !holdsDeviceItem(player, kind)) {
                ++leftOut;
                continue;
            }
            if(!placeFromInventory(kind, x, y, player)) {
                ++leftOut;
                continue;
            }
            taken[free] = true;
            rot[free] = turn;
            size[free] = sizeIndex;
            cellX[free] = half(clampX(x, scaleOf(free)));
            cellY[free] = half(clampY(y, scaleOf(free)));
            if(!label.isEmpty())
                labels[free] = label;
            if(c.contains("Color"))
                color[free] = Math.floorMod(c.getInt("Color"), LED_COLORS.length);
            ++fitted;
        }
        dirty = true;
        syncTimer = 2;
        notifyUpdate();
        player.displayClientMessage(Lang.builder().translate("message.controls.layout_pasted", moved, fitted, leftOut).style(leftOut > 0 ? ChatFormatting.YELLOW : ChatFormatting.GRAY).component(), true);
    }

    /** Whether the player carries a device item of that kind. */
    private static boolean holdsDeviceItem(Player player, PanelDevice kind) {
        var inventory = player.getInventory();
        for(int i = 0; i < inventory.getContainerSize(); ++i)
            if(PanelDevice.DeviceItem.of(inventory.getItem(i)) == kind)
                return true;
        return false;
    }

    private double clampTextX(double x) {
        return Math.max(2.2 + sectionOffset(sections - 1).x, Math.min(13.8, x));
    }

    private double clampTextY(double y) {
        return Math.max(1.2 + sectionOffset(sections - 1).y, Math.min(14.8, y));
    }

    /** The text whose centre is nearest a point, within {@code reach} 16ths, or -1. */
    private int nearestText(double x, double y, double reach) {
        int best = -1;
        double bestD = reach * reach;
        for(int i = 0; i < texts.size(); ++i) {
            double dx = textX(i) - x, dy = textY(i) - y;
            double d = dx * dx + dy * dy;
            if(d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** A device's centre on the door, 16ths of the north frame; the extensions' cells have y below 1. */
    public double cellX(int cell) {
        return cellX[cell] / 2.0;
    }

    public double cellY(int cell) {
        return cellY[cell] / 2.0;
    }

    /** The door's inner bounds for a device centre: inside the frame, with room for the device at its size. */
    private double clampX(double x) {
        return clampX(x, 1);
    }

    private double clampX(double x, double scale) {
        return Math.max(2 + 1.6 * scale + sectionOffset(sections - 1).x, Math.min(14 - 1.6 * scale, x));
    }

    private double clampY(double y) {
        return clampY(y, 1);
    }

    private double clampY(double y, double scale) {
        return Math.max(1 + 1.8 * scale + sectionOffset(sections - 1).y, Math.min(15 - 1.6 * scale, y));
    }

    private static int half(double v) {
        return (int) Math.round(v * 2);
    }

    /** The cell whose device is under a point on the door, or -1: the nearest within a cell's reach. */
    public int cellAt(double x, double y) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for(int cell = 0; cell < cells(); ++cell) {
            if(panel[cell] == null)
                continue;
            double dx = Math.abs(cellX(cell) - x), dy = Math.abs(cellY(cell) - y);
            double reach = ControlsCabinetBlock.CELL_W / 2 * scaleOf(cell);
            if(dx > reach || dy > reach)
                continue;
            double d = dx * dx + dy * dy;
            if(d < bestD) {
                bestD = d;
                best = cell;
            }
        }
        return best;
    }

    /** The first empty cell of the door as built, or -1. */
    public int freeCell() {
        for(int cell = 0; cell < cells(); ++cell)
            if(panel[cell] == null)
                return cell;
        return -1;
    }

    /** Server side: a device goes in where the door was clicked, in the first free cell. */
    public boolean installDeviceAt(PanelDevice device, double x, double y, Player player) {
        if(cellAt(x, y) >= 0) {
            player.displayClientMessage(Lang.builder().translate("message.controls.cell_used").style(ChatFormatting.RED).component(), true);
            return false;
        }
        int cell = freeCell();
        if(cell < 0) {
            player.displayClientMessage(Lang.builder().translate("message.controls.door_full", cells()).style(ChatFormatting.RED).component(), true);
            return false;
        }
        cellX[cell] = half(clampX(x));
        cellY[cell] = half(clampY(y));
        return installDevice(cell, device, player);
    }

    public int movingCell() {
        return movingCell;
    }

    /** The first end of a mimic line being drawn, or null. */
    public double @Nullable [] lineStart() {
        return Double.isNaN(lineX) ? null : new double[] {lineX, lineY};
    }

    /** Mimic lines as drawn: x1, y1, x2, y2 (16ths) and the colour, per line. */
    public int mimicCount() {
        return mimic.length / 5;
    }

    public double[] mimicLine(int i) {
        return new double[] {mimic[i * 5] / 2.0, mimic[i * 5 + 1] / 2.0, mimic[i * 5 + 2] / 2.0, mimic[i * 5 + 3] / 2.0};
    }

    public int mimicColor(int i) {
        return MimicMarkerItem.COLORS[Math.floorMod(mimic[i * 5 + 4], MimicMarkerItem.COLORS.length)];
    }

    /**
     * Server side: the marker on the door at a point. Sneaking rubs out: the work in progress
     * first, else the nearest line within a pixel. Otherwise a picked-up device is put down here;
     * a device under the point is picked up; else this is one end of a line, the second click the
     * other.
     */
    public void mimicClick(double x, double y, boolean sneaking, int color, Player player) {
        if(level == null)
            return;
        if(sneaking) {
            if(movingCell >= 0 || movingText >= 0 || !Double.isNaN(lineX)) {
                movingCell = -1;
                movingText = -1;
                lineX = lineY = Double.NaN;
                player.displayClientMessage(Lang.builder().translate("message.mimic.cancelled").style(ChatFormatting.GRAY).component(), true);
            } else {
                int text = nearestText(x, y, 1.5);
                int line = nearestLine(x, y, 1.0);
                if(text >= 0) {
                    texts.remove(text);
                    level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.5f, 1.4f);
                } else if(line < 0) {
                    player.displayClientMessage(Lang.builder().translate("message.mimic.nothing_here").style(ChatFormatting.RED).component(), true);
                    return;
                } else {
                    var next = new int[mimic.length - 5];
                    System.arraycopy(mimic, 0, next, 0, line * 5);
                    System.arraycopy(mimic, line * 5 + 5, next, line * 5, mimic.length - line * 5 - 5);
                    mimic = next;
                    level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.5f, 1.4f);
                }
            }
            notifyUpdate();
            return;
        }
        if(movingText >= 0) {
            if(movingText < texts.size()) {
                var old = texts.get(movingText);
                texts.set(movingText, new PlateText(half(clampTextX(x)), half(clampTextY(y)), old.color, old.size, old.text));
                level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_PLACE, SoundSource.BLOCKS, 0.6f, 1.2f);
                player.displayClientMessage(Lang.builder().translate("message.mimic.text_placed").style(ChatFormatting.GRAY).component(), true);
            }
            movingText = -1;
            notifyUpdate();
            return;
        }
        if(movingCell >= 0) {
            if(movingCell < MAX_CELLS && panel[movingCell] != null) {
                cellX[movingCell] = half(clampX(x, scaleOf(movingCell)));
                cellY[movingCell] = half(clampY(y, scaleOf(movingCell)));
                level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_PLACE, SoundSource.BLOCKS, 0.6f, 1.2f);
                player.displayClientMessage(Lang.builder().translate("message.mimic.placed", movingCell + 1).style(ChatFormatting.GRAY).component(), true);
            }
            movingCell = -1;
            notifyUpdate();
            return;
        }
        int cell = cellAt(x, y);
        if(cell >= 0) {
            movingCell = cell;
            lineX = lineY = Double.NaN;
            level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.6f, 1.0f);
            player.displayClientMessage(Lang.builder().translate("message.mimic.picked", cell + 1).style(ChatFormatting.GRAY).component(), true);
            notifyUpdate();
            return;
        }
        int text = nearestText(x, y, 1.5);
        if(text >= 0) {
            movingText = text;
            lineX = lineY = Double.NaN;
            level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.6f, 1.0f);
            player.displayClientMessage(Lang.builder().translate("message.mimic.text_picked").style(ChatFormatting.GRAY).component(), true);
            notifyUpdate();
            return;
        }
        var lo = sectionOffset(sections - 1);
        double cx = Math.max(2.2 + lo.x, Math.min(13.8, x)), cy = Math.max(1.2 + lo.y, Math.min(14.8, y));
        if(Double.isNaN(lineX)) {
            lineX = cx;
            lineY = cy;
            level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.4f, 1.6f);
            player.displayClientMessage(Lang.builder().translate("message.mimic.line_start").style(ChatFormatting.GRAY).component(), true);
            notifyUpdate();
            return;
        }
        if(mimicCount() >= MAX_MIMIC) {
            player.displayClientMessage(Lang.builder().translate("message.mimic.full", MAX_MIMIC).style(ChatFormatting.RED).component(), true);
            return;
        }
        if(Math.abs(cx - lineX) < 0.4 && Math.abs(cy - lineY) < 0.4) {
            lineX = lineY = Double.NaN;
            notifyUpdate();
            return;
        }
        var next = java.util.Arrays.copyOf(mimic, mimic.length + 5);
        next[mimic.length] = half(lineX);
        next[mimic.length + 1] = half(lineY);
        next[mimic.length + 2] = half(cx);
        next[mimic.length + 3] = half(cy);
        next[mimic.length + 4] = color;
        mimic = next;
        lineX = lineY = Double.NaN;
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6f, 1.2f);
        notifyUpdate();
    }

    /** The line nearest a point, within {@code reach} 16ths of its segment, or -1. */
    private int nearestLine(double x, double y, double reach) {
        int best = -1;
        double bestD = reach;
        for(int i = 0; i < mimicCount(); ++i) {
            var l = mimicLine(i);
            double dx = l[2] - l[0], dy = l[3] - l[1];
            double len2 = dx * dx + dy * dy;
            double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - l[0]) * dx + (y - l[1]) * dy) / len2));
            double px = l[0] + t * dx - x, py = l[1] + t * dy - y;
            double d = Math.sqrt(px * px + py * py);
            if(d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** Server side: a wrench on a device cycles its setting. False for a device with none. */
    public boolean configure(int cell, Player player, boolean sneaking) {
        var device = cell >= 0 && cell < MAX_CELLS ? panel[cell] : null;
        if(device == null || !device.isConfigurable() || level == null)
            return false;
        config[cell] = nextConfig(device, config[cell], sneaking);
        if(device == PanelDevice.ROTARY)
            selector[cell] = Math.min(selector[cell], rotaryPositions(config[cell]) - 1);
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.6f, 1.2f);
        player.displayClientMessage(Lang.builder().add(configText(device, config[cell])).style(ChatFormatting.GRAY).component(), true);
        deviceChanged(cell);
        return true;
    }

    /** Server side: the Control Key in a key switch. */
    public boolean turnKey(int cell, Player player) {
        if(cell < 0 || cell >= MAX_CELLS || panel[cell] != PanelDevice.KEY || level == null)
            return false;
        latched[cell] = !latched[cell];
        level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.4f, latched[cell] ? 1.4f : 1.1f);
        deviceChanged(cell);
        return true;
    }

    /** From the client's drag or scroll: a step in a direction, or a value to sit at. */
    public void deviceInput(int cell, int action, int value, Player player) {
        if(cell < 0 || cell >= MAX_CELLS || panel[cell] == null || !panel[cell].isDraggable() || !coverClosed())
            return;
        if(action == com.nolanbaker.pgmodernized.network.packets.DeviceValuePayload.STEP)
            step(cell, value >= 0 ? 1 : -1, player);
        else
            setValue(cell, value);
    }

    /** One step of a dial, slider, knob, selector or rotary switch, up or down. */
    public void step(int cell, int direction, Player player) {
        var device = panel[cell];
        if(device == null || level == null)
            return;
        if(direction > 0 && (device == PanelDevice.DIAL || device == PanelDevice.SELECTOR)) {
            operate(cell, player);   // a click on the old devices does what it always did, wrapping round
            return;
        }
        if(device.isContinuous())
            setValue(cell, dial[cell] + direction * device.step());
        else if(device.isPositional())
            setValue(cell, Math.floorMod(selector[cell] + direction, positionsOf(device, config[cell])));
    }

    /** Puts a continuous device at a percent or a switch at a position; clicks softly as it passes a mark. */
    public void setValue(int cell, int value) {
        var device = panel[cell];
        if(device == null || level == null)
            return;
        if(device.isContinuous()) {
            int next = Math.max(0, Math.min(100, value));
            if(next == dial[cell])
                return;
            if(next / 10 != dial[cell] / 10)
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.15f, 1.2f + next / 200f);
            dial[cell] = next;
        } else if(device.isPositional()) {
            int next = Math.max(0, Math.min(positionsOf(device, config[cell]) - 1, value));
            if(device == PanelDevice.ROTARY && rotaryMomentary(config[cell]))
                pulse[cell] = PULSE_TICKS;
            if(next == selector[cell])
                return;
            selector[cell] = next;
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 0.9f);
        } else {
            return;
        }
        deviceChanged(cell);
    }

    private void deviceChanged(int cell) {
        dirty = true;
        syncTimer = 2;
        var device = panel[cell];
        if(device != null)
            for(var listener : listeners)
                listener.device(cell, device, deviceState(cell));
    }

    /** A button with a lamp in its cap: momentary, up, down and toggle. */
    public static boolean hasLamp(PanelDevice device) {
        return device == PanelDevice.MOMENTARY || device == PanelDevice.UP || device == PanelDevice.DOWN || device == PanelDevice.TOGGLE;
    }

    /** The rail changed: the circuit gets the fitted modules' wires. */
    private void rebuildCircuit() {
        var behaviour = getBehaviour(ElectricBehaviour.TYPE);
        if(behaviour != null)
            behaviour.rebuildCircuit(false);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    private boolean hasModule(ControlModule module) {
        for(var m : rail)
            if(m == module)
                return true;
        return false;
    }

    private int moduleCount() {
        int n = 0;
        for(var m : rail)
            if(m != null)
                ++n;
        return n;
    }

    @Override
    public void electricalTick() {
        if(slotContacts == null)
            return;
        boolean psu = psuSlot >= 0 && sense != null;
        if(psu) {
            reading.sample(sense);
            volts = (float) reading.rmsVoltage();
        } else {
            volts = 0;
        }
        boolean now = psu && volts >= MIN_VOLTS;
        if(now != powered) {
            powered = now;
            dirty = true;
        }
        if(psu) {
            // The supply's own draw: fifteen watts and two per module, at whatever voltage it sees.
            float load = volts > 1 ? Math.max(50, volts * volts / (15 + 2 * moduleCount())) : OPEN;
            if(Math.abs(load - appliedLoad) > appliedLoad * 0.01f) {
                psuLoad.setResistance(load);
                appliedLoad = load;
            }
            // Regulated: the bus holds its setting whatever Line does, within reason.
            if(volts > 1) {
                float ratio = Math.min(10, psuVolts[psuSlot] / volts);
                if(Math.abs(ratio - appliedPsuRatio) > appliedPsuRatio * 0.01f) {
                    psuCoupling.setRatio(ratio);
                    appliedPsuRatio = ratio;
                }
            }
        }
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            var module = rail[slot];
            if(module == null || !module.commandsDrive())
                continue;
            if(module == ControlModule.DRIVE && ctlInSense[slot] != null) {
                ctlInReading[slot].sample(ctlInSense[slot]);
                float vin = (float) ctlInReading[slot].rmsVoltage();
                if(vin > 1) {
                    float r24 = Math.min(10, 24 / vin), r10 = Math.min(10, SPEED_REF / vin);
                    if(Math.abs(r24 - ctlApplied24[slot]) > ctlApplied24[slot] * 0.01f) {
                        ctlRef24[slot].setRatio(r24);
                        ctlApplied24[slot] = r24;
                    }
                    if(Math.abs(r10 - ctlApplied10[slot]) > ctlApplied10[slot] * 0.01f) {
                        ctlRef10[slot].setRatio(r10);
                        ctlApplied10[slot] = r10;
                    }
                }
            } else if(module == ControlModule.VFD && ctlRef10[slot] != null && psuSlot >= 0) {
                float r10 = Math.min(10, SPEED_REF / Math.max(1, psuVolts[psuSlot]));
                if(Math.abs(r10 - ctlApplied10[slot]) > ctlApplied10[slot] * 0.01f) {
                    ctlRef10[slot].setRatio(r10);
                    ctlApplied10[slot] = r10;
                }
            }
            for(int k = 0; k < 4; ++k) {
                int i = slot * 4 + k;
                if(ctlSense[i] == null)
                    continue;
                ctlReading[i].sample(ctlSense[i]);
                ctlVolts[i] = (float) ctlReading[i].rmsVoltage();
            }
        }
        for(var entry : plcs.entrySet()) {
            var p = entry.getValue();
            boolean live = false;
            if(p.sense != null && entry.getKey() >= 0 && rail[entry.getKey()] == ControlModule.PLC) {
                p.reading.sample(p.sense);
                live = p.reading.rmsVoltage() >= PLC_VOLTS;
            }
            if(live != p.powered) {
                p.powered = live;
                dirty = true;
            }
        }
        for(int cell = 0; cell < MAX_CELLS; ++cell) {
            var device = panel[cell];
            if(device == null)
                continue;
            if(lampLoad[cell] != null) {
                lampReading[cell].sample(lampLoad[cell]);
                boolean lit = lampReading[cell].rmsVoltage() >= INDICATOR_VOLTS;
                if(lit != manualBacklit[cell]) {
                    manualBacklit[cell] = lit;
                    dirty = true;
                }
            }
            if(wire[cell] != MANUAL)
                continue;
            if(cellPot[cell * 2] != null && appliedDial[cell] != dial[cell]) {
                float p = Math.max(0, Math.min(100, dial[cell])) / 100f;
                cellPot[cell * 2].setResistance(Math.max(1, POT_OHMS * (1 - p)));
                cellPot[cell * 2 + 1].setResistance(Math.max(1, POT_OHMS * p));
                appliedDial[cell] = dial[cell];
            }
            var first = cellSwitch[cell * 2];
            if(first != null) {
                switch(device) {
                    case E_STOP -> first.setState(!latched[cell]);
                    case TOGGLE, KEY -> first.setState(latched[cell]);
                    case MOMENTARY, UP, DOWN -> first.setState(pulse[cell] > 0);
                    case SELECTOR, ROTARY -> {
                        first.setState(selector[cell] == 0);
                        if(cellSwitch[cell * 2 + 1] != null)
                            cellSwitch[cell * 2 + 1].setState(selector[cell] == (device == PanelDevice.ROTARY ? 1 : 2));
                    }
                    default -> {}
                }
            }
            if(cellLoad[cell] != null) {
                cellReading[cell].sample(cellLoad[cell]);
                if(device.isAnalogDisplay()) {
                    int shown = Math.round((float) (cellReading[cell].signedRmsVoltage() * gaugeFullScale(config[cell]) / 10.0));
                    shown = Math.max(-999, Math.min(9999, shown));
                    if(display[cell] != shown) {
                        display[cell] = shown;
                        dirty = true;
                    }
                } else {
                    boolean lit = cellReading[cell].rmsVoltage() >= INDICATOR_VOLTS;
                    if(lit != manualLit[cell]) {
                        manualLit[cell] = lit;
                        dirty = true;
                    }
                }
            }
        }
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            boolean relay = rail[slot] == ControlModule.RELAY;
            for(int ch = 0; ch < RELAY_CHANNELS; ++ch) {
                int i = slot * RELAY_CHANNELS + ch;
                if(contacts[i] != null)
                    contacts[i].setState(powered && relay && relays[i]);
            }
            // Output terminals source the 24 V control bus while their channel is on; input terminals read against neutral.
            boolean in = rail[slot] == ControlModule.DIGITAL_IN, out = rail[slot] == ControlModule.DIGITAL_OUT;
            for(int ch = 0; ch < CHANNELS; ++ch) {
                int i = slot * CHANNELS + ch;
                if(ioOut[i] != null)
                    ioOut[i].setState(powered && out && outputs[i]);
                if(in && powered && ioSense[i] != null) {
                    ioReading[i].sample(ioSense[i]);
                    external[i] = ioReading[i].rmsVoltage() >= INPUT_VOLTS;
                } else {
                    external[i] = false;
                }
            }
            boolean analog = rail[slot] == ControlModule.ANALOG_IN;
            for(int ch = 0; ch < ANALOG_CHANNELS; ++ch) {
                int i = slot * ANALOG_CHANNELS + ch;
                if(analog && powered && aiSense[i] != null) {
                    aiReading[i].sample(aiSense[i]);
                    aiVolts[i] = (float) aiReading[i].rmsVoltage();
                } else {
                    aiVolts[i] = 0;
                }
            }
            var module = rail[slot];
            if(module != null && module.isRelayDevice())
                electricalRelayTick(slot, module);
            else if(module == ControlModule.DRIVE && driveCores != null && driveCores[slot] != null)
                driveTick(slot);
        }
    }

    /** A drive module's setting ramps toward what the control asks, and its power stage follows; the output is off once the ramp has run down. */
    private void driveTick(int slot) {
        var core = driveCores[slot];
        float target = vfdRun[slot] ? driveTarget[slot] : 0;
        float step = Math.max(0.01f, driveRamp[slot]) * 0.05f;
        driveSetting[slot] += Mth.clamp(target - driveSetting[slot], -step, step);
        if(Math.abs(driveSetting[slot]) < 1e-3f)
            driveSetting[slot] = 0;
        core.tick(driveSetting[slot], driveRatedVolts[slot], driveRatedHz[slot], driveSetting[slot] > 0, driveReverse[slot]);
        driveIn[slot] = core.inputVolts();
        driveOut[slot] = core.outputVolts();
        driveAmps[slot] = core.outputAmps();
        driveHz[slot] = core.outputHz();
    }

    /** A drive module's second slot: taken, though nothing is listed in it. */
    public boolean isTail(int slot) {
        return slot > 0 && slot < MAX_RAIL && slot % RAIL_COLS != 0 && rail[slot - 1] == ControlModule.DRIVE;
    }

    /** Whether a two-wide module starting at that slot would have its second slot on the same rail and free. */
    private boolean driveFits(int slot) {
        return slot % RAIL_COLS < RAIL_COLS - 1 && slot + 1 < slots() && rail[slot + 1] == null;
    }

    /** Whether contact k of that device is closed while the device is on (an NO contact) rather than while it is off. */
    private static boolean contactClosesWhenOn(ControlModule module, int k) {
        return module == ControlModule.CONTROL_RELAY ? k < 2 : k == 0;
    }

    /** Whether the device's contacts are in their "on" position: a coil energised, a timer timed out, a monitor satisfied. */
    public boolean closed(int slot) {
        var module = slot >= 0 && slot < MAX_RAIL ? rail[slot] : null;
        if(module == null)
            return false;
        return switch(module) {
            case CONTACTOR, CONTROL_RELAY -> energised[slot];
            case TIMER_RELAY -> timers[slot].out;
            case VOLTAGE_MONITOR -> monitors[slot].ok;
            default -> false;
        };
    }

    private void electricalRelayTick(int slot, ControlModule module) {
        boolean on = closed(slot);
        if(coilWires[slot] != null) {
            coilReading[slot].sample(coilWires[slot]);
            coilVolts[slot] = coilReading[slot].rmsVoltage();
        }
        if(auxContacts[slot] != null)
            auxContacts[slot].setState(energised[slot]);
        for(int k = 0; k < SLOT_CONTACTS; ++k) {
            var contact = slotContacts[slot * SLOT_CONTACTS + k];
            if(contact == null)
                continue;
            if(module == ControlModule.CONTACTOR) {
                contact.setState(on);
                poleReading[slot * SLOT_CONTACTS + k].sample(contact);
            } else {
                contact.setState(contactClosesWhenOn(module, k) == on);
            }
        }
        if(module == ControlModule.CONTACTOR) {
            double max = 0;
            for(int p = 0; p < SLOT_CONTACTS; ++p)
                if(poleReading[slot * SLOT_CONTACTS + p] != null)
                    max = Math.max(max, poleReading[slot * SLOT_CONTACTS + p].rmsCurrent());
            poleAmps[slot] = on ? max : 0;
        } else if(module == ControlModule.VOLTAGE_MONITOR) {
            for(int ph = 0; ph < 3; ++ph) {
                int i = slot * 3 + ph;
                if(vmSense[i] == null)
                    continue;
                vmReading[i].sample(vmSense[i]);
                vmVolts[i] = vmReading[i].rmsVoltage();
                vmReadingLL[i].sample(vmSenseLL[i]);
                vmVoltsLL[i] = vmReadingLL[i].rmsVoltage();
            }
            double hz = 0;
            for(int ph = 0; ph < 3; ++ph) {
                int i = slot * 3 + ph;
                if(vmSense[i] == null || vmVolts[i] <= 10)
                    continue;
                double f = ForkHooks.get().frequency(vmSense[i]);
                if(!Double.isNaN(f) && f > hz)
                    hz = f;
            }
            vmHz[slot] = hz;
            vmSequence[slot] = sequenceReads(slot);
        }
    }

    /**
     * Whether the three senses rise in the order the monitor is set to want. Each sense knows
     * where in its cycle it is on the fork; a third of a cycle from L1 to L2 and again to L3 is
     * mode 1, two thirds is mode 2. Stock Power Grid cannot tell, and reads as right.
     */
    private boolean sequenceReads(int slot) {
        int mode = vmSequenceMode[slot];
        if(mode == 0)
            return true;
        double f1 = ForkHooks.get().phaseFraction(vmSense[slot * 3]);
        double f2 = ForkHooks.get().phaseFraction(vmSense[slot * 3 + 1]);
        double f3 = ForkHooks.get().phaseFraction(vmSense[slot * 3 + 2]);
        if(f1 < 0 || f2 < 0 || f3 < 0)
            return true;
        double want = mode == 1 ? 1 / 3.0 : 2 / 3.0;
        double d12 = ((f1 - f2) % 1 + 1) % 1, d23 = ((f2 - f3) % 1 + 1) % 1;
        return Math.abs(d12 - want) < 0.12 && Math.abs(d23 - want) < 0.12;
    }

    @Override
    public void tick() {
        super.tick();
        jack.tick();
        if(railDirty) {
            railDirty = false;
            rebuildCircuit();
        }
        if(level == null || level.isClientSide)
            return;
        for(int cell = 0; cell < MAX_CELLS; ++cell) {
            if(pulse[cell] > 0 && --pulse[cell] == 0) {
                dirty = true;
                if(panel[cell] == PanelDevice.ROTARY && rotaryMomentary(config[cell]) && selector[cell] != 0) {
                    selector[cell] = 0;
                    level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3f, 1.1f);
                    for(var listener : listeners)
                        listener.device(cell, PanelDevice.ROTARY, 0);
                }
            }
        }
        if(level.getGameTime() % 8 == 0)
            for(int cell = 0; cell < MAX_CELLS; ++cell) {
                if(panel[cell] == PanelDevice.BUZZER && deviceState(cell) != 0)
                    level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.7f, 0.55f);
                else if(panel[cell] == PanelDevice.HOOTER && deviceState(cell) != 0)
                    hooterSound(level, worldPosition, config[cell]);
            }
        refreshInputs();
        refreshAnalog();
        scanRelays();
        scanProtection();
        scanPlcs();
        commandDrives();
        boolean estop = isEStopped();
        if(estop != estopWas) {
            estopWas = estop;
            for(var listener : listeners)
                listener.estop(estop);
        }
        if(dirty && ++syncTimer >= 2) {
            syncTimer = 0;
            dirty = false;
            setChanged();
            sendData();
        }
    }

    /** What a device is doing right now: 0 or 1 for buttons and lights, the position for a selector, the value for a display, percent for a dial. */
    public int deviceState(int cell) {
        var device = panel[cell];
        if(device == null)
            return 0;
        return switch(device) {
            case E_STOP, TOGGLE, KEY -> latched[cell] ? 1 : 0;
            case MOMENTARY, UP, DOWN -> pulse[cell] > 0 ? 1 : 0;
            case SELECTOR, ROTARY -> selector[cell];
            case LED, BUZZER, HOOTER -> wire[cell] == MANUAL ? (manualLit[cell] ? 1 : 0) : powered && wire[cell] >= 0 && outputs[wire[cell]] ? 1 : 0;
            case DISPLAY, GAUGE, BAR_GAUGE -> display[cell];
            case DIAL, SLIDER, KNOB -> dial[cell];
            case CLOCK -> level == null ? 0 : (int) (level.getDayTime() % 24000);
        };
    }

    /** Whether the device in a cell closes the given input channel index (slot * CHANNELS + channel). */
    private boolean drives(int cell, int channel) {
        var device = panel[cell];
        if(device == null || !device.isInput() || wire[cell] < 0)
            return false;
        return switch(device) {
            case E_STOP, TOGGLE, KEY -> wire[cell] == channel && latched[cell];
            case MOMENTARY, UP, DOWN -> wire[cell] == channel && pulse[cell] > 0;
            case SELECTOR -> (selector[cell] == 0 && wire[cell] == channel) || (selector[cell] == 2 && wire[cell] + 1 == channel && (wire[cell] % CHANNELS) < CHANNELS - 1);
            case ROTARY -> rotaryDrives(wire[cell], selector[cell], channel);
            default -> false;
        };
    }

    /** A rotary switch at position p closes the channel p past its own, while that stays on the same module. */
    public static boolean rotaryDrives(int wire, int position, int channel) {
        return wire >= 0 && wire + position == channel && (wire % CHANNELS) + position < CHANNELS;
    }

    /** Analog inputs follow a wired dial or their terminal; displays wired to an analog output follow it. */
    private void refreshAnalog() {
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            for(int ch = 0; ch < ANALOG_CHANNELS; ++ch) {
                int i = slot * ANALOG_CHANNELS + ch;
                float value = 0;
                if(powered && rail[slot] == ControlModule.ANALOG_IN) {
                    value = aiVolts[i];
                    if(!stations.isEmpty())
                        for(var station : stationEntities()) {
                            int v = station.dialFor(slot * CHANNELS + ch);
                            if(v >= 0)
                                value = v;
                        }
                }
                analogIn[i] = value;
            }
        }
        for(int cell = 0; cell < MAX_CELLS; ++cell) {
            if(panel[cell] == null || !panel[cell].isAnalogDisplay() || wire[cell] < 0)
                continue;
            int slot = wire[cell] / CHANNELS, ch = wire[cell] % CHANNELS;
            if(rail[slot] != ControlModule.ANALOG_OUT || ch >= ANALOG_CHANNELS)
                continue;
            int shown = powered ? Math.round(analogOut[slot * ANALOG_CHANNELS + ch]) : 0;
            shown = Math.max(-999, Math.min(9999, shown));
            if(display[cell] != shown) {
                display[cell] = shown;
                dirty = true;
            }
        }
    }

    private void refreshInputs() {
        var stationList = stations.isEmpty() ? List.<StationBlockEntity>of() : stationEntities();
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            boolean digital = rail[slot] == ControlModule.DIGITAL_IN;
            boolean vfd = rail[slot] != null && rail[slot].commandsDrive();
            for(int ch = 0; ch < CHANNELS; ++ch) {
                int i = slot * CHANNELS + ch;
                boolean state = false;
                if(powered && (digital || (vfd && ch < ControlModule.VFD_SPEED))) {
                    for(int cell = 0; cell < MAX_CELLS && !state; ++cell)
                        state = drives(cell, i);
                    if(digital && external[i])
                        state = true;
                    for(var station : stationList)
                        if(!state && station.drives(i))
                            state = true;
                }
                if(state != inputs[i]) {
                    inputs[i] = state;
                    dirty = true;
                    for(var listener : listeners)
                        listener.input(slot, ch, state);
                }
            }
        }
    }

    // ---- the relay-panel devices ----

    /**
     * Every relay device in slot order: a monitor reads its phases; a coil follows its rung (or
     * the PLC driving it) while its supply is right, no E-stop is in and, under a contactor, the
     * overload has not tripped; a timer relay's rung is its input. Each device's result is there
     * for the rungs after it in the same tick, and for all of them next tick.
     */
    /**
     * The protective relays: each reads its breaker's amps, bus volts or reverse kilowatts over
     * the network and, after its time, fires that breaker's trip coil. A relay needs the control
     * bus live, as a real one needs its DC supply.
     */
    private void scanProtection() {
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            if(rail[slot] != ControlModule.PROTECTIVE_RELAY)
                continue;
            var p = protections[slot];
            var section = powered && p.unit > 0 ? breakerNumber(p.unit) : null;
            double value = Double.NaN;
            if(section != null) {
                value = switch(p.function) {
                    case ControlLogic.Protection.UNDERVOLTAGE -> section.busVolts();
                    case ControlLogic.Protection.REVERSE_POWER -> -section.powerKw();
                    default -> section.breaker().current();
                };
            }
            boolean wasPicked = p.picked, wasTripped = p.tripped;
            if(p.tick(value) && section != null) {
                section.commandOpen();
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_SNARE.value(), SoundSource.BLOCKS, 0.6f, 0.7f);
            }
            if(wasPicked != p.picked || wasTripped != p.tripped)
                dirty = true;
        }
    }

    public ControlLogic.Protection protection(int slot) {
        return protections[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    /** A relay's settings: its function, the Q number it protects, its pickup and its delay in tenths. */
    public void setProtection(int slot, int function, int unit, int pickup, int delayTenths) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.PROTECTIVE_RELAY)
            return;
        var p = protections[slot];
        int fn = Math.floorMod(function, ControlLogic.Protection.FUNCTIONS);
        if(fn != p.function) {
            p.function = fn;
            p.pickup = ControlLogic.Protection.defaultPickup(fn);
        } else {
            p.pickup = Math.max(1, Math.min(100000, pickup));
        }
        p.unit = Math.max(0, Math.min(Math.max(breakers.size(), p.unit), unit));
        p.delayTenths = Math.max(1, Math.min(9999, delayTenths));
        p.reset();
        dirty = true;
        syncTimer = 2;
    }

    public void resetProtection(int slot) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.PROTECTIVE_RELAY)
            return;
        protections[slot].reset();
        dirty = true;
        syncTimer = 2;
    }

    /** How many Q breakers the cabinet knows, for the screen's picker. */
    public int breakerCount() {
        return breakers.size();
    }

    private void scanRelays() {
        boolean estop = isEStopped();
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            var module = rail[slot];
            if(module == null || !module.isRelayDevice())
                continue;
            if(module == ControlModule.VOLTAGE_MONITOR) {
                var monitor = monitors[slot];
                boolean was = monitor.ok;
                int wasFault = monitor.fault;
                monitor.tick(monitorVolts(slot), vmMode[slot] != 0 || monitorPhases(slot) < 3 || vmSequence[slot], vmCriteria[slot]);
                if(was != monitor.ok || wasFault != monitor.fault)
                    dirty = true;
                continue;
            }
            // A wired coil pulls in on the volts across A1 and A2; a rung, or a PLC that took it over, is a contact in series with that.
            boolean rungOk = rungs[slot].isBlank() ? !plcHolds[slot] || driven[slot] : evalRung(slot) || (plcHolds[slot] && driven[slot]);
            boolean want = coils[slot].supplied(coilVolts[slot]) && rungOk && !estop;
            if(module == ControlModule.CONTACTOR && overloadFitted[slot]) {
                var overload = overloads[slot];
                boolean wasTripped = overload.tripped;
                overload.tick(energised[slot] ? poleAmps[slot] : 0);
                if(overload.tripped) {
                    want = false;
                    if(!wasTripped) {
                        dirty = true;
                        level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5f, 1.4f);
                    }
                }
            }
            if(module == ControlModule.TIMER_RELAY) {
                boolean was = timers[slot].out;
                timers[slot].tick(want);
                if(was != timers[slot].out)
                    dirty = true;
                energised[slot] = want;
                continue;
            }
            if(want != energised[slot]) {
                energised[slot] = want;
                dirty = true;
                if(module == ControlModule.CONTACTOR)
                    level.playSound(null, worldPosition, want ? SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON : SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, SoundSource.BLOCKS, 0.6f, 0.6f);
                else
                    level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.2f, 1.6f);
            }
        }
    }

    private double[] monitorReadings(int slot) {
        return vmMode[slot] == 0 ? vmVolts : vmVoltsLL;
    }

    /** How many of a monitor's three readings, against N or line to line as it is set, see a voltage. */
    private int monitorPhases(int slot) {
        int seen = 0;
        var readings = monitorReadings(slot);
        for(int ph = 0; ph < 3; ++ph)
            if(readings[slot * 3 + ph] > 10)
                ++seen;
        return seen;
    }

    /** The volts a monitor judges: the readings that see something; none at all reads as one dead phase. */
    private double[] monitorVolts(int slot) {
        int seen = monitorPhases(slot);
        if(seen == 0)
            return new double[] {0};
        var readings = monitorReadings(slot);
        var out = new double[seen];
        int n = 0;
        for(int ph = 0; ph < 3; ++ph)
            if(readings[slot * 3 + ph] > 10)
                out[n++] = readings[slot * 3 + ph];
        return out;
    }

    private boolean evalRung(int slot) {
        if(!rungCompiled[slot])
            compileRung(slot);
        var program = rungPrograms[slot];
        if(program == null)
            return false;
        program.scan(plcIo);
        var error = program.lastError();
        if(!error.equals(rungErrors[slot])) {
            rungErrors[slot] = error;
            dirty = true;
        }
        return error.isEmpty() && program.bit("C1") != 0;
    }

    /** The rung is compiled as the one line {@code C1 = <rung>} against the cabinet's names; the error, if any, is kept for the screen. */
    private void compileRung(int slot) {
        rungCompiled[slot] = true;
        rungPrograms[slot] = null;
        var text = rungs[slot].strip();
        String error = "";
        if(!text.isEmpty()) {
            try {
                rungPrograms[slot] = PlcProgram.compile("C1 = " + text, plcIo);
            } catch(PlcProgram.CompileError e) {
                error = e.getMessage();
            }
        }
        if(!error.equals(rungErrors[slot])) {
            rungErrors[slot] = error;
            dirty = true;
        }
    }

    /** The rail changed: every rung is checked again, since a rung may name a device that just came or went. */
    private void recompileRungs() {
        Arrays.fill(rungCompiled, false);
    }

    /** Slot of a relay device's tag (K3, CR2.NC, VM1.V) by its ID, for the PLC asking (-1 for anyone), or -1 for any other name or no such device. */
    private int relaySlot(String name, int plc) {
        int letters = 0;
        while(letters < name.length() && Character.isLetter(name.charAt(letters)))
            ++letters;
        if(letters == 0 || letters > 2)
            return -1;
        int dot = name.indexOf('.');
        int id;
        try {
            id = Integer.parseInt(name.substring(letters, dot < 0 ? name.length() : dot));
        } catch(NumberFormatException e) {
            return -1;
        }
        var prefix = name.substring(0, letters);
        if(prefix.isEmpty())
            return -1;
        return slotWithId(id, m -> m.prefix().equals(prefix), plc);
    }

    private static String tagPart(String name) {
        int dot = name.indexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1);
    }

    /**
     * A relay device's tags. Any device: K3 (or .13, .14, .NO) its contacts' on position, .21,
     * .22, .NC the opposite. A contactor: .COIL, .OL tripped, .95 and .96 the overload's NC,
     * .97 and .98 its NO, .A the hottest pole's amps, .POLES. A timer: .IN its rung, .ELAPSED
     * seconds. A monitor: .V the lowest phase it sees, .FAULT 0 fine, 1 under, 2 over, 3 sequence,
     * 4 loss; .V1, .V2, .V3 each phase to N, .V12, .V23, .V31 line to line, .HZ the frequency.
     */
    private double readRelayTag(int slot, String name) {
        var what = tagPart(name);
        if(rail[slot] == ControlModule.REACTOR_INSTRUMENT)
            return level == null ? Double.NaN : StaCompat.read(level, linkTarget[slot], plantProbe(slot), what, worldPosition);
        if(rail[slot] == ControlModule.PROTECTIVE_RELAY) {
            var p = protections[slot];
            return switch(what) {
                case "", "TRIP", "TRIPPED" -> p.tripped ? 1 : 0;
                case "PICKUP" -> p.picked ? 1 : 0;
                case "VALUE" -> p.reading;
                case "SET" -> p.pickup;
                case "UNIT" -> p.unit;
                case "FUNCTION" -> p.function;
                default -> Double.NaN;
            };
        }
        boolean on = closed(slot);
        switch(what) {
            case "", "13", "14", "NO" -> { return on ? 1 : 0; }
            case "21", "22", "NC" -> { return on ? 0 : 1; }
            default -> {}
        }
        return switch(rail[slot]) {
            case CONTACTOR -> switch(what) {
                case "COIL" -> energised[slot] ? 1 : 0;
                case "OL" -> overloadFitted[slot] && overloads[slot].tripped ? 1 : 0;
                case "95", "96" -> overloadFitted[slot] && overloads[slot].tripped ? 0 : 1;
                case "97", "98" -> overloadFitted[slot] && overloads[slot].tripped ? 1 : 0;
                case "A" -> poleAmps[slot];
                case "POLES" -> poles[slot];
                default -> Double.NaN;
            };
            case CONTROL_RELAY -> what.equals("COIL") ? (energised[slot] ? 1 : 0) : Double.NaN;
            case TIMER_RELAY -> switch(what) {
                case "IN", "COIL" -> energised[slot] ? 1 : 0;
                case "ELAPSED" -> timers[slot].elapsed / (double) ControlLogic.TICKS;
                default -> Double.NaN;
            };
            case VOLTAGE_MONITOR -> switch(what) {
                case "V" -> {
                    double low = Double.MAX_VALUE;
                    for(double v : monitorVolts(slot))
                        low = Math.min(low, v);
                    yield low == Double.MAX_VALUE ? 0 : low;
                }
                case "FAULT" -> monitors[slot].fault;
                case "V1", "V2", "V3" -> vmVolts[slot * 3 + (what.charAt(1) - '1')];
                case "V12" -> vmVoltsLL[slot * 3];
                case "V23" -> vmVoltsLL[slot * 3 + 1];
                case "V31" -> vmVoltsLL[slot * 3 + 2];
                case "HZ" -> vmHz[slot];
                default -> Double.NaN;
            };
            default -> Double.NaN;
        };
    }

    /** The probe memory for a Reactor Instrument Module's slot, made when first asked for. */
    @Nullable
    private Object plantProbe(int slot) {
        if(plantProbe[slot] == null && linkTarget[slot] != null)
            plantProbe[slot] = StaCompat.newProbe();
        return plantProbe[slot];
    }

    /** The plant block a slot's Reactor Instrument Module reads, or null. */
    @Nullable
    public BlockPos linkTarget(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? linkTarget[slot] : null;
    }

    /** SHIP and SHIP.<part>: what a Ship Instrument Module on the rail reads off the body the console rides; see {@link ShipInstrument}. */
    private double readShipTag(String name) {
        if(level == null || !hasModule(ControlModule.SHIP_INSTRUMENT))
            return Double.NaN;
        String what;
        if(name.equals("SHIP"))
            what = "";
        else if(name.startsWith("SHIP."))
            what = name.substring(5);
        else
            return Double.NaN;
        return ShipInstrument.read(level, worldPosition, ControlsCabinetBlock.facing(getBlockState()).getOpposite(), what);
    }

    /** K3, K3.COIL, CR2, TR1 drive the coil from the PLC or a computer; K3.RESET resets its overload. A NaN only asks. */
    private boolean writeRelayTag(int slot, String name, double value) {
        boolean probe = Double.isNaN(value);
        var what = tagPart(name);
        var module = rail[slot];
        if(module == ControlModule.REACTOR_INSTRUMENT) {
            if(!what.equals("SCRAM") || level == null)
                return false;
            if(probe)
                return StaCompat.isReactor(level, linkTarget[slot]);
            return value == 0 || StaCompat.scram(level, linkTarget[slot]);
        }
        if(module == ControlModule.PROTECTIVE_RELAY) {
            if(!what.equals("RESET"))
                return false;
            if(!probe && value != 0)
                resetProtection(slot);
            return true;
        }
        if(module.hasRung() && (what.isEmpty() || what.equals("COIL") || (module == ControlModule.TIMER_RELAY && what.equals("IN")))) {
            if(!probe) {
                driven[slot] = value != 0;
                plcHolds[slot] = true;
            }
            return true;
        }
        if(module == ControlModule.CONTACTOR && what.equals("RESET")) {
            if(!probe && value != 0)
                resetOverload(slot, null);
            return true;
        }
        return false;
    }

    // ---- drives ----

    /** Whether a drive's or VFD module's control input pin is high: 12 V or more against its COM. */
    private boolean pinHigh(int slot, int k) {
        return ctlVolts[slot * 4 + k] >= INPUT_VOLTS;
    }

    /**
     * The speed a drive is asked for, 0 to 100. From the PLC when it is in PLC mode (full speed
     * until it says); otherwise from the AI pin, 0 to 10 V, or a control station's dial wired to
     * the module's speed channel when the pin sees nothing.
     */
    private float speedPercent(int slot) {
        if(driveMode[slot] != 0)
            return plcSpeed[slot] >= 0 ? plcSpeed[slot] : 100;
        float ai = ctlVolts[slot * 4 + 3];
        if(ai >= 0.1f)
            return Math.max(0, Math.min(100, ai / SPEED_REF * 100));
        int target = slot * CHANNELS + ControlModule.VFD_SPEED;
        if(!stations.isEmpty())
            for(var station : stationEntities()) {
                int v = station.dialFor(target);
                if(v >= 0)
                    return v;
            }
        return 0;
    }

    public int driveMode(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? driveMode[slot] : 0;
    }

    /** Server side, from the screen: 0 run from the control pins, 1 from the PLC or a computer. */
    public void setDriveMode(int slot, int mode) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] == null || !rail[slot].commandsDrive())
            return;
        driveMode[slot] = Math.floorMod(mode, 2);
        dirty = true;
        syncTimer = 2;
    }

    /** What a drive's control pins read, for the screen: DI1, DI2, DI3 high, and the AI volts. */
    public float controlVolts(int slot, int k) {
        return slot >= 0 && slot < MAX_RAIL && k >= 0 && k < 4 ? ctlVolts[slot * 4 + k] : 0;
    }

    /** Start and Stop latch a run on their rising edges; Reverse is a level; an E-stop or a dead bus stops everything. */
    private void commandDrives() {
        if(++commandTimer < 5)
            return;
        commandTimer = 0;
        boolean estop = isEStopped();
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            if(rail[slot] == null || !rail[slot].commandsDrive()) {
                vfdRun[slot] = false;
                continue;
            }
            boolean pins = driveMode[slot] == 0;
            boolean start = pins ? pinHigh(slot, 0) || inputs[slot * CHANNELS + ControlModule.VFD_START] : plcVfd[slot * 3 + ControlModule.VFD_START];
            boolean stop = pins ? pinHigh(slot, 1) || inputs[slot * CHANNELS + ControlModule.VFD_STOP] : plcVfd[slot * 3 + ControlModule.VFD_STOP];
            boolean reverse = pins ? pinHigh(slot, 2) || inputs[slot * CHANNELS + ControlModule.VFD_REVERSE] : plcVfd[slot * 3 + ControlModule.VFD_REVERSE];
            if(start && !startWas[slot])
                vfdRun[slot] = true;
            if(stop && !stopWas[slot])
                vfdRun[slot] = false;
            startWas[slot] = start;
            stopWas[slot] = stop;
            if(estop || (rail[slot] == ControlModule.VFD && !powered))
                vfdRun[slot] = false;
            if(rail[slot] == ControlModule.DRIVE) {
                float percent = speedPercent(slot);
                float setting = vfdMin[slot] + (vfdMax[slot] - vfdMin[slot]) * Math.max(0, Math.min(100, percent)) / 100f;
                boolean changed = Math.abs(setting - driveTarget[slot]) > 0.01f || reverse != driveReverse[slot];
                driveTarget[slot] = setting;
                driveReverse[slot] = reverse;
                if(changed)
                    dirty = true;
                continue;
            }
            var target = vfdTarget[slot];
            if(target == null || !level.isLoaded(target))
                continue;
            var be = level.getBlockEntity(target);
            if(!DriveLink.isDrive(be))
                continue;
            float percent = speedPercent(slot);
            float setting = vfdMin[slot] + (vfdMax[slot] - vfdMin[slot]) * Math.max(0, Math.min(100, percent)) / 100f;
            int command = (vfdRun[slot] ? 1 : 0) | (reverse ? 2 : 0) | Math.round(setting * 100) << 2;
            if(command != lastCommand[slot]) {
                lastCommand[slot] = command;
                DriveLink.command(be, vfdRun[slot], reverse, setting);
                dirty = true;
            }
        }
    }

    public @Nullable BlockPos vfdTarget(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? vfdTarget[slot] : null;
    }

    public float vfdMin(int slot) {
        return vfdMin[slot];
    }

    public float vfdMax(int slot) {
        return vfdMax[slot];
    }

    public boolean vfdRunning(int slot) {
        return slot >= 0 && slot < MAX_RAIL && vfdRun[slot];
    }

    /** Drives found over the Cat6 at the last look, by position. */
    /** The stations found over the Cat6 that are loaded right now. */
    public List<StationBlockEntity> stationEntities() {
        var list = new ArrayList<StationBlockEntity>(stations.size());
        if(level == null)
            return list;
        for(var at : stations)
            if(level.isLoaded(at) && level.getBlockEntity(at) instanceof StationBlockEntity station)
                list.add(station);
        return list;
    }

    /** The switchgear sections found over the Cat6 that are loaded right now, in Q order. */
    public List<com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity> breakerEntities() {
        var list = new ArrayList<com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity>(breakers.size());
        if(level == null)
            return list;
        for(var at : breakers)
            if(level.isLoaded(at) && level.getBlockEntity(at) instanceof com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity section)
                list.add(section);
        return list;
    }

    /** Section Q{@code number} on the network, counted from 1 in position order, or null. */
    @Nullable
    public com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity breakerNumber(int number) {
        if(level == null || number < 1 || number > breakers.size())
            return null;
        var at = breakers.get(number - 1);
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity section ? section : null;
    }

    /** The Q tags: Q3 or Q3.CLOSED, Q3.OPEN, Q3.TRIPPED, Q3.CHARGED, Q3.RACKED, Q3.LOCKED, Q3.A, Q3.RATING. */
    private double readBreakerTag(String name) {
        int dot = name.indexOf('.');
        com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity section;
        try {
            section = breakerNumber(Integer.parseInt(name.substring(1, dot < 0 ? name.length() : dot)));
        } catch(NumberFormatException e) {
            return Double.NaN;
        }
        if(section == null)
            return Double.NaN;
        var breaker = section.breaker();
        var what = dot < 0 ? "" : name.substring(dot + 1);
        return switch(what) {
            case "", "CLOSED" -> breaker.closed() ? 1 : 0;
            case "OPEN" -> breaker.closed() ? 0 : 1;
            case "TRIPPED" -> breaker.state() == com.nolanbaker.pgmodernized.device.breaker.BreakerState.TRIPPED ? 1 : 0;
            case "CHARGED" -> section.actuator().charged() ? 1 : 0;
            case "RACKED" -> section.rackedIn() ? 1 : 0;
            case "LOCKED" -> breaker.locked() ? 1 : 0;
            case "A", "CURRENT" -> breaker.current();
            case "V", "VOLTS" -> section.busVolts();
            case "KW" -> section.powerKw();
            case "RATING" -> breaker.isBreaker() ? breaker.rating() : 0;
            case "INSTALLED" -> breaker.isBreaker() ? 1 : 0;
            default -> Double.NaN;
        };
    }

    /** Writable Q tags: Q3.CLOSE and Q3.OPEN pulse the coils on a nonzero value; Q3.RACK racks in on 1 and out on 0. */
    private boolean writeBreakerTag(String name, double value) {
        int dot = name.indexOf('.');
        if(dot < 2)
            return false;
        com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity section;
        try {
            section = breakerNumber(Integer.parseInt(name.substring(1, dot)));
        } catch(NumberFormatException e) {
            return false;
        }
        if(section == null)
            return false;
        boolean probe = Double.isNaN(value);
        switch(name.substring(dot + 1)) {
            case "CLOSE" -> { if(!probe && value != 0) section.commandClose(); }
            case "OPEN" -> { if(!probe && value != 0) section.commandOpen(); }
            case "RACK" -> { if(!probe) section.rack(value != 0, null); }
            default -> { return false; }
        }
        return true;
    }

    @Nullable
    public StationBlockEntity stationNumber(int number) {
        for(var station : stationEntities())
            if(station.station() == number)
                return station;
        return null;
    }

    /** The redstone ports found over the Cat6 that are loaded right now. */
    public List<RedstonePortBlockEntity> portEntities() {
        var list = new ArrayList<RedstonePortBlockEntity>(ports.size());
        if(level == null)
            return list;
        for(var at : ports)
            if(level.isLoaded(at) && level.getBlockEntity(at) instanceof RedstonePortBlockEntity port)
                list.add(port);
        return list;
    }

    @Nullable
    public RedstonePortBlockEntity portNumber(int number) {
        for(var port : portEntities())
            if(port.number() == number)
                return port;
        return null;
    }

    /** The port a tag RS<n> names, or null: no such port on this Cat6, or not a port name. */
    @Nullable
    private RedstonePortBlockEntity portOf(String name) {
        return portOf(name, "RS");
    }

    /** The port a tag names with that prefix, RS<n> for its output or RI<n> for the redstone it reads. */
    @Nullable
    private RedstonePortBlockEntity portOf(String name, String prefix) {
        if(!name.startsWith(prefix) || name.length() <= prefix.length() || ports.isEmpty())
            return null;
        try {
            return portNumber(Integer.parseInt(name.substring(prefix.length())));
        } catch(NumberFormatException e) {
            return null;
        }
    }

    /** Whether a device of that kind may be wired to slot * CHANNELS + channel, for stations as for door cells, or by hand ({@link #MANUAL}). */
    public boolean canWireDevice(PanelDevice device, int target) {
        if(target == MANUAL)
            return canWireManually(device);
        if(target < 0)
            return true;
        int slot = target / CHANNELS, ch = target % CHANNELS;
        var module = slot < MAX_RAIL ? rail[slot] : null;
        if(device.isContinuous())
            return (module != null && module.commandsDrive() && ch == ControlModule.VFD_SPEED) || (module == ControlModule.ANALOG_IN && ch < ANALOG_CHANNELS);
        if(device.isAnalogDisplay())
            return module == ControlModule.ANALOG_OUT && ch < ANALOG_CHANNELS;
        if(device.isInput())
            return module == ControlModule.DIGITAL_IN || (module != null && module.commandsDrive() && ch < ControlModule.VFD_SPEED);
        return device.isOutput() && module == ControlModule.DIGITAL_OUT;
    }

    /** The first channel a device of that kind could take that no door cell uses, or -1. */
    public int firstFreeTarget(PanelDevice device) {
        for(int slot = 0; slot < slots(); ++slot) {
            for(int ch = 0; ch < CHANNELS; ++ch) {
                int target = slot * CHANNELS + ch;
                if(canWireDevice(device, target) && freeTarget(target, -1))
                    return target;
            }
        }
        return -1;
    }

    public List<BlockPos> drives() {
        return drives;
    }

    /** Whether the n-th found drive is set in hertz (a three-phase drive) rather than volts. */
    public boolean driveUsesHertz(int index) {
        return index >= 0 && index < drivesHertz.length && drivesHertz[index];
    }

    /** Server side, from the screen. The range is clamped to what the drive can do. */
    public void setVfd(int slot, @Nullable BlockPos target, float min, float max) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] == null || !rail[slot].commandsDrive())
            return;
        if(rail[slot] == ControlModule.DRIVE)
            target = null;
        if(target != null && !(level != null && level.isLoaded(target) && DriveLink.isDrive(level.getBlockEntity(target))))
            target = null;
        float ceiling = rail[slot] == ControlModule.DRIVE ? driveCeiling(slot) : target == null ? 10_000 : DriveLink.ceiling(level.getBlockEntity(target));
        min = Float.isFinite(min) ? Math.max(0, Math.min(min, ceiling)) : 0;
        max = Float.isFinite(max) ? Math.max(min, Math.min(max, ceiling)) : min;
        vfdTarget[slot] = target;
        vfdMin[slot] = min;
        vfdMax[slot] = max;
        lastCommand[slot] = Integer.MIN_VALUE;
        dirty = true;
        syncTimer = 2;
    }

    /** Whether a drive module puts out hertz on three phases (the fork) rather than volts on DC (stock). */
    public boolean driveAlternating(int slot) {
        return driveCores != null && slot >= 0 && slot < MAX_RAIL && driveCores[slot] != null ? driveCores[slot].alternating() : ForkHooks.get().present();
    }

    public float driveCeiling(int slot) {
        return driveCores != null && slot >= 0 && slot < MAX_RAIL && driveCores[slot] != null ? driveCores[slot].ceiling() : driveAlternating(slot) ? 100 : DcDriveCore.MAX_VOLTS;
    }

    public float driveRatedVolts(int slot) {
        return driveRatedVolts[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public float driveRatedHz(int slot) {
        return driveRatedHz[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public float driveRamp(int slot) {
        return driveRamp[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public float driveInputVolts(int slot) {
        return driveIn[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public float driveOutputVolts(int slot) {
        return driveOut[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public float driveOutputAmps(int slot) {
        return driveAmps[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public float driveOutputHz(int slot) {
        return driveHz[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public float driveSetting(int slot) {
        return driveSetting[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    /** Server side, from the screen: a drive module's rated volts, rated hertz or ramp per second, in tenths. */
    public void setDrive(int slot, int which, int tenths) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.DRIVE)
            return;
        float value = Math.max(1, tenths) / 10f;
        switch(which) {
            case 0 -> driveRatedVolts[slot] = Math.min(value, 1400);
            case 1 -> driveRatedHz[slot] = Math.min(value, 100);
            default -> driveRamp[slot] = Math.min(value, 1000);
        }
        dirty = true;
        syncTimer = 2;
    }

    private void refreshDrives() {
        var found = DriveLink.discover(level, jack);
        var hertz = new boolean[found.size()];
        for(int i = 0; i < found.size(); ++i)
            hertz[i] = DriveLink.usesHertz(level.getBlockEntity(found.get(i)));
        if(!found.equals(drives) || !Arrays.equals(hertz, drivesHertz)) {
            drives = found;
            drivesHertz = hertz;
            dirty = true;
        }
    }

    // ---- the PLC ----

    /** The OpenComputers binding supplies the view of the internal network. */
    public void setDeviceBridge(@Nullable DeviceBridge bridge) {
        this.bridge = bridge;
    }

    /**
     * One PLC module's program and what it is doing, kept by slot so two PLCs on one rail each
     * run their own. A program outlives its module: taken off the rail it waits under ORPHAN for
     * the next PLC fitted, so a PLC moved along the rail keeps its program.
     */
    private final class Plc {
        int slot;
        PlcGraph graph = new PlcGraph();
        CompoundTag graphTag = graph.save();
        int revision;
        @Nullable
        PlcRunner runner;
        float[] values = new float[0];
        List<String> messages = List.of();
        String error = "";
        boolean compiled, powered;
        @Nullable
        ElectricWire sense;
        AcReadings.Filter reading;
        final PlcIo io = new PlcIo(this);

        Plc(int slot) {
            this.slot = slot;
        }
    }

    /** The record of the PLC in that slot, made when first asked for. */
    private Plc plc(int slot) {
        var p = plcs.get(slot);
        if(p == null)
            plcs.put(slot, p = new Plc(slot));
        return p;
    }

    /** The slot of the first PLC module on the rail, or -1. */
    public int primaryPlcSlot() {
        for(int slot = 0; slot < MAX_RAIL; ++slot)
            if(rail[slot] == ControlModule.PLC)
                return slot;
        return -1;
    }

    /** The slots that hold a PLC module, in rail order. */
    public List<Integer> plcSlots() {
        var out = new ArrayList<Integer>();
        for(int slot = 0; slot < MAX_RAIL; ++slot)
            if(rail[slot] == ControlModule.PLC)
                out.add(slot);
        return out;
    }

    /** The first PLC's record, or the waiting program's when no PLC is fitted: what the one-PLC calls and the external port mean by "the PLC". */
    private Plc primaryPlc() {
        int slot = primaryPlcSlot();
        return plc(slot >= 0 ? slot : ORPHAN);
    }

    /** A PLC module fitted: a program left by one taken off the rail becomes its own, unless it has one of its own already. */
    private void plcFitted(int slot) {
        var waiting = plcs.get(ORPHAN);
        if(waiting == null)
            return;
        var own = plcs.get(slot);
        if(own != null && !own.graph.isEmpty())
            return;
        plcs.remove(ORPHAN);
        waiting.slot = slot;
        waiting.compiled = false;
        plcs.put(slot, waiting);
    }

    /** A PLC module taken off: its program waits for the next one, unless another is waiting already, in which case it stays with the slot. */
    private void plcRemoved(int slot) {
        var p = plcs.get(slot);
        if(p == null)
            return;
        p.runner = null;
        p.powered = false;
        p.sense = null;
        if(p.graph.isEmpty()) {
            plcs.remove(slot);
            return;
        }
        if(!plcs.containsKey(ORPHAN)) {
            plcs.remove(slot);
            p.slot = ORPHAN;
            plcs.put(ORPHAN, p);
        }
    }

    /** The first PLC's program as drawn; the editor copies it. */
    public PlcGraph graph() {
        return primaryPlc().graph;
    }

    /** The program of the PLC in that slot. */
    public PlcGraph graph(int slot) {
        return plc(slot).graph;
    }

    public boolean graphEmpty() {
        return graph().isEmpty();
    }

    public boolean graphEmpty(int slot) {
        return graph(slot).isEmpty();
    }

    /** Counts up whenever any program changes, so screens know to rebuild. */
    public int plcRevision() {
        int n = 0;
        for(var p : plcs.values())
            n += p.revision;
        return n;
    }

    public int plcRevision(int slot) {
        return plc(slot).revision;
    }

    /** Every block's output pins of that PLC's program, in block order, as last synced. */
    public float[] plcValues(int slot) {
        return plc(slot).values;
    }

    public List<String> plcMessages(int slot) {
        return plc(slot).messages;
    }

    /** The text of the first PLC's first rung block, for computers on the external port. */
    public String rungsText() {
        for(var node : graph().nodes)
            if(node.type == NodeType.RUNGS)
                return node.text;
        return "";
    }

    /** Server side: writes the first PLC's first rung block, adding one when there is none. */
    public void setRungsText(String text) {
        var p = primaryPlc();
        PlcGraph.Node rungs = null;
        for(var node : p.graph.nodes)
            if(node.type == NodeType.RUNGS) {
                rungs = node;
                break;
            }
        if(rungs == null)
            rungs = p.graph.add(NodeType.RUNGS, 20, 20);
        if(rungs == null)
            return;
        rungs.text = text == null ? "" : text;
        setGraph(p, p.graph.save());
    }

    /** The first PLC's compile or scan error, or an empty string. */
    public String plcError() {
        return primaryPlc().error;
    }

    public String plcError(int slot) {
        return plc(slot).error;
    }

    public boolean plcPowered() {
        return primaryPlc().powered;
    }

    public boolean plcPowered(int slot) {
        return plc(slot).powered;
    }

    public boolean hasPlc() {
        return hasModule(ControlModule.PLC);
    }

    /** Devices the PLC can see, each as alias, type, then its method names; synced for the screen. */
    public List<List<String>> plcDevices() {
        return plcDevices;
    }

    public Map<String, Double> plcBits() {
        return plcBits;
    }

    private static boolean isBitName(String name) {
        if(name.length() < 2)
            return false;
        char kind = name.charAt(0);
        return (kind == 'C' || kind == 'N' || kind == 'T') && name.substring(1).chars().allMatch(Character::isDigit);
    }

    /** Server side: a new program for the first PLC, compiled now; the error is kept for the screen and the port. */
    public void setGraph(CompoundTag tag) {
        setGraph(primaryPlc(), tag);
    }

    /** Server side, from the editor: a new program for the PLC in that slot. */
    public void setGraph(int slot, CompoundTag tag) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.PLC)
            return;
        setGraph(plc(slot), tag);
    }

    private void setGraph(Plc p, CompoundTag tag) {
        p.graph = PlcGraph.load(tag);
        p.graph.sanitise();
        p.graphTag = p.graph.save();
        ++p.revision;
        Arrays.fill(plcVfd, false);
        Arrays.fill(plcSpeed, -1);
        compilePlc(p);
        dirty = true;
        syncTimer = 2;
    }

    /** A program read from a tag, the editor's or the save's: taken only when it differs, so a sync does not restart the scan. */
    private void loadGraph(Plc p, CompoundTag newGraph) {
        if(newGraph.equals(p.graphTag))
            return;
        p.graphTag = newGraph.copy();
        p.graph = PlcGraph.load(newGraph);
        ++p.revision;
        p.compiled = false;
    }

    private void compilePlc(Plc p) {
        p.compiled = true;
        if(p.graph.isEmpty()) {
            p.runner = null;
            p.error = "";
            return;
        }
        try {
            p.runner = PlcRunner.compile(p.graph, p.io, () -> plcDevices, plcBits);
            p.error = "";
        } catch(PlcRunner.CompileError e) {
            p.runner = null;
            var node = p.graph.node(e.node);
            p.error = "#" + e.node + " " + (node == null ? "" : node.type.title) + ": " + e.getMessage();
        }
    }

    /** Every fitted, powered PLC scans its program once; with none running, what they told the drives is withdrawn. */
    private void scanPlcs() {
        boolean ran = false;
        for(var entry : plcs.entrySet()) {
            int slot = entry.getKey();
            var p = entry.getValue();
            if(slot < 0 || rail[slot] != ControlModule.PLC)
                continue;
            if(!p.compiled)
                compilePlc(p);
            if(p.runner == null || !p.powered)
                continue;
            ran = true;
            p.runner.scan();
            var error = p.runner.lastError();
            if(!error.equals(p.error)) {
                p.error = error;
                dirty = true;
            }
            if(level != null && level.getGameTime() % 10 == 0) {
                var values = p.runner.values();
                var messages = p.runner.messages();
                if(!Arrays.equals(values, p.values) || !messages.equals(p.messages)) {
                    p.values = values;
                    p.messages = messages;
                    dirty = true;
                }
            }
        }
        if(!ran) {
            Arrays.fill(plcVfd, false);
            Arrays.fill(plcSpeed, -1);
        }
    }

    /** A name the program or the external port reads: NaN when unknown. */
    /** S1, S2, ...: the text tags. */
    public static boolean isTextName(String name) {
        return name.length() > 1 && name.charAt(0) == 'S' && name.substring(1).chars().allMatch(Character::isDigit);
    }

    /** A text tag's value, empty when unwritten; null for a name that is not a text tag. */
    @Nullable
    public String plcReadText(String name) {
        name = name.toUpperCase(Locale.ROOT);
        return isTextName(name) ? plcText.getOrDefault(name, "") : null;
    }

    public boolean plcWriteText(String name, String text) {
        name = name.toUpperCase(Locale.ROOT);
        if(!isTextName(name))
            return false;
        if(text == null)
            text = "";
        if(text.length() > 200)
            text = text.substring(0, 200);
        if(!text.equals(plcText.get(name))) {
            plcText.put(name, text);
            setChanged();
        }
        return true;
    }

    public double plcRead(String name) {
        name = name.toUpperCase(Locale.ROOT);
        if(isBitName(name))
            return plcBits.getOrDefault(name, 0.0);
        return plcIo.read(name);
    }

    /** From the external port: network bits and coils go to the program, anything else to the cabinet. */
    public boolean plcWrite(String name, double value) {
        name = name.toUpperCase(Locale.ROOT);
        if(isBitName(name) && name.charAt(0) != 'T') {
            plcBits.put(name, value);
            return true;
        }
        return plcIo.write(name, value);
    }

    /** Parses X1.1-style names: letter, ID, dot, channel; the ID as written, the channel from 0. */
    private static int[] slotChannel(String name) {
        int dot = name.indexOf('.');
        if(dot < 2)
            return null;
        try {
            return new int[] {Integer.parseInt(name.substring(1, dot)), Integer.parseInt(name.substring(dot + 1)) - 1};
        } catch(NumberFormatException e) {
            return null;
        }
    }

    /** Index of an AI1.2-style analog name (slot * ANALOG_CHANNELS + channel) for the PLC asking, the module found by its ID, or -1. */
    private int analogIndex(String name, int plc) {
        int dot = name.indexOf('.');
        if(dot < 3)
            return -1;
        try {
            int id = Integer.parseInt(name.substring(2, dot));
            int ch = Integer.parseInt(name.substring(dot + 1)) - 1;
            boolean in = name.charAt(1) == 'I';
            int slot = slotWithId(id, m -> m == (in ? ControlModule.ANALOG_IN : ControlModule.ANALOG_OUT), plc);
            return slot < 0 || ch < 0 || ch >= ANALOG_CHANNELS ? -1 : slot * ANALOG_CHANNELS + ch;
        } catch(NumberFormatException e) {
            return -1;
        }
    }

    /** The fire alarm panel found over the Cat6 that is loaded right now, or null. */
    @Nullable
    public com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlockEntity firePanel() {
        if(level == null)
            return null;
        for(var at : firePanels)
            if(level.isLoaded(at) && level.getBlockEntity(at) instanceof com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlockEntity panel)
                return panel;
        return null;
    }

    /**
     * The fire alarm panel's tags: FA or FA.ALARM, FA.TROUBLE, FA.SILENCED, FA.POWER, FA.DRILL,
     * and FA.n for the device at address n, 1 tripped or pulled. NaN with no panel on the network.
     */
    private double readFireTag(String name) {
        var panel = firePanel();
        if(panel == null)
            return Double.NaN;
        if(name.equals("FA"))
            return panel.inAlarm() ? 1 : 0;
        if(!name.startsWith("FA."))
            return Double.NaN;
        var what = name.substring(3);
        switch(what) {
            case "ALARM": return panel.inAlarm() ? 1 : 0;
            case "TROUBLE": return panel.state() == com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlockEntity.State.TROUBLE ? 1 : 0;
            case "SILENCED": return panel.silenced() ? 1 : 0;
            case "POWER": return panel.powered() ? 1 : 0;
            case "DRILL": return panel.drill() ? 1 : 0;
            default: break;
        }
        try {
            if(what.startsWith("Z")) {
                int zone = Integer.parseInt(what.substring(1));
                return zone >= 1 && zone <= com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlockEntity.MAX_ZONES ? (panel.zoneAlarm(zone) ? 1 : 0) : Double.NaN;
            }
            return panel.deviceTripped(Integer.parseInt(what));
        } catch(NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** Writable fire alarm tags: FA.SILENCE, FA.RESET and FA.DRILL, each acting on a nonzero value. */
    private boolean writeFireTag(String name, double value) {
        var panel = firePanel();
        if(panel == null || !name.startsWith("FA."))
            return false;
        boolean probe = Double.isNaN(value);
        switch(name.substring(3)) {
            case "SILENCE" -> { if(!probe && value != 0) panel.plcSilence(); }
            case "RESET" -> { if(!probe && value != 0) panel.plcReset(); }
            case "DRILL" -> { if(!probe) panel.plcDrill(value != 0); }
            default -> { return false; }
        }
        return true;
    }

    private final class PlcIo implements PlcProgram.Io {
        /** The PLC this view belongs to, or null for the cabinet's own: rungs, the external port, computers and HMIs, which see every module. */
        @Nullable
        private final Plc owner;

        PlcIo() {
            this(null);
        }

        PlcIo(@Nullable Plc owner) {
            this.owner = owner;
        }

        private int me() {
            return owner == null ? -1 : owner.slot;
        }

        @Override
        public long dayTime() {
            return level == null ? 0 : level.getDayTime() % 24000;
        }

        @Override
        public double read(String name) {
            if(name.equals("E"))
                return isEStopped() ? 1 : 0;
            if(name.startsWith("SHIP"))
                return seesAny(ControlModule.SHIP_INSTRUMENT, me()) ? readShipTag(name) : Double.NaN;
            int relay = relaySlot(name, me());
            if(relay >= 0)
                return readRelayTag(relay, name);
            if(name.startsWith("FA"))
                return readFireTag(name);
            if(name.startsWith("RS")) {
                var port = portOf(name);
                return port == null ? Double.NaN : port.output();
            }
            if(name.startsWith("RI")) {
                var port = portOf(name, "RI");
                return port == null ? Double.NaN : port.input();
            }
            if(name.startsWith("B") && name.indexOf('.') > 1) {
                int dot = name.indexOf('.');
                try {
                    var station = stationNumber(Integer.parseInt(name.substring(1, dot)));
                    int cell = Integer.parseInt(name.substring(dot + 1)) - 1;
                    return station != null && cell >= 0 && cell < StationBlockEntity.CELLS && station.device(cell) != null ? station.deviceState(cell) : Double.NaN;
                } catch(NumberFormatException e) {
                    return Double.NaN;
                }
            }
            if(name.startsWith("AI") || name.startsWith("AO")) {
                int i = analogIndex(name, me());
                if(i < 0)
                    return Double.NaN;
                boolean in = name.charAt(1) == 'I';
                if(rail[i / ANALOG_CHANNELS] != (in ? ControlModule.ANALOG_IN : ControlModule.ANALOG_OUT))
                    return Double.NaN;
                return in ? analogIn[i] : analogOut[i];
            }
            if(name.equals("P"))
                return powered ? 1 : 0;
            if(name.startsWith("D") && name.length() > 1 && name.indexOf('.') < 0) {
                try {
                    int cell = Integer.parseInt(name.substring(1)) - 1;
                    return cell >= 0 && cell < MAX_CELLS && panel[cell] != null ? deviceState(cell) : Double.NaN;
                } catch(NumberFormatException e) {
                    return Double.NaN;
                }
            }
            if(name.startsWith("Q") && name.length() > 1 && Character.isDigit(name.charAt(1)))
                return readBreakerTag(name);
            if(name.startsWith("V")) {
                int dot = name.indexOf('.');
                if(dot < 2)
                    return Double.NaN;
                int slot;
                try {
                    slot = slotWithId(Integer.parseInt(name.substring(1, dot)), ControlModule::commandsDrive, me());
                } catch(NumberFormatException e) {
                    return Double.NaN;
                }
                if(slot < 0)
                    return Double.NaN;
                return switch(name.substring(dot + 1)) {
                    case "RUN" -> vfdRun[slot] ? 1 : 0;
                    case "HZ" -> rail[slot] == ControlModule.DRIVE ? driveHz[slot] : Double.NaN;
                    case "OUT" -> rail[slot] == ControlModule.DRIVE ? driveOut[slot] : Double.NaN;
                    case "AMPS" -> rail[slot] == ControlModule.DRIVE ? driveAmps[slot] : Double.NaN;
                    case "IN" -> rail[slot] == ControlModule.DRIVE ? driveIn[slot] : Double.NaN;
                    case "START" -> plcVfd[slot * 3] ? 1 : 0;
                    case "STOP" -> plcVfd[slot * 3 + 1] ? 1 : 0;
                    case "REVERSE" -> plcVfd[slot * 3 + 2] ? 1 : 0;
                    case "SPEED" -> speedPercent(slot);
                    case "MODE" -> driveMode[slot];
                    default -> Double.NaN;
                };
            }
            var sc = slotChannel(name);
            if(sc == null || sc[1] < 0)
                return Double.NaN;
            int slot = ioSlot(name.charAt(0), sc[0], me()), ch = sc[1];
            if(slot < 0)
                return Double.NaN;
            return switch(name.charAt(0)) {
                case 'X' -> ch < CHANNELS && (rail[slot] == ControlModule.DIGITAL_IN || (rail[slot] != null && rail[slot].commandsDrive() && ch < ControlModule.VFD_SPEED)) ? (inputs[slot * CHANNELS + ch] ? 1 : 0) : Double.NaN;
                case 'Y' -> ch < CHANNELS && rail[slot] == ControlModule.DIGITAL_OUT ? (outputs[slot * CHANNELS + ch] ? 1 : 0) : Double.NaN;
                case 'R' -> ch < RELAY_CHANNELS && rail[slot] == ControlModule.RELAY ? (relays[slot * RELAY_CHANNELS + ch] ? 1 : 0) : Double.NaN;
                default -> Double.NaN;
            };
        }

        @Override
        public boolean exists(String name) {
            return !Double.isNaN(read(name));
        }

        /** A NaN value only asks whether the name may be written. */
        @Override
        public boolean write(String name, double value) {
            boolean probe = Double.isNaN(value);
            int relay = relaySlot(name, me());
            if(relay >= 0)
                return writeRelayTag(relay, name, value);
            if(name.startsWith("FA"))
                return writeFireTag(name, value);
            if(name.startsWith("RS")) {
                var port = portOf(name);
                if(port == null)
                    return false;
                if(!probe)
                    port.setOutput((int) Math.round(value));
                return true;
            }
            if(name.startsWith("AO")) {
                int i = analogIndex(name, me());
                if(i < 0 || rail[i / ANALOG_CHANNELS] != ControlModule.ANALOG_OUT)
                    return false;
                if(!probe)
                    analogOut[i] = (float) value;
                return true;
            }
            if(name.startsWith("Q") && name.length() > 1 && Character.isDigit(name.charAt(1)))
                return writeBreakerTag(name, value);
            if(name.startsWith("V")) {
                int dot = name.indexOf('.');
                if(dot < 2)
                    return false;
                int slot;
                try {
                    slot = slotWithId(Integer.parseInt(name.substring(1, dot)), ControlModule::commandsDrive, me());
                } catch(NumberFormatException e) {
                    return false;
                }
                if(slot < 0)
                    return false;
                switch(name.substring(dot + 1)) {
                    case "START" -> { if(!probe) plcVfd[slot * 3] = value != 0; }
                    case "STOP" -> { if(!probe) plcVfd[slot * 3 + 1] = value != 0; }
                    case "REVERSE" -> { if(!probe) plcVfd[slot * 3 + 2] = value != 0; }
                    case "SPEED" -> { if(!probe) plcSpeed[slot] = (float) value; }
                    default -> { return false; }
                }
                return true;
            }
            var sc = slotChannel(name);
            if(sc == null || sc[1] < 0)
                return false;
            int slot = ioSlot(name.charAt(0), sc[0], me()), ch = sc[1];
            if(slot < 0)
                return false;
            switch(name.charAt(0)) {
                case 'Y' -> {
                    if(ch >= CHANNELS || rail[slot] != ControlModule.DIGITAL_OUT)
                        return false;
                    if(!probe)
                        setOutput(slot, ch, value != 0);
                    return true;
                }
                case 'R' -> {
                    if(ch >= RELAY_CHANNELS || rail[slot] != ControlModule.RELAY)
                        return false;
                    if(!probe)
                        setRelay(slot, ch, value != 0);
                    return true;
                }
                default -> {
                    return false;
                }
            }
        }

        @Override
        public @Nullable Object call(String alias, String method, List<Object> args) throws Exception {
            return bridge == null ? null : bridge.call(alias, method, args);
        }

        @Override
        public @Nullable String readText(String name) {
            return plcReadText(name);
        }

        @Override
        public boolean writeText(String name, String value) {
            return plcWriteText(name, value);
        }

        @Override
        public boolean hasDevice(String alias) {
            for(var device : plcDevices)
                if(device.get(0).equals(alias))
                    return true;
            return false;
        }
    }

    /**
     * The scan screen's report. Server side. The controls section lists what hangs on the
     * controls jack with the PLC tags that reach it, each read live and marked writable or not:
     * stations and their door devices, redstone ports, the fire alarm panel with its zones and
     * devices, the drives and the VFD modules that run them, the HMIs. The computer section is
     * every OpenComputers device on the PC jack with its methods, documentation and live readings.
     */
    public net.minecraft.nbt.CompoundTag scanDevices() {
        var report = DeviceScan.report(bridge);
        report.put("Cabinet", scanCabinet());
        var controls = new net.minecraft.nbt.ListTag();
        for(var station : stationEntities()) {
            int n = station.station();
            var g = DeviceScan.group(controls, "Station " + n, station.networkJack().label(), station.getBlockPos());
            boolean any = false;
            for(int cell = 0; cell < StationBlockEntity.CELLS; ++cell) {
                var device = station.device(cell);
                if(device == null)
                    continue;
                any = true;
                String label = station.labelOf(cell);
                DeviceScan.tag(g, plcIo, "B" + n + "." + (cell + 1), deviceTitle(device) + (label.isEmpty() ? "" : " \"" + label + "\"") + " in cell " + (cell + 1));
            }
            if(!any)
                DeviceScan.note(g, "no devices in its cells");
        }
        for(var port : portEntities()) {
            int n = port.number();
            var g = DeviceScan.group(controls, "Redstone port " + n, port.networkJack().label(), port.getBlockPos());
            DeviceScan.tag(g, plcIo, "RS" + n, "the redstone it puts out, 0 to 15");
            DeviceScan.tag(g, plcIo, "RI" + n, "the redstone it reads from the block it faces, 0 to 15");
        }
        var panel = firePanel();
        if(panel != null) {
            var g = DeviceScan.group(controls, "Fire alarm panel", panel.networkJack().label(), panel.getBlockPos());
            DeviceScan.tag(g, plcIo, "FA", "1 while the panel is in alarm");
            DeviceScan.tag(g, plcIo, "FA.TROUBLE", "1 while the panel shows trouble: a device missing or not spliced");
            DeviceScan.tag(g, plcIo, "FA.SILENCED", "1 while the horns are silenced");
            DeviceScan.tag(g, plcIo, "FA.POWER", "1 while the panel has power");
            DeviceScan.tag(g, plcIo, "FA.DRILL", "1 during a drill; write 1 to start one, 0 to end it");
            DeviceScan.tag(g, plcIo, "FA.SILENCE", "write 1 to silence the horns");
            DeviceScan.tag(g, plcIo, "FA.RESET", "write 1 to reset the panel");
            for(int zone = 1; zone <= com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlockEntity.MAX_ZONES; ++zone)
                if(panel.zoneCount(zone) > 0)
                    DeviceScan.tag(g, plcIo, "FA.Z" + zone, "zone " + panel.zoneName(zone) + ", " + panel.zoneCount(zone) + " device(s); 1 while one is in alarm");
            var devices = new ArrayList<>(panel.devices());
            devices.sort(java.util.Comparator.comparingInt(com.nolanbaker.pgmodernized.conduit.fire.FireDevice::address));
            for(var device : devices)
                DeviceScan.tag(g, plcIo, "FA." + device.address(), device.display() + "; 1 while tripped or pulled");
        }
        if(level != null) {
            for(var at : drives) {
                if(!level.isLoaded(at))
                    continue;
                var be = level.getBlockEntity(at);
                if(!DriveLink.isDrive(be))
                    continue;
                String label = be instanceof INetworkJack j ? j.networkJack().label() : "";
                var g = DeviceScan.group(controls, level.getBlockState(at).getBlock().getName().getString(), label, at);
                boolean any = false;
                for(int slot = 0; slot < MAX_RAIL; ++slot) {
                    if(rail[slot] != ControlModule.VFD || !at.equals(vfdTarget[slot]))
                        continue;
                    any = true;
                    String v = "V" + (slot + 1) + ".";
                    DeviceScan.note(g, "run by the VFD module in slot " + (slot + 1) + ", " + vfdMin[slot] + " to " + vfdMax[slot] + (DriveLink.usesHertz(be) ? " Hz" : " V"));
                    DeviceScan.tag(g, plcIo, v + "RUN", "1 while the module runs the drive");
                    DeviceScan.tag(g, plcIo, v + "START", "the program's Start; write 1 to run");
                    DeviceScan.tag(g, plcIo, v + "STOP", "the program's Stop; write 1 to stop");
                    DeviceScan.tag(g, plcIo, v + "REVERSE", "the program's Reverse");
                    DeviceScan.tag(g, plcIo, v + "SPEED", "the program's speed reference, 0 to 100");
                    DeviceScan.tag(g, plcIo, v + "MODE", "the module's mode selector");
                }
                if(!any)
                    DeviceScan.note(g, "no VFD module targets this drive; pick it in a VFD module's screen");
            }
            for(var at : DriveLink.discoverAll(level, jack, com.nolanbaker.pgmodernized.device.hmi.HmiBlockEntity.class)) {
                if(level.getBlockEntity(at) instanceof com.nolanbaker.pgmodernized.device.hmi.HmiBlockEntity hmi) {
                    var g = DeviceScan.group(controls, "HMI", hmi.networkJack().label(), at);
                    DeviceScan.note(g, "shows and sets this cabinet's tags from its own screen; nothing for the program to address");
                }
            }
        }
        report.put("Controls", controls);
        return report;
    }

    /**
     * The cabinet's own section of the scan: the door with its devices, the E-stop and the bus,
     * then every module on the rail with the tags that reach it, then the program memory the
     * program, an HMI or a computer has written so far.
     */
    private net.minecraft.nbt.ListTag scanCabinet() {
        var cabinet = new net.minecraft.nbt.ListTag();
        var door = DeviceScan.group(cabinet, "Door", cabinetLabel, worldPosition);
        DeviceScan.tag(door, plcIo, "P", "1 while the control bus is live");
        DeviceScan.tag(door, plcIo, "E", "1 while an E-stop is pressed");
        for(int cell = 0; cell < MAX_CELLS; ++cell) {
            var device = panel[cell];
            if(device == null)
                continue;
            String label = labels[cell];
            DeviceScan.tag(door, plcIo, "D" + (cell + 1), deviceTitle(device) + (label.isEmpty() ? "" : " \"" + label + "\"") + " in door cell " + (cell + 1));
        }
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            var module = rail[slot];
            if(module == null)
                continue;
            int n = stationId(slot);
            String tag = tagOf(slot);
            String title = ModItems.CONTROL_MODULES.get(module).asStack().getHoverName().getString() + ", slot " + (slot + 1) + (module == ControlModule.POWER_SUPPLY ? "" : ", ID " + n);
            var g = DeviceScan.group(cabinet, module.isRelayDevice() ? tag + "  " + title : title, "", null);
            switch(module) {
                case DIGITAL_IN -> {
                    for(int ch = 0; ch < CHANNELS; ++ch)
                        DeviceScan.tag(g, plcIo, "X" + n + "." + (ch + 1), "input channel " + (ch + 1));
                }
                case DIGITAL_OUT -> {
                    for(int ch = 0; ch < CHANNELS; ++ch)
                        DeviceScan.tag(g, plcIo, "Y" + n + "." + (ch + 1), "output channel " + (ch + 1));
                }
                case RELAY -> {
                    for(int ch = 0; ch < RELAY_CHANNELS; ++ch)
                        DeviceScan.tag(g, plcIo, "R" + n + "." + (ch + 1), "relay contact " + (ch + 1));
                }
                case ANALOG_IN -> {
                    for(int ch = 0; ch < ANALOG_CHANNELS; ++ch)
                        DeviceScan.tag(g, plcIo, "AI" + n + "." + (ch + 1), "analog input " + (ch + 1) + ": volts, or 0 to 100 from a wired dial");
                }
                case ANALOG_OUT -> {
                    for(int ch = 0; ch < ANALOG_CHANNELS; ++ch)
                        DeviceScan.tag(g, plcIo, "AO" + n + "." + (ch + 1), "analog output " + (ch + 1) + ", put out as volts on its terminal");
                }
                case VFD, DRIVE -> {
                    String v = "V" + n + ".";
                    DeviceScan.tag(g, plcIo, v + "RUN", "1 while the module runs the drive");
                    DeviceScan.tag(g, plcIo, v + "HZ", "the drive's output frequency");
                    DeviceScan.tag(g, plcIo, v + "OUT", "the drive's output volts");
                    DeviceScan.tag(g, plcIo, v + "AMPS", "the drive's amps");
                    DeviceScan.tag(g, plcIo, v + "IN", "the drive's line volts");
                    DeviceScan.tag(g, plcIo, v + "START", "the program's Start; write 1 to run");
                    DeviceScan.tag(g, plcIo, v + "STOP", "the program's Stop; write 1 to stop");
                    DeviceScan.tag(g, plcIo, v + "REVERSE", "the program's Reverse");
                    DeviceScan.tag(g, plcIo, v + "SPEED", "the program's speed reference, 0 to 100");
                    DeviceScan.tag(g, plcIo, v + "MODE", "0 the control pins run it, 1 the program does");
                    String[] pins = {"Start", "Stop", "Reverse"};
                    for(int ch = 0; ch < pins.length; ++ch)
                        DeviceScan.tag(g, plcIo, "X" + n + "." + (ch + 1), "the " + pins[ch] + " pin, 1 at 12 V or more against COM");
                }
                case CONTACTOR -> {
                    DeviceScan.tag(g, plcIo, tag, "1 while pulled in; also .13, .14, .NO");
                    DeviceScan.tag(g, plcIo, tag + ".NC", "1 while dropped out; also .21, .22");
                    DeviceScan.tag(g, plcIo, tag + ".COIL", "the coil; write 1 or 0 to drive it from the program");
                    DeviceScan.tag(g, plcIo, tag + ".OL", "1 while the overload is tripped");
                    DeviceScan.tag(g, plcIo, tag + ".95", "the overload's NC, open when tripped; also .96");
                    DeviceScan.tag(g, plcIo, tag + ".97", "the overload's NO, closed when tripped; also .98");
                    DeviceScan.tag(g, plcIo, tag + ".A", "amps on the hottest pole");
                    DeviceScan.tag(g, plcIo, tag + ".POLES", "poles fitted");
                    DeviceScan.tag(g, plcIo, tag + ".RESET", "write 1 to reset the overload");
                }
                case CONTROL_RELAY -> {
                    DeviceScan.tag(g, plcIo, tag, "1 while pulled in; also .13, .14, .NO");
                    DeviceScan.tag(g, plcIo, tag + ".NC", "1 while dropped out; also .21, .22");
                    DeviceScan.tag(g, plcIo, tag + ".COIL", "the coil; write 1 or 0 to drive it from the program");
                }
                case TIMER_RELAY -> {
                    DeviceScan.tag(g, plcIo, tag, "1 while its contact is on; also .13, .14, .NO");
                    DeviceScan.tag(g, plcIo, tag + ".NC", "the opposite; also .21, .22");
                    DeviceScan.tag(g, plcIo, tag + ".IN", "its input; write 1 or 0 to drive it from the program");
                    DeviceScan.tag(g, plcIo, tag + ".ELAPSED", "seconds since its input changed");
                }
                case VOLTAGE_MONITOR -> {
                    DeviceScan.tag(g, plcIo, tag, "1 while the supply is good; also .13, .14, .NO");
                    DeviceScan.tag(g, plcIo, tag + ".NC", "1 while it has tripped; also .21, .22");
                    DeviceScan.tag(g, plcIo, tag + ".V", "the lowest phase it reads, volts, the way it is set to read");
                    DeviceScan.tag(g, plcIo, tag + ".FAULT", "0 fine, 1 under voltage, 2 over voltage, 3 phase sequence, 4 phase loss");
                    DeviceScan.tag(g, plcIo, tag + ".HZ", "line frequency from its senses, 0 when it cannot tell");
                    DeviceScan.tag(g, plcIo, tag + ".V1", "L1 to N, volts");
                    DeviceScan.tag(g, plcIo, tag + ".V2", "L2 to N, volts");
                    DeviceScan.tag(g, plcIo, tag + ".V3", "L3 to N, volts");
                    DeviceScan.tag(g, plcIo, tag + ".V12", "L1 to L2, volts");
                    DeviceScan.tag(g, plcIo, tag + ".V23", "L2 to L3, volts");
                    DeviceScan.tag(g, plcIo, tag + ".V31", "L3 to L1, volts");
                }
                case SHIP_INSTRUMENT -> {
                    DeviceScan.tag(g, plcIo, "SHIP", "1 while the console rides a physics body");
                    DeviceScan.tag(g, plcIo, "SHIP.HDG", "heading of the bow (the console's back) in degrees, 0 north, 90 east");
                    DeviceScan.tag(g, plcIo, "SHIP.PITCH", "pitch in degrees, bow up positive");
                    DeviceScan.tag(g, plcIo, "SHIP.ROLL", "roll in degrees, right side down positive");
                    DeviceScan.tag(g, plcIo, "SHIP.HDGRATE", "turn rate, degrees a second");
                    DeviceScan.tag(g, plcIo, "SHIP.PITCHRATE", "pitch rate, degrees a second");
                    DeviceScan.tag(g, plcIo, "SHIP.ROLLRATE", "roll rate, degrees a second");
                    DeviceScan.tag(g, plcIo, "SHIP.ALT", "the console's height in the world; also .Y");
                    DeviceScan.tag(g, plcIo, "SHIP.X", "the console's x in the world");
                    DeviceScan.tag(g, plcIo, "SHIP.Z", "the console's z in the world");
                    DeviceScan.tag(g, plcIo, "SHIP.SPD", "speed over the ground, metres a second");
                    DeviceScan.tag(g, plcIo, "SHIP.VS", "climb rate, metres a second");
                }
                case REACTOR_INSTRUMENT -> {
                    DeviceScan.tag(g, plcIo, tag, "1 while the linked plant block answers");
                    DeviceScan.tag(g, plcIo, tag + ".RAD", "dose rate in grays an hour at the linked block, or here when unlinked");
                    if(linkTarget[slot] == null)
                        DeviceScan.note(g, StaCompat.LOADED ? "not linked: sneak-click the module item on a reactor, turbine, pump or other plant block before fitting it"
                                : "needs Create: Split the Atom");
                    else {
                        DeviceScan.note(g, "linked to " + linkTarget[slot].toShortString());
                        for(var t : StaCompat.tags(level, linkTarget[slot], plantProbe(slot)))
                            DeviceScan.tag(g, plcIo, tag + "." + t[0], t[1]);
                        DeviceScan.tag(g, plcIo, tag + ".TEMP", "the system's temperature: its core, steam, inlet or basin, whichever it has");
                        DeviceScan.tag(g, plcIo, tag + ".PRESS", "the system's pressure, kPa");
                        DeviceScan.tag(g, plcIo, tag + ".FLOW", "the system's flow, mB a tick");
                        DeviceScan.tag(g, plcIo, tag + ".LEVEL", "the system's level, percent");
                        DeviceScan.tag(g, plcIo, tag + ".POWER", "fission power, turbine output or generator output, whichever it has");
                        DeviceScan.tag(g, plcIo, tag + ".RODS", "control rod insertion, percent");
                        if(StaCompat.isReactor(level, linkTarget[slot]))
                            DeviceScan.tag(g, plcIo, tag + ".SCRAM", "write 1 to drop every control rod of the reactor");
                    }
                }
                default -> DeviceScan.note(g, "no tags of its own");
            }
        }
        var memory = DeviceScan.group(cabinet, "Program memory", "", null);
        var bits = new ArrayList<>(plcBits.keySet());
        bits.sort(java.util.Comparator.comparing((String s) -> s.charAt(0)).thenComparingInt(s -> Integer.parseInt(s.substring(1))));
        for(var name : bits) {
            String kind = switch(name.charAt(0)) {
                case 'C' -> "coil";
                case 'N' -> "network bit, the HMI and program handshake";
                default -> "timer";
            };
            DeviceScan.entry(memory, name, kind, DeviceScan.format(plcBits.get(name)), name.charAt(0) != 'T');
        }
        var texts = new ArrayList<>(plcText.keySet());
        texts.sort(java.util.Comparator.comparingInt(s -> Integer.parseInt(s.substring(1))));
        for(var name : texts)
            DeviceScan.entry(memory, name, "text", "\"" + plcText.get(name) + "\"", true);
        if(bits.isEmpty() && texts.isEmpty())
            DeviceScan.note(memory, "nothing written yet: C1.., N1.., T1.. and S1.. appear here once the program, an HMI or a computer writes them");
        return cabinet;
    }

    /** "Momentary button" from {@code momentary_button}. */
    private static String deviceTitle(PanelDevice device) {
        var words = device.id().replace('_', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private void refreshPlcDevices() {
        var found = new ArrayList<List<String>>();
        if(bridge != null) {
            for(var device : bridge.devices()) {
                var entry = new ArrayList<String>();
                entry.add(device.alias());
                entry.add(device.type());
                entry.addAll(device.methods());
                found.add(entry);
            }
        }
        if(!found.equals(plcDevices)) {
            plcDevices = found;
            dirty = true;
            for(var p : plcs.values())
                if(!p.error.isEmpty() && p.runner == null)
                    compilePlc(p);   // a device that was missing may be here now
        }
    }

    // ---- the mounting plate: rails, ducts and where the modules stand ----

    public int railCount() {
        return plateRails.size();
    }

    /** Rail {@code i}: its two ends and its centre line, {x1, x2, y} in 16ths. */
    public double[] rail(int i) {
        var r = plateRails.get(i);
        return new double[] {r[0] / (double) PlateLayout.E, r[1] / (double) PlateLayout.E, r[2] / (double) PlateLayout.E};
    }

    public int ductCount() {
        return plateDucts.size();
    }

    /** Duct {@code i}: {x1, y1, x2, y2} in 16ths. */
    public double[] duct(int i) {
        return PlateLayout.ductRect(plateDucts.get(i));
    }

    /** The centre of a module's body along x, 16ths. */
    public double moduleX(int slot) {
        return slotX[slot] / (double) PlateLayout.E;
    }

    /** The foot of a module's body, 16ths. */
    public double moduleY(int slot) {
        return slotY[slot] / (double) PlateLayout.E;
    }

    /** A module's body {x1, y1, x2, y2} in 16ths, or null for an empty slot (a drive's tail included). */
    public double[] moduleBox(int slot) {
        var module = module(slot);
        return module == null ? null : PlateLayout.moduleRect(slotX[slot], slotY[slot], module.width());
    }

    /** The slot whose module stands under a point on the plate, or -1. */
    public int moduleAt(double x, double y) {
        for(int slot = 0; slot < slots(); ++slot) {
            var box = moduleBox(slot);
            if(box != null && PlateLayout.contains(box, x, y))
                return slot;
        }
        return -1;
    }

    /** The rail under a point, or -1. */
    public int railAt(double x, double y) {
        for(int i = 0; i < plateRails.size(); ++i)
            if(PlateLayout.contains(PlateLayout.railRect(plateRails.get(i)), x, y))
                return i;
        return -1;
    }

    /** The duct under a point, or -1. */
    public int ductAt(double x, double y) {
        for(int i = 0; i < plateDucts.size(); ++i)
            if(PlateLayout.contains(PlateLayout.ductRect(plateDucts.get(i)), x, y))
                return i;
        return -1;
    }

    /** The rail a module dropped at a point would clip onto: the point over its span and within the band a module on it fills, the nearest of those, or -1. */
    public int railFor(double x, double y) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for(int i = 0; i < plateRails.size(); ++i) {
            var r = rail(i);
            if(x < r[0] - 0.5 || x > r[1] + 0.5)
                continue;
            double foot = r[2] - PlateLayout.RAIL_DROP;
            if(y < foot - 0.75 || y > foot + PlateLayout.MODULE_H + 0.75)
                continue;
            double d = Math.abs(y - (foot + PlateLayout.MODULE_H / 2));
            if(d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** The rail a module stands on, or -1. */
    public int railOf(int slot) {
        var box = moduleBox(slot);
        if(box == null)
            return -1;
        for(int i = 0; i < plateRails.size(); ++i)
            if(PlateLayout.carries(plateRails.get(i), box, slotY[slot]))
                return i;
        return -1;
    }

    /** Which section's plate a rectangle lies within, or -1 when it crosses a wall or reaches outside. */
    private int sectionOfRect(double[] rect) {
        if(rect == null)
            return -1;
        for(int s = 0; s < sections; ++s)
            if(PlateLayout.inside(rect, sectionOffset(s)))
                return s;
        return -1;
    }

    private boolean plateEmpty(int section) {
        for(var r : plateRails)
            if(sectionOfRect(PlateLayout.railRect(r)) == section)
                return false;
        for(var d : plateDucts)
            if(sectionOfRect(PlateLayout.ductRect(d)) == section)
                return false;
        return true;
    }

    /** A section's rails and ducts as every cabinet starts with them. */
    private void defaultPlate(int section) {
        var off = sectionOffset(section);
        plateRails.addAll(PlateLayout.defaultRails(off));
        plateDucts.addAll(PlateLayout.defaultDucts(off));
    }

    /** The plate from the tag; a cabinet saved before the plate could be laid out gets the default plate with its modules where the fixed slots stood. */
    private void readPlate(CompoundTag tag) {
        plateRails.clear();
        plateDucts.clear();
        if(!tag.contains("SlotX")) {
            int n = ControlsCabinetBlock.sectionsOf(getBlockState());
            for(int s = 0; s < n; ++s)
                defaultPlate(s);
            for(int slot = 0; slot < MAX_RAIL; ++slot) {
                var off = sectionOffset(slot / ControlsCabinetBlock.RAIL);
                slotX[slot] = PlateLayout.legacyX(slot, rail[slot] == null ? 1 : rail[slot].width(), off);
                slotY[slot] = PlateLayout.legacyY(slot, off);
            }
            return;
        }
        var railsTag = tag.getIntArray("Rails");
        for(int i = 0; i + 2 < railsTag.length; i += 3)
            plateRails.add(new int[] {railsTag[i], railsTag[i + 1], railsTag[i + 2]});
        var ductsTag = tag.getIntArray("Ducts");
        for(int i = 0; i + 3 < ductsTag.length; i += 4)
            plateDucts.add(new int[] {ductsTag[i], ductsTag[i + 1], ductsTag[i + 2], ductsTag[i + 3]});
        fill(slotX, tag.getIntArray("SlotX"), 0);
        fill(slotY, tag.getIntArray("SlotY"), 0);
    }

    /** Tells the player why not, when there is a reason; true when there is. */
    private static boolean complain(@Nullable Player player, @Nullable String key) {
        if(key == null)
            return false;
        if(player != null)
            player.displayClientMessage(Lang.builder().translate(key).style(ChatFormatting.RED).component(), true);
        return true;
    }

    /** Why a module {@code width} slots wide could not stand centred at {@code cx} with its foot at {@code foot} (eighths), slot {@code self} aside: a message key, or null when it can. */
    private @Nullable String moduleProblem(int self, int width, int cx, int foot) {
        var rect = PlateLayout.moduleRect(cx, foot, width);
        if(sectionOfRect(rect) < 0)
            return "message.controls.plate_outside";
        boolean carried = false;
        for(var r : plateRails)
            if(PlateLayout.carries(r, rect, foot)) {
                carried = true;
                break;
            }
        if(!carried)
            return "message.controls.plate_needs_rail";
        for(int slot = 0; slot < slots(); ++slot) {
            if(slot == self)
                continue;
            var other = moduleBox(slot);
            if(other != null && PlateLayout.overlaps(rect, other))
                return "message.controls.plate_overlap";
        }
        for(var d : plateDucts)
            if(PlateLayout.overlaps(rect, PlateLayout.ductRect(d)))
                return "message.controls.plate_overlap";
        return null;
    }

    /** Why rail {@code r} could not lie where it is, rail {@code self} and the modules on it aside. */
    private @Nullable String railProblem(int self, int[] r) {
        if(r[1] - r[0] < PlateLayout.MIN_LEN * PlateLayout.E)
            return "message.controls.plate_too_short";
        var rect = PlateLayout.railRect(r);
        if(sectionOfRect(rect) < 0)
            return "message.controls.plate_outside";
        for(int i = 0; i < plateRails.size(); ++i)
            if(i != self && PlateLayout.overlaps(rect, PlateLayout.railRect(plateRails.get(i))))
                return "message.controls.plate_overlap";
        for(var d : plateDucts)
            if(PlateLayout.overlaps(rect, PlateLayout.ductRect(d)))
                return "message.controls.plate_overlap";
        for(int slot = 0; slot < slots(); ++slot) {
            var box = moduleBox(slot);
            if(box != null && railOf(slot) != self && PlateLayout.overlaps(rect, box))
                return "message.controls.plate_overlap";
        }
        return null;
    }

    /** Why duct {@code d} could not lie where it is, duct {@code self} aside. */
    private @Nullable String ductProblem(int self, int[] d) {
        if(Math.max(d[2] - d[0], d[3] - d[1]) < PlateLayout.MIN_LEN * PlateLayout.E)
            return "message.controls.plate_too_short";
        var rect = PlateLayout.ductRect(d);
        if(sectionOfRect(rect) < 0)
            return "message.controls.plate_outside";
        for(var r : plateRails)
            if(PlateLayout.overlaps(rect, PlateLayout.railRect(r)))
                return "message.controls.plate_overlap";
        for(int i = 0; i < plateDucts.size(); ++i)
            if(i != self && PlateLayout.overlaps(rect, PlateLayout.ductRect(plateDucts.get(i))))
                return "message.controls.plate_overlap";
        for(int slot = 0; slot < slots(); ++slot) {
            var box = moduleBox(slot);
            if(box != null && PlateLayout.overlaps(rect, box))
                return "message.controls.plate_overlap";
        }
        return null;
    }

    private void plateChanged() {
        dirty = true;
        syncTimer = 2;
    }

    /** Server side: a rail from {@code x1} to {@code x2} on the line {@code y}, eighths. */
    public boolean addRail(int x1, int x2, int y, @Nullable Player player) {
        var r = new int[] {Math.min(x1, x2), Math.max(x1, x2), y};
        if(complain(player, railProblem(-1, r)))
            return false;
        plateRails.add(r);
        plateChanged();
        return true;
    }

    /** Server side: rail {@code i} moves or stretches; its modules ride along with a rail that only moved and stay put along one that was stretched. */
    public boolean setRail(int i, int x1, int x2, int y, @Nullable Player player) {
        if(i < 0 || i >= plateRails.size())
            return false;
        var old = plateRails.get(i);
        var r = new int[] {Math.min(x1, x2), Math.max(x1, x2), y};
        if(complain(player, railProblem(i, r)))
            return false;
        int dx = r[1] - r[0] == old[1] - old[0] ? r[0] - old[0] : 0, foot = r[2] - PlateLayout.RAIL_DROP_E;
        var riding = new ArrayList<Integer>();
        for(int slot = 0; slot < slots(); ++slot)
            if(railOf(slot) == i)
                riding.add(slot);
        var oldX = slotX.clone();
        var oldY = slotY.clone();
        plateRails.set(i, r);
        for(int slot : riding) {
            slotX[slot] += dx;
            slotY[slot] = foot;
        }
        for(int slot : riding) {
            if(moduleProblem(slot, rail[slot].width(), slotX[slot], slotY[slot]) != null) {
                plateRails.set(i, old);
                System.arraycopy(oldX, 0, slotX, 0, slotX.length);
                System.arraycopy(oldY, 0, slotY, 0, slotY.length);
                complain(player, "message.controls.plate_rail_in_use");
                return false;
            }
        }
        plateChanged();
        return true;
    }

    /** Server side: an empty rail comes off. */
    public boolean removeRail(int i, @Nullable Player player) {
        if(i < 0 || i >= plateRails.size())
            return false;
        for(int slot = 0; slot < slots(); ++slot)
            if(railOf(slot) == i)
                return !complain(player, "message.controls.plate_rail_in_use");
        plateRails.remove(i);
        plateChanged();
        return true;
    }

    /** Server side: a duct over {x1, y1, x2, y2}, eighths. */
    public boolean addDuct(int x1, int y1, int x2, int y2, @Nullable Player player) {
        var d = new int[] {Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2)};
        if(complain(player, ductProblem(-1, d)))
            return false;
        plateDucts.add(d);
        plateChanged();
        return true;
    }

    /** Server side: duct {@code i} moves or stretches. */
    public boolean setDuct(int i, int x1, int y1, int x2, int y2, @Nullable Player player) {
        if(i < 0 || i >= plateDucts.size())
            return false;
        var d = new int[] {Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2)};
        if(complain(player, ductProblem(i, d)))
            return false;
        plateDucts.set(i, d);
        plateChanged();
        return true;
    }

    public boolean removeDuct(int i, @Nullable Player player) {
        if(i < 0 || i >= plateDucts.size())
            return false;
        plateDucts.remove(i);
        plateChanged();
        return true;
    }

    /** Server side: the module in {@code slot} stands centred at {@code cx} with its foot at {@code foot} (eighths), on whatever rail runs there. */
    public boolean moveModule(int slot, int cx, int foot, @Nullable Player player) {
        var module = module(slot);
        if(module == null)
            return false;
        if(complain(player, moduleProblem(slot, module.width(), cx, foot)))
            return false;
        slotX[slot] = cx;
        slotY[slot] = foot;
        plateChanged();
        return true;
    }

    /** Server side, from the layout screen: a module of that kind from the player's inventory goes on at ({@code cx}, {@code foot}), eighths, one item used. */
    public boolean placeModuleFromInventory(ControlModule module, int cx, int foot, Player player) {
        var inventory = player.getInventory();
        int found = -1;
        for(int i = 0; i < inventory.getContainerSize(); ++i) {
            if(ControlModule.ModuleItem.of(inventory.getItem(i)) == module) {
                found = i;
                break;
            }
        }
        if(found < 0 && !player.isCreative())
            return !complain(player, "message.controls.plate_no_item");
        int slot = freeSlot(module);
        if(slot < 0)
            return !complain(player, "message.controls.rail_full");
        if(complain(player, moduleProblem(slot, module.width(), cx, foot)))
            return false;
        var stack = found >= 0 ? inventory.getItem(found) : net.minecraft.world.item.ItemStack.EMPTY;
        fitModule(slot, module, cx, foot, stack);
        if(found >= 0 && !player.isCreative())
            stack.shrink(1);
        return true;
    }

    /** The first clear place for a module that wide: the rails from the top down, along each from the viewer's left, by half pixels; null when there is none. */
    private int[] freePlace(int width) {
        var order = new ArrayList<Integer>();
        for(int i = 0; i < plateRails.size(); ++i)
            order.add(i);
        order.sort((a, b) -> {
            int dy = Integer.compare(plateRails.get(b)[2], plateRails.get(a)[2]);
            return dy != 0 ? dy : Integer.compare(plateRails.get(b)[1], plateRails.get(a)[1]);
        });
        double w = PlateLayout.moduleW(width);
        for(int i : order) {
            var r = plateRails.get(i);
            int foot = r[2] - PlateLayout.RAIL_DROP_E;
            double x1 = r[0] / (double) PlateLayout.E, x2 = r[1] / (double) PlateLayout.E;
            for(double cx = Math.floor((x2 - w / 2) * 2) / 2; cx >= x1 + w / 2 - 1e-6; cx -= 0.5) {
                int cxE = PlateLayout.eighths(cx);
                if(moduleProblem(-1, width, cxE, foot) == null)
                    return new int[] {cxE, foot};
            }
        }
        return null;
    }

    // ---- the rail and the door ----

    public @Nullable ControlModule module(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? rail[slot] : null;
    }

    public @Nullable PanelDevice device(int cell) {
        return cell >= 0 && cell < MAX_CELLS ? panel[cell] : null;
    }

    public int wireOf(int cell) {
        return wire[cell];
    }

    /** The nameplate on the door. */
    private String cabinetLabel = "";

    public String cabinetLabel() {
        return cabinetLabel;
    }

    /** A renamed name tag on the door labels the cabinet; a plain one clears the label. The tag is used up. */
    public void labelCabinet(Player player, net.minecraft.world.item.ItemStack tag) {
        if(level == null || level.isClientSide)
            return;
        String text = com.nolanbaker.pgmodernized.util.Labels.text(tag);
        cabinetLabel = text.length() > 24 ? text.substring(0, 24) : text;
        com.nolanbaker.pgmodernized.util.Labels.consume(player, tag);
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.4f);
        player.displayClientMessage(Lang.builder().translate(cabinetLabel.isEmpty() ? "message.controls.label_cleared" : "message.controls.labelled", cabinetLabel)
                .style(ChatFormatting.GRAY).component(), true);
        notifyUpdate();
    }

    public String labelOf(int cell) {
        return cell >= 0 && cell < MAX_CELLS ? labels[cell] : "";
    }

    public int backlightOf(int cell) {
        return cell >= 0 && cell < MAX_CELLS ? backlight[cell] : -1;
    }

    /** -1 with no backlight wired, else 0 or 1 for the wired output's state. */
    public int backlitState(int cell) {
        int target = backlightOf(cell);
        if(target == MANUAL)
            return manualBacklit[cell] ? 1 : 0;
        return target < 0 ? -1 : powered && outputs[target] ? 1 : 0;
    }

    /** Server side, from the screen. */
    public void setLabel(int cell, String text) {
        if(cell < 0 || cell >= MAX_CELLS)
            return;
        labels[cell] = text == null ? "" : text;
        dirty = true;
        syncTimer = 2;
        setChanged();
    }

    /** Server side, from the screen: light a button's cap from an output channel, or -1 for none. */
    public void setBacklight(int cell, int target) {
        if(cell < 0 || cell >= MAX_CELLS || (target >= 0 && !canWireDevice(PanelDevice.LED, target)))
            return;
        if(target == MANUAL && (panel[cell] == null || !hasLamp(panel[cell])))
            return;
        boolean rebuild = backlight[cell] == MANUAL || target == MANUAL;
        backlight[cell] = target;
        if(rebuild)
            rebuildCircuit();
        dirty = true;
        syncTimer = 2;
        setChanged();
    }

    public int colorOf(int cell) {
        return color[cell];
    }

    public int displayValue(int cell) {
        return display[cell];
    }

    public boolean isPowered() {
        return powered;
    }

    public float volts() {
        return volts;
    }

    public boolean isEStopped() {
        for(int cell = 0; cell < MAX_CELLS; ++cell)
            if(panel[cell] == PanelDevice.E_STOP && latched[cell])
                return true;
        if(!stations.isEmpty())
            for(var station : stationEntities())
                if(station.isEStopped())
                    return true;
        return false;
    }

    public boolean input(int slot, int channel) {
        return slot >= 0 && slot < MAX_RAIL && channel >= 0 && channel < CHANNELS && inputs[slot * CHANNELS + channel];
    }

    public boolean output(int slot, int channel) {
        return slot >= 0 && slot < MAX_RAIL && channel >= 0 && channel < CHANNELS && outputs[slot * CHANNELS + channel];
    }

    public float analogIn(int slot, int channel) {
        return slot >= 0 && slot < MAX_RAIL && channel >= 0 && channel < ANALOG_CHANNELS ? analogIn[slot * ANALOG_CHANNELS + channel] : 0;
    }

    public float analogOut(int slot, int channel) {
        return slot >= 0 && slot < MAX_RAIL && channel >= 0 && channel < ANALOG_CHANNELS ? analogOut[slot * ANALOG_CHANNELS + channel] : 0;
    }

    /** Server side, from the PLC or a computer. Only an analog output module's channels take a value. */
    public boolean setAnalogOut(int slot, int channel, float value) {
        if(slot < 0 || slot >= MAX_RAIL || channel < 0 || channel >= ANALOG_CHANNELS || rail[slot] != ControlModule.ANALOG_OUT)
            return false;
        if(Float.isNaN(value) || Float.isInfinite(value))
            return false;
        analogOut[slot * ANALOG_CHANNELS + channel] = value;
        return true;
    }

    public boolean relay(int slot, int channel) {
        return slot >= 0 && slot < MAX_RAIL && channel >= 0 && channel < RELAY_CHANNELS && relays[slot * RELAY_CHANNELS + channel];
    }

    /** Server side, from the computer. Only an output module's channels take a value. */
    public boolean setOutput(int slot, int channel, boolean state) {
        if(slot < 0 || slot >= MAX_RAIL || channel < 0 || channel >= CHANNELS || rail[slot] != ControlModule.DIGITAL_OUT)
            return false;
        int i = slot * CHANNELS + channel;
        if(outputs[i] != state) {
            outputs[i] = state;
            dirty = true;
        }
        return true;
    }

    public boolean setRelay(int slot, int channel, boolean state) {
        if(slot < 0 || slot >= MAX_RAIL || channel < 0 || channel >= RELAY_CHANNELS || rail[slot] != ControlModule.RELAY)
            return false;
        int i = slot * RELAY_CHANNELS + channel;
        if(relays[i] != state) {
            relays[i] = state;
            dirty = true;
        }
        return true;
    }

    public boolean setDisplay(int cell, int value) {
        if(cell < 0 || cell >= MAX_CELLS || panel[cell] == null || !panel[cell].isAnalogDisplay())
            return false;
        value = Math.max(-999, Math.min(9999, value));
        if(display[cell] != value) {
            display[cell] = value;
            dirty = true;
        }
        return true;
    }

    /** Server side: a sneaking player steps a dial, slider or knob down, or a selector or rotary switch back a position. */
    public void stepBack(int cell, Player player) {
        var device = panel[cell];
        if(device == null || level == null)
            return;
        switch(device) {
            case SELECTOR -> {
                selector[cell] = (selector[cell] + 2) % 3;
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 0.9f);
            }
            case ROTARY -> {
                int n = rotaryPositions(config[cell]);
                selector[cell] = (selector[cell] + n - 1) % n;
                if(rotaryMomentary(config[cell]))
                    pulse[cell] = PULSE_TICKS;
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 0.9f);
            }
            case DIAL, SLIDER, KNOB -> {
                dial[cell] = Math.max(0, dial[cell] - device.step());
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.25f, 1.2f + dial[cell] / 200f);
            }
            default -> {
                return;
            }
        }
        dirty = true;
        syncTimer = 2;
        for(var listener : listeners)
            listener.device(cell, device, deviceState(cell));
    }

    /** Server side: a player works the device in a cell. */
    public void operate(int cell, Player player) {
        var device = panel[cell];
        if(device == null || level == null)
            return;
        switch(device) {
            case E_STOP -> {
                latched[cell] = !latched[cell];
                level.playSound(null, worldPosition, latched[cell] ? SoundEvents.ANVIL_LAND : SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3f, latched[cell] ? 1.6f : 0.8f);
            }
            case TOGGLE -> {
                latched[cell] = !latched[cell];
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, latched[cell] ? 0.7f : 0.6f);
            }
            case MOMENTARY, UP, DOWN -> {
                pulse[cell] = PULSE_TICKS;
                level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4f, 1.2f);
            }
            case SELECTOR -> {
                selector[cell] = (selector[cell] + 1) % 3;
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 0.9f);
            }
            case ROTARY -> {
                selector[cell] = (selector[cell] + 1) % rotaryPositions(config[cell]);
                if(rotaryMomentary(config[cell]))
                    pulse[cell] = PULSE_TICKS;
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 0.9f);
            }
            case DIAL, SLIDER, KNOB -> {
                dial[cell] = dial[cell] >= 100 ? 0 : Math.min(100, dial[cell] + device.step());
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.25f, 1.2f + dial[cell] / 200f);
            }
            case KEY -> {
                player.displayClientMessage(Lang.builder().translate("message.controls.needs_key").style(ChatFormatting.RED).component(), true);
                return;
            }
            default -> {
                return;
            }
        }
        dirty = true;
        syncTimer = 2;
        for(var listener : listeners)
            listener.device(cell, device, deviceState(cell));
    }

    // ---- the door ----

    /** The door with its six cells, fitted as an item; a cabinet saved before the door was an item reads as having one. */
    private boolean cover, coverOpen;

    /** A desk or a wall panel: the plate is part of the block, always shut. */
    private static boolean fixedPanel(BlockState state) {
        return state.getBlock() instanceof ControlsCabinetBlock block && block.fixedPanel();
    }

    public boolean fixedPanel() {
        return fixedPanel(getBlockState());
    }

    public boolean hasCover() {
        return cover;
    }

    public boolean coverOpen() {
        return cover && coverOpen;
    }

    /** A closed door: the rails are out of reach and out of sight, the devices on it can be worked. */
    public boolean coverClosed() {
        return cover && !coverOpen;
    }

    /** Server side. */
    public boolean fitCover(Player player) {
        if(cover) {
            player.displayClientMessage(Lang.builder().translate("message.controls.has_door").style(ChatFormatting.RED).component(), true);
            return false;
        }
        cover = true;
        coverOpen = false;
        if(level != null)
            level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.2f);
        player.displayClientMessage(Lang.builder().translate("message.controls.door_fitted").style(ChatFormatting.GRAY).component(), true);
        notifyUpdate();
        return true;
    }

    /** Server side: the door comes off as an item, once nothing is mounted on it. */
    public boolean removeCover(Player player) {
        if(!cover || level == null)
            return false;
        if(fixedPanel()) {
            player.displayClientMessage(Lang.builder().translate("message.controls.panel_fixed").style(ChatFormatting.RED).component(), true);
            return false;
        }
        for(int cell = 0; cell < MAX_CELLS; ++cell)
            if(panel[cell] != null) {
                player.displayClientMessage(Lang.builder().translate("message.controls.door_has_devices").style(ChatFormatting.RED).component(), true);
                return false;
            }
        cover = false;
        coverOpen = false;
        var door = ModItems.CONTROLS_CABINET_DOOR.asStack();
        if(!player.getInventory().add(door))
            player.drop(door, false);
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.6f, 1.2f);
        notifyUpdate();
        return true;
    }

    /** Server side. */
    public void setCoverOpen(boolean open) {
        if(!cover || coverOpen == open || level == null || fixedPanel())
            return;
        coverOpen = open;
        level.playSound(null, worldPosition, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.3f);
        notifyUpdate();
    }

    /** Server side. */
    public boolean installDevice(int cell, PanelDevice device, Player player) {
        if(!cover) {
            player.displayClientMessage(Lang.builder().translate("message.controls.needs_door").style(ChatFormatting.RED).component(), true);
            return false;
        }
        if(cell < 0 || cell >= cells() || panel[cell] != null) {
            player.displayClientMessage(Lang.builder().translate("message.controls.cell_used").style(ChatFormatting.RED).component(), true);
            return false;
        }
        panel[cell] = device;
        wire[cell] = canWireManually(device) ? MANUAL : -1;
        color[cell] = 0;
        rot[cell] = 0;
        size[cell] = DEFAULT_SIZE;
        labels[cell] = "";
        backlight[cell] = hasLamp(device) ? MANUAL : -1;
        if(cellX[cell] == 0 && cellY[cell] == 0) {
            var at = defaultCellPos(cell);
            cellX[cell] = half(at.x);
            cellY[cell] = half(at.y);
        }
        latched[cell] = false;
        selector[cell] = device == PanelDevice.ROTARY ? 0 : 1;
        pulse[cell] = 0;
        display[cell] = 0;
        dial[cell] = 0;
        config[cell] = defaultConfig(device);
        if(!canWireManually(device))
            autoWire(cell);
        rebuildCircuit();
        dirty = true;
        syncTimer = 2;
        return true;
    }

    /** Server side: into slot {@code wanted}, or the first free one, standing at the first clear place on the rails. */
    public boolean installModule(ControlModule module, Player player, int wanted) {
        return installModule(module, player, wanted, net.minecraft.world.item.ItemStack.EMPTY);
    }

    /** As {@link #installModule(ControlModule, Player, int)}, from the item in hand: a Reactor Instrument Module brings the plant block it was linked to. */
    public boolean installModule(ControlModule module, Player player, int wanted, net.minecraft.world.item.ItemStack stack) {
        int slot = wanted >= 0 ? wanted : freeSlot(module);
        if(wanted >= slots() || slot < 0) {
            player.displayClientMessage(Lang.builder().translate("message.controls.rail_full").style(ChatFormatting.RED).component(), true);
            return false;
        }
        if(wanted >= 0 && (rail[wanted] != null || isTail(wanted))) {
            player.displayClientMessage(Lang.builder().translate("message.controls.slot_used", wanted + 1).style(ChatFormatting.RED).component(), true);
            return false;
        }
        if(wanted >= 0 && module.width() > 1 && !driveFits(wanted)) {
            player.displayClientMessage(Lang.builder().translate("message.controls.drive_needs_two").style(ChatFormatting.RED).component(), true);
            return false;
        }
        var at = freePlace(module.width());
        if(at == null) {
            player.displayClientMessage(Lang.builder().translate("message.controls.plate_no_room").style(ChatFormatting.RED).component(), true);
            return false;
        }
        fitModule(slot, module, at[0], at[1], stack);
        return true;
    }

    /**
     * Server side, from a click on the plate with the door open: the module clips onto the rail
     * under the point, centred where the point is to the half pixel and kept within the rail's
     * ends, in the first free slot.
     */
    public boolean installModuleAt(ControlModule module, Player player, double x, double y, net.minecraft.world.item.ItemStack stack) {
        int slot = freeSlot(module);
        if(slot < 0) {
            player.displayClientMessage(Lang.builder().translate("message.controls.rail_full").style(ChatFormatting.RED).component(), true);
            return false;
        }
        int r = railFor(x, y);
        if(r < 0) {
            player.displayClientMessage(Lang.builder().translate("message.controls.plate_needs_rail").style(ChatFormatting.RED).component(), true);
            return false;
        }
        var rr = rail(r);
        double w = PlateLayout.moduleW(module.width());
        double cx = Math.max(rr[0] + w / 2, Math.min(rr[1] - w / 2, Math.round(x * 2) / 2.0));
        int cxE = PlateLayout.eighths(cx), foot = plateRails.get(r)[2] - PlateLayout.RAIL_DROP_E;
        if(complain(player, moduleProblem(slot, module.width(), cxE, foot)))
            return false;
        fitModule(slot, module, cxE, foot, stack);
        return true;
    }

    /** The first slot a module of that kind can take: free, not a drive's tail, and for a drive with a free slot beside it. */
    private int freeSlot(ControlModule module) {
        for(int slot = 0; slot < slots(); ++slot)
            if(rail[slot] == null && !isTail(slot) && (module.width() == 1 || driveFits(slot)))
                return slot;
        return -1;
    }

    /** The module goes into the slot and stands at ({@code cx}, {@code foot}) (eighths), fresh: settings cleared, devices wired to it where they were waiting. */
    private void fitModule(int slot, ControlModule module, int cx, int foot, net.minecraft.world.item.ItemStack stack) {
        rail[slot] = module;
        stationId[slot] = 0;
        if(module == ControlModule.PLC)
            plcFitted(slot);
        slotX[slot] = cx;
        slotY[slot] = foot;
        driveSetting[slot] = 0;
        driveTarget[slot] = 0;
        driveReverse[slot] = false;
        clearRelaySlot(slot);
        recompileRungs();
        rebuildCircuit();
        vfdTarget[slot] = null;
        linkTarget[slot] = module == ControlModule.REACTOR_INSTRUMENT && !stack.isEmpty() ? ControlModule.ModuleItem.linkOf(stack) : null;
        plantProbe[slot] = null;
        vfdMin[slot] = 5;
        vfdMax[slot] = 30;
        vfdRun[slot] = false;
        for(int cell = 0; cell < MAX_CELLS; ++cell)
            if(panel[cell] != null && wire[cell] < 0)
                autoWire(cell);
        if(module == ControlModule.VFD && level != null && drives.size() == 1)
            vfdTarget[slot] = drives.get(0);
        dirty = true;
        syncTimer = 2;
    }

    private boolean freeTarget(int target, int cell) {
        if(target < 0)
            return true;
        for(int other = 0; other < MAX_CELLS; ++other)
            if(other != cell && wire[other] == target)
                return false;
        return true;
    }

    private boolean wireTo(int cell, ControlModule module, int firstChannel, int lastChannel) {
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            if(rail[slot] != module)
                continue;
            for(int ch = firstChannel; ch <= lastChannel; ++ch) {
                int target = slot * CHANNELS + ch;
                if(freeTarget(target, cell)) {
                    wire[cell] = target;
                    return true;
                }
            }
        }
        return false;
    }

    /** A new device takes the first free channel of the first fitting module, so simple cabinets wire themselves. */
    private void autoWire(int cell) {
        var device = panel[cell];
        if(device == null)
            return;
        if(device.isContinuous()) {
            if(!wireTo(cell, ControlModule.VFD, ControlModule.VFD_SPEED, ControlModule.VFD_SPEED) && !wireTo(cell, ControlModule.DRIVE, ControlModule.VFD_SPEED, ControlModule.VFD_SPEED))
                wireTo(cell, ControlModule.ANALOG_IN, 0, ANALOG_CHANNELS - 1);
        } else if(device.isAnalogDisplay()) {
            wireTo(cell, ControlModule.ANALOG_OUT, 0, ANALOG_CHANNELS - 1);
        } else if(device.isInput()) {
            if(!wireTo(cell, ControlModule.DIGITAL_IN, 0, CHANNELS - 1) && !wireTo(cell, ControlModule.VFD, ControlModule.VFD_START, ControlModule.VFD_REVERSE))
                wireTo(cell, ControlModule.DRIVE, ControlModule.VFD_START, ControlModule.VFD_REVERSE);
        } else if(device.isOutput()) {
            wireTo(cell, ControlModule.DIGITAL_OUT, 0, CHANNELS - 1);
        }
    }

    /** Whether a device may be wired to slot * CHANNELS + channel, or by hand. */
    public boolean canWire(int cell, int target) {
        var device = cell >= 0 && cell < MAX_CELLS ? panel[cell] : null;
        if(device == null)
            return false;
        if(target == MANUAL)
            return canWireManually(device);
        if(target < 0)
            return true;
        int slot = target / CHANNELS, ch = target % CHANNELS;
        var module = slot < MAX_RAIL ? rail[slot] : null;
        if(device.isContinuous())
            return (module != null && module.commandsDrive() && ch == ControlModule.VFD_SPEED) || (module == ControlModule.ANALOG_IN && ch < ANALOG_CHANNELS);
        if(device.isAnalogDisplay())
            return module == ControlModule.ANALOG_OUT && ch < ANALOG_CHANNELS;
        if(device.isInput())
            return module == ControlModule.DIGITAL_IN || (module != null && module.commandsDrive() && ch < ControlModule.VFD_SPEED);
        return device.isOutput() && module == ControlModule.DIGITAL_OUT;
    }

    /**
     * Server side, from the screen: wire a cell to slot * CHANNELS + channel, or -1 for nothing.
     * For a device wired by hand this lays the splices: its old ones come off its terminals and
     * the ones that put it on that channel go on, through the supply's + and - where the
     * circuit needs them, so the wires are real and can be cut again. The clock, which has no
     * terminals, just takes the channel.
     */
    public void setWire(int cell, int target) {
        if(!canWire(cell, target))
            return;
        var device = panel[cell];
        var splices = splices();
        if(!canWireManually(device) || splices == null || target == MANUAL) {
            boolean rebuild = wire[cell] == MANUAL || target == MANUAL;
            wire[cell] = target;
            if(rebuild)
                rebuildCircuit();
            dirty = true;
            syncTimer = 2;
            return;
        }
        splices.removeWhere(s -> CabinetLayout.cellOfTerminal(s[0]) == cell || CabinetLayout.cellOfTerminal(s[1]) == cell);
        if(target >= 0)
            layWires(cell, device, target);
        wire[cell] = MANUAL;
        rebuildCircuit();
        dirty = true;
        syncTimer = 2;
        setChanged();
    }

    /** The slot of the first power supply on the rail, or -1. */
    private int supplySlot() {
        for(int slot = 0; slot < MAX_RAIL; ++slot)
            if(rail[slot] == ControlModule.POWER_SUPPLY)
                return slot;
        return -1;
    }

    private void splice(int a, int b) {
        if(a >= 0 && b >= 0)
            splices().add(a, b);
    }

    /** A splice a module needs once, its COM to the supply's -, laid only while nothing is on the terminal yet. */
    private void spliceIfFree(int a, int b) {
        if(a >= 0 && b >= 0 && !splices().touches(a))
            splices().add(a, b);
    }

    /**
     * The splices that put a hand-wired device on a channel: a button from the supply's + through
     * its contact into an input channel (a selector's or rotary's second contact into the next
     * channel), with the module's COM on the supply's - if it has nothing yet; a light from an
     * output channel to the supply's -; a dial across + and - with its wiper on an analog input,
     * or across a drive's +10 and COM with the wiper on AI; a button on a drive's +24 and DI pin;
     * a display across an analog output's channel and COM.
     */
    private void layWires(int cell, PanelDevice device, int target) {
        int slot = target / CHANNELS, ch = target % CHANNELS;
        var module = rail[slot];
        if(module == null)
            return;
        int psu = supplySlot();
        int plus = psu < 0 ? -1 : CabinetLayout.ioTerminal(psu, SLOT_CONTACTS), minus = psu < 0 ? -1 : CabinetLayout.ioTerminal(psu, SLOT_CONTACTS + 1);
        int t0 = CabinetLayout.cellTerminal(cell, 0), t1 = CabinetLayout.cellTerminal(cell, 1), t2 = CabinetLayout.cellTerminal(cell, 2);
        int pins = module == ControlModule.DRIVE ? slot + 1 : slot;
        if(device.isAnalogDisplay()) {
            splice(t0, CabinetLayout.aiTerminal(slot, ch));
            splice(t1, CabinetLayout.ioTerminal(slot, 0));
        } else if(device.isContinuous()) {
            if(module == ControlModule.ANALOG_IN) {
                splice(t0, plus);
                splice(t2, minus);
                splice(t1, CabinetLayout.aiTerminal(slot, ch));
                spliceIfFree(CabinetLayout.ioTerminal(slot, 0), minus);
            } else {
                splice(t0, CabinetLayout.ioTerminal(pins, CTL_P10));
                splice(t2, CabinetLayout.ioTerminal(pins, CTL_COM));
                splice(t1, CabinetLayout.ioTerminal(pins, CTL_AI));
            }
        } else if(device.isInput()) {
            if(module == ControlModule.DIGITAL_IN) {
                splice(t0, plus);
                splice(t1, CabinetLayout.ioTerminal(slot, ch));
                if(device.isPositional() && ch < CHANNELS - 1)
                    splice(t2, CabinetLayout.ioTerminal(slot, ch + 1));
                spliceIfFree(CabinetLayout.aiTerminal(slot, 0), minus);
            } else {
                splice(t0, CabinetLayout.ioTerminal(pins, CTL_P24));
                splice(t1, CabinetLayout.ioTerminal(pins, CTL_DI1 + ch));
            }
        } else if(device.isOutput()) {
            splice(t0, CabinetLayout.ioTerminal(slot, ch));
            splice(t1, minus);
        }
    }

    /**
     * The channel index a hand-wired cell's splices put it on, read off the splice from its
     * signal pin (a button's 2, a selector's L, a light's A1, a dial's W, a display's +) to a
     * module's terminal; -1 when that pin lands nowhere a channel lives. Client and server.
     */
    public int wiredTarget(int cell) {
        var device = cell >= 0 && cell < MAX_CELLS ? panel[cell] : null;
        var splices = splices();
        if(device == null || splices == null || wire[cell] != MANUAL)
            return -1;
        int pin = device.isAnalogDisplay() || device.isOutput() ? 0 : 1;
        int term = CabinetLayout.cellTerminal(cell, pin);
        for(var s : splices.list()) {
            int other = s[0] == term ? s[1] : s[1] == term ? s[0] : -1;
            if(other < 0)
                continue;
            int target = channelOfTerminal(other);
            if(target >= 0 && canWire(cell, target))
                return target;
        }
        return -1;
    }

    /** The channel index (slot * CHANNELS + channel) a module terminal stands for: an I/O channel, an analog channel, or a drive's or VFD module's DI or AI pin; -1 for any other terminal. */
    private int channelOfTerminal(int terminal) {
        int io = CabinetLayout.ioChannel(terminal);
        if(io >= 0) {
            int slot = io / CHANNELS, ch = io % CHANNELS;
            var module = rail[slot];
            if(module == ControlModule.DIGITAL_IN || module == ControlModule.DIGITAL_OUT)
                return io;
            int drive = module == ControlModule.VFD ? slot : module == null && isTail(slot) ? slot - 1 : -1;
            if(drive >= 0) {
                if(ch >= CTL_DI1 && ch <= CTL_DI3)
                    return drive * CHANNELS + (ch - CTL_DI1);
                if(ch == CTL_AI)
                    return drive * CHANNELS + ControlModule.VFD_SPEED;
            }
            return -1;
        }
        int ai = CabinetLayout.aiIndex(terminal);
        if(ai >= 0) {
            int slot = ai / ANALOG_CHANNELS, ch = ai % ANALOG_CHANNELS;
            var module = rail[slot];
            if(module == ControlModule.ANALOG_IN || module == ControlModule.ANALOG_OUT)
                return slot * CHANNELS + ch;
        }
        return -1;
    }

    public int psuVolts(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? psuVolts[slot] : 24;
    }

    /** Server side, from the screen: the supply's DC output, by index into {@link #PSU_VOLTS}. */
    public void setPsuVolts(int slot, int index) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.POWER_SUPPLY)
            return;
        psuVolts[slot] = PSU_VOLTS[Math.floorMod(index, PSU_VOLTS.length)];
        dirty = true;
        syncTimer = 2;
    }

    public int monitorMode(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? vmMode[slot] : 0;
    }

    public int monitorCriteria(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? vmCriteria[slot] : ControlLogic.Monitor.ALL;
    }

    /** Server side, from the screen: what a monitor reads (0 each phase to N, 1 line to line) and what it trips on. */
    public void setMonitorMode(int slot, int mode, int criteria) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.VOLTAGE_MONITOR)
            return;
        vmMode[slot] = Math.floorMod(mode, 2);
        vmCriteria[slot] = criteria & ControlLogic.Monitor.ALL;
        monitors[slot].reset();
        dirty = true;
        syncTimer = 2;
    }

    public double coilVolts(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? coilVolts[slot] : 0;
    }

    public void setColor(int cell, int index) {
        if(cell < 0 || cell >= MAX_CELLS)
            return;
        color[cell] = Math.floorMod(index, LED_COLORS.length);
        dirty = true;
        syncTimer = 2;
    }

    /** Server side. */
    public void removeDevice(int cell, @Nullable Player player) {
        removeDevice(cell, player, false);
    }

    /** The device comes out of its cell, dropped in front of the door or, {@code toPlayer}, into the player's inventory. */
    public void removeDevice(int cell, @Nullable Player player, boolean toPlayer) {
        if(cell < 0 || cell >= MAX_CELLS || panel[cell] == null || level == null)
            return;
        var stack = ModItems.PANEL_DEVICES.get(panel[cell]).asStack();
        if(toPlayer && player != null)
            player.getInventory().placeItemBackInInventory(stack);
        else
            drop(stack);
        boolean manual = wire[cell] == MANUAL || backlight[cell] == MANUAL;
        panel[cell] = null;
        cellX[cell] = 0;
        cellY[cell] = 0;
        rot[cell] = 0;
        size[cell] = DEFAULT_SIZE;
        if(movingCell == cell)
            movingCell = -1;
        if(manual)
            rebuildCircuit();
        labels[cell] = "";
        backlight[cell] = -1;
        wire[cell] = -1;
        latched[cell] = false;
        pulse[cell] = 0;
        dirty = true;
        syncTimer = 2;
    }

    /** Server side: the last module on the rail comes off. */
    public void removeLastModule(@Nullable Player player) {
        for(int slot = MAX_RAIL - 1; slot >= 0; --slot) {
            if(rail[slot] != null) {
                removeModule(slot, player);
                return;
            }
        }
    }

    public void removeModule(int slot, @Nullable Player player) {
        removeModule(slot, player, false);
    }

    /** Server side: the module comes out of the slot, into the player's inventory when {@code toPlayer}, else dropped at the front. */
    public void removeModule(int slot, @Nullable Player player, boolean toPlayer) {
        if(isTail(slot))
            --slot;
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] == null || level == null)
            return;
        if(rail[slot] == ControlModule.VFD && vfdTarget[slot] != null && level.isLoaded(vfdTarget[slot])) {
            var be = level.getBlockEntity(vfdTarget[slot]);
            if(DriveLink.isDrive(be))
                DriveLink.command(be, false, false, 0);
        }
        var moduleStack = ModItems.CONTROL_MODULES.get(rail[slot]).asStack();
        if(linkTarget[slot] != null)
            ControlModule.ModuleItem.setLink(moduleStack, linkTarget[slot]);
        if(toPlayer && player != null)
            player.getInventory().placeItemBackInInventory(moduleStack);
        else
            drop(moduleStack);
        dropAccessories(slot);
        if(rail[slot] == ControlModule.PLC)
            plcRemoved(slot);
        rail[slot] = null;
        stationId[slot] = 0;
        linkTarget[slot] = null;
        plantProbe[slot] = null;
        clearRelaySlot(slot);
        recompileRungs();
        rebuildCircuit();
        vfdTarget[slot] = null;
        vfdRun[slot] = false;
        for(int cell = 0; cell < MAX_CELLS; ++cell) {
            if(backlight[cell] >= 0 && backlight[cell] / CHANNELS == slot)
                backlight[cell] = -1;
            if(wire[cell] >= 0 && wire[cell] / CHANNELS == slot)
                wire[cell] = -1;
        }
        for(int ch = 0; ch < CHANNELS; ++ch)
            outputs[slot * CHANNELS + ch] = false;
        for(int ch = 0; ch < RELAY_CHANNELS; ++ch)
            relays[slot * RELAY_CHANNELS + ch] = false;
        for(int ch = 0; ch < ANALOG_CHANNELS; ++ch)
            analogOut[slot * ANALOG_CHANNELS + ch] = 0;
        dirty = true;
        syncTimer = 2;
    }

    /** A contactor's extra poles and its overload relay, as items. */
    private void dropAccessories(int slot) {
        if(rail[slot] != ControlModule.CONTACTOR)
            return;
        for(int p = 1; p < poles[slot]; ++p)
            drop(ModItems.CONTROL_ACCESSORIES.get(ControlAccessory.POLE).asStack());
        if(overloadFitted[slot])
            drop(ModItems.CONTROL_ACCESSORIES.get(ControlAccessory.OVERLOAD).asStack());
    }

    /** A slot's relay-device settings and state back to new, with the module coming or going. */
    private void clearRelaySlot(int slot) {
        poles[slot] = 1;
        coils[slot] = ControlLogic.Coil.V120;
        rungs[slot] = "";
        rungErrors[slot] = "";
        rungPrograms[slot] = null;
        energised[slot] = false;
        driven[slot] = false;
        plcHolds[slot] = false;
        coilVolts[slot] = 0;
        vmMode[slot] = 0;
        vmCriteria[slot] = ControlLogic.Monitor.ALL;
        psuVolts[slot] = 24;
        overloadFitted[slot] = false;
        overloads[slot].clear();
        overloads[slot].flaTenths = 100;
        timers[slot].reset();
        timers[slot].mode = ControlLogic.TimerMode.ON_DELAY;
        timers[slot].tenths = 50;
        monitors[slot].reset();
        monitors[slot].nominal = 120;
        monitors[slot].underPercent = 85;
        monitors[slot].overPercent = 110;
        monitors[slot].delayTenths = 20;
        vmSequenceMode[slot] = 0;
        poleAmps[slot] = 0;
        protections[slot].clear();
    }

    /** Server side: a pole onto the clicked contactor (or the first short of four), an overload relay under the clicked one (or the first without one). */
    public boolean installAccessory(ControlAccessory accessory, Player player, int wanted) {
        boolean anyContactor = false;
        for(int slot = 0; slot < slots(); ++slot) {
            if(rail[slot] != ControlModule.CONTACTOR || (wanted >= 0 && slot != wanted))
                continue;
            anyContactor = true;
            if(accessory == ControlAccessory.POLE && poles[slot] < SLOT_CONTACTS) {
                ++poles[slot];
                rebuildCircuit();
                dirty = true;
                syncTimer = 2;
                return true;
            }
            if(accessory == ControlAccessory.OVERLOAD && !overloadFitted[slot]) {
                overloadFitted[slot] = true;
                overloads[slot].clear();
                dirty = true;
                syncTimer = 2;
                return true;
            }
        }
        player.displayClientMessage(Lang.builder().translate(!anyContactor ? "message.controls.needs_contactor"
                : accessory == ControlAccessory.POLE ? "message.controls.poles_full" : "message.controls.overloads_full").style(ChatFormatting.RED).component(), true);
        return false;
    }

    /** Server side, from the screen: a contactor's last added pole comes off as an item. */
    public void removePole(int slot) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.CONTACTOR || poles[slot] <= 1 || level == null)
            return;
        --poles[slot];
        drop(ModItems.CONTROL_ACCESSORIES.get(ControlAccessory.POLE).asStack());
        rebuildCircuit();
        dirty = true;
        syncTimer = 2;
    }

    /** Server side, from the screen: the overload relay comes off as an item. */
    public void removeOverload(int slot) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.CONTACTOR || !overloadFitted[slot] || level == null)
            return;
        overloadFitted[slot] = false;
        overloads[slot].clear();
        drop(ModItems.CONTROL_ACCESSORIES.get(ControlAccessory.OVERLOAD).asStack());
        dirty = true;
        syncTimer = 2;
    }

    // ---- relay-device settings, server side from the screen ----

    public int poles(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? poles[slot] : 1;
    }

    public ControlLogic.Coil coil(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? coils[slot] : ControlLogic.Coil.V120;
    }

    public void setCoil(int slot, int ordinal) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] == null || !rail[slot].hasRung())
            return;
        coils[slot] = ControlLogic.Coil.of(ordinal);
        rebuildCircuit();   // the coil's resistance follows its rating
        dirty = true;
        syncTimer = 2;
    }

    public String rung(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? rungs[slot] : "";
    }

    public String rungError(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? rungErrors[slot] : "";
    }

    public void setRung(int slot, String text) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] == null || !rail[slot].hasRung())
            return;
        if(text == null)
            text = "";
        if(text.length() > 200)
            text = text.substring(0, 200);
        rungs[slot] = text.strip();
        rungCompiled[slot] = false;
        plcHolds[slot] = false;
        dirty = true;
        syncTimer = 2;
        setChanged();
    }

    public boolean energised(int slot) {
        return slot >= 0 && slot < MAX_RAIL && energised[slot];
    }

    public boolean overloadFitted(int slot) {
        return slot >= 0 && slot < MAX_RAIL && overloadFitted[slot];
    }

    public ControlLogic.Overload overload(int slot) {
        return overloads[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public double poleAmps(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? poleAmps[slot] : 0;
    }

    public void setFla(int slot, int tenths) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.CONTACTOR)
            return;
        overloads[slot].flaTenths = Math.max(1, Math.min(99990, tenths));
        dirty = true;
        syncTimer = 2;
    }

    /** The overload's reset button; a still-hot relay says so to the player, when there is one. */
    public void resetOverload(int slot, @Nullable Player player) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.CONTACTOR || !overloadFitted[slot])
            return;
        boolean done = overloads[slot].reset();
        if(player != null)
            player.displayClientMessage(Lang.builder().translate(done ? "message.controls.overload_reset" : "message.controls.overload_hot").style(done ? ChatFormatting.GREEN : ChatFormatting.RED).component(), true);
        if(done && level != null)
            level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4f, 0.9f);
        dirty = true;
        syncTimer = 2;
    }

    public ControlLogic.Timer timer(int slot) {
        return timers[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public void setTimer(int slot, int modeOrdinal, int tenths) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.TIMER_RELAY)
            return;
        var timer = timers[slot];
        var mode = ControlLogic.TimerMode.of(modeOrdinal);
        if(mode != timer.mode) {
            timer.mode = mode;
            timer.reset();
        }
        timer.tenths = Math.max(1, Math.min(9999, tenths));
        dirty = true;
        syncTimer = 2;
    }

    public ControlLogic.Monitor monitor(int slot) {
        return monitors[Math.max(0, Math.min(MAX_RAIL - 1, slot))];
    }

    public int monitorSequenceMode(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? vmSequenceMode[slot] : 0;
    }

    /** The monitor's settings: nominal volts, under and over percent, delay in tenths, sequence mode. */
    public void setMonitor(int slot, int nominal, int under, int over, int delayTenths, int sequence) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.VOLTAGE_MONITOR)
            return;
        var monitor = monitors[slot];
        monitor.nominal = ControlLogic.Monitor.NOMINALS[Math.floorMod(ControlLogic.Monitor.nominalIndex(nominal), ControlLogic.Monitor.NOMINALS.length)];
        monitor.underPercent = Math.max(50, Math.min(99, under));
        monitor.overPercent = Math.max(101, Math.min(150, over));
        monitor.delayTenths = Math.max(1, Math.min(9999, delayTenths));
        vmSequenceMode[slot] = Math.floorMod(sequence, 3);
        monitor.reset();
        dirty = true;
        syncTimer = 2;
    }

    /** The lowest phase a monitor sees, for the screen. */
    public double monitorVoltsSeen(int slot) {
        if(slot < 0 || slot >= MAX_RAIL || rail[slot] != ControlModule.VOLTAGE_MONITOR)
            return 0;
        double low = Double.MAX_VALUE;
        for(double v : monitorVolts(slot))
            low = Math.min(low, v);
        return low == Double.MAX_VALUE ? 0 : low;
    }

    public int monitorPhasesSeen(int slot) {
        return slot >= 0 && slot < MAX_RAIL ? monitorPhases(slot) : 0;
    }

    private void drop(net.minecraft.world.item.ItemStack stack) {
        var at = Vec3.atCenterOf(worldPosition).add(Vec3.atLowerCornerOf(facing(getBlockState()).getNormal()).scale(0.6));
        Containers.dropItemStack(level, at.x, at.y, at.z, stack);
    }

    @Override
    public void destroy() {
        super.destroy();
        if(level == null || level.isClientSide)
            return;
        for(int cell = 0; cell < MAX_CELLS; ++cell)
            if(panel[cell] != null)
                drop(ModItems.PANEL_DEVICES.get(panel[cell]).asStack());
        for(int slot = 0; slot < MAX_RAIL; ++slot)
            if(rail[slot] != null) {
                drop(ModItems.CONTROL_MODULES.get(rail[slot]).asStack());
                dropAccessories(slot);
            }
        if(cover)
            drop(ModItems.CONTROLS_CABINET_DOOR.asStack());
    }

    // ---- jack ----

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(level == null || level.isClientSide)
            return;
        splices().prune();
        if(hasModule(ControlModule.VFD) || !drives.isEmpty())
            refreshDrives();
        var foundStations = DriveLink.discoverAll(level, jack, StationBlockEntity.class);
        if(!foundStations.equals(stations))
            stations = foundStations;
        var foundPorts = DriveLink.discoverAll(level, jack, RedstonePortBlockEntity.class);
        if(!foundPorts.equals(ports))
            ports = foundPorts;
        var foundBreakers = DriveLink.discoverAll(level, jack, com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity.class);
        // Q numbers run along the lineup and, within a vertical section, from the top compartment down, as on a real nameplate.
        foundBreakers.sort(java.util.Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ).thenComparingInt(pos -> -pos.getY()));
        if(!foundBreakers.equals(breakers))
            breakers = foundBreakers;
        var foundPanels = DriveLink.discoverAll(level, jack, com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlockEntity.class);
        if(!foundPanels.equals(firePanels))
            firePanels = foundPanels;
        if(hasPlc() || !plcDevices.isEmpty())
            refreshPlcDevices();
    }

    @Override
    public void remove() {
        super.remove();
        jack.remove();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        jack.unload();
    }

    @Override
    public JackSupport networkJack() {
        return jack;
    }

    /** A tag on the cabinet is its door's nameplate, handled by the block. */
    @Override
    public boolean takesDeviceLabel() {
        return false;
    }

    @Override
    public int portCount() {
        return 2;
    }

    /** The nearer jack: port 0 on the right side, port 1 (the PLC's) on the left. */
    @Override
    public int portAt(Vec3 localHit) {
        var frame = toNorthFrame(getBlockState(), localHit);
        return frame.x < 8 ? 1 : 0;
    }

    @Override
    public Vec3 jackPosition(int port) {
        return IElectric.getTerminalPos(level, worldPosition, port == 1 ? PLC_JACK : JACK);
    }

    @Override
    public int jackTerminalIndex() {
        return JACK;
    }

    // ---- persistence ----

    private static byte[] bytes(boolean[] values) {
        var out = new byte[values.length];
        for(int i = 0; i < values.length; ++i)
            out[i] = (byte) (values[i] ? 1 : 0);
        return out;
    }

    private static void fill(boolean[] values, byte[] in) {
        for(int i = 0; i < values.length; ++i)
            values[i] = i < in.length && in[i] != 0;
    }

    private static void fill(int[] values, int[] in, int fallback) {
        for(int i = 0; i < values.length; ++i)
            values[i] = i < in.length ? in[i] : fallback;
    }

    private static int[] tenths(float[] values) {
        var out = new int[values.length];
        for(int i = 0; i < values.length; ++i)
            out[i] = Math.round(values[i] * 10);
        return out;
    }

    private static void fillTenths(float[] values, int[] in, float fallback) {
        for(int i = 0; i < values.length; ++i)
            values[i] = i < in.length ? in[i] / 10f : fallback;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        splices().write(tag);
        tag.putString("CabinetLabel", cabinetLabel);
        tag.putBoolean("Cover", cover);
        tag.putBoolean("CoverOpen", coverOpen);
        var railTag = new int[MAX_RAIL];
        for(int i = 0; i < MAX_RAIL; ++i)
            railTag[i] = rail[i] == null ? -1 : rail[i].ordinal();
        var panelTag = new int[MAX_CELLS];
        for(int i = 0; i < MAX_CELLS; ++i)
            panelTag[i] = panel[i] == null ? -1 : panel[i].ordinal();
        var targets = new long[MAX_RAIL];
        for(int i = 0; i < MAX_RAIL; ++i)
            targets[i] = vfdTarget[i] == null ? Long.MIN_VALUE : vfdTarget[i].asLong();
        tag.putIntArray("Rail", railTag);
        var railsTag = new int[plateRails.size() * 3];
        for(int i = 0; i < plateRails.size(); ++i)
            System.arraycopy(plateRails.get(i), 0, railsTag, i * 3, 3);
        var ductsTag = new int[plateDucts.size() * 4];
        for(int i = 0; i < plateDucts.size(); ++i)
            System.arraycopy(plateDucts.get(i), 0, ductsTag, i * 4, 4);
        tag.putIntArray("Rails", railsTag);
        tag.putIntArray("Ducts", ductsTag);
        tag.putIntArray("SlotX", slotX);
        tag.putIntArray("SlotY", slotY);
        tag.putIntArray("Panel", panelTag);
        tag.putIntArray("Wire", wire);
        tag.putIntArray("Color", color);
        tag.putIntArray("Backlight", backlight);
        var labelList = new net.minecraft.nbt.ListTag();
        for(var label : labels)
            labelList.add(net.minecraft.nbt.StringTag.valueOf(label));
        tag.put("Labels", labelList);
        tag.putByteArray("Latched", bytes(latched));
        tag.putIntArray("Selector", selector);
        tag.putIntArray("Display", display);
        tag.putIntArray("Dial", dial);
        tag.putIntArray("Config", config);
        tag.putIntArray("PosX", cellX);
        tag.putIntArray("PosY", cellY);
        tag.putIntArray("Rot", rot);
        tag.putIntArray("Size", size);
        tag.putIntArray("Mimic", mimic);
        var textList = new net.minecraft.nbt.ListTag();
        for(var text : texts)
            textList.add(text.write());
        tag.put("Texts", textList);
        if(clientPacket) {
            tag.putInt("Moving", movingCell);
            tag.putInt("MovingText", movingText);
            if(!Double.isNaN(lineX)) {
                tag.putDouble("LineX", lineX);
                tag.putDouble("LineY", lineY);
            }
        }
        tag.putByteArray("Outputs", bytes(outputs));
        tag.putByteArray("Relays", bytes(relays));
        tag.putLongArray("VfdTarget", targets);
        var links = new long[MAX_RAIL];
        for(int i = 0; i < MAX_RAIL; ++i)
            links[i] = linkTarget[i] == null ? Long.MIN_VALUE : linkTarget[i].asLong();
        tag.putLongArray("LinkTarget", links);
        tag.putIntArray("VfdMin", tenths(vfdMin));
        tag.putIntArray("VfdMax", tenths(vfdMax));
        tag.putByteArray("VfdRun", bytes(vfdRun));
        var aoBits = new int[analogOut.length];
        for(int i = 0; i < aoBits.length; ++i)
            aoBits[i] = Float.floatToIntBits(analogOut[i]);
        tag.putIntArray("AnalogOut", aoBits);
        writeRelays(tag, clientPacket);
        var plcList = new net.minecraft.nbt.ListTag();
        for(var entry : plcs.entrySet()) {
            int slot = entry.getKey();
            var p = entry.getValue();
            if((slot < 0 || rail[slot] != ControlModule.PLC) && p.graph.isEmpty())
                continue;
            var t = new CompoundTag();
            t.putInt("Slot", slot);
            t.put("Graph", p.graphTag.copy());
            if(clientPacket) {
                t.putString("Error", p.error);
                var valueBits = new int[p.values.length];
                for(int i = 0; i < valueBits.length; ++i)
                    valueBits[i] = Float.floatToIntBits(p.values[i]);
                t.putIntArray("Values", valueBits);
                var messageList = new net.minecraft.nbt.ListTag();
                for(var message : p.messages)
                    messageList.add(net.minecraft.nbt.StringTag.valueOf(message));
                t.put("Messages", messageList);
                t.putBoolean("Powered", p.powered);
            }
            plcList.add(t);
        }
        tag.put("Plcs", plcList);
        tag.putIntArray("StationIds", stationId);
        if(!clientPacket) {
            var bitsTag = new CompoundTag();
            for(var entry : plcBits.entrySet())
                if(entry.getValue() != 0)
                    bitsTag.putDouble(entry.getKey(), entry.getValue());
            tag.put("PlcBits", bitsTag);
            var textTag = new CompoundTag();
            for(var entry : plcText.entrySet())
                if(!entry.getValue().isEmpty())
                    textTag.putString(entry.getKey(), entry.getValue());
            tag.put("PlcText", textTag);
        }
        if(clientPacket) {
            var deviceList = new net.minecraft.nbt.ListTag();
            for(var device : plcDevices)
                deviceList.add(net.minecraft.nbt.StringTag.valueOf(String.join("|", device)));
            tag.put("PlcDevices", deviceList);
            tag.putByteArray("Inputs", bytes(inputs));
            tag.putIntArray("Pulse", pulse);
            tag.putBoolean("Powered", powered);
            tag.putFloat("Volts", volts);
            var found = new long[drives.size()];
            for(int i = 0; i < found.length; ++i)
                found[i] = drives.get(i).asLong();
            tag.putLongArray("Drives", found);
            tag.putByteArray("DrivesHertz", bytes(drivesHertz));
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        splices().read(tag);
        cabinetLabel = tag.getString("CabinetLabel");
        cover = !tag.contains("Cover") || tag.getBoolean("Cover");
        coverOpen = tag.getBoolean("CoverOpen");
        if(fixedPanel()) {
            cover = true;
            coverOpen = false;
        }
        var railTag = tag.getIntArray("Rail");
        boolean sixWide = railTag.length == OLD_RAIL * MAX_SECTIONS;
        boolean railChanged = false;
        for(int i = 0; i < MAX_RAIL; ++i) {
            var module = i < railTag.length ? ControlModule.fromOrdinal(railTag[i]) : null;
            if(module != rail[i])
                railChanged = true;
            rail[i] = module;
        }
        if(railChanged)
            railDirty = true;
        readPlate(tag);
        var panelTag = tag.getIntArray("Panel");
        for(int i = 0; i < MAX_CELLS; ++i)
            panel[i] = i < panelTag.length ? PanelDevice.fromOrdinal(panelTag[i]) : null;
        fill(wire, tag.getIntArray("Wire"), -1);
        fill(color, tag.getIntArray("Color"), 0);
        fill(backlight, tag.getIntArray("Backlight"), -1);
        var labelList = tag.getList("Labels", net.minecraft.nbt.Tag.TAG_STRING);
        for(int i = 0; i < MAX_CELLS; ++i)
            labels[i] = i < labelList.size() ? labelList.getString(i) : "";
        fill(latched, tag.getByteArray("Latched"));
        fill(selector, tag.getIntArray("Selector"), 1);
        fill(display, tag.getIntArray("Display"), 0);
        fill(dial, tag.getIntArray("Dial"), 0);
        fill(config, tag.getIntArray("Config"), 0);
        fill(cellX, tag.getIntArray("PosX"), 0);
        fill(cellY, tag.getIntArray("PosY"), 0);
        fill(rot, tag.getIntArray("Rot"), 0);
        fill(size, tag.getIntArray("Size"), DEFAULT_SIZE);
        for(int cell = 0; cell < MAX_CELLS; ++cell) {
            // A door laid out before 0.131 keeps its devices on the old grid.
            if(panel[cell] != null && cellX[cell] == 0 && cellY[cell] == 0) {
                var at = defaultCellPos(cell);
                cellX[cell] = half(at.x);
                cellY[cell] = half(at.y);
            }
        }
        var mimicTag = tag.getIntArray("Mimic");
        mimic = java.util.Arrays.copyOf(mimicTag, mimicTag.length - mimicTag.length % 5);
        texts.clear();
        var textList = tag.getList("Texts", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for(int i = 0; i < Math.min(textList.size(), MAX_TEXTS); ++i)
            texts.add(PlateText.read(textList.getCompound(i)));
        if(clientPacket) {
            movingCell = tag.contains("Moving") ? tag.getInt("Moving") : -1;
            movingText = tag.contains("MovingText") ? tag.getInt("MovingText") : -1;
            if(tag.contains("LineX")) {
                lineX = tag.getDouble("LineX");
                lineY = tag.getDouble("LineY");
            } else {
                lineX = lineY = Double.NaN;
            }
        }
        fill(outputs, tag.getByteArray("Outputs"));
        fill(relays, tag.getByteArray("Relays"));
        var targets = tag.getLongArray("VfdTarget");
        for(int i = 0; i < MAX_RAIL; ++i)
            vfdTarget[i] = i < targets.length && targets[i] != Long.MIN_VALUE ? BlockPos.of(targets[i]) : null;
        var links = tag.getLongArray("LinkTarget");
        for(int i = 0; i < MAX_RAIL; ++i)
            linkTarget[i] = i < links.length && links[i] != Long.MIN_VALUE ? BlockPos.of(links[i]) : null;
        fillTenths(vfdMin, tag.getIntArray("VfdMin"), 5);
        fillTenths(vfdMax, tag.getIntArray("VfdMax"), 30);
        fill(vfdRun, tag.getByteArray("VfdRun"));
        var aoBits = tag.getIntArray("AnalogOut");
        for(int i = 0; i < Math.min(aoBits.length, analogOut.length); ++i)
            analogOut[i] = Float.intBitsToFloat(aoBits[i]);
        readRelays(tag, clientPacket);
        if(sixWide && !clientPacket)
            migrateFromSix(tag);
        if(!clientPacket) {
            // Door devices are wired by hand since 0.118: whatever channels they were on, they come off them.
            boolean moved = false;
            for(int cell = 0; cell < MAX_CELLS; ++cell) {
                var device = panel[cell];
                if(device == null)
                    continue;
                if(canWireManually(device) && !device.isAnalogDisplay() && wire[cell] != MANUAL) {
                    wire[cell] = MANUAL;
                    moved = true;
                }
                if(hasLamp(device) && backlight[cell] != MANUAL) {
                    backlight[cell] = MANUAL;
                    moved = true;
                } else if(!hasLamp(device) && backlight[cell] == MANUAL) {
                    backlight[cell] = -1;
                    moved = true;
                }
            }
            if(moved) {
                railDirty = true;
                dirty = true;
                syncTimer = 2;
            }
        }
        if(!clientPacket && tag.contains("PlcText")) {
            var textTag = tag.getCompound("PlcText");
            for(var key : textTag.getAllKeys())
                plcText.put(key, textTag.getString(key));
        }
        if(!clientPacket && tag.contains("PlcBits")) {
            var bitsTag = tag.getCompound("PlcBits");
            for(var key : bitsTag.getAllKeys())
                plcBits.put(key, bitsTag.getDouble(key));
        }
        fill(stationId, tag.getIntArray("StationIds"), 0);
        busDirty = true;
        if(tag.contains("Plcs")) {
            var plcList = tag.getList("Plcs", net.minecraft.nbt.Tag.TAG_COMPOUND);
            var kept = new java.util.HashSet<Integer>();
            for(int i = 0; i < plcList.size(); ++i) {
                var t = plcList.getCompound(i);
                int slot = t.getInt("Slot");
                if(slot < ORPHAN || slot >= MAX_RAIL)
                    continue;
                kept.add(slot);
                var p = plc(slot);
                loadGraph(p, t.getCompound("Graph"));
                if(clientPacket) {
                    p.error = t.getString("Error");
                    var valueBits = t.getIntArray("Values");
                    p.values = new float[valueBits.length];
                    for(int k = 0; k < valueBits.length; ++k)
                        p.values[k] = Float.intBitsToFloat(valueBits[k]);
                    var messageList = t.getList("Messages", net.minecraft.nbt.Tag.TAG_STRING);
                    var messages = new ArrayList<String>(messageList.size());
                    for(int k = 0; k < messageList.size(); ++k)
                        messages.add(messageList.getString(k));
                    p.messages = messages;
                    p.powered = t.getBoolean("Powered");
                }
            }
            plcs.keySet().retainAll(kept);
        } else if(tag.contains("Graph")) {
            // Before 0.150 a cabinet had one program: it is the first PLC's now, or waits for one to be fitted.
            loadGraph(primaryPlc(), tag.getCompound("Graph"));
        } else if(!tag.getString("Program").isBlank()) {
            // A 0.20 text program becomes one rung block.
            var graph = new PlcGraph();
            var rungs = graph.add(NodeType.RUNGS, 20, 20);
            if(rungs != null)
                rungs.text = tag.getString("Program");
            loadGraph(primaryPlc(), graph.save());
        }
        if(clientPacket) {
            var deviceList = tag.getList("PlcDevices", net.minecraft.nbt.Tag.TAG_STRING);
            var foundDevices = new ArrayList<List<String>>();
            for(int i = 0; i < deviceList.size(); ++i)
                foundDevices.add(List.of(deviceList.getString(i).split("\\|")));
            plcDevices = foundDevices;
            fill(inputs, tag.getByteArray("Inputs"));
            fill(pulse, tag.getIntArray("Pulse"), 0);
            powered = tag.getBoolean("Powered");
            volts = tag.getFloat("Volts");
            var found = tag.getLongArray("Drives");
            var list = new ArrayList<BlockPos>(found.length);
            for(long l : found)
                list.add(BlockPos.of(l));
            drives = list;
            drivesHertz = new boolean[found.length];
            fill(drivesHertz, tag.getByteArray("DrivesHertz"));
        }
    }

    /** Slots a section had before the rails grew to eight. */
    private static final int OLD_RAIL = 6;

    /**
     * A cabinet saved with six slots a section: its modules move to the same place on the
     * wider rail (slot 7 becomes 9, and so on), the devices' wiring with them. Its splices are
     * numbered against the old terminal table and cannot be read back, so they are dropped and
     * the cabinet is spliced again by hand.
     */
    private void migrateFromSix(CompoundTag tag) {
        var map = new int[MAX_RAIL];
        Arrays.fill(map, -1);
        for(int old = 0; old < OLD_RAIL * MAX_SECTIONS; ++old)
            map[old] = old / OLD_RAIL * RAIL + old % OLD_RAIL;
        var railOld = rail.clone();
        var targetOld = vfdTarget.clone();
        var minOld = vfdMin.clone();
        var maxOld = vfdMax.clone();
        var runOld = vfdRun.clone();
        var polesOld = poles.clone();
        var coilsOld = coils.clone();
        var rungsOld = rungs.clone();
        var energisedOld = energised.clone();
        var drivenOld = driven.clone();
        var overloadOld = overloadFitted.clone();
        var overloadsOld = overloads.clone();
        var timersOld = timers.clone();
        var monitorsOld = monitors.clone();
        var seqOld = vmSequenceMode.clone();
        var outputsOld = outputs.clone();
        var relaysOld = relays.clone();
        var analogOutOld = analogOut.clone();
        Arrays.fill(rail, null);
        Arrays.fill(vfdTarget, null);
        Arrays.fill(vfdRun, false);
        Arrays.fill(energised, false);
        Arrays.fill(driven, false);
        Arrays.fill(overloadFitted, false);
        Arrays.fill(outputs, false);
        Arrays.fill(relays, false);
        Arrays.fill(analogOut, 0);
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            overloads[slot] = new ControlLogic.Overload();
            timers[slot] = new ControlLogic.Timer();
            monitors[slot] = new ControlLogic.Monitor();
            protections[slot] = new ControlLogic.Protection();
            poles[slot] = 1;
            coils[slot] = ControlLogic.Coil.V120;
            rungs[slot] = "";
        }
        for(int old = 0; old < OLD_RAIL * MAX_SECTIONS; ++old) {
            int now = map[old];
            rail[now] = railOld[old];
            vfdTarget[now] = targetOld[old];
            vfdMin[now] = minOld[old];
            vfdMax[now] = maxOld[old];
            vfdRun[now] = runOld[old];
            poles[now] = polesOld[old];
            coils[now] = coilsOld[old];
            rungs[now] = rungsOld[old];
            energised[now] = energisedOld[old];
            driven[now] = drivenOld[old];
            overloadFitted[now] = overloadOld[old];
            overloads[now] = overloadsOld[old];
            timers[now] = timersOld[old];
            monitors[now] = monitorsOld[old];
            vmSequenceMode[now] = seqOld[old];
            for(int ch = 0; ch < CHANNELS; ++ch)
                outputs[now * CHANNELS + ch] = outputsOld[old * CHANNELS + ch];
            for(int ch = 0; ch < RELAY_CHANNELS; ++ch)
                relays[now * RELAY_CHANNELS + ch] = relaysOld[old * RELAY_CHANNELS + ch];
            for(int ch = 0; ch < ANALOG_CHANNELS; ++ch)
                analogOut[now * ANALOG_CHANNELS + ch] = analogOutOld[old * ANALOG_CHANNELS + ch];
        }
        for(int cell = 0; cell < MAX_CELLS; ++cell) {
            if(wire[cell] >= 0 && wire[cell] / CHANNELS < OLD_RAIL * MAX_SECTIONS)
                wire[cell] = map[wire[cell] / CHANNELS] * CHANNELS + wire[cell] % CHANNELS;
            if(backlight[cell] >= 0 && backlight[cell] / CHANNELS < OLD_RAIL * MAX_SECTIONS)
                backlight[cell] = map[backlight[cell] / CHANNELS] * CHANNELS + backlight[cell] % CHANNELS;
        }
        splices().read(new CompoundTag());
        Arrays.fill(rungCompiled, false);
        for(var p : plcs.values())
            p.compiled = false;
        railDirty = true;
        dirty = true;
        syncTimer = 2;
        PowerGridModernized.LOGGER.info("Controls cabinet at {} moved to the eight-slot rail; its splices need doing again", worldPosition);
    }

    private void writeRelays(CompoundTag tag, boolean clientPacket) {
        tag.putIntArray("Poles", poles);
        var coilTag = new int[MAX_RAIL];
        var fla = new int[MAX_RAIL];
        var heat = new int[MAX_RAIL];
        var timerMode = new int[MAX_RAIL];
        var timerTenths = new int[MAX_RAIL];
        var timerElapsed = new int[MAX_RAIL];
        var timerOut = new boolean[MAX_RAIL];
        var tripped = new boolean[MAX_RAIL];
        var vmNominal = new int[MAX_RAIL];
        var vmUnder = new int[MAX_RAIL];
        var vmOver = new int[MAX_RAIL];
        var vmDelay = new int[MAX_RAIL];
        var vmOk = new boolean[MAX_RAIL];
        var vmFault = new int[MAX_RAIL];
        var amps = new int[MAX_RAIL];
        var seen = new int[MAX_RAIL];
        var phases = new int[MAX_RAIL];
        var rungList = new net.minecraft.nbt.ListTag();
        var errorList = new net.minecraft.nbt.ListTag();
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            coilTag[slot] = coils[slot].ordinal();
            fla[slot] = overloads[slot].flaTenths;
            heat[slot] = (int) Math.round(overloads[slot].heat);
            tripped[slot] = overloads[slot].tripped;
            timerMode[slot] = timers[slot].mode.ordinal();
            timerTenths[slot] = timers[slot].tenths;
            timerElapsed[slot] = timers[slot].elapsed;
            timerOut[slot] = timers[slot].out;
            vmNominal[slot] = monitors[slot].nominal;
            vmUnder[slot] = monitors[slot].underPercent;
            vmOver[slot] = monitors[slot].overPercent;
            vmDelay[slot] = monitors[slot].delayTenths;
            vmOk[slot] = monitors[slot].ok;
            vmFault[slot] = monitors[slot].fault;
            amps[slot] = (int) Math.round(poleAmps[slot] * 10);
            seen[slot] = (int) Math.round(rail[slot] == ControlModule.VOLTAGE_MONITOR ? monitorVoltsSeen(slot) : 0);
            phases[slot] = rail[slot] == ControlModule.VOLTAGE_MONITOR ? monitorPhases(slot) : 0;
            rungList.add(net.minecraft.nbt.StringTag.valueOf(rungs[slot]));
            errorList.add(net.minecraft.nbt.StringTag.valueOf(rungErrors[slot]));
        }
        tag.putIntArray("Coils", coilTag);
        tag.put("Rungs", rungList);
        tag.putByteArray("Energised", bytes(energised));
        tag.putByteArray("Driven", bytes(driven));
        tag.putByteArray("Overloads", bytes(overloadFitted));
        tag.putIntArray("Fla", fla);
        tag.putIntArray("OlHeat", heat);
        tag.putByteArray("OlTripped", bytes(tripped));
        tag.putIntArray("TimerMode", timerMode);
        tag.putIntArray("TimerTenths", timerTenths);
        tag.putIntArray("TimerElapsed", timerElapsed);
        tag.putByteArray("TimerOut", bytes(timerOut));
        tag.putIntArray("VmNominal", vmNominal);
        tag.putIntArray("VmUnder", vmUnder);
        tag.putIntArray("VmOver", vmOver);
        tag.putIntArray("VmDelay", vmDelay);
        tag.putIntArray("VmSequence", vmSequenceMode);
        tag.putByteArray("VmOk", bytes(vmOk));
        tag.putIntArray("VmMode", vmMode);
        tag.putIntArray("VmCriteria", vmCriteria);
        tag.putIntArray("PsuVolts", psuVolts);
        var prFunction = new int[MAX_RAIL];
        var prUnit = new int[MAX_RAIL];
        var prPickup = new int[MAX_RAIL];
        var prDelay = new int[MAX_RAIL];
        var prValue = new int[MAX_RAIL];
        var prTripped = new boolean[MAX_RAIL];
        var prPicked = new boolean[MAX_RAIL];
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            var p = protections[slot];
            prFunction[slot] = p.function;
            prUnit[slot] = p.unit;
            prPickup[slot] = p.pickup;
            prDelay[slot] = p.delayTenths;
            prValue[slot] = (int) Math.round(p.reading * 10);
            prTripped[slot] = p.tripped;
            prPicked[slot] = p.picked;
        }
        tag.putIntArray("PrFunction", prFunction);
        tag.putIntArray("PrUnit", prUnit);
        tag.putIntArray("PrPickup", prPickup);
        tag.putIntArray("PrDelay", prDelay);
        tag.putByteArray("PrTripped", bytes(prTripped));
        if(clientPacket) {
            tag.putIntArray("PrValue", prValue);
            tag.putByteArray("PrPicked", bytes(prPicked));
        }
        tag.putByteArray("PlcHolds", bytes(plcHolds));
        if(clientPacket) {
            tag.putByteArray("ManualLit", bytes(manualLit));
            tag.putByteArray("ManualBacklit", bytes(manualBacklit));
            var cv = new int[MAX_RAIL];
            for(int slot = 0; slot < MAX_RAIL; ++slot)
                cv[slot] = (int) Math.round(coilVolts[slot]);
            tag.putIntArray("CoilVolts", cv);
        }
        tag.putIntArray("DriveMode", driveMode);
        tag.putIntArray("DriveVolts", tenths(driveRatedVolts));
        tag.putIntArray("DriveRatedHz", tenths(driveRatedHz));
        tag.putIntArray("DriveRamp", tenths(driveRamp));
        tag.putIntArray("DriveTarget", tenths(driveTarget));
        tag.putByteArray("DriveReverse", bytes(driveReverse));
        if(clientPacket) {
            tag.putIntArray("DriveIn", tenths(driveIn));
            tag.putIntArray("DriveOut", tenths(driveOut));
            tag.putIntArray("DriveAmps", tenths(driveAmps));
            tag.putIntArray("DriveHz", tenths(driveHz));
            tag.putIntArray("DriveSetting", tenths(driveSetting));
            tag.put("RungErrors", errorList);
            tag.putIntArray("VmFault", vmFault);
            tag.putIntArray("PoleAmps", amps);
            tag.putIntArray("VmSeen", seen);
            tag.putIntArray("VmPhases", phases);
        }
    }

    /** Client-side mirrors of what the server computes, for the screen and goggles. */
    private final int[] clientVmFault = new int[MAX_RAIL], clientVmSeen = new int[MAX_RAIL], clientVmPhases = new int[MAX_RAIL];

    private void readRelays(CompoundTag tag, boolean clientPacket) {
        if(!tag.contains("Poles"))
            return;
        fill(poles, tag.getIntArray("Poles"), 1);
        var coilTag = tag.getIntArray("Coils");
        var rungList = tag.getList("Rungs", net.minecraft.nbt.Tag.TAG_STRING);
        var fla = tag.getIntArray("Fla");
        var heat = tag.getIntArray("OlHeat");
        var tripped = tag.getByteArray("OlTripped");
        var timerMode = tag.getIntArray("TimerMode");
        var timerTenths = tag.getIntArray("TimerTenths");
        var timerElapsed = tag.getIntArray("TimerElapsed");
        var timerOut = tag.getByteArray("TimerOut");
        var vmNominal = tag.getIntArray("VmNominal");
        var vmUnder = tag.getIntArray("VmUnder");
        var vmOver = tag.getIntArray("VmOver");
        var vmDelay = tag.getIntArray("VmDelay");
        var vmOk = tag.getByteArray("VmOk");
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            coils[slot] = ControlLogic.Coil.of(slot < coilTag.length ? coilTag[slot] : 1);
            var rung = slot < rungList.size() ? rungList.getString(slot) : "";
            if(!rung.equals(rungs[slot])) {
                rungs[slot] = rung;
                rungCompiled[slot] = false;
            }
            overloads[slot].flaTenths = slot < fla.length ? Math.max(1, fla[slot]) : 100;
            overloads[slot].heat = slot < heat.length ? heat[slot] : 0;
            overloads[slot].tripped = slot < tripped.length && tripped[slot] != 0;
            timers[slot].mode = ControlLogic.TimerMode.of(slot < timerMode.length ? timerMode[slot] : 0);
            timers[slot].tenths = slot < timerTenths.length ? Math.max(1, timerTenths[slot]) : 50;
            timers[slot].elapsed = slot < timerElapsed.length ? timerElapsed[slot] : 0;
            timers[slot].out = slot < timerOut.length && timerOut[slot] != 0;
            monitors[slot].nominal = slot < vmNominal.length ? vmNominal[slot] : 120;
            monitors[slot].underPercent = slot < vmUnder.length ? vmUnder[slot] : 85;
            monitors[slot].overPercent = slot < vmOver.length ? vmOver[slot] : 110;
            monitors[slot].delayTenths = slot < vmDelay.length ? vmDelay[slot] : 20;
            monitors[slot].ok = slot < vmOk.length && vmOk[slot] != 0;
        }
        fill(energised, tag.getByteArray("Energised"));
        fill(driven, tag.getByteArray("Driven"));
        fill(driveMode, tag.getIntArray("DriveMode"), 0);
        if(tag.contains("DriveVolts")) {
            fillTenths(driveRatedVolts, tag.getIntArray("DriveVolts"), 120);
            fillTenths(driveRatedHz, tag.getIntArray("DriveRatedHz"), 10);
            fillTenths(driveRamp, tag.getIntArray("DriveRamp"), 5);
            fillTenths(driveTarget, tag.getIntArray("DriveTarget"), 0);
            fill(driveReverse, tag.getByteArray("DriveReverse"));
        }
        if(clientPacket && tag.contains("DriveIn")) {
            fillTenths(driveIn, tag.getIntArray("DriveIn"), 0);
            fillTenths(driveOut, tag.getIntArray("DriveOut"), 0);
            fillTenths(driveAmps, tag.getIntArray("DriveAmps"), 0);
            fillTenths(driveHz, tag.getIntArray("DriveHz"), 0);
            fillTenths(driveSetting, tag.getIntArray("DriveSetting"), 0);
        }
        fill(overloadFitted, tag.getByteArray("Overloads"));
        fill(vmSequenceMode, tag.getIntArray("VmSequence"), 0);
        fill(vmMode, tag.getIntArray("VmMode"), 0);
        fill(vmCriteria, tag.getIntArray("VmCriteria"), ControlLogic.Monitor.ALL);
        fill(psuVolts, tag.getIntArray("PsuVolts"), 24);
        if(tag.contains("PrFunction")) {
            var prFunction = tag.getIntArray("PrFunction");
            var prUnit = tag.getIntArray("PrUnit");
            var prPickup = tag.getIntArray("PrPickup");
            var prDelay = tag.getIntArray("PrDelay");
            var prTripped = tag.getByteArray("PrTripped");
            var prValue = tag.getIntArray("PrValue");
            var prPicked = tag.getByteArray("PrPicked");
            for(int slot = 0; slot < MAX_RAIL; ++slot) {
                var p = protections[slot];
                p.function = slot < prFunction.length ? prFunction[slot] : 0;
                p.unit = slot < prUnit.length ? prUnit[slot] : 0;
                p.pickup = slot < prPickup.length ? prPickup[slot] : 100;
                p.delayTenths = slot < prDelay.length ? prDelay[slot] : 10;
                p.tripped = slot < prTripped.length && prTripped[slot] != 0;
                if(clientPacket) {
                    p.reading = slot < prValue.length ? prValue[slot] / 10.0 : 0;
                    p.picked = slot < prPicked.length && prPicked[slot] != 0;
                }
            }
        }
        fill(plcHolds, tag.getByteArray("PlcHolds"));
        if(clientPacket) {
            fill(manualLit, tag.getByteArray("ManualLit"));
            fill(manualBacklit, tag.getByteArray("ManualBacklit"));
            var cv = tag.getIntArray("CoilVolts");
            for(int slot = 0; slot < MAX_RAIL; ++slot)
                coilVolts[slot] = slot < cv.length ? cv[slot] : 0;
            var errorList = tag.getList("RungErrors", net.minecraft.nbt.Tag.TAG_STRING);
            for(int slot = 0; slot < MAX_RAIL; ++slot)
                rungErrors[slot] = slot < errorList.size() ? errorList.getString(slot) : "";
            fill(clientVmFault, tag.getIntArray("VmFault"), 0);
            fill(clientVmSeen, tag.getIntArray("VmSeen"), 0);
            fill(clientVmPhases, tag.getIntArray("VmPhases"), 0);
            var amps = tag.getIntArray("PoleAmps");
            for(int slot = 0; slot < MAX_RAIL; ++slot) {
                poleAmps[slot] = slot < amps.length ? amps[slot] / 10.0 : 0;
                monitors[slot].fault = clientVmFault[slot];
                overloads[slot].amps = poleAmps[slot];
            }
        }
    }

    /** The lowest phase a monitor sees, as the server last sent it; the screen's number. */
    public double monitorVoltsShown(int slot) {
        if(level != null && !level.isClientSide)
            return monitorVoltsSeen(slot);
        return slot >= 0 && slot < MAX_RAIL ? clientVmSeen[slot] : 0;
    }

    public int monitorPhasesShown(int slot) {
        if(level != null && !level.isClientSide)
            return monitorPhasesSeen(slot);
        return slot >= 0 && slot < MAX_RAIL ? clientVmPhases[slot] : 0;
    }

    // ---- goggles ----

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        Lang.builder().translate("gui.controls.title").style(ChatFormatting.GRAY).forGoggles(tooltip);
        if(!cabinetLabel.isEmpty())
            Lang.builder().text(cabinetLabel).style(ChatFormatting.WHITE).forGoggles(tooltip, 1);
        Lang.builder().translate(powered ? "gui.controls.powered" : "gui.controls.unpowered", String.format("%.0f", volts))
                .style(powered ? ChatFormatting.GREEN : ChatFormatting.RED).forGoggles(tooltip, 1);
        if(isEStopped())
            Lang.builder().translate("gui.controls.estopped").style(ChatFormatting.RED).forGoggles(tooltip, 1);
        Lang.builder().translate("gui.controls.modules", moduleCount(), slots()).style(ChatFormatting.WHITE).forGoggles(tooltip, 1);
        for(int slot : plcSlots()) {
            var p = plc(slot);
            Lang.builder().translate(!p.powered ? "gui.controls.plc_unpowered" : p.error.isEmpty() ? (p.graph.isEmpty() ? "gui.controls.plc_empty" : "gui.controls.plc_ok") : "gui.controls.plc_error_short")
                    .style(p.powered && p.error.isEmpty() ? ChatFormatting.AQUA : ChatFormatting.RED).forGoggles(tooltip, 1);
        }
        for(int slot = 0; slot < MAX_RAIL; ++slot) {
            if(rail[slot] == ControlModule.VFD)
                Lang.builder().translate(vfdRun[slot] ? "gui.controls.vfd_running" : "gui.controls.vfd_stopped", slot + 1)
                        .style(vfdRun[slot] ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY).forGoggles(tooltip, 1);
            if(rail[slot] == ControlModule.DRIVE)
                Lang.builder().text("Drive " + (slot + 1) + ": ").style(ChatFormatting.WHITE)
                        .add(Lang.builder().translate(vfdRun[slot] ? "gui.controls.drive_running" : "gui.controls.drive_stopped",
                                String.format("%.1f", driveAlternating(slot) ? driveHz[slot] : driveOut[slot]), driveAlternating(slot) ? "Hz" : "V",
                                String.format("%.0f", driveOut[slot]), String.format("%.1f", driveAmps[slot]), String.format("%.0f", driveIn[slot]))
                                .style(vfdRun[slot] ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY))
                        .forGoggles(tooltip, 1);
            var module = rail[slot];
            if(module == null || !module.isRelayDevice())
                continue;
            boolean on = closed(slot);
            var line = Lang.builder().text(tagOf(slot) + ": ").style(ChatFormatting.WHITE)
                    .add(Lang.builder().translate(on ? "gui.controls.contacts_on" : "gui.controls.contacts_off").style(on ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
            if(module.hasRung())
                line.add(Lang.builder().text(String.format(", coil %.0f V", coilVolts[slot])).style(coils[slot].supplied(coilVolts[slot]) ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
            if(module == ControlModule.CONTACTOR) {
                if(on)
                    line.add(Lang.builder().text(String.format(", %.1f A", poleAmps[slot])).style(ChatFormatting.AQUA));
                if(overloadFitted[slot] && overloads[slot].tripped)
                    line.add(Lang.builder().translate("gui.controls.overload_tripped_short").style(ChatFormatting.RED));
            } else if(module == ControlModule.VOLTAGE_MONITOR && monitors[slot].fault != 0) {
                line.add(Lang.builder().translate("gui.controls.vm_fault_" + monitors[slot].fault).style(ChatFormatting.RED));
            }
            if(!rungErrors[slot].isEmpty())
                line.add(Lang.builder().translate("gui.controls.rung_error_short").style(ChatFormatting.RED));
            line.forGoggles(tooltip, 1);
        }
        splices().addGoggleLines(tooltip, isPlayerSneaking);
        return true;
    }
}
