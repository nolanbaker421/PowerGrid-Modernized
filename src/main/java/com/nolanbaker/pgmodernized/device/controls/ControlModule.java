package com.nolanbaker.pgmodernized.device.controls;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What clips onto the cabinet's DIN rail. */
public enum ControlModule {
    /** Makes the control bus live from the cabinet's line and neutral; nothing works without one. */
    POWER_SUPPLY("power_supply_module", 0),
    /** Eight inputs the panel's buttons and switches are wired to. */
    DIGITAL_IN("digital_in_module", 8),
    /** Eight outputs the panel's lights are wired to, set by the computer. */
    DIGITAL_OUT("digital_out_module", 8),
    /** Two dry contacts on the cabinet's terminals, closed by the computer. */
    RELAY("relay_module", 2),
    /** Runs one drive found over the cabinet's Cat6 from Start, Stop, Reverse and a speed dial; no computer needed. */
    VFD("vfd_control_module", 4),
    /** Runs a ladder program over everything in the cabinet and on its internal network, and opens the external port. */
    PLC("plc_module", 0),
    /** Four analog inputs: a terminal's volts against neutral, or a dial's percent. */
    ANALOG_IN("analog_in_module", 4),
    /** Four analog values set by the PLC or a computer, shown on displays wired to them. */
    ANALOG_OUT("analog_out_module", 4),
    /** A coil closed by its rung, one to four power poles on the slot's terminals, an overload relay under it if fitted. */
    CONTACTOR("contactor", 0),
    /** A coil closed by its rung with two NO and two NC dry contacts on the slot's terminals. */
    CONTROL_RELAY("control_relay", 0),
    /** On delay, off delay, interval or flasher on its rung, with a NO and an NC contact. */
    TIMER_RELAY("timer_relay", 0),
    /** Watches Line against Neutral, or three phases on its sense terminals, and closes a contact while they are right. */
    VOLTAGE_MONITOR("voltage_monitor", 0),
    /** A drive on the rail, two slots wide: lines in on its first slot's top terminals, the motor out on the bottom ones, run from Start, Stop, Reverse and a speed dial like the VFD module. */
    DRIVE("drive_module", 4),
    /** Watches one switchgear breaker over the network for overcurrent, undervoltage or reverse power and fires its trip coil. */
    PROTECTIVE_RELAY("protective_relay", 0);

    /** The VFD module's channels. */
    public static final int VFD_START = 0, VFD_STOP = 1, VFD_REVERSE = 2, VFD_SPEED = 3;

    private final String id;
    private final int channels;

    ControlModule(String id, int channels) {
        this.id = id;
        this.channels = channels;
    }

    public String id() {
        return id;
    }

    public int channels() {
        return channels;
    }

    /** Lower-case key the computers see. */
    public String key() {
        return name().toLowerCase();
    }

    /** Rail slots the module takes, side by side on one rail. */
    public int width() {
        return this == DRIVE ? 2 : 1;
    }

    /** Runs a drive from Start, Stop, Reverse and Speed: the VFD module over the Cat6, or the drive module on the rail. */
    public boolean commandsDrive() {
        return this == VFD || this == DRIVE;
    }

    /** A device with a coil its rung closes: a contactor, a control relay or a timer relay. */
    public boolean hasRung() {
        return this == CONTACTOR || this == CONTROL_RELAY || this == TIMER_RELAY;
    }

    /** A relay-panel device: one that works with no computer and no PLC. */
    public boolean isRelayDevice() {
        return hasRung() || this == VOLTAGE_MONITOR;
    }

    /** The letters its tags start with: K3 is the contactor in slot 3. */
    public String prefix() {
        return switch(this) {
            case CONTACTOR -> "K";
            case CONTROL_RELAY -> "CR";
            case TIMER_RELAY -> "TR";
            case VOLTAGE_MONITOR -> "VM";
            case PROTECTIVE_RELAY -> "PR";
            default -> "";
        };
    }

    public static ControlModule fromOrdinal(int ordinal) {
        var values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
    }

    /** The item for a module. */
    public static class ModuleItem extends Item {
        private final ControlModule module;

        public ModuleItem(Properties properties, ControlModule module) {
            super(properties);
            this.module = module;
        }

        public ControlModule module() {
            return module;
        }

        public static ControlModule of(ItemStack stack) {
            return stack.getItem() instanceof ModuleItem item ? item.module : null;
        }
    }
}
