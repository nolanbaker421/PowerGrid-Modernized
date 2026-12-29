package com.nolanbaker.pgmodernized.device.controls;

import com.nolanbaker.pgmodernized.conduit.ConductorColors;
import com.nolanbaker.pgmodernized.conduit.splice.DeviceHubs;
import net.minecraft.ChatFormatting;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.Lang;

import java.util.Arrays;

import static com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock.*;

/**
 * Terminal numbering for a controls cabinet and the extensions below it. The head keeps the
 * numbering it always had: its own terminals, its twelve knockouts and their landings, then the
 * digital and analog channel terminals. Each extension section then appends a group of its own:
 * its slots' relay contacts, digital channels and analog inputs, its eight knockouts (four along
 * the bottom, two down each side) and their landings. Everything in an extension is described in
 * the head's frame, a block lower per section; the extension block moves its own back up.
 */
public final class CabinetLayout {
    /** The bus wire's colour on terminals and in the ducts. */
    public static final int BUS_RGB = 0x50C8B0;
    public static final int EXT_HUBS = 8;
    public static final int PER_HUB = DeviceHubs.PER_HUB;
    private static final int EXT_RELAYS = RAIL * RELAY_CHANNELS * 2;
    static final int EXT_RELAY_OFF = 0, EXT_IO_OFF = EXT_RELAYS, EXT_AI_OFF = EXT_IO_OFF + IO_COUNT, EXT_HUB_OFF = EXT_AI_OFF + AI_COUNT, EXT_LANDING_OFF = EXT_HUB_OFF + EXT_HUBS;
    public static final int EXT_SIZE = EXT_LANDING_OFF + EXT_HUBS * PER_HUB;
    /** Where the head's terminals end and the first extension's begin. */
    public static final int EXT_BASE = LAYOUT.terminalCount();
    /** Where the extensions' terminals end. */
    public static final int EXT_END = EXT_BASE + MAX_EXT * EXT_SIZE;
    /**
     * A door cell's own terminals, for a device wired by hand: numbered after everything else, so
     * older splices keep their numbers. The first LEGACY_CELLS cells have their three contact terminals
     * in one run and their two lamp terminals in the next, as they were numbered before the cap rose;
     * every cell after that has its five together, appended after those.
     */
    public static final int CELL_TERMINALS = 3;
    public static final int CELL_BASE = EXT_END;
    public static final int CELL_END = CELL_BASE + LEGACY_CELLS * CELL_TERMINALS;
    /** A lit button's lamp, X1 and X2, when its backlight is wired by hand. */
    public static final int LAMP_TERMINALS = 2;
    public static final int LAMP_BASE = CELL_END;
    public static final int LAMP_END = LAMP_BASE + LEGACY_CELLS * LAMP_TERMINALS;
    private static final int EXTRA_PER_CELL = CELL_TERMINALS + LAMP_TERMINALS;
    public static final int EXTRA_BASE = LAMP_END;
    public static final int EXTRA_END = EXTRA_BASE + (MAX_CELLS - LEGACY_CELLS) * EXTRA_PER_CELL;
    /** Each slot's IN and OUT for the bus wire that chains a PLC to the modules it runs, numbered last of all. */
    public static final int BUS_TERMINALS = 2;
    public static final int BUS_BASE = EXTRA_END;
    public static final int TERMINAL_COUNT = BUS_BASE + MAX_RAIL * BUS_TERMINALS;

    public static int busTerminal(int slot, int pin) {
        return BUS_BASE + slot * BUS_TERMINALS + pin;
    }

    /** The slot whose bus terminal this is, or -1. */
    public static int busSlot(int terminal) {
        return terminal >= BUS_BASE && terminal < TERMINAL_COUNT ? (terminal - BUS_BASE) / BUS_TERMINALS : -1;
    }

    /** 0 for IN, 1 for OUT. */
    public static int busPin(int terminal) {
        return (terminal - BUS_BASE) % BUS_TERMINALS;
    }

    public static int lampTerminal(int cell, int pin) {
        return cell < LEGACY_CELLS ? LAMP_BASE + cell * LAMP_TERMINALS + pin : EXTRA_BASE + (cell - LEGACY_CELLS) * EXTRA_PER_CELL + CELL_TERMINALS + pin;
    }

    /** The door cell whose lamp a terminal belongs to, or -1. */
    public static int cellOfLamp(int terminal) {
        if(terminal >= LAMP_BASE && terminal < LAMP_END)
            return (terminal - LAMP_BASE) / LAMP_TERMINALS;
        if(terminal >= EXTRA_BASE && terminal < EXTRA_END && (terminal - EXTRA_BASE) % EXTRA_PER_CELL >= CELL_TERMINALS)
            return LEGACY_CELLS + (terminal - EXTRA_BASE) / EXTRA_PER_CELL;
        return -1;
    }

