package com.nolanbaker.pgmodernized.device.breaker;

import com.nolanbaker.pgmodernized.conduit.splice.SplicePoint;
import com.nolanbaker.pgmodernized.conduit.splice.SpliceSupport;
import com.nolanbaker.pgmodernized.device.controls.ControlLogic;
import com.nolanbaker.pgmodernized.util.AcReadings;
import com.nolanbaker.pgmodernized.util.TerminalBoxes;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import org.patryk3211.powergrid.electricity.base.IElectricEntity;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;
import java.util.Map;

/**
 * The remote operator of a large breaker: twelve hidden control terminals in its host's splice
 * editor, all for 120 V control. {@code C1}-{@code C2} is the close coil, which closes the breaker
 * on a rising edge when the spring is charged (and not again while it stays energised: a held
 * close does not pump a breaker that trips straight back out). {@code O1}-{@code O2} is the trip
 * coil, a shunt trip (opens while energised, and wins over a close) or, chosen with the wrench, an
 * undervoltage release (holds the breaker open, and opens it, whenever it has no supply; nothing
 * wired to it means no release). {@code M1}-{@code M2} is the spring charging motor, a load that
 * charges the closing spring in {@link #CHARGE_TICKS} once it is supplied; a hand on the handle
 * charges it too, so a breaker with no motor wired is still worked by hand. {@code 13}-{@code 14}
 * closes with the breaker, {@code 21}-{@code 22} opens with it, {@code S1}-{@code S2} closes while
 * the spring is charged.
 * <p>
 * The host builds the wires through {@link #buildCircuit}, calls {@link #tick} every electrical
 * tick and does what it says through {@link Host}; the actuator keeps its own state in the host's
 * tag under "Actuator".
 */
public final class BreakerActuator {
    /** What the trip coil does. */
    public enum Trip {
        SHUNT, UNDERVOLTAGE;

        public String key() {
            return name().toLowerCase();
        }

        public Trip next() {
            return this == SHUNT ? UNDERVOLTAGE : SHUNT;
        }

        public static Trip of(int ordinal) {
            return ordinal == 1 ? UNDERVOLTAGE : SHUNT;
        }
    }

    /** What the actuator does to its breaker. Server side; each returns whether it happened. */
    public interface Host {
        /** A real breaker is installed, not a blank or nothing. */
        boolean installed();
        boolean closed();
        boolean locked();
        /** Close the breaker (from off or tripped: the operator resets it). */
        boolean remoteClose();
        boolean remoteOpen();
        /** The spring finished charging, or a coil changed the breaker; sync and sound as wanted. */
        void actuatorChanged();
    }

    public static final int COUNT = 12;
    public static final int C1 = 0, C2 = 1, O1 = 2, O2 = 3, M1 = 4, M2 = 5, AUX_13 = 6, AUX_14 = 7, AUX_21 = 8, AUX_22 = 9, S1 = 10, S2 = 11;
    public static final String[] LABELS = {"C1", "C2", "O1", "O2", "M1", "M2", "13", "14", "21", "22", "S1", "S2"};
    /** Ticks the motor runs to charge the spring: two and a half seconds. */
    public static final int CHARGE_TICKS = 50;
    /** Every coil here is a 120 V coil. */
    public static final ControlLogic.Coil COIL = ControlLogic.Coil.V120;
    /** The charging motor as a load: 100 W at 120 V. */
    public static final float MOTOR_OHMS = 144;

    private final int base;
    private Trip trip = Trip.SHUNT;
    private boolean charged;
    private int charging;
    private boolean closeWas;
    private float closeVolts, openVolts, motorVolts;

    private ElectricWire closeCoil, openCoil, motor;
    private AcReadings.Filter closeReading, openReading, motorReading;
    private SwitchedWire auxNo, auxNc, auxCharged;

    public BreakerActuator(int base) {
        this.base = base;
    }

    // ---- terminals ----

    public int terminal(int k) {
        return base + k;
    }

    public boolean isTerminal(int terminal) {
        return terminal >= base && terminal < base + COUNT;
    }

    public static Component name(int k) {
        return Lang.builder().translate("actuator.terminal", LABELS[k]).component();
    }

    /** The close coil red, the trip coil amber, the motor blue, the contacts grey. */
    public static int rgb(int k) {
        if(k < 2)
            return 0xE05050;
        if(k < 4)
            return 0xD8A030;
        if(k < 6)
            return 0x5080E0;
        return 0xB0B4B8;
    }

