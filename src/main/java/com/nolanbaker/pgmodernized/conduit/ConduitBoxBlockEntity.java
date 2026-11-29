package com.nolanbaker.pgmodernized.conduit;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Containers;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulbState;
import org.patryk3211.powergrid.electricity.light.bulb.ILightBulb;
import org.patryk3211.powergrid.electricity.light.bulb.IFixtureEntity;
import com.nolanbaker.pgmodernized.conduit.splice.ISpliceHost;
import com.nolanbaker.pgmodernized.conduit.splice.SplicePoint;
import com.nolanbaker.pgmodernized.conduit.splice.SpliceSupport;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.core.Direction;
import net.minecraft.ChatFormatting;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.utility.Lang;

import java.util.ArrayList;
import java.util.List;

/**
 * Terminals plus splices; which runs are attached is read from the wire entities on the hubs. A
 * light socket cover puts a lamp between cover terminals 0 and 1 that lights the block from ten
 * watts and goes dark under five.
 */
public class ConduitBoxBlockEntity extends ElectricBlockEntity implements ISpliceHost, IHaveGoggleInformation, IFixtureEntity, com.nolanbaker.pgmodernized.conduit.fire.IFireDevice {
    /** Written by every box saved since the facing turned to point into its mount; a save without it gets turned once. */
    private static final String MOUNT_FACING_KEY = "MountFacing";
    private boolean flipFacing;

    public static final float LIT_WATTS = 10, DARK_WATTS = 5;
    /** A strobe runs from this many volts on the notification loop, a horn from this many: silenced is twelve. */
    public static final float STROBE_VOLTS = 8, HORN_VOLTS = 16;
    /** Blocks each way a smoke detector looks for fire, and ticks it holds its alarm after the last smoke. */
    public static final int SMOKE_RANGE = 4, SMOKE_HOLD = 200;
    /** The horn pattern, temporal-three: three half-second pulses and a pause, eighty ticks round; the sound file is one cycle of it. */
    public static final int HORN_CYCLE = 80;

    private SpliceSupport splices;
    private List<SplicePoint> points;
    /** The filament of the bulb in a light socket cover, made in buildCircuit; null under any other cover or with no bulb. */
    private SwitchedWire lamp;
    private float lampWatts;
    /** The watts last sent to clients; goggles read the client copy. */
    private float syncedWatts;
    /** The bulb in the socket: any of Power Grid's. Its state sets the filament's resistance and the power level. */
    @Nullable
    private LightBulbState bulb;
    private int powerLevel;
    /** Bulb data read before the filament wire existed; applied when the circuit is next built. */
    @Nullable
    private CompoundTag pendingBulb;
    /** The alarm contact of a detector or pull station cover, closed in alarm; null under any other cover. */
    private SwitchedWire detector;
    /** A rotary cover's contacts, four poles: lines to loads for the isolator; source 1 to the loads then source 2 to the loads for the changeover; null under any other cover. */
    private SwitchedWire[] rotary;
    private boolean smokeAlarm;
    private int smokeClearTicks;
    /** A pull station's handle, down until a wrench resets it. */
    private boolean pulled;
    /** The loop address a fire alarm panel gave the device under the cover, and the name a name tag gave it. */
    private int fireAddress;
    private String fireLabel = "";
    /** The load of a horn strobe cover; null under any other cover. */
    private org.patryk3211.powergrid.electricity.sim.ElectricWire horn;
    private float hornVolts;
    private int hornTimer;
    private final com.nolanbaker.pgmodernized.util.Settled lampSettled = new com.nolanbaker.pgmodernized.util.Settled(), hornSettled = new com.nolanbaker.pgmodernized.util.Settled();
    /** Game time of the next fire scan; detectors start out of step so a building's worth never scan on one tick. */
    private long nextSmokeScan = -1;