    public static int lampPin(int terminal) {
        return terminal < LAMP_END ? (terminal - LAMP_BASE) % LAMP_TERMINALS : (terminal - EXTRA_BASE) % EXTRA_PER_CELL - CELL_TERMINALS;
    }

    public static int cellTerminal(int cell, int pin) {
        return cell < LEGACY_CELLS ? CELL_BASE + cell * CELL_TERMINALS + pin : EXTRA_BASE + (cell - LEGACY_CELLS) * EXTRA_PER_CELL + pin;
    }

    /** The door cell a terminal belongs to, or -1. */
    public static int cellOfTerminal(int terminal) {
        if(terminal >= CELL_BASE && terminal < CELL_END)
            return (terminal - CELL_BASE) / CELL_TERMINALS;
        if(terminal >= EXTRA_BASE && terminal < EXTRA_END && (terminal - EXTRA_BASE) % EXTRA_PER_CELL < CELL_TERMINALS)
            return LEGACY_CELLS + (terminal - EXTRA_BASE) / EXTRA_PER_CELL;
        return -1;
    }

    public static int cellPin(int terminal) {
        return terminal < CELL_END ? (terminal - CELL_BASE) % CELL_TERMINALS : (terminal - EXTRA_BASE) % EXTRA_PER_CELL;
    }

    private CabinetLayout() {}

    // ---- sections ----

    private static int extStart(int section) {
        return EXT_BASE + (section - 1) * EXT_SIZE;
    }

    /** Section a terminal belongs to: 0 the head, 1.. the extensions below. A device's terminals are the head's wherever it sits. */
    public static int sectionOf(int terminal) {
        if(terminal >= CELL_BASE)
            return 0;
        return terminal < EXT_BASE ? 0 : Math.min(MAX_EXT, 1 + (terminal - EXT_BASE) / EXT_SIZE);
    }

    /** Offset of a terminal inside its extension's group, or -1 for a head terminal. */
    private static int extLocal(int terminal) {
        return terminal < EXT_BASE || terminal >= EXT_END ? -1 : (terminal - EXT_BASE) % EXT_SIZE;
    }

    public static int sectionOfSlot(int slot) {
        return slot / RAIL;
    }

    // ---- module terminals, by global slot ----

    public static int relayTerminal(int slot, int channel, int side) {
        int section = slot / RAIL, local = slot % RAIL;
        return section == 0 ? ControlsCabinetBlock.relayTerminal(local, channel, side)
                : extStart(section) + EXT_RELAY_OFF + (local * RELAY_CHANNELS + channel) * 2 + side;
    }

    public static int ioTerminal(int slot, int channel) {
        int section = slot / RAIL, local = slot % RAIL;
        return section == 0 ? ControlsCabinetBlock.ioTerminal(local, channel) : extStart(section) + EXT_IO_OFF + local * IO_CHANNELS + channel;
    }

    public static int aiTerminal(int slot, int channel) {
        int section = slot / RAIL, local = slot % RAIL;
        return section == 0 ? ControlsCabinetBlock.aiTerminal(local, channel) : extStart(section) + EXT_AI_OFF + local * ANALOG_CHANNELS + channel;
    }

    /** Global slot of a relay contact terminal, or -1. */
    public static int relaySlot(int terminal) {
        if(terminal >= RELAY_BASE && terminal < JACK)
            return (terminal - RELAY_BASE) / (RELAY_CHANNELS * 2);
        int local = extLocal(terminal);
        return local >= EXT_RELAY_OFF && local < EXT_IO_OFF ? sectionOf(terminal) * RAIL + (local - EXT_RELAY_OFF) / (RELAY_CHANNELS * 2) : -1;
    }

    /** Global channel index (slot * CHANNELS + channel) of a digital channel terminal, or -1. */
    public static int ioChannel(int terminal) {
        if(terminal >= IO_BASE && terminal < IO_BASE + IO_COUNT)
            return terminal - IO_BASE;
        int local = extLocal(terminal);
        return local >= EXT_IO_OFF && local < EXT_AI_OFF ? sectionOf(terminal) * RAIL * IO_CHANNELS + (local - EXT_IO_OFF) : -1;
    }

    /** Global analog index (slot * ANALOG_CHANNELS + channel) of an analog input terminal, or -1. */
    public static int aiIndex(int terminal) {
        if(terminal >= AI_BASE && terminal < AI_BASE + AI_COUNT)
            return terminal - AI_BASE;
        int local = extLocal(terminal);
        return local >= EXT_AI_OFF && local < EXT_HUB_OFF ? sectionOf(terminal) * RAIL * ANALOG_CHANNELS + (local - EXT_AI_OFF) : -1;
    }

    // ---- knockouts ----

    public static int hubCount(int sections) {
        return HUB_COUNT + EXT_HUBS * (sections - 1);
    }

