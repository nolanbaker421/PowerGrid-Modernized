package com.nolanbaker.pgmodernized.device.controls;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What mounts in the cabinet door's six cells, and which way it is wired. */
public enum PanelDevice {
    /** Latching mushroom head: press to stop everything, press again to twist it out. */
    E_STOP("estop_button", true, false),
    /** Stays where you put it. */
    TOGGLE("toggle_button", true, false),
    /** Closed for half a second when pressed. */
    MOMENTARY("momentary_button", true, false),
    /** Three positions, left, centre, right: left closes its input, right closes the next one. */
    SELECTOR("selector_switch", true, false),
    /** A pilot light on an output. */
    LED("pilot_light", false, true),
    /** Four digits the computer writes. */
    DISPLAY("number_display", false, false),
    /** A knob from 0 to 100 % in steps of ten, the speed reference of a VFD module. */
    DIAL("speed_dial", true, false),
    /** A momentary button with an up arrow on its cap. */
    UP("up_button", true, false),
    /** A momentary button with a down arrow on its cap. */
    DOWN("down_button", true, false),
    /** A horn on an output: sounds while the output is on. */
    BUZZER("buzzer", false, true),
    /** A slide potentiometer, 0 to 100 %, dragged up and down; wired like the dial. */
    SLIDER("slider", true, false),
    /** A continuous knob, 0 to 100 % in steps of five; wired like the dial. */
    KNOB("rotary_knob", true, false),
    /** A rotary switch with 2 to 8 positions (a wrench sets them), latching or spring-return; position p closes its channel + p. */
    ROTARY("rotary_switch", true, false),
    /** A two-position switch that only the Control Key turns. */
    KEY("key_switch", true, false),
    /** A round gauge with a needle over an analog output's value; a wrench sets its full scale. */
    GAUGE("round_gauge", false, false),
    /** A bar gauge over an analog output's value. */
    BAR_GAUGE("linear_gauge", false, false),
    /** A hooter on an output: a warbling horn in one of four tones (a wrench picks). */
    HOOTER("hooter", false, true),
    /** A clock face showing the world's time. */
    CLOCK("panel_clock", false, false);

    private final String id;
    private final boolean input;
    private final boolean output;

    PanelDevice(String id, boolean input, boolean output) {
        this.id = id;
        this.input = input;
        this.output = output;
    }

    public String id() {
        return id;
    }

    /** Wired to an input module's channel. */
    public boolean isInput() {
        return input;
    }

    /** Wired to an output module's channel. */
    public boolean isOutput() {
        return output;
    }

    public String key() {
        return name().toLowerCase();
    }

    /** A value from 0 to 100: the dial, slider and knob. */
    public boolean isContinuous() {
        return this == DIAL || this == SLIDER || this == KNOB;
    }

    /** Has positions: the selector and the rotary switch. */
    public boolean isPositional() {
        return this == SELECTOR || this == ROTARY;
    }

    /** Worked by holding and dragging, or the scroll wheel, as well as a click. */
    public boolean isDraggable() {
        return isContinuous() || isPositional();
    }

    /** Shows an analog output's value: the number display and the gauges. */
    public boolean isAnalogDisplay() {
        return this == DISPLAY || this == GAUGE || this == BAR_GAUGE;
    }

    /** Sounds while its output is on. */
    public boolean isSounder() {
        return this == BUZZER || this == HOOTER;
    }

    /** Has a setting a wrench on it cycles. */
    public boolean isConfigurable() {
        return this == ROTARY || this == HOOTER || this == GAUGE || this == BAR_GAUGE || this == DISPLAY;
    }

    /** A click's step on a continuous device, percent. */
    public int step() {
        return this == KNOB ? 5 : 10;
    }

    public static PanelDevice fromOrdinal(int ordinal) {
        var values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
    }

    /** The item for a panel device. */
    public static class DeviceItem extends Item {
        private final PanelDevice device;

        public DeviceItem(Properties properties, PanelDevice device) {
            super(properties);
            this.device = device;
        }

        public PanelDevice device() {
            return device;
        }

        public static PanelDevice of(ItemStack stack) {
            return stack.getItem() instanceof DeviceItem item ? item.device : null;
        }
    }
}