    public ConduitBoxBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(20);
    }

    @Override
    public SpliceSupport splices() {
        if(splices == null)
            splices = new SpliceSupport(this);
        return splices;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(ConduitBoxGeometry.TERMINAL_COUNT);
        splices().buildCircuit(builder);
        // A light socket always has its filament wire, open with no bulb in: the bulb's state loader and
        // ticker both reach for it, on the client as on the server.
        lamp = cover().isLight() ? builder.connectSwitch(bulb != null ? bulb.resistance() : resistance("lamp"), builder.terminalNode(0), builder.terminalNode(1), bulb != null) : null;
        if(lamp != null && bulb != null && pendingBulb != null) {
            bulb.read(pendingBulb);
            pendingBulb = null;
        }
        // A detector or a pull station: a supervisory resistor the panel sees it by, and a contact that closes in alarm.
        detector = null;
        if(cover().isInitiating()) {
            builder.connect(resistance("supervisory"), builder.terminalNode(0), builder.terminalNode(1));
            detector = builder.connectSwitch(resistance("detector"), builder.terminalNode(0), builder.terminalNode(1), contactClosed());
        }
        // A horn strobe: a load the panel supervises at two volts and drives at twenty-four.
        horn = cover().isHorn() ? builder.connect(resistance("horn"), builder.terminalNode(0), builder.terminalNode(1)) : null;
        // A rotary switch on the plate: its contacts follow the cover's position.
        var cover = cover();
        if(cover.isRotary()) {
            rotary = new SwitchedWire[4];
            for(int k = 0; k < 4; ++k)
                rotary[k] = builder.connectSwitch(resistance("contact"), builder.terminalNode(k), builder.terminalNode(4 + k), cover == ConduitCover.ROTARY_ON);
        } else if(cover.isRotary3()) {
            rotary = new SwitchedWire[8];
            for(int k = 0; k < 4; ++k) {
                rotary[k] = builder.connectSwitch(resistance("contact"), builder.terminalNode(k), builder.terminalNode(8 + k), cover == ConduitCover.ROTARY3_1);
                rotary[4 + k] = builder.connectSwitch(resistance("contact"), builder.terminalNode(4 + k), builder.terminalNode(8 + k), cover == ConduitCover.ROTARY3_2);
            }
        } else {
            rotary = null;
        }
    }

    /** The rotary contacts set to the cover's position. */
    private void applyRotary() {
        var cover = cover();
        if(rotary == null)
            return;
        if(cover.isRotary()) {
            for(var wire : rotary)
                wire.setState(cover == ConduitCover.ROTARY_ON);
        } else if(cover.isRotary3()) {
            for(int k = 0; k < rotary.length; ++k)
                rotary[k].setState(k < 4 ? cover == ConduitCover.ROTARY3_1 : cover == ConduitCover.ROTARY3_2);
        }
    }

    /** Server side: turns a rotary cover's knob one position clockwise. */
    public void turnRotary(Player player) {
        if(level == null || level.isClientSide)
            return;
        var state = getBlockState();
        if(!(state.getBlock() instanceof ConduitBoxBlock) || !cover().isRotarySwitch())
            return;
        var next = cover().turned();
        level.setBlock(worldPosition, state.setValue(ConduitBoxBlock.COVER, next), Block.UPDATE_ALL);
        boolean off = next == ConduitCover.ROTARY_OFF || next == ConduitCover.ROTARY3_OFF;
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, off ? 0.5f : 0.6f);
    }

    // ---- the smoke detector and the horn strobe ----

    public boolean smokeAlarm() {
        return smokeAlarm;
    }

    public boolean pulled() {
        return pulled;
    }

    /** Whether the cover's contact across the loop is closed: a tripped detector or a pulled station. */
    private boolean contactClosed() {
        return cover().isPull() ? pulled : smokeAlarm;
    }

    // ---- as a fire alarm device ----

    @Override
    public int fireSlots() {
        return 1;
    }

    @Override
    public @Nullable com.nolanbaker.pgmodernized.conduit.fire.FireDeviceKind fireKind(int slot) {
        var cover = cover();
        if(cover.isSmoke())
            return com.nolanbaker.pgmodernized.conduit.fire.FireDeviceKind.SMOKE;
        if(cover.isHeat())
            return com.nolanbaker.pgmodernized.conduit.fire.FireDeviceKind.HEAT;
        if(cover.isPull())
            return com.nolanbaker.pgmodernized.conduit.fire.FireDeviceKind.PULL;
        if(cover.isHorn())
            return com.nolanbaker.pgmodernized.conduit.fire.FireDeviceKind.HORN;
        return null;
    }

    @Override
    public int fireAddress(int slot) {
        return fireAddress;
    }

    @Override
    public void setFireAddress(int slot, int address) {
        if(fireAddress == address)
            return;
        fireAddress = address;
        setChanged();
        sendData();
    }

    @Override
    public String fireLabel(int slot) {
        return fireLabel;
    }

    @Override
    public boolean fireTripped(int slot) {
        return contactClosed();
    }

    @Override
    public float fireHornVolts(int slot) {
        return cover().isHorn() ? hornVolts : 0;
    }

    @Override
    public boolean fireSpliced(int slot) {
        for(var splice : splices().list())
            if(splice[0] <= 1 || splice[1] <= 1)
                return true;
        return false;
    }

    @Override
    public int[] fireTerminals(int slot) {
        return new int[] {0, 1};
    }

    /** A renamed name tag names the device under the cover; a plain one clears the name. The tag is used up. Server side. */
    public boolean label(Player player, ItemStack tag) {
        if(level == null || level.isClientSide || fireKind(0) == null)
            return false;
        String text = com.nolanbaker.pgmodernized.util.Labels.text(tag);
        fireLabel = text.length() > 24 ? text.substring(0, 24) : text;
        com.nolanbaker.pgmodernized.util.Labels.consume(player, tag);
        level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6f, 1.4f);
        player.displayClientMessage(Lang.builder().translate(fireLabel.isEmpty() ? "message.fire_alarm.label_cleared" : "message.fire_alarm.labelled", fireLabel)
                .style(ChatFormatting.GRAY).component(), true);
        setChanged();
        sendData();
        return true;
    }

    /** Server side: the pull station's handle comes down and the loop closes. */
    public boolean pull(Player player) {
        if(level == null || level.isClientSide || !cover().isPull())
            return false;
        if(pulled) {
            player.displayClientMessage(Lang.translate("message.conduit_box.pull_reset_wrench").style(ChatFormatting.GRAY).component(), true);
            return true;
        }
        pulled = true;
        if(detector != null)
            detector.setState(true);
        var state = getBlockState();
        level.setBlock(worldPosition, state.setValue(ConduitBoxBlock.COVER, ConduitCover.PULL_PULLED), Block.UPDATE_ALL);
        level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8f, 0.5f);
        player.displayClientMessage(Lang.translate("message.conduit_box.pulled").style(ChatFormatting.RED).component(), true);
        setChanged();
        sendData();
        return true;
    }

    /** Server side: a wrench resets a pulled station. */
    public boolean resetPull(Player player) {
        if(level == null || level.isClientSide || !cover().isPull() || !pulled)
            return false;
        pulled = false;
        if(detector != null)
            detector.setState(false);
        var state = getBlockState();
        level.setBlock(worldPosition, state.setValue(ConduitBoxBlock.COVER, ConduitCover.PULL), Block.UPDATE_ALL);
        level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8f, 0.7f);
        player.displayClientMessage(Lang.translate("message.conduit_box.pull_reset").style(ChatFormatting.GREEN).component(), true);
        setChanged();
        sendData();
        return true;
    }

    public float hornVolts() {
        return hornVolts;
    }

    /** Every second: fire within range trips the detector, four blocks and anything burning for smoke, the next block over for heat; it holds ten seconds past the last. */
    private void smokeTick() {
        boolean heat = cover().isHeat();
        boolean fire = smokeNearby(heat ? 1 : SMOKE_RANGE, !heat);
        if(fire)
            smokeClearTicks = SMOKE_HOLD;
        else if(smokeClearTicks > 0)
            smokeClearTicks -= 20;
        boolean next = fire || smokeClearTicks > 0;
        if(next == smokeAlarm)
            return;
        smokeAlarm = next;
        if(detector != null)
            detector.setState(smokeAlarm);
        var state = getBlockState();
        if(state.getBlock() instanceof ConduitBoxBlock && ConduitBoxBlock.cover(state).isDetector()) {
            var shown = heat ? (smokeAlarm ? ConduitCover.HEAT_ALARM : ConduitCover.HEAT) : (smokeAlarm ? ConduitCover.SMOKE_ALARM : ConduitCover.SMOKE);
            level.setBlock(worldPosition, state.setValue(ConduitBoxBlock.COVER, shown), Block.UPDATE_ALL);
        }
        setChanged();
        sendData();
    }

    private boolean smokeNearby(int range, boolean burningThings) {
        return com.nolanbaker.pgmodernized.conduit.fire.FireSensing.nearby(level, worldPosition, range, burningThings);
    }

    /** Every tick: the loop's volts at the horn strobe set its strobe and its horn; the horn plays the three-pulse pattern. */
    private void hornTick() {
        if(horn == null || level == null || level.isClientSide)
            return;
        var hornState = hornSettled.of(horn);
        if(hornState == com.nolanbaker.pgmodernized.util.Settled.State.LIVE) {
            double v = Math.abs(horn.current()) * horn.getResistance();   // the volts across the load, from its current
            hornVolts = Float.isFinite((float) v) ? (float) v : 0;
        } else if(hornState == com.nolanbaker.pgmodernized.util.Settled.State.DEAD) {
            hornVolts = 0;
        }
        boolean strobe = hornVolts >= STROBE_VOLTS, sound = hornVolts >= HORN_VOLTS;
        var state = getBlockState();
        if(state.getBlock() instanceof ConduitBoxBlock && ConduitBoxBlock.cover(state).isHorn()) {
            var next = strobe ? ConduitCover.HORN_ON : ConduitCover.HORN_OFF;
            if(next != ConduitBoxBlock.cover(state))
                level.setBlock(worldPosition, state.setValue(ConduitBoxBlock.COVER, next), Block.UPDATE_ALL);
        }
        if(!sound) {
            hornTimer = 0;
            return;
        }
        if(hornTimer++ % HORN_CYCLE == 0)
            level.playSound(null, worldPosition, com.nolanbaker.pgmodernized.registry.ModSounds.FIRE_ALARM_HORN.get(), SoundSource.BLOCKS, 2.0f, 1.0f);
    }

    // ---- the bulb ----

    @Nullable
    public LightBulbState bulb() {
        return bulb;
    }

    @Override
    public SwitchedWire getFilament() {
        return lamp;
    }

    @Override
    public void setPowerLevel(int level) {
        powerLevel = level;
    }

    @Override
    public int getPowerLevel() {
        return powerLevel;
    }

    /** Server side: puts a bulb in, handing back the one that was there. */
    public boolean fitBulb(Player player, ItemStack stack) {
        if(!(stack.getItem() instanceof ILightBulb kind) || !cover().isLight() || level == null || level.isClientSide)
            return false;
        if(bulb != null)
            dropBulb();
        bulb = kind.createState(this);
        if(!player.isCreative())
            stack.shrink(1);
        bulbChanged();
        return true;
    }

    /** Server side: takes the bulb out and hands it to the player. */
    public boolean takeBulb(Player player) {
        if(bulb == null || level == null || level.isClientSide)
            return false;
        var stack = bulb.toStack();
        bulb = null;
        if(!player.getInventory().add(stack))
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack);
        bulbChanged();
        return true;
    }

    /** The cover came off, or the box broke: the bulb falls out. */
    public void dropBulb() {
        if(bulb == null || level == null || level.isClientSide)
            return;
        Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, bulb.toStack());
        bulb = null;
    }

    private void bulbChanged() {
        powerLevel = 0;
        lampWatts = 0;
        if(level != null && !level.isClientSide && electricBehaviour != null)
            electricBehaviour.rebuildCircuit(false);
        setChanged();
        sendData();
    }

    private ConduitCover cover() {
        var state = getBlockState();
        return state.getBlock() instanceof ConduitBoxBlock ? ConduitBoxBlock.cover(state) : ConduitCover.OPEN;
    }

    public float lampWatts() {
        return lampWatts;
    }

    @Override
    public void electricalTick() {
        hornTick();
        if(lamp == null || bulb == null || level == null || level.isClientSide)
            return;
        var lampState = lampSettled.of(lamp);
        if(lampState == com.nolanbaker.pgmodernized.util.Settled.State.WAIT)
            return;
        int before = powerLevel;
        if(lampState == com.nolanbaker.pgmodernized.util.Settled.State.DEAD) {
            lampWatts = 0;
            powerLevel = 0;
        } else {
            double watts = Math.abs(lamp.power());
            lampWatts = Float.isFinite((float) watts) ? (float) watts : 0;
            // The bulb's own physics: filament resistance with temperature, the power level, burning out.
            bulb.tick();
        }
        if(powerLevel != before)
            sendData();
        var state = getBlockState();
        if(!(state.getBlock() instanceof ConduitBoxBlock))
            return;
        var cover = ConduitBoxBlock.cover(state);
        var next = powerLevel > 0 && !bulb.isBurned() ? ConduitCover.LIGHT_ON : ConduitCover.LIGHT_OFF;
        if(next != cover)
            level.setBlock(worldPosition, state.setValue(ConduitBoxBlock.COVER, next), Block.UPDATE_ALL);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(flipFacing && level != null && !level.isClientSide) {
            flipFacing = false;
            var state = getBlockState();
            if(state.hasProperty(ConduitBoxBlock.FACING))
                level.setBlock(worldPosition, state.setValue(ConduitBoxBlock.FACING, state.getValue(ConduitBoxBlock.FACING).getOpposite()), net.minecraft.world.level.block.Block.UPDATE_ALL);
            setChanged();
        }
        if(level != null && !level.isClientSide) {
            splices().prune();
            if(Math.abs(lampWatts - syncedWatts) > 0.5f) {
                syncedWatts = lampWatts;
                sendData();
            }
            if(cover().isDetector()) {
                long now = level.getGameTime();
                if(nextSmokeScan < 0)
                    nextSmokeScan = now + Math.floorMod(worldPosition.asLong(), 20);
                if(now >= nextSmokeScan) {
                    nextSmokeScan = now + 20;
                    smokeTick();
                }
            }
        }
    }

    // ---- splice host ----

    private boolean coverTerminals() {
        return cover().hasTerminals();
    }

    /** Any hanging wire on a cover terminal, which a node plate cannot be taken off under. */
    public boolean hasCoverWires() {
        var behaviour = getElectricBehaviour();
        if(behaviour == null)
            return false;
        for(var entry : behaviour.getConnections().entrySet()) {
            if(ConduitBoxGeometry.isFront(entry.getKey().getTerminal()) && !entry.getValue().isEmpty())
                return true;
        }
        return false;
    }

    /** The cover changed: the points come and go with the plate, and a light socket's lamp with it. */
    @Override
    public void setBlockState(BlockState state) {
        var before = cover();
        super.setBlockState(state);
        var after = cover();
        if(before.terminals() != after.terminals()) {
            points = null;
            if(level != null && !level.isClientSide)
                splices().prune();
        }
        boolean rewire = before.isLight() != after.isLight() || before.isInitiating() != after.isInitiating() || before.isHorn() != after.isHorn()
                || before.isRotary() != after.isRotary() || before.isRotary3() != after.isRotary3();
        if(rewire && level != null && !level.isClientSide && electricBehaviour != null)
            electricBehaviour.rebuildCircuit(false);
        else if(after.isRotarySwitch())
            applyRotary();
    }

    @Override
    public List<SplicePoint> points() {
        if(points == null) {
            points = new ArrayList<>();
            var cover = cover();
            if(cover.isInitiating() || cover.isHorn()) {
                String device = cover.isHorn() ? "horn" : cover.isPull() ? "pull" : "detector";
                points.add(new SplicePoint(0, Lang.builder().translate("conduit_box." + device + "_plus").style(ChatFormatting.RED).component(), com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlock.LOOP_PLUS_RGB));
                points.add(new SplicePoint(1, Lang.builder().translate("conduit_box." + device + "_minus").style(ChatFormatting.DARK_GRAY).component(), com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlock.LOOP_MINUS_RGB));
            } else if(cover.isRotarySwitch()) {
                // Four poles a group: L1, L2, L3 in the hot colours, N white; the groups lines and loads, or source 1, source 2 and loads.
                String[] groups = cover.isRotary() ? new String[] {"rotary_line", "rotary_load"} : new String[] {"rotary_source1", "rotary_source2", "rotary_load"};
                for(int k = 0; k < cover.terminals(); ++k) {
                    String key = "conduit_box." + groups[k / 4];
                    int pole = k % 4;
                    var name = pole < 3 ? ConductorColors.hotLabel(key, pole, "L" + (pole + 1)) : ConductorColors.neutralLabel(key, "N");
                    points.add(new SplicePoint(k, name, pole < 3 ? ConductorColors.hotRgb(pole) : ConductorColors.neutralRgb()));
                }
            } else if(cover.isDevice()) {
                String device = cover.isLight() ? "lamp" : "receptacle";
                points.add(new SplicePoint(0, ConductorColors.hotLabel("conduit_box." + device + "_line", 0), ConductorColors.hotRgb(0)));
                points.add(new SplicePoint(1, ConductorColors.neutralLabel("conduit_box." + device + "_neutral"), ConductorColors.neutralRgb()));
            } else for(int k = 0; k < cover.terminals(); ++k) {
                var name = Lang.builder().translate("gui.conduit_box.cover").style(ChatFormatting.GRAY).text(" ").add(ConductorColors.name(k)).component();
                points.add(new SplicePoint(k, name, ConductorColors.rgb(k)));
            }
        }
        return points;
    }

    @Override
    public boolean isPoint(int terminal) {
        return ConduitBoxGeometry.isFront(terminal) && cover().exposes(terminal);
    }

    @Override
    public int hubCount() {
        return ConduitBoxGeometry.HUB_COUNT;
    }

    @Override
    public Component hubName(int hub) {
        return ConduitBoxGeometry.hubName(hub);
    }

    @Override
    public int hubTerminal(int hub) {
        return ConduitBoxGeometry.hubTerminal(hub);
    }

    @Override
    public int hubAt(int terminal) {
        return ConduitBoxGeometry.hubOf(terminal);
    }

    @Override
    public int conductorTerminal(int hub, int conductor) {
        return ConduitBoxGeometry.conductorTerminal(hub, conductor);
    }

    @Override
    public int hubOf(int terminal) {
        return ConduitBoxGeometry.conductorHub(terminal);
    }

    @Override
    public int conductorOf(int terminal) {
        return ConduitBoxGeometry.conductorOf(terminal);
    }

    @Override
    public @Nullable ConduitRunEntity hubRun(int hub) {
        return hub < 0 || hub >= hubCount() ? null : SpliceSupport.runAt(this, hubTerminal(hub));
    }

    // ---- persistence ----

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean(MOUNT_FACING_KEY, true);
        splices().write(tag);
        writeBulb(tag);
        tag.putFloat("LampWatts", lampWatts);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        splices().write(tag);
        writeBulb(tag);
        tag.putFloat("LampWatts", lampWatts);
    }

    private void writeBulb(CompoundTag tag) {
        if(bulb != null) {
            var b = new CompoundTag();
            bulb.write(b);
            tag.put("Bulb", b);
        }
        tag.putInt("PowerLevel", powerLevel);
        tag.putBoolean("BulbKept", true);
        tag.putBoolean("SmokeAlarm", smokeAlarm);
        tag.putInt("SmokeClear", smokeClearTicks);
        tag.putBoolean("Pulled", pulled);
        tag.putFloat("HornVolts", hornVolts);
        tag.putInt("FireAddress", fireAddress);
        tag.putString("FireLabel", fireLabel);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // Boxes saved before 0.53.4 faced out of their mount; the facing points into it now.
        if(!clientPacket && !tag.getBoolean(MOUNT_FACING_KEY))
            flipFacing = true;
        splices().read(tag);
        powerLevel = tag.getInt("PowerLevel");
        smokeAlarm = tag.getBoolean("SmokeAlarm");
        smokeClearTicks = tag.getInt("SmokeClear");
        pulled = tag.getBoolean("Pulled");
        hornVolts = tag.getFloat("HornVolts");
        fireAddress = tag.getInt("FireAddress");
        fireLabel = tag.getString("FireLabel");
        if(detector != null)
            detector.setState(contactClosed());
        if(clientPacket)
            lampWatts = tag.getFloat("LampWatts");
        if(tag.contains("Bulb")) {
            var b = tag.getCompound("Bulb");
            var item = LightBulbState.getBulbItem(b);
            if(bulb == null || !bulb.isOf(item)) {
                bulb = item instanceof ILightBulb kind ? kind.createState(this) : null;
                if(!clientPacket && level != null && !level.isClientSide && electricBehaviour != null)
                    electricBehaviour.rebuildCircuit(false);
            }
            if(bulb != null) {
                if(lamp == null && electricBehaviour != null)
                    electricBehaviour.rebuildCircuit(false);
                if(lamp != null)
                    bulb.read(b);
                else
                    pendingBulb = b.copy();
            }
        } else if(!tag.getBoolean("BulbKept") && !clientPacket && cover().isLight()) {
            // A light socket from before bulbs were real: it had a lamp built in, so it keeps a standard bulb.
            bulb = ModdedItems.LIGHT_BULB.get().createState(this);
        } else if(!tag.contains("Bulb")) {
            bulb = null;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        Lang.builder().translate("gui.conduit_box.title").style(ChatFormatting.GRAY).forGoggles(tooltip);
        if(cover().isLight() && bulb == null)
            Lang.builder().translate("gui.conduit_box.no_bulb").style(ChatFormatting.RED).forGoggles(tooltip, 1);
        if(cover().isLight() && bulb != null) {
            boolean lit = cover() == ConduitCover.LIGHT_ON;
            Lang.builder().add(bulb.toStack().getHoverName().copy()).style(ChatFormatting.WHITE).text(": ")
                    .add(Lang.builder().translate(lit ? "gui.conduit_box.lamp_lit" : "gui.conduit_box.lamp_dark", String.format("%.0f", lampWatts))
                            .style(lit ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY))
                    .forGoggles(tooltip, 1);
        }
        if(fireKind(0) != null) {
            var line = Lang.builder().add(fireKind(0).title().copy()).style(ChatFormatting.WHITE).text(" ");
            if(fireAddress > 0)
                line.add(Lang.builder().translate("gui.fire_alarm.address", String.format("%03d", fireAddress)).style(ChatFormatting.AQUA));
            else
                line.add(Lang.builder().translate("gui.fire_alarm.no_address").style(ChatFormatting.DARK_GRAY));
            if(!fireLabel.isEmpty())
                line.text(" ").add(Lang.builder().text(fireLabel).style(ChatFormatting.YELLOW));
            line.forGoggles(tooltip, 1);
        }
        if(cover().isDetector())
            Lang.builder().translate(smokeAlarm ? "gui.conduit_box.smoke_alarm" : "gui.conduit_box.smoke_normal").style(smokeAlarm ? ChatFormatting.RED : ChatFormatting.GREEN).forGoggles(tooltip, 1);
        if(cover().isPull())
            Lang.builder().translate(pulled ? "gui.conduit_box.pull_pulled" : "gui.conduit_box.pull_set").style(pulled ? ChatFormatting.RED : ChatFormatting.GREEN).forGoggles(tooltip, 1);
        if(cover().isHorn()) {
            String key = hornVolts >= HORN_VOLTS ? "gui.conduit_box.horn_sounding" : hornVolts >= STROBE_VOLTS ? "gui.conduit_box.horn_strobe" : "gui.conduit_box.horn_quiet";
            Lang.builder().translate(key, String.format("%.0f", hornVolts)).style(hornVolts >= STROBE_VOLTS ? ChatFormatting.RED : ChatFormatting.DARK_GRAY).forGoggles(tooltip, 1);
        }
        if(cover().isRotarySwitch()) {
            var c = cover();
            String key = c == ConduitCover.ROTARY_ON ? "gui.rotary.on" : c == ConduitCover.ROTARY3_1 ? "gui.rotary.source1" : c == ConduitCover.ROTARY3_2 ? "gui.rotary.source2" : "gui.rotary.off";
            boolean off = c == ConduitCover.ROTARY_OFF || c == ConduitCover.ROTARY3_OFF;
            Lang.builder().translate(key).style(off ? ChatFormatting.RED : ChatFormatting.GREEN).forGoggles(tooltip, 1);
        }
        splices().addGoggleLines(tooltip, isPlayerSneaking);
        return true;
    }
}