    public static int sectionOfHub(int hub) {
        return hub < HUB_COUNT ? 0 : 1 + (hub - HUB_COUNT) / EXT_HUBS;
    }

    /** The head's four bottom knockouts, which an extension covers. */
    public static boolean isHeadBottomHub(int hub) {
        return hub >= 4 && hub < 8;
    }

    public static int hubTerminal(int hub) {
        return hub < HUB_COUNT ? LAYOUT.hubTerminal(hub) : extStart(sectionOfHub(hub)) + EXT_HUB_OFF + (hub - HUB_COUNT) % EXT_HUBS;
    }

    public static int hubAt(int terminal) {
        int hub = LAYOUT.hubAt(terminal);
        if(hub >= 0)
            return hub;
        int local = extLocal(terminal);
        return local >= EXT_HUB_OFF && local < EXT_LANDING_OFF ? HUB_COUNT + (sectionOf(terminal) - 1) * EXT_HUBS + local - EXT_HUB_OFF : -1;
    }

    public static int conductorTerminal(int hub, int conductor) {
        return hub < HUB_COUNT ? LAYOUT.conductorTerminal(hub, conductor)
                : extStart(sectionOfHub(hub)) + EXT_LANDING_OFF + ((hub - HUB_COUNT) % EXT_HUBS) * PER_HUB + conductor;
    }

    public static int hubOf(int terminal) {
        if(terminal < EXT_BASE)
            return LAYOUT.hubOf(terminal);
        int local = extLocal(terminal);
        return local >= EXT_LANDING_OFF ? HUB_COUNT + (sectionOf(terminal) - 1) * EXT_HUBS + (local - EXT_LANDING_OFF) / PER_HUB : -1;
    }

    public static int conductorOf(int terminal) {
        if(terminal < EXT_BASE)
            return LAYOUT.hubOf(terminal) >= 0 ? LAYOUT.conductorOf(terminal) : -1;
        int local = extLocal(terminal);
        return local >= EXT_LANDING_OFF ? (local - EXT_LANDING_OFF) % PER_HUB : -1;
    }

    public static boolean isPoint(int terminal) {
        if(terminal >= CELL_BASE)
            return terminal < TERMINAL_COUNT;
        if(terminal < EXT_BASE)
            return LAYOUT.isPoint(terminal);
        int local = extLocal(terminal);
        return local >= 0 && local < EXT_HUB_OFF;
    }

    /** Every splice point a cabinet with that many sections has: the head's, then each extension's. */
    public static int[] points(int sections) {
        var head = LAYOUT.points();
        var out = Arrays.copyOf(head, head.length + (sections - 1) * EXT_HUB_OFF + MAX_CELLS * (CELL_TERMINALS + LAMP_TERMINALS) + MAX_RAIL * BUS_TERMINALS);
        int at = head.length;
        for(int section = 1; section < sections; ++section)
            for(int local = 0; local < EXT_HUB_OFF; ++local)
                out[at++] = extStart(section) + local;
        for(int cell = 0; cell < MAX_CELLS; ++cell)
            for(int pin = 0; pin < CELL_TERMINALS; ++pin)
                out[at++] = cellTerminal(cell, pin);
        for(int cell = 0; cell < MAX_CELLS; ++cell)
            for(int pin = 0; pin < LAMP_TERMINALS; ++pin)
                out[at++] = lampTerminal(cell, pin);
        for(int slot = 0; slot < MAX_RAIL; ++slot)
            for(int pin = 0; pin < BUS_TERMINALS; ++pin)
                out[at++] = busTerminal(slot, pin);
        return out;
    }

    // ---- geometry ----

    /** An extension's knockouts in its own frame: four along the bottom, then right lower, right upper, left lower, left upper. */
    public static AABB[] extHubs(double yOffset) {
        var hubs = new AABB[EXT_HUBS];
        for(int i = 0; i < 4; ++i) {
            var head = HUBS[4 + i];
            hubs[i] = new AABB(head.minX, head.minY + yOffset, head.minZ, head.maxX, head.maxY + yOffset, head.maxZ);
        }
        for(int i = 0; i < 4; ++i) {
            var head = HUBS[8 + i];
            hubs[4 + i] = new AABB(head.minX, head.minY + yOffset, head.minZ, head.maxX, head.maxY + yOffset, head.maxZ);
        }
        return hubs;
    }

    /** A sideways section's knockouts in the head's frame: the kind's four top and four bottom ones, moved along the row. */
    public static AABB[] sideExtHubs(AABB[] kindHubs, double xOffset) {
        var hubs = new AABB[EXT_HUBS];
        for(int i = 0; i < EXT_HUBS; ++i) {
            var head = kindHubs[i];
            hubs[i] = new AABB(head.minX + xOffset, head.minY, head.minZ, head.maxX + xOffset, head.maxY, head.maxZ);
        }
        return hubs;
    }

