package com.nolanbaker.pgmodernized.device.breaker;

import com.nolanbaker.pgmodernized.bus.BusLinks;
import com.nolanbaker.pgmodernized.bus.IBusJoin;
import com.nolanbaker.pgmodernized.bus.IBusLinkHost;
import com.nolanbaker.pgmodernized.conduit.ConduitSize;
import com.nolanbaker.pgmodernized.conduit.ConduitRunEntity;
import com.nolanbaker.pgmodernized.conduit.splice.ISpliceHost;
import com.nolanbaker.pgmodernized.conduit.splice.SplicePoint;
import com.nolanbaker.pgmodernized.conduit.splice.SpliceSupport;
import com.nolanbaker.pgmodernized.fork.ForkHooks;
import com.nolanbaker.pgmodernized.network.INetworkJack;
import com.nolanbaker.pgmodernized.util.AcReadings;
import com.nolanbaker.pgmodernized.network.JackSupport;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.IElectric;
import com.nolanbaker.pgmodernized.registry.ModItems;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.particles.SparkParticleData;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.nolanbaker.pgmodernized.device.breaker.SwitchgearLayout.*;

/**
 * Circuit: the four bus points each tie to their couplers on both sides; three switched poles run
 * from bus L1, L2, L3 to the load points. Every ten ticks the section looks at the block on each
 * side and, on the viewer's right, spawns hidden bus bars to a neighbouring section facing the same
 * way (the neighbour on the left does the same towards this one), so a row of sections shares one
 * bus. The breaker is one of the panel's records, restricted to three poles, with a
 * {@link BreakerActuator} behind it: close and trip coils, a spring charging motor and auxiliary
 * contacts on hidden control terminals in the splice editor, so a controls cabinet or a computer
 * works the breaker from a distance.
 */
public class SwitchgearBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation, ISpliceHost, IBusJoin, IBusLinkHost, BreakerActuator.Host, INetworkJack {
    private static final float COUPLER_R = 0.0001f;

    private BreakerPanelBlockEntity.Breaker breaker;
    private SwitchedWire[] poles;
    private SwitchgearRatingBehaviour rating;
    private SpliceSupport splices;
    private List<SplicePoint> points;
    private BreakerActuator actuator;
    /** The HV section's Cat6 jack; a plain section carries one that nothing can reach. */
    private final JackSupport jack = new JackSupport(this, false);
    /** HV: whether the draw-out breaker is racked onto the bus. A plain section's breaker is always in. */
    private boolean racked;
    /** L1 against the neutral bus, and a wattmeter shunt in L1's load path: bus volts and real power for relays and computers. */
    private static final float SENSE = 1_000_000f, SHUNT = 0.001f;
    private ElectricWire sense, shunt;
    private final AcReadings.Filter reading = new AcReadings.Filter();