    /** Twelve hidden terminal boxes, for a block's terminal array. */
    public static TerminalBoundingBox[] terminals(AABB hidden) {
        var terminals = new TerminalBoundingBox[COUNT];
        for(int k = 0; k < COUNT; ++k)
            terminals[k] = TerminalBoxes.px(name(k), hidden).withColor(rgb(k));
        return terminals;
    }

    /** Fills a block's terminal array from {@code base}. */
    public static void fill(TerminalBoundingBox[] into, int base, AABB hidden) {
        var mine = terminals(hidden);
        System.arraycopy(mine, 0, into, base, COUNT);
    }

    /** The twelve as splice points, the suffix (a label in brackets) after each name. */
    public void addPoints(List<SplicePoint> points, String suffix) {
        for(int k = 0; k < COUNT; ++k)
            points.add(new SplicePoint(terminal(k), Lang.builder().add(name(k)).text(suffix).component(), rgb(k)));
    }

    /** Whether anything is spliced to either terminal of the pair starting at {@code k}. */
    public boolean wired(SpliceSupport splices, int k) {
        int a = terminal(k), b = terminal(k + 1);
        for(var splice : splices.list()) {
            if(splice[0] == a || splice[0] == b || splice[1] == a || splice[1] == b)
                return true;
        }
        return false;
    }

    /** Whether a splice pair touches this actuator; for dropping them with the breaker. */
    public boolean touches(int[] splice) {
        return isTerminal(splice[0]) || isTerminal(splice[1]);
    }

    // ---- circuit ----

    public void buildCircuit(IElectricEntity.CircuitBuilder builder, float contactOhms, boolean closed) {
        closeCoil = builder.connect(COIL.ohms(true), builder.terminalNode(terminal(C1)), builder.terminalNode(terminal(C2)));
        openCoil = builder.connect(COIL.ohms(true), builder.terminalNode(terminal(O1)), builder.terminalNode(terminal(O2)));
        motor = builder.connect(MOTOR_OHMS, builder.terminalNode(terminal(M1)), builder.terminalNode(terminal(M2)));
        closeReading = new AcReadings.Filter();
        openReading = new AcReadings.Filter();
        motorReading = new AcReadings.Filter();
        auxNo = builder.connectSwitch(contactOhms, builder.terminalNode(terminal(AUX_13)), builder.terminalNode(terminal(AUX_14)), closed);
        auxNc = builder.connectSwitch(contactOhms, builder.terminalNode(terminal(AUX_21)), builder.terminalNode(terminal(AUX_22)), !closed);
        auxCharged = builder.connectSwitch(contactOhms, builder.terminalNode(terminal(S1)), builder.terminalNode(terminal(S2)), charged);
    }

    /** The contacts follow the breaker and the spring. */
    public void updateContacts(boolean closed) {
        if(auxNo != null)
            auxNo.setState(closed);
        if(auxNc != null)
            auxNc.setState(!closed);
        if(auxCharged != null)
            auxCharged.setState(charged);
    }

    private static float finite(double value) {
        return Float.isFinite((float) value) ? (float) value : 0;
    }

    /**
     * One electrical tick, server side: samples the coils, charges the spring, and works the
     * breaker through the host. Calls {@link Host#actuatorChanged()} itself when something moved.
     */
    public void tick(Host host, SpliceSupport splices) {
        if(closeCoil != null && closeReading != null) {
            closeReading.sample(closeCoil);
            closeVolts = finite(closeReading.rmsVoltage());
        }
        if(openCoil != null && openReading != null) {
            openReading.sample(openCoil);
            openVolts = finite(openReading.rmsVoltage());
        }
        if(motor != null && motorReading != null) {
            motorReading.sample(motor);
            motorVolts = finite(motorReading.rmsVoltage());
        }
        if(!host.installed()) {
            closeWas = false;
            updateContacts(false);
            return;
        }
        boolean changed = false;
        boolean closeOn = COIL.supplied(closeVolts);
        boolean motorOn = COIL.supplied(motorVolts);
        if(!charged) {
            if(motorOn) {
                if(++charging >= CHARGE_TICKS) {
                    charged = true;
                    charging = 0;
                    changed = true;
                }
            } else {
                charging = 0;
            }
        }
        boolean openCmd = openCommanded(splices);
        if(openCmd && host.closed() && host.remoteOpen())
            changed = true;
        boolean rise = closeOn && !closeWas;
        closeWas = closeOn;
        if(rise && !openCmd && charged && !host.locked() && !host.closed() && host.remoteClose()) {
            charged = false;
            changed = true;
        }
        updateContacts(host.closed());
        if(changed)
            host.actuatorChanged();
    }