    public static VoxelShape extensionShape() {
        return DeviceHubs.withHubs(BODY, extHubs(0));
    }

    private static TerminalBoundingBox terminal(net.minecraft.network.chat.Component name, AABB px) {
        return new TerminalBoundingBox(name, px.minX, px.minY, px.minZ, px.maxX, px.maxY, px.maxZ);
    }

    /** The head's terminal array with every extension section's group appended, in the head's frame. */
    public static TerminalBoundingBox[] terminals(TerminalBoundingBox[] head) {
        return terminals(head, null);
    }

    /**
     * The same for a kind whose sections run sideways: each section's knockouts are {@code sideHubs}'
     * first eight (its top and bottom ones) a block to the viewer's right per section, instead of the
     * cabinet's bottom and side ones a block down.
     */
    public static TerminalBoundingBox[] terminals(TerminalBoundingBox[] head, AABB @org.jetbrains.annotations.Nullable [] sideHubs) {
        if(head.length != EXT_BASE)
            throw new IllegalStateException("cabinet head terminals: " + head.length + ", layout expects " + EXT_BASE);
        var terminals = Arrays.copyOf(head, TERMINAL_COUNT);
        for(int section = 1; section <= MAX_EXT; ++section) {
            int start = extStart(section);
            for(int local = 0; local < RAIL; ++local) {
                int slot = section * RAIL + local;
                for(int ch = 0; ch < RELAY_CHANNELS; ++ch) {
                    terminals[relayTerminal(slot, ch, 0)] = terminal(Lang.builder().translate("controls.relay_com", slot + 1, ch + 1).style(ChatFormatting.GOLD).component(), HIDDEN).withColor(0xE0A030);
                    terminals[relayTerminal(slot, ch, 1)] = terminal(Lang.builder().translate("controls.relay_no", slot + 1, ch + 1).style(ChatFormatting.YELLOW).component(), HIDDEN).withColor(0xF0E060);
                }
                for(int ch = 0; ch < IO_CHANNELS; ++ch)
                    terminals[ioTerminal(slot, ch)] = terminal(Lang.builder().translate("controls.io", slot + 1, ch + 1).style(ChatFormatting.AQUA).component(), HIDDEN).withColor(0x70C8F0);
                for(int ch = 0; ch < ANALOG_CHANNELS; ++ch)
                    terminals[aiTerminal(slot, ch)] = terminal(Lang.builder().translate("controls.ai", slot + 1, ch + 1).style(ChatFormatting.GREEN).component(), HIDDEN).withColor(0x90E0A0);
            }
            var hubs = sideHubs != null ? sideExtHubs(sideHubs, -16 * section) : extHubs(-16 * section);
            for(int h = 0; h < EXT_HUBS; ++h) {
                int hub = HUB_COUNT + (section - 1) * EXT_HUBS + h;
                terminals[start + EXT_HUB_OFF + h] = terminal(DeviceHubs.hubName(hub), hubs[h]).withColor(com.nolanbaker.pgmodernized.conduit.ConduitSize.ONE.bandColor());
                for(int k = 0; k < PER_HUB; ++k) {
                    var name = Lang.builder().add(DeviceHubs.hubName(hub)).text(" ").add(ConductorColors.name(k)).component();
                    terminals[start + EXT_LANDING_OFF + h * PER_HUB + k] = terminal(name, HIDDEN).withColor(ConductorColors.rgb(k));
                }
            }
        }
        for(int cell = 0; cell < MAX_CELLS; ++cell)
            for(int pin = 0; pin < CELL_TERMINALS; ++pin)
                terminals[cellTerminal(cell, pin)] = terminal(Lang.builder().translate("controls.device_terminal", "D" + (cell + 1), String.valueOf(pin + 1)).style(ChatFormatting.LIGHT_PURPLE).component(), HIDDEN)
                        .withColor(0xD080E0);
        for(int cell = 0; cell < MAX_CELLS; ++cell)
            for(int pin = 0; pin < LAMP_TERMINALS; ++pin)
                terminals[lampTerminal(cell, pin)] = terminal(Lang.builder().translate("controls.device_terminal", "D" + (cell + 1), "X" + (pin + 1)).style(ChatFormatting.LIGHT_PURPLE).component(), HIDDEN)
                        .withColor(0xF0D060);
        for(int slot = 0; slot < MAX_RAIL; ++slot)
            for(int pin = 0; pin < BUS_TERMINALS; ++pin)
                terminals[busTerminal(slot, pin)] = terminal(Lang.builder().translate("controls.device_terminal", "Slot " + (slot + 1), pin == 0 ? "IN" : "OUT").style(ChatFormatting.DARK_AQUA).component(), HIDDEN)
                        .withColor(BUS_RGB);
        return terminals;
    }
}