    public SwitchgearBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        ensureInit();
        setLazyTickRate(10);
    }

    private void ensureInit() {
        if(breaker == null) {
            breaker = new BreakerPanelBlockEntity.Breaker();
            poles = new SwitchedWire[3];
            actuator = new BreakerActuator(CTRL_BASE);
        }
    }

    /** Whether this is the high-voltage section: a draw-out breaker worked by its coils, and a Cat6 jack. */
    public boolean isHv() {
        return getBlockState().getBlock() instanceof SwitchgearBlock block && block.hv();
    }

    /** Whether the breaker's poles reach the bus: always on a plain section; on an HV section once racked in. */
    public boolean rackedIn() {
        return !isHv() || racked;
    }

    /** Whether the poles conduct: a closed breaker that is racked in. */
    private boolean conducting() {
        return breaker.closed() && rackedIn();
    }

    /**
     * HV: racks the breaker in or out. Only an open breaker moves; racking in charges the
     * closing spring by hand, as the racking handle does. Null player for a computer.
     */
    public boolean rack(boolean in, @Nullable Player player) {
        if(!isHv() || !breaker.installed() || level == null || level.isClientSide)
            return false;
        if(racked == in)
            return false;
        if(breaker.closed()) {
            if(player != null)
                message(player, Lang.builder().translate("message.switchgear.rack_open_first", name()).style(ChatFormatting.RED).component());
            return false;
        }
        racked = in;
        if(in && breaker.isBreaker())
            actuator.handCharged();
        applyWireStates();
        points = null;
        level.playSound(null, worldPosition, in ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.7f, 0.6f);
        if(player != null)
            message(player, Lang.builder().translate(in ? "message.switchgear.racked_in" : "message.switchgear.racked_out", name()).style(ChatFormatting.GRAY).component());
        notifyUpdate();
        return true;
    }

    public BreakerPanelBlockEntity.Breaker breaker() {
        ensureInit();
        return breaker;
    }

    public BreakerActuator actuator() {
        ensureInit();
        return actuator;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        ensureInit();
        rating = new SwitchgearRatingBehaviour(this);
        rating.withCallback(this::onRating);
        behaviours.add(rating);
        super.addBehaviours(behaviours);
    }

    private void onRating(int value) {
        if(!breaker.isBreaker())
            return;
        int snapped = breaker.frame().clamp(value);
        if(snapped != value)
            rating.mirror(snapped);
        if(snapped == breaker.rating())
            return;
        breaker.setRating(snapped);
        notifyUpdate();
    }

    // ---- circuit ----

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        ensureInit();
        builder.setTerminalCount(TERMINAL_COUNT);
        splices().buildCircuit(builder);
        for(int k = 0; k < COUPLERS; ++k) {
            var bus = builder.terminalNode(BUS_L1 + k);
            builder.connect(COUPLER_R, bus, builder.terminalNode(COUPLER_LEFT + k));
            builder.connect(COUPLER_R, bus, builder.terminalNode(COUPLER_RIGHT + k));
        }
        for(int k = 1; k < 3; ++k)
            poles[k] = builder.connectSwitch(resistance("pole"), builder.terminalNode(BUS_L1 + k), builder.terminalNode(LOAD_L1 + k), conducting());
        // L1 runs through its pole and then a wattmeter shunt, so the section reads the power it passes; the sense reads the bus.
        var inner = builder.addInternalNode();
        poles[0] = builder.connectSwitch(resistance("pole"), builder.terminalNode(BUS_L1), inner, conducting());
        sense = ForkHooks.get().phaseSense(builder, SENSE, builder.terminalNode(BUS_L1), builder.terminalNode(BUS_N));
        shunt = ForkHooks.get().shunt(builder, SHUNT, sense, inner, builder.terminalNode(LOAD_L1));
        actuator.buildCircuit(builder, resistance("contact"), breaker.closed());
    }

    private void applyWireStates() {
        for(var pole : poles) {
            if(pole != null)
                pole.setState(conducting());
        }
        actuator.updateContacts(breaker.closed());
    }

    // ---- remote operation ----

    @Override
    public boolean installed() {
        return breaker.isBreaker();
    }

    @Override
    public boolean closed() {
        return breaker.closed();
    }

    @Override
    public boolean locked() {
        return breaker.locked();
    }

    @Override
    public boolean remoteClose() {
        if(!breaker.isBreaker() || breaker.closed() || !rackedIn() || level == null || level.isClientSide)
            return false;
        breaker.setState(BreakerState.ON);
        applyWireStates();
        ModdedSoundEvents.BREAKER_ON.playOnServer(level, worldPosition);
        return true;
    }

    @Override
    public boolean remoteOpen() {
        if(!breaker.closed() || level == null || level.isClientSide)
            return false;
        breaker.setState(BreakerState.OFF);
        applyWireStates();
        ModdedSoundEvents.BREAKER_OFF.playOnServer(level, worldPosition);
        return true;
    }

    @Override
    public void actuatorChanged() {
        notifyUpdate();
    }

    /** A computer's close: a pulse on the close coil, with the same conditions. */
    public boolean commandClose() {
        if(!breaker.isBreaker() || breaker.closed() || breaker.locked() || !actuator.charged() || actuator.openCommanded(splices()))
            return false;
        if(!remoteClose())
            return false;
        actuator.discharge();
        notifyUpdate();
        return true;
    }

    /** A computer's open: the trip coil. */
    public boolean commandOpen() {
        if(!remoteOpen())
            return false;
        notifyUpdate();
        return true;
    }

    /** A wrench on the breaker face: the trip coil becomes a shunt trip or an undervoltage release. */
    public boolean cycleTrip(Player player) {
        if(!breaker.isBreaker())
            return false;
        if(level == null || level.isClientSide)
            return true;
        var trip = actuator.cycleTrip();
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.6f, 1.2f);
        message(player, Lang.builder().translate("message.actuator.trip_mode", name(), BreakerActuator.tripText(trip)).style(ChatFormatting.GRAY).component());
        notifyUpdate();
        return true;
    }

    /** on, off, tripped, blank, or empty; racked_out for an HV breaker drawn out of the bus. */
    public String stateName() {
        if(!breaker.installed())
            return "empty";
        if(breaker.isBlank())
            return "blank";
        if(!rackedIn())
            return "racked_out";
        return breaker.state().key();
    }

    /** For computers: the breaker, its current and rating, and the operator. */
    public Map<String, Object> describe() {
        var table = new LinkedHashMap<String, Object>();
        table.put("state", stateName());
        table.put("closed", breaker.closed());
        table.put("tripped", breaker.state() == BreakerState.TRIPPED);
        table.put("locked", breaker.locked());
        table.put("current", (double) breaker.current());
        table.put("rating", (double) (breaker.isBreaker() ? breaker.rating() : 0));
        table.put("label", breaker.label());
        table.put("lineup", lineupSize());
        table.put("compartment", compartment());
        table.put("hv", isHv());
        table.put("racked", rackedIn());
        table.put("volts", busVolts());
        table.put("kw", powerKw());
        actuator.describe(table, splices());
        return table;
    }

    @Override
    public void tick() {
        super.tick();
        jack.tick();
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    /** Magnitude of the current through one pole, amperes. */
    protected float readCurrent(SwitchedWire wire) {
        float current = (float) Math.abs(wire.current());
        return Float.isFinite(current) ? current : 0;
    }

    /** RMS volts of bus L1 against the neutral bus. */
    public double busVolts() {
        return reading.rmsVoltage();
    }

    /** Real power through the breaker, kilowatts, three phases taken as three of L1; positive from bus to load. */
    public double powerKw() {
        return 3 * reading.realPower() / 1000;
    }

    @Override
    public void electricalTick() {
        if(level != null && !level.isClientSide)
            actuator.tick(this, splices());
        if(sense != null && shunt != null)
            reading.sample(sense, shunt, ForkHooks.get().drainRealPower(shunt));
        if(!breaker.isBreaker())
            return;
        if(breaker.state() != BreakerState.ON) {
            breaker.tickOpen();
            return;
        }
        float current = 0;
        boolean converged = false;
        for(var pole : poles) {
            if(pole == null || !pole.isConverged())
                continue;
            converged = true;
            current = Math.max(current, readCurrent(pole));
        }
        if(!converged)
            return;
        if(breaker.tickClosed(current)) {
            for(var pole : poles)
                pole.setState(false);
            if(level != null && !level.isClientSide)
                ModdedSoundEvents.BREAKER_OFF.playOnServer(level, worldPosition);
            notifyUpdate();
        }
    }

    // ---- lineup ----

    /** Which compartment of its vertical section this is, 1 at the top. */
    public int compartment() {
        if(level == null)
            return 1;
        int n = 1;
        var pos = worldPosition;
        while(n <= MAX_STACK && linked(level, pos, pos.above())) {
            pos = pos.above();
            ++n;
        }
        return n;
    }

    /**
     * Two positions hold sections of the same class facing the same way, side by side across their
     * fronts or one on the other: the next section of the row, or the next compartment of the
     * vertical section.
     */
    public static boolean linked(Level level, BlockPos a, BlockPos b) {
        var stateA = level.getBlockState(a);
        var stateB = level.getBlockState(b);
        if(!SwitchgearBlock.stacks(stateA, stateB))
            return false;
        var facing = SwitchgearBlock.facing(stateA);
        return a.relative(facing.getClockWise()).equals(b) || a.relative(facing.getCounterClockWise()).equals(b)
                || a.above().equals(b) || a.below().equals(b);
    }

    /** The section on the viewer's right, if any: the one this section links towards. */
    @Nullable
    private SwitchgearBlockEntity rightNeighbour() {
        if(level == null)
            return null;
        var facing = SwitchgearBlock.facing(getBlockState());
        var pos = worldPosition.relative(facing.getCounterClockWise());
        return level.getBlockEntity(pos) instanceof SwitchgearBlockEntity other && linked(level, worldPosition, pos) ? other : null;
    }

    /** The compartment on top of this one, if any: the one this section links up to (the one below does the same towards this). */
    @Nullable
    private SwitchgearBlockEntity upNeighbour() {
        if(level == null)
            return null;
        var pos = worldPosition.above();
        return level.getBlockEntity(pos) instanceof SwitchgearBlockEntity other && linked(level, worldPosition, pos) ? other : null;
    }

    private void linkNeighbour() {
        if(!(level instanceof ServerLevel server) || electricBehaviour == null)
            return;
        var right = rightNeighbour();
        if(right != null)
            link(server, right, COUPLER_RIGHT, COUPLER_LEFT);
        var up = upNeighbour();
        if(up != null)
            link(server, up, COUPLER_UP, COUPLER_DOWN);
    }

    private void link(ServerLevel server, SwitchgearBlockEntity other, int mineBase, int theirsBase) {
        var connections = electricBehaviour.getConnections();
        for(int k = 0; k < COUPLERS; ++k) {
            var mine = new BlockWireEndpoint(worldPosition, mineBase + k);
            var existing = connections.get(mine);
            if(existing != null && existing.stream().anyMatch(wire -> wire.isAlive() && wire instanceof BusLinkEntity))
                continue;
            var theirs = new BlockWireEndpoint(other.worldPosition, theirsBase + k);
            server.addFreshEntity(BusLinkEntity.create(level, mine, theirs));
        }
    }

    /** A bus duct standing on the section joins its bus; the couplers only ever join the next section. */
    @Override
    public int busJoin(net.minecraft.core.Direction side, int k) {
        return side == net.minecraft.core.Direction.UP && k >= 0 && k < COUPLERS ? BUS_L1 + k : -1;
    }

    @Override
    public boolean busLinkValid(int terminal, BlockPos other, int otherTerminal) {
        if(level == null)
            return false;
        if(isCoupler(terminal))
            return linked(level, worldPosition, other);
        return BusLinks.joinValid(level, worldPosition, terminal, other, otherTerminal);
    }

    /** Sections in this lineup: every compartment reached along the row and up and down the stacks. */
    public int lineupSize() {
        if(level == null)
            return 1;
        var facing = SwitchgearBlock.facing(getBlockState());
        var dirs = new net.minecraft.core.Direction[] {facing.getClockWise(), facing.getCounterClockWise(), net.minecraft.core.Direction.UP, net.minecraft.core.Direction.DOWN};
        var seen = new java.util.HashSet<BlockPos>();
        var queue = new java.util.ArrayDeque<BlockPos>();
        seen.add(worldPosition);
        queue.add(worldPosition);
        while(!queue.isEmpty() && seen.size() <= 64) {
            var pos = queue.poll();
            for(var dir : dirs) {
                var next = pos.relative(dir);
                if(!seen.contains(next) && linked(level, pos, next)) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return seen.size();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(level == null || level.isClientSide)
            return;
        splices().prune();
        linkNeighbour();
        if(breaker.currentChanged())
            sendData();
    }

    // ---- interaction ----

    @Nullable
    public Component installProblem(BreakerItem item) {
        if(breaker.installed())
            return Lang.builder().translate("message.breaker_panel.space_taken").style(ChatFormatting.RED).component();
        if(item.isBlank())
            return null;
        if(item.poles() != 3)
            return Lang.builder().translate("message.breaker_panel.main_poles", 3).style(ChatFormatting.RED).component();
        return null;
    }

    public boolean canInstall(BreakerItem item) {
        return installProblem(item) == null;
    }

    public boolean install(BreakerItem item, Player player, ItemStack stack) {
        var problem = installProblem(item);
        if(problem != null) {
            message(player, problem);
            return false;
        }
        if(level == null || level.isClientSide)
            return true;
        breaker.installFrom(item, 3);
        racked = false;   // an HV breaker goes in drawn out, in the test position
        rating.follow(breaker);
        applyWireStates();
        points = null;
        if(!player.isCreative())
            stack.shrink(1);
        ModdedSoundEvents.FUSE_INSTALL.playOnServer(level, worldPosition);
        message(player, item.isBlank()
                ? Lang.builder().translate("message.breaker_panel.blank_installed", name()).style(ChatFormatting.GRAY).component()
                : Lang.builder().translate("message.breaker_panel.installed", name(), item.rating()).style(ChatFormatting.GRAY).component());
        notifyUpdate();
        return true;
    }

    public boolean pull(Player player) {
        if(!breaker.installed())
            return false;
        if(level == null || level.isClientSide)
            return true;
        if(isHv() && racked && !breaker.locked()) {
            message(player, Lang.builder().translate("message.switchgear.rack_out_first", name()).style(ChatFormatting.RED).component());
            return true;
        }
        if(breaker.locked()) {
            breaker.setLocked(false);
            give(player, ModItems.BREAKER_LOCK.asStack());
            level.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.6f, 1.2f);
            message(player, Lang.builder().translate("message.breaker_panel.unlocked", name()).style(ChatFormatting.GRAY).component());
            notifyUpdate();
            return true;
        }
        var stack = breaker.item();
        breaker.clear();
        rating.follow(breaker);
        applyWireStates();
        dropControlSplices();
        give(player, stack);
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.6f, 1.2f);
        message(player, Lang.builder().translate("message.breaker_panel.removed", name()).style(ChatFormatting.GRAY).component());
        notifyUpdate();
        return true;
    }

    private static void give(Player player, ItemStack stack) {
        if(!player.getInventory().add(stack))
            player.drop(stack, false);
    }

    /** A breaker leaving takes the splices on its control terminals with it. */
    private void dropControlSplices() {
        var list = new ArrayList<>(splices().list());
        for(var splice : list) {
            if(actuator.touches(splice))
                splices().toggle(splice[0], splice[1]);
        }
        points = null;
    }

    public boolean toggle(Player player) {
        if(!breaker.isBreaker())
            return false;
        if(level == null || level.isClientSide)
            return true;
        if(isHv()) {
            // No handle on a draw-out breaker: a hand on it racks it in or out; the coils, a computer or a PLC close it.
            if(breaker.locked()) {
                message(player, Lang.builder().translate("message.breaker_panel.locked", name()).style(ChatFormatting.RED).component());
                return true;
            }
            if(breaker.closed()) {
                message(player, Lang.builder().translate("message.switchgear.no_handle", name()).style(ChatFormatting.RED).component());
                return true;
            }
            if(!rack(!racked, player))
                return true;
            return true;
        }
        if(breaker.locked()) {
            message(player, Lang.builder().translate("message.breaker_panel.locked", name()).style(ChatFormatting.RED).component());
            level.playSound(null, worldPosition, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.5f, 1.0f);
            return true;
        }
        var next = breaker.state() == BreakerState.OFF ? BreakerState.ON : BreakerState.OFF;
        if(next == BreakerState.ON && actuator.heldOpen(splices())) {
            message(player, Lang.builder().translate("message.actuator.held_open", name()).style(ChatFormatting.RED).component());
            level.playSound(null, worldPosition, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.5f, 1.0f);
            return true;
        }
        breaker.setState(next);
        actuator.handCharged();
        applyWireStates();
        (next == BreakerState.ON ? ModdedSoundEvents.BREAKER_ON : ModdedSoundEvents.BREAKER_OFF).playOnServer(level, worldPosition);
        message(player, Lang.builder().translate("message.breaker_panel.switched", name()).add(stateText(next)).component());
        notifyUpdate();
        return true;
    }

    public boolean lock(Player player, ItemStack stack) {
        if(!breaker.isBreaker()) {
            message(player, Lang.builder().translate("message.breaker_panel.nothing_to_lock").style(ChatFormatting.RED).component());
            return false;
        }
        if(breaker.locked()) {
            message(player, Lang.builder().translate("message.breaker_panel.already_locked").style(ChatFormatting.RED).component());
            return false;
        }
        if(level == null || level.isClientSide)
            return true;
        breaker.setLocked(true);
        if(!player.isCreative())
            stack.shrink(1);
        level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6f, 1.0f);
        message(player, Lang.builder().translate("message.breaker_panel.locked_on", name()).add(stateText(breaker.state())).component());
        notifyUpdate();
        return true;
    }

    public boolean label(Player player, ItemStack tag) {
        if(level == null || level.isClientSide)
            return true;
        String text = com.nolanbaker.pgmodernized.util.Labels.text(tag);
        breaker.setLabel(text.length() > 32 ? text.substring(0, 32) : text);
        com.nolanbaker.pgmodernized.util.Labels.consume(player, tag);
        points = null;
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6f, 1.4f);
        message(player, breaker.label().isEmpty()
                ? Lang.builder().translate("message.breaker_panel.label_cleared", name()).style(ChatFormatting.GRAY).component()
                : Lang.builder().translate("message.breaker_panel.labelled", name(), breaker.label()).style(ChatFormatting.GRAY).component());
        notifyUpdate();
        return true;
    }

    private void message(Player player, Component text) {
        if(level != null && !level.isClientSide)
            player.displayClientMessage(text, true);
    }

    /** "Feeder", with the label in brackets when there is one. */
    public Component name() {
        var name = Lang.builder().translate("gui.switchgear.feeder");
        if(!breaker.label().isEmpty())
            name.text(" (" + breaker.label() + ")");
        return name.component();
    }

    private static Component stateText(BreakerState state) {
        var style = switch(state) {
            case ON -> ChatFormatting.GREEN;
            case OFF -> ChatFormatting.GRAY;
            case TRIPPED -> ChatFormatting.RED;
        };
        return Lang.builder().translate("gui.breaker_panel." + state.key()).style(style).component();
    }

    // ---- persistence ----

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        writeAll(tag, clientPacket);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        writeAll(tag, false);
    }

    private void writeAll(CompoundTag tag, boolean clientPacket) {
        ensureInit();
        splices().write(tag);
        tag.put("Breaker", breaker.write(clientPacket));
        tag.put("Actuator", actuator.write(clientPacket));
        tag.putBoolean("Racked", racked);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        ensureInit();
        super.read(tag, registries, clientPacket);
        var previous = breaker.state();
        if(tag.contains("Breaker"))
            breaker.read(tag.getCompound("Breaker"), clientPacket);
        if(tag.contains("Actuator"))
            actuator.read(tag.getCompound("Actuator"), clientPacket);
        racked = tag.getBoolean("Racked");
        if(rating != null)
            rating.follow(breaker);
        splices().read(tag);
        applyWireStates();
        points = null;
        if(clientPacket && level != null && previous == BreakerState.ON && breaker.state() == BreakerState.TRIPPED) {
            var facing = SwitchgearBlock.facing(getBlockState());
            var box = SwitchgearLayout.BREAKER;
            var center = new net.minecraft.world.phys.Vec3((box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, box.minZ);
            var local = PanelLayout.fromNorthFrame(center, facing).scale(1 / 16.0);
            var pos = local.add(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
            SparkParticleData.explodeParticles(level, pos.x, pos.y, pos.z, facing, 3);
        }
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

    // ---- network jack ----

    @Override
    public JackSupport networkJack() {
        return jack;
    }

    @Override
    public Vec3 jackPosition(int port) {
        return IElectric.getTerminalPos(level, worldPosition, JACK);
    }

    @Override
    public int jackTerminalIndex() {
        return JACK;
    }

    /** A tag on the breaker face labels the breaker; the section never takes a device label through its jack. */
    @Override
    public boolean takesDeviceLabel() {
        return false;
    }

    @Override
    public void destroy() {
        super.destroy();
        if(level instanceof ServerLevel && breaker.installed()) {
            var center = worldPosition.getCenter();
            Containers.dropItemStack(level, center.x, center.y, center.z, breaker.item());
            if(breaker.locked())
                Containers.dropItemStack(level, center.x, center.y, center.z, ModItems.BREAKER_LOCK.asStack());
            breaker.clear();
        }
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state) {
        if(!breaker.installed())
            return ItemRequirement.NONE;
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, breaker.item());
    }

    // ---- goggles ----

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        Lang.builder().translate(isHv() ? "gui.switchgear.title_hv" : "gui.switchgear.title", lineupSize()).style(ChatFormatting.GRAY).forGoggles(tooltip);
        var line = Lang.builder().add(Lang.builder().add(name()).style(ChatFormatting.GRAY)).text(": ");
        if(!breaker.installed()) {
            line.add(Lang.builder().translate("gui.breaker_panel.empty").style(ChatFormatting.DARK_GRAY));
        } else if(breaker.isBlank()) {
            line.add(Lang.builder().translate("gui.breaker_panel.blank").style(ChatFormatting.DARK_GRAY));
        } else {
            line.add(Lang.builder().text(breaker.rating() + " ").add(Unit.CURRENT.get()).style(ChatFormatting.WHITE))
                    .text(" ").add(Lang.builder().translate("gui.breaker_panel.poles", 3).style(ChatFormatting.WHITE))
                    .text("  ").add(Lang.builder().add(stateText(breaker.state())));
            if(breaker.state() == BreakerState.ON)
                line.text("  ").add(Lang.builder().text(String.format("%.1f ", breaker.current())).add(Unit.CURRENT.get()).style(ChatFormatting.GOLD));
            if(breaker.locked())
                line.text("  ").add(Lang.builder().translate("gui.breaker_panel.locked").style(ChatFormatting.RED));
            if(isHv())
                line.text("  ").add(Lang.builder().translate(racked ? "gui.switchgear.racked_in" : "gui.switchgear.racked_out").style(racked ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        }
        line.forGoggles(tooltip, 1);
        if(breaker.isBreaker())
            Lang.builder().add(actuator.goggleLine(splices())).forGoggles(tooltip, 1);
        splices().addGoggleLines(tooltip, isPlayerSneaking);
        return true;
    }

    // ---- splice host ----

    @Override
    public SpliceSupport splices() {
        if(splices == null)
            splices = new SpliceSupport(this);
        return splices;
    }

    @Override
    public List<SplicePoint> points() {
        if(points == null) {
            points = new ArrayList<>();
            for(int k = 0; k < 4; ++k)
                points.add(new SplicePoint(BUS_L1 + k, busName(k), phaseRgb(k)));
            for(int k = 0; k < 3; ++k) {
                var name = Lang.builder().add(loadName(k));
                if(!breaker.label().isEmpty())
                    name.text(" (" + breaker.label() + ")");
                points.add(new SplicePoint(LOAD_L1 + k, name.component(), phaseRgb(k)));
            }
            if(breaker.isBreaker())
                actuator.addPoints(points, breaker.label().isEmpty() ? "" : " (" + breaker.label() + ")");
        }
        return points;
    }

    @Override
    public boolean isPoint(int terminal) {
        return SwitchgearLayout.isPoint(terminal) || isCtrl(terminal) && breaker.isBreaker();
    }

    @Override
    public ConduitSize maxConduit() {
        return ConduitSize.FOUR;
    }

    @Override
    public int hubCount() {
        return HUB_COUNT;
    }

    @Override
    public Component hubName(int hub) {
        return SwitchgearLayout.hubName(hub);
    }

    @Override
    public int hubTerminal(int hub) {
        return SwitchgearLayout.hubTerminal(hub);
    }

    @Override
    public int hubAt(int terminal) {
        return SwitchgearLayout.hubAt(terminal);
    }

    @Override
    public int conductorTerminal(int hub, int conductor) {
        return SwitchgearLayout.conductorTerminal(hub, conductor);
    }

    @Override
    public int hubOf(int terminal) {
        return SwitchgearLayout.conductorHub(terminal);
    }

    @Override
    public int conductorOf(int terminal) {
        return SwitchgearLayout.conductorOf(terminal);
    }

    @Override
    public @Nullable ConduitRunEntity hubRun(int hub) {
        return hub < 0 || hub >= HUB_COUNT ? null : SpliceSupport.runAt(this, hubTerminal(hub));
    }
}