    /** Whether the trip coil wants the breaker open right now: energised as a shunt trip, dead as a wired undervoltage release. */
    public boolean openCommanded(SpliceSupport splices) {
        boolean openOn = COIL.supplied(openVolts);
        return trip == Trip.SHUNT ? openOn : wired(splices, O1) && !openOn;
    }

    /** Whether an undervoltage release with no supply holds the breaker open: then a hand cannot close it either. */
    public boolean heldOpen(SpliceSupport splices) {
        return trip == Trip.UNDERVOLTAGE && wired(splices, O1) && !COIL.supplied(openVolts);
    }

    /** A hand on the handle charges the spring. */
    public void handCharged() {
        charged = true;
        charging = 0;
    }

    /** A close spends the charge. */
    public void discharge() {
        charged = false;
        charging = 0;
    }

    public Trip trip() {
        return trip;
    }

    public Trip cycleTrip() {
        trip = trip.next();
        return trip;
    }

    public boolean charged() {
        return charged;
    }

    public boolean charging() {
        return !charged && charging > 0;
    }

    public float closeVolts() {
        return closeVolts;
    }

    public float openVolts() {
        return openVolts;
    }

    public float motorVolts() {
        return motorVolts;
    }

    // ---- persistence ----

    public CompoundTag write(boolean clientPacket) {
        var tag = new CompoundTag();
        tag.putByte("Trip", (byte) trip.ordinal());
        tag.putBoolean("Charged", charged);
        if(clientPacket) {
            tag.putBoolean("Charging", charging());
            tag.putFloat("CloseV", closeVolts);
            tag.putFloat("OpenV", openVolts);
            tag.putFloat("MotorV", motorVolts);
        } else {
            tag.putInt("Charging", charging);
            tag.putBoolean("CloseWas", closeWas);
        }
        return tag;
    }

    public void read(CompoundTag tag, boolean clientPacket) {
        trip = Trip.of(tag.getByte("Trip"));
        charged = tag.getBoolean("Charged");
        if(clientPacket) {
            charging = tag.getBoolean("Charging") ? 1 : 0;
            closeVolts = tag.getFloat("CloseV");
            openVolts = tag.getFloat("OpenV");
            motorVolts = tag.getFloat("MotorV");
        } else {
            charging = tag.getInt("Charging");
            closeWas = tag.getBoolean("CloseWas");
        }
    }

    // ---- text ----

    public static Component tripText(Trip trip) {
        return Lang.builder().translate("gui.actuator." + trip.key()).component();
    }

    /** "shunt trip  spring charged  close 0 V  open 118 V": the coils only when something is wired to them. */
    public Component goggleLine(SpliceSupport splices) {
        var line = Lang.builder().add(Lang.builder().add(tripText(trip)).style(ChatFormatting.GRAY));
        var spring = charged ? "charged" : charging() ? "charging" : "discharged";
        line.text("  ").add(Lang.builder().translate("gui.actuator.spring_" + spring).style(charged ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        if(wired(splices, C1))
            line.text("  ").add(coilText("close", closeVolts));
        if(wired(splices, O1))
            line.text("  ").add(coilText("open", openVolts));
        if(wired(splices, M1))
            line.text("  ").add(coilText("motor", motorVolts));
        return line.component();
    }

    private static Component coilText(String key, float volts) {
        return Lang.builder().translate("gui.actuator." + key, String.format("%.0f", volts))
                .style(COIL.supplied(volts) ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY).component();
    }

    /** For a computer's table. */
    public void describe(Map<String, Object> table, SpliceSupport splices) {
        table.put("charged", charged);
        table.put("trip", trip.key());
        table.put("closeVolts", (double) closeVolts);
        table.put("openVolts", (double) openVolts);
        table.put("motorVolts", (double) motorVolts);
        table.put("remote", wired(splices, C1) || wired(splices, O1));
    }
}
