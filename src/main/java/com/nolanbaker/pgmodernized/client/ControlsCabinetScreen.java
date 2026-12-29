package com.nolanbaker.pgmodernized.client;

import com.nolanbaker.pgmodernized.device.controls.CabinetLayout;
import com.nolanbaker.pgmodernized.device.controls.ControlLogic;
import com.nolanbaker.pgmodernized.device.controls.ControlModule;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import com.nolanbaker.pgmodernized.device.controls.PanelDevice;
import com.nolanbaker.pgmodernized.network.packets.ControlsPayload;
import com.nolanbaker.pgmodernized.network.packets.ControlsVfdPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock.CELLS;
import static com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock.RAIL;
import static com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity.CHANNELS;

/**
 * The cabinet with the door open: the rail's modules, the door's devices, and what each device
 * is wired to. Wiring is a pair of arrows that step a device through the channels it may use.
 * A VFD module gets two more rows: the drive it commands, chosen from those found over the
 * Cat6, and its minimum and maximum setting (shift steps by ten, control by a hundred). Items go
 * in by hand on the block and come out with the Remove buttons here, or wire cutters on the door.
 * The rows scroll with the mouse wheel when they outgrow the window.
 */
public class ControlsCabinetScreen extends Screen {
    private static final int PANEL_W = 400, ROW = 20, PADDING = 10, HEADER = 14, FOOTER = 16;
    private static final int PANEL_BG = 0xE0202024, PANEL_EDGE = 0xFF606068, TEXT = 0xFFE8E8E8, DIM = 0xFF9A9A9A, WIRE = 0xFFE0C060;
    private static final String[] CELL_KEYS = {"top_left", "top_centre", "top_right", "bottom_left", "bottom_centre", "bottom_right"};
    private static final String[] VFD_CHANNELS = {"vfd_start", "vfd_stop", "vfd_reverse", "vfd_speed"};

    private final BlockPos pos;
    /** Only this slot's or this cell's rows, when opened from the cabinet view; -1 for the whole list. */
    private final int focusSlot, focusCell;
    /** What the cabinet view last opened, so the label, rung and PLC screens come back to the same item. */
    private static BlockPos lastFocusPos;
    private static int lastFocusSlot = -1, lastFocusCell = -1;
    private int panelX, panelY, panelH;
    private int contentTop, contentH, contentFull, scroll;
    private long key = -1;
    private final List<Line> lines = new ArrayList<>();
    /** Each button's y before scrolling. */
    private final Map<Button, Integer> baseY = new HashMap<>();

    private record Line(Component text, int x, int y, int color) {}

    public ControlsCabinetScreen(BlockPos pos) {
        this(pos, pos.equals(lastFocusPos) ? lastFocusSlot : -1, pos.equals(lastFocusPos) ? lastFocusCell : -1);
    }

    public ControlsCabinetScreen(BlockPos pos, int focusSlot, int focusCell) {
        super(Component.translatable("powergrid.gui.controls.title"));
        this.pos = pos;
        this.focusSlot = focusSlot;
        this.focusCell = focusCell;
        lastFocusPos = pos;
        lastFocusSlot = focusSlot;
        lastFocusCell = focusCell;
    }

    /** The next plain opening lists everything. */
    public static void forgetFocus() {
        lastFocusPos = null;
        lastFocusSlot = -1;
        lastFocusCell = -1;
    }

    private boolean focused() {
        return focusSlot >= 0 || focusCell >= 0;
    }

    private boolean showSlot(int slot) {
        return focusCell < 0 && (focusSlot < 0 || focusSlot == slot);
    }

    private boolean showCell(int cell) {
        return focusSlot < 0 && (focusCell < 0 || focusCell == cell);
    }

    @Nullable
    private ControlsCabinetBlockEntity cabinet() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof ControlsCabinetBlockEntity cabinet ? cabinet : null;
    }

    static long keyOf(ControlsCabinetBlockEntity cabinet) {
        long k = (cabinet.isPowered() ? 1 : 0) + cabinet.slots() * 2L;
        for(int slot = 0; slot < cabinet.slots(); ++slot) {
            var module = cabinet.module(slot);
            k = k * 7 + (module == null ? 0 : module.ordinal() + 1);
            if(module != null && module.commandsDrive()) {
                var target = cabinet.vfdTarget(slot);
                k = k * 31 + (target == null ? 0 : target.asLong());
                k = k * 31 + Math.round(cabinet.vfdMin(slot) * 10) + Math.round(cabinet.vfdMax(slot) * 10) * 1_000_003L;
                k = k * 3 + (cabinet.vfdRunning(slot) ? 1 : 0);
                k = k * 3 + cabinet.driveMode(slot);
                for(int pin = 0; pin < 4; ++pin)
                    k = k * 31 + Math.round(cabinet.controlVolts(slot, pin) * 2);
            }
            k = k * 31 + cabinet.psuVolts(slot) + cabinet.monitorMode(slot) * 7 + cabinet.monitorCriteria(slot) * 13 + (cabinet.plcPowered(slot) ? 1 : 0) + (int) cabinet.coilVolts(slot) * 3;
            k = k * 31 + cabinet.stationId(slot) * 3 + cabinet.idClash(slot) + (module == ControlModule.PLC ? cabinet.busCount(slot) * 7 + (cabinet.busWired() ? 1 : 0) : 0);
            if(module == ControlModule.PLC)
                k = k * 31 + cabinet.plcError(slot).hashCode();
            if(module == ControlModule.PROTECTIVE_RELAY) {
                var p = cabinet.protection(slot);
                k = k * 31 + p.function + p.unit * 5 + p.pickup * 11 + p.delayTenths * 13 + (p.tripped ? 1 : 0) + (p.picked ? 2 : 0) + (int) Math.round(p.reading * 10) * 17 + cabinet.breakerCount() * 19;
            }
            if(module == ControlModule.DRIVE) {
                k = k * 31 + Math.round(cabinet.driveRatedVolts(slot) * 10) + Math.round(cabinet.driveRatedHz(slot) * 10) * 131L + Math.round(cabinet.driveRamp(slot) * 10) * 1021L;
                k = k * 31 + Math.round(cabinet.driveOutputVolts(slot)) + Math.round(cabinet.driveOutputAmps(slot) * 10) * 7L + Math.round(cabinet.driveOutputHz(slot) * 10) * 97L + Math.round(cabinet.driveInputVolts(slot)) * 13L;
            }
            if(module != null && module.isRelayDevice()) {
                k = k * 31 + cabinet.rung(slot).hashCode();
                k = k * 31 + cabinet.rungError(slot).hashCode();
                k = k * 5 + cabinet.poles(slot);
                k = k * 5 + cabinet.coil(slot).ordinal();
                k = k * 3 + (cabinet.closed(slot) ? 1 : 0);
                k = k * 3 + (cabinet.overloadFitted(slot) ? 1 : 0) + (cabinet.overload(slot).tripped ? 4 : 0);
                k = k * 31 + cabinet.overload(slot).flaTenths + Math.round(cabinet.poleAmps(slot) * 10) * 7;
                k = k * 31 + cabinet.timer(slot).mode.ordinal() + cabinet.timer(slot).tenths * 5 + (cabinet.timer(slot).elapsed / 20) * 101;
                var m = cabinet.monitor(slot);
                k = k * 31 + m.nominal + m.underPercent * 3 + m.overPercent * 7 + m.delayTenths * 11 + m.fault * 13 + cabinet.monitorSequenceMode(slot) * 17 + (int) cabinet.monitorVoltsShown(slot) * 19;
            }
        }
        for(int cell = 0; cell < cabinet.cells(); ++cell) {
            k = k * 31 + (cabinet.device(cell) == null ? 0 : cabinet.device(cell).ordinal() + 1);
            k = k * 67 + cabinet.wireOf(cell) + 2;
            k = k * 67 + cabinet.wiredTarget(cell) + 2;
            k = k * 11 + cabinet.colorOf(cell);
            k = k * 67 + cabinet.backlightOf(cell) + 2;
            k = k * 31 + cabinet.labelOf(cell).hashCode();
        }
        for(var drive : cabinet.drives())
            k = k * 31 + drive.asLong();
        k = k * 31 + cabinet.plcRevision();
        return k;
    }

    private static Component moduleName(ControlModule module) {
        return Component.translatable("item.powergrid_modernized." + module.id());
    }

    /** A device by its number, the name its tags use: devices sit anywhere on the face, so a place name would say nothing. */
    private static net.minecraft.network.chat.MutableComponent cellName(int cell) {
        return Component.literal("D" + (cell + 1));
    }

    /** Devices with a cap that can be lit from an output. */
    static boolean isButton(PanelDevice device) {
        return device == PanelDevice.MOMENTARY || device == PanelDevice.UP || device == PanelDevice.DOWN || device == PanelDevice.TOGGLE;
    }

    static Component backlightName(ControlsCabinetBlockEntity cabinet, int target) {
        if(target == ControlsCabinetBlockEntity.MANUAL)
            return Component.translatable("powergrid.gui.controls.backlight_manual");
        return target < 0 ? Component.translatable("powergrid.gui.controls.no_backlight")
                : Component.translatable("powergrid.gui.controls.backlight", wireNameFor(cabinet, PanelDevice.LED, target));
    }

    private void stepBacklight(ControlsCabinetBlockEntity cabinet, int cell, int direction) {
        var targets = targetsFor(cabinet, PanelDevice.LED);
        int at = targets.indexOf(cabinet.backlightOf(cell));
        int next = Math.floorMod((at < 0 ? targets.size() - 1 : at) + direction, targets.size());
        PacketDistributor.sendToServer(new ControlsPayload(pos, ControlsPayload.BACKLIGHT, cell, targets.get(next)));
    }

    private static Component deviceName(PanelDevice device) {
        return Component.translatable("item.powergrid_modernized." + device.id());
    }

    /** Every channel index a device in that cell may be wired to, in rail order, then "nothing". */
    private static List<Integer> targets(ControlsCabinetBlockEntity cabinet, int cell) {
        var device = cabinet.device(cell);
        return device == null ? List.of() : targetsFor(cabinet, device);
    }

    /** Every channel index a device of that kind may be wired to, in rail order, then "nothing". */
    static List<Integer> targetsFor(ControlsCabinetBlockEntity cabinet, PanelDevice device) {
        var out = new ArrayList<Integer>();
        for(int slot = 0; slot < cabinet.slots(); ++slot)
            for(int ch = 0; ch < CHANNELS; ++ch)
                if(cabinet.canWireDevice(device, slot * CHANNELS + ch))
                    out.add(slot * CHANNELS + ch);
        out.add(-1);
        return out;
    }

    /** What a cell is wired to: for a device wired by hand, the channel its splices land it on, else its own terminals. */
    private static int current(ControlsCabinetBlockEntity cabinet, int cell) {
        int target = cabinet.wireOf(cell);
        if(target != ControlsCabinetBlockEntity.MANUAL)
            return target;
        int laid = cabinet.wiredTarget(cell);
        return laid >= 0 ? laid : ControlsCabinetBlockEntity.MANUAL;
    }

    private static Component wireName(ControlsCabinetBlockEntity cabinet, int cell) {
        return wireNameFor(cabinet, cabinet.device(cell), current(cabinet, cell));
    }

    static Component wireNameFor(ControlsCabinetBlockEntity cabinet, @Nullable PanelDevice device, int target) {
        if(device != null && target == ControlsCabinetBlockEntity.MANUAL) {
            var pins = new StringBuilder();
            for(int pin = 0; pin < CabinetLayout.CELL_TERMINALS; ++pin) {
                var label = ControlsCabinetBlockEntity.cellPinLabel(device, pin);
                if(label != null)
                    pins.append(pins.isEmpty() ? "" : ", ").append(label);
            }
            return Component.translatable("powergrid.gui.controls.wire_manual", pins.toString());
        }
        if(device == PanelDevice.DISPLAY && target < 0)
            return Component.translatable("powergrid.gui.controls.by_computer");
        if(device == null || target < 0)
            return Component.translatable("powergrid.gui.controls.not_wired");
        int slot = target / CHANNELS, ch = target % CHANNELS;
        if(cabinet.module(slot) == ControlModule.ANALOG_IN)
            return Component.translatable("powergrid.gui.controls.wire_ai", slot + 1, ch + 1);
        if(cabinet.module(slot) == ControlModule.ANALOG_OUT)
            return Component.translatable("powergrid.gui.controls.wire_ao", slot + 1, ch + 1);
        if(cabinet.module(slot) != null && cabinet.module(slot).commandsDrive())
            return Component.translatable("powergrid.gui.controls.wire_vfd", slot + 1, Component.translatable("powergrid.gui.controls." + VFD_CHANNELS[Math.min(ch, 3)]));
        if(device == PanelDevice.SELECTOR)
            return Component.translatable("powergrid.gui.controls.wire_selector", slot + 1, ch + 1, Math.min(CHANNELS, ch + 2));
        if(device == PanelDevice.ROTARY)
            return Component.translatable("powergrid.gui.controls.wire_rotary", slot + 1, ch + 1);
        return Component.translatable(device.isInput() ? "powergrid.gui.controls.wire_in" : "powergrid.gui.controls.wire_out", slot + 1, ch + 1);
    }

    private void step(ControlsCabinetBlockEntity cabinet, int cell, int direction) {
        var targets = targets(cabinet, cell);
        if(targets.isEmpty())
            return;
        int at = targets.indexOf(current(cabinet, cell));
        int next = Math.floorMod((at < 0 ? targets.size() - 1 : at) + direction, targets.size());
        PacketDistributor.sendToServer(new ControlsPayload(pos, ControlsPayload.WIRE, cell, targets.get(next)));
    }

    private void stepDrive(ControlsCabinetBlockEntity cabinet, int slot, int direction) {
        var drives = cabinet.drives();
        int at = cabinet.vfdTarget(slot) == null ? drives.size() : drives.indexOf(cabinet.vfdTarget(slot));
        int next = Math.floorMod(at + direction, drives.size() + 1);
        var target = next < drives.size() ? drives.get(next) : null;
        PacketDistributor.sendToServer(new ControlsVfdPayload(pos, slot, target != null, target == null ? BlockPos.ZERO : target, cabinet.vfdMin(slot), cabinet.vfdMax(slot)));
    }

    private void stepRange(ControlsCabinetBlockEntity cabinet, int slot, boolean maximum, int direction) {
        float step = hasControlDown() ? 100 : hasShiftDown() ? 10 : 1;
        float min = cabinet.vfdMin(slot), max = cabinet.vfdMax(slot);
        if(maximum)
            max = Math.max(0, max + direction * step);
        else
            min = Math.max(0, min + direction * step);
        var target = cabinet.vfdTarget(slot);
        PacketDistributor.sendToServer(new ControlsVfdPayload(pos, slot, target != null, target == null ? BlockPos.ZERO : target, min, max));
    }

    private Component driveName(ControlsCabinetBlockEntity cabinet, int slot) {
        var target = cabinet.vfdTarget(slot);
        if(target == null)
            return Component.translatable(cabinet.drives().isEmpty() ? "powergrid.gui.controls.drive_none_found" : "powergrid.gui.controls.drive_none");
        int index = cabinet.drives().indexOf(target);
        boolean hertz = index >= 0 && cabinet.driveUsesHertz(index);
        return Component.translatable(hertz ? "powergrid.gui.controls.drive_hz" : "powergrid.gui.controls.drive_v", target.getX(), target.getY(), target.getZ());
    }

    private String unit(ControlsCabinetBlockEntity cabinet, int slot) {
        if(cabinet.module(slot) == ControlModule.DRIVE)
            return cabinet.driveAlternating(slot) ? "Hz" : "V";
        var target = cabinet.vfdTarget(slot);
        int index = target == null ? -1 : cabinet.drives().indexOf(target);
        return index >= 0 && !cabinet.driveUsesHertz(index) ? "V" : "Hz";
    }

    private Button button(Component label, int x, int y, int w, Button.OnPress press) {
        var button = addRenderableWidget(Button.builder(label, press).bounds(x, y - scroll, w, 18).build());
        baseY.put(button, y);
        return button;
    }

    private void setScroll(int value) {
        scroll = Math.max(0, Math.min(Math.max(0, contentFull - contentH), value));
        for(var entry : baseY.entrySet())
            entry.getKey().setY(entry.getValue() - scroll);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if(contentFull > contentH) {
            setScroll(scroll - (int) Math.signum(scrollY) * ROW);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Buttons scrolled out of the window must not take clicks through the title or the hint. */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if(mouseX >= panelX && mouseX < panelX + PANEL_W && (mouseY < contentTop || mouseY >= contentTop + contentH))
            return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void init() {
        super.init();
        lines.clear();
        var cabinet = cabinet();
        int vfds = 0, plcs = 0, drivesOnRail = 0, psus = 0, slotsShown = 0, cellsShown = 0, protectiveRelays = 0, idRows = 0;
        if(cabinet != null) {
            for(int slot = 0; slot < cabinet.slots(); ++slot) {
                if(!showSlot(slot))
                    continue;
                ++slotsShown;
                if(cabinet.module(slot) != null && cabinet.module(slot) != ControlModule.POWER_SUPPLY)
                    ++idRows;
                if(cabinet.module(slot) == ControlModule.VFD)
                    ++vfds;
                if(cabinet.module(slot) == ControlModule.DRIVE)
                    ++drivesOnRail;
                if(cabinet.module(slot) == ControlModule.PLC)
                    ++plcs;
                if(cabinet.module(slot) == ControlModule.POWER_SUPPLY)
                    ++psus;
                if(cabinet.module(slot) == ControlModule.PROTECTIVE_RELAY)
                    ++protectiveRelays;
            }
        }
        int fitted = 0;
        if(cabinet != null)
            for(int cell = 0; cell < cabinet.cells(); ++cell) {
                if(!showCell(cell))
                    continue;
                ++cellsShown;
                if(cabinet.device(cell) != null)
                    ++fitted;
            }
        int relayRows = 0;
        if(cabinet != null)
            for(int slot = 0; slot < cabinet.slots(); ++slot) {
                var module = cabinet.module(slot);
                if(module == null || !module.isRelayDevice() || !showSlot(slot))
                    continue;
                relayRows += module == ControlModule.CONTACTOR || module == ControlModule.TIMER_RELAY || module == ControlModule.VOLTAGE_MONITOR ? 3 : 2;
                if(!cabinet.rungError(slot).isEmpty())
                    ++relayRows;
            }
        int rows = 1 + (focusCell < 0 ? 1 : 0) + (cabinet == null ? RAIL : slotsShown) + vfds * 3 + drivesOnRail * 4 + plcs * 2 + psus + protectiveRelays * 2 + relayRows + idRows
                + (focusSlot < 0 ? 1 : 0) + (cabinet == null ? CELLS : cellsShown) + fitted + (focused() ? 1 : 0);
        contentFull = rows * ROW;
        panelH = Math.min(height - 8, PADDING * 2 + HEADER + contentFull + FOOTER);
        contentH = panelH - PADDING * 2 - HEADER - FOOTER;
        panelX = (width - PANEL_W) / 2;
        panelY = (height - panelH) / 2;
        contentTop = panelY + PADDING + HEADER;
        baseY.clear();
        if(cabinet == null)
            return;
        key = keyOf(cabinet);
        int left = panelX + PADDING;
        int right = panelX + PANEL_W - PADDING;
        int y = contentTop;
        lines.add(new Line(Component.translatable(cabinet.isPowered() ? "powergrid.gui.controls.powered" : "powergrid.gui.controls.unpowered", String.format("%.0f", cabinet.volts())),
                left, y + 6, cabinet.isPowered() ? 0xFF60E060 : 0xFFE06060));
        y += ROW;
        if(focusCell < 0) {
            lines.add(new Line(Component.translatable("powergrid.gui.controls.rail"), left, y + 6, DIM));
            y += ROW;
        }
        for(int slot = 0; slot < cabinet.slots(); ++slot) {
            if(!showSlot(slot))
                continue;
            var module = cabinet.module(slot);
            var text = Component.translatable("powergrid.gui.controls.slot", slot + 1).append(": ")
                    .append(module == null ? Component.translatable(cabinet.isTail(slot) ? "powergrid.gui.controls.drive_tail" : "powergrid.gui.controls.empty") : moduleName(module));
            lines.add(new Line(text, left, y + 6, module == null ? DIM : TEXT));
            if(module != null) {
                int s = slot;
                button(Component.translatable("powergrid.gui.controls.remove"), right - 60, y, 60,
                        b -> PacketDistributor.sendToServer(new ControlsPayload(pos, ControlsPayload.REMOVE_MODULE, s, 0)));
            }
            y += ROW;
            if(module != null && module != ControlModule.POWER_SUPPLY) {
                int s = slot, id = cabinet.stationId(slot), clash = cabinet.idClash(slot);
                lines.add(new Line(clash < 0 ? Component.translatable("powergrid.gui.controls.station_id", id) : Component.translatable("powergrid.gui.controls.station_id_clash", id, clash + 1),
                        left + 12, y + 6, clash < 0 ? TEXT : 0xFFE0A040));
                button(Component.literal("<"), left + 120, y, 14, b -> send(ControlsPayload.STATION_ID, s, cabinet.stationId(s) - step(1)));
                button(Component.literal(">"), left + 136, y, 14, b -> send(ControlsPayload.STATION_ID, s, cabinet.stationId(s) + step(1)));
                lines.add(new Line(Component.translatable(module.onBus() ? "powergrid.gui.controls.station_id_bus" : "powergrid.gui.controls.station_id_hint"), left + 160, y + 6, DIM));
                y += ROW;
            }
            if(module == ControlModule.POWER_SUPPLY) {
                int s = slot;
                lines.add(new Line(Component.translatable("powergrid.gui.controls.psu_volts", cabinet.psuVolts(slot)), left + 12, y + 6, TEXT));
                button(Component.literal("<"), left + 120, y, 14, b -> send(ControlsPayload.PSU_VOLTS, s, indexOf(ControlsCabinetBlockEntity.PSU_VOLTS, cabinet.psuVolts(s)) - 1));
                button(Component.literal(">"), left + 136, y, 14, b -> send(ControlsPayload.PSU_VOLTS, s, indexOf(ControlsCabinetBlockEntity.PSU_VOLTS, cabinet.psuVolts(s)) + 1));
                lines.add(new Line(Component.translatable("powergrid.gui.controls.psu_pins"), left + 160, y + 6, DIM));
                y += ROW;
            }
            if(module == ControlModule.PLC) {
                int s = slot;
                var error = cabinet.plcError(slot);
                lines.add(new Line(!cabinet.plcPowered(slot) ? Component.translatable("powergrid.gui.controls.plc_unpowered")
                                : error.isEmpty() ? Component.translatable(cabinet.graphEmpty(slot) ? "powergrid.gui.controls.plc_empty" : "powergrid.gui.controls.plc_ok") : Component.literal(error),
                        left + 12, y + 6, cabinet.plcPowered(slot) && error.isEmpty() ? 0xFF60E060 : 0xFFE06060));
                button(Component.translatable("powergrid.gui.controls.program"), right - 80, y, 80, b -> Minecraft.getInstance().setScreen(new PlcGraphScreen(pos, s)));
                y += ROW;
                int onBus = cabinet.busCount(slot);
                lines.add(new Line(Component.translatable(!cabinet.busWired() ? "powergrid.gui.controls.plc_bus_all" : onBus == 0 ? "powergrid.gui.controls.plc_bus_none" : "powergrid.gui.controls.plc_bus", onBus),
                        left + 12, y + 6, cabinet.busWired() && onBus == 0 ? 0xFFE0A040 : DIM));
                y += ROW;
            }
            if(module == ControlModule.VFD) {
                int s = slot;
                y = controlModeRow(cabinet, slot, left, right, y);
                lines.add(new Line(Component.translatable("powergrid.gui.controls.drive"), left + 12, y + 6, DIM));
                button(Component.literal("<"), left + 50, y, 14, b -> stepDrive(cabinet, s, -1));
                lines.add(new Line(driveName(cabinet, slot), left + 68, y + 6, cabinet.vfdTarget(slot) == null ? DIM : WIRE));
                button(Component.literal(">"), right - 14, y, 14, b -> stepDrive(cabinet, s, 1));
                y += ROW;
                String unit = unit(cabinet, slot);
                lines.add(new Line(Component.translatable("powergrid.gui.controls.min", String.format("%.0f", cabinet.vfdMin(slot)), unit), left + 12, y + 6, TEXT));
                button(Component.literal("-"), left + 100, y, 14, b -> stepRange(cabinet, s, false, -1));
                button(Component.literal("+"), left + 116, y, 14, b -> stepRange(cabinet, s, false, 1));
                lines.add(new Line(Component.translatable("powergrid.gui.controls.max", String.format("%.0f", cabinet.vfdMax(slot)), unit), left + 150, y + 6, TEXT));
                button(Component.literal("-"), left + 240, y, 14, b -> stepRange(cabinet, s, true, -1));
                button(Component.literal("+"), left + 256, y, 14, b -> stepRange(cabinet, s, true, 1));
                lines.add(new Line(Component.translatable(cabinet.vfdRunning(slot) ? "powergrid.gui.controls.running" : "powergrid.gui.controls.stopped"),
                        right - 60, y + 6, cabinet.vfdRunning(slot) ? 0xFF60E060 : DIM));
                y += ROW;
            }
            if(module == ControlModule.DRIVE)
                y = driveRows(cabinet, slot, left, right, y);
            if(module == ControlModule.PROTECTIVE_RELAY)
                y = protectionRows(cabinet, slot, left, right, y);
            if(module != null && module.isRelayDevice())
                y = relayRows(cabinet, slot, module, left, right, y);
        }
        if(focusSlot < 0) {
            lines.add(new Line(Component.translatable("powergrid.gui.controls.door"), left, y + 6, DIM));
            y += ROW;
        }
        for(int cell = 0; cell < cabinet.cells(); ++cell) {
            if(!showCell(cell))
                continue;
            var device = cabinet.device(cell);
            var text = cellName(cell).append(": ")
                    .append(device == null ? Component.translatable("powergrid.gui.controls.empty") : deviceName(device));
            lines.add(new Line(text, left, y + 6, device == null ? DIM : TEXT));
            if(device != null) {
                int c = cell;
                int x = left + 130;
                if(device != PanelDevice.CLOCK) {
                    // The arrows lay the splices for a channel, or take them off; the name reads what the splices say.
                    button(Component.literal("<"), x, y, 14, b -> step(cabinet, c, -1));
                    lines.add(new Line(wireName(cabinet, cell), x + 18, y + 6, current(cabinet, cell) < 0 && current(cabinet, cell) != ControlsCabinetBlockEntity.MANUAL ? DIM : WIRE));
                    button(Component.literal(">"), x + 110, y, 14, b -> step(cabinet, c, 1));
                } else {
                    lines.add(new Line(wireName(cabinet, cell), x, y + 6, WIRE));
                }
                button(Component.translatable("powergrid.gui.controls.remove"), right - 60, y, 60,
                        b -> PacketDistributor.sendToServer(new ControlsPayload(pos, ControlsPayload.REMOVE_DEVICE, c, 0)));
                // The second row: label, colour, and for buttons the output that lights their cap.
                y += ROW;
                var label = cabinet.labelOf(cell);
                lines.add(new Line(Component.translatable("powergrid.gui.controls.label_is", label.isEmpty() ? "-" : label), left + 12, y + 6, DIM));
                button(Component.translatable("powergrid.gui.controls.label"), left + 110, y, 44,
                        b -> Minecraft.getInstance().setScreen(new CellLabelScreen(pos, c, cabinet.labelOf(c), false)));
                if(device != PanelDevice.DISPLAY)
                    button(Component.translatable("powergrid.gui.controls.colour"), left + 158, y, 44,
                            b -> PacketDistributor.sendToServer(new ControlsPayload(pos, ControlsPayload.COLOR, c, cabinet.colorOf(c) + 1)));
                if(isButton(device))
                    lines.add(new Line(backlightName(cabinet, ControlsCabinetBlockEntity.MANUAL), right - 150, y + 6, WIRE));
            }
            y += ROW;
        }
        if(focused())
            button(Component.translatable("powergrid.gui.controls.focus_back"), left, y, 120, b -> {
                forgetFocus();
                Minecraft.getInstance().setScreen(new SpliceScreen(pos));
            });
        setScroll(scroll);
    }

    private void send(int action, int slot, int value) {
        PacketDistributor.sendToServer(new ControlsPayload(pos, action, slot, value));
    }

    /** The step a +/- button takes: one, ten with shift, a hundred with control; in whatever unit the value is kept in. */
    private static int step(int unit) {
        return unit * (hasControlDown() ? 100 : hasShiftDown() ? 10 : 1);
    }

    private static String tenths(int tenths) {
        return String.format("%.1f", tenths / 10.0);
    }

    private static int indexOf(int[] values, int value) {
        for(int i = 0; i < values.length; ++i)
            if(values[i] == value)
                return i;
        return 0;
    }

    /** What a relay device is doing: its contacts, its current, its fault. */
    static Component status(ControlsCabinetBlockEntity cabinet, int slot, ControlModule module) {
        boolean on = cabinet.closed(slot);
        return switch(module) {
            case CONTACTOR -> {
                if(cabinet.overloadFitted(slot) && cabinet.overload(slot).tripped)
                    yield Component.translatable("powergrid.gui.controls.overload_tripped");
                yield on ? Component.translatable("powergrid.gui.controls.closed_amps", String.format("%.1f", cabinet.poleAmps(slot))) : Component.translatable("powergrid.gui.controls.contacts_off");
            }
            case TIMER_RELAY -> Component.translatable(on ? "powergrid.gui.controls.timer_on" : "powergrid.gui.controls.timer_off", String.format("%.1f", cabinet.timer(slot).elapsed / 20.0));
            case VOLTAGE_MONITOR -> {
                var m = cabinet.monitor(slot);
                int phases = cabinet.monitorPhasesShown(slot);
                var volts = Component.translatable(phases >= 2 ? "powergrid.gui.controls.vm_volts_phases" : "powergrid.gui.controls.vm_volts", String.format("%.0f", cabinet.monitorVoltsShown(slot)), phases);
                yield m.fault == 0 ? Component.translatable(m.ok ? "powergrid.gui.controls.vm_ok" : "powergrid.gui.controls.vm_waiting", volts) : Component.translatable("powergrid.gui.controls.vm_fault_" + m.fault).append(" ").append(volts);
            }
            default -> Component.translatable(on ? "powergrid.gui.controls.contacts_on" : "powergrid.gui.controls.contacts_off");
        };
    }

    private static int statusColor(ControlsCabinetBlockEntity cabinet, int slot, ControlModule module) {
        if(module == ControlModule.CONTACTOR && cabinet.overloadFitted(slot) && cabinet.overload(slot).tripped)
            return 0xFFE06060;
        if(module == ControlModule.VOLTAGE_MONITOR && cabinet.monitor(slot).fault != 0)
            return 0xFFE06060;
        return cabinet.closed(slot) ? 0xFF60E060 : DIM;
    }

    /** The row that says where a drive takes its orders: its control pins, or the PLC and computers. */
    private int controlModeRow(ControlsCabinetBlockEntity cabinet, int slot, int left, int right, int y) {
        int s = slot;
        int mode = cabinet.driveMode(slot);
        lines.add(new Line(Component.translatable("powergrid.gui.controls.drive_control", Component.translatable("powergrid.gui.controls.drive_control_" + mode)), left + 12, y + 6, TEXT));
        button(Component.literal("<"), left + 140, y, 14, b -> send(ControlsPayload.DRIVE_MODE, s, 1 - cabinet.driveMode(s)));
        button(Component.literal(">"), left + 156, y, 14, b -> send(ControlsPayload.DRIVE_MODE, s, 1 - cabinet.driveMode(s)));
        if(mode == 0) {
            var pins = Component.translatable("powergrid.gui.controls.drive_pins",
                    cabinet.controlVolts(slot, 0) >= ControlsCabinetBlockEntity.INPUT_VOLTS ? "1" : "0",
                    cabinet.controlVolts(slot, 1) >= ControlsCabinetBlockEntity.INPUT_VOLTS ? "1" : "0",
                    cabinet.controlVolts(slot, 2) >= ControlsCabinetBlockEntity.INPUT_VOLTS ? "1" : "0",
                    String.format("%.1f", cabinet.controlVolts(slot, 3)));
            lines.add(new Line(pins, left + 180, y + 6, DIM));
        }
        return y + ROW;
    }

    /** The rows under a drive module: its range, its ratings and ramp, and what it is putting out. */
    private int driveRows(ControlsCabinetBlockEntity cabinet, int slot, int left, int right, int y) {
        int s = slot;
        y = controlModeRow(cabinet, slot, left, right, y);
        String unit = unit(cabinet, slot);
        boolean ac = cabinet.driveAlternating(slot);
        lines.add(new Line(Component.translatable("powergrid.gui.controls.min", String.format("%.0f", cabinet.vfdMin(slot)), unit), left + 12, y + 6, TEXT));
        button(Component.literal("-"), left + 100, y, 14, b -> stepRange(cabinet, s, false, -1));
        button(Component.literal("+"), left + 116, y, 14, b -> stepRange(cabinet, s, false, 1));
        lines.add(new Line(Component.translatable("powergrid.gui.controls.max", String.format("%.0f", cabinet.vfdMax(slot)), unit), left + 150, y + 6, TEXT));
        button(Component.literal("-"), left + 240, y, 14, b -> stepRange(cabinet, s, true, -1));
        button(Component.literal("+"), left + 256, y, 14, b -> stepRange(cabinet, s, true, 1));
        lines.add(new Line(Component.translatable(cabinet.vfdRunning(slot) ? "powergrid.gui.controls.running" : "powergrid.gui.controls.stopped"),
                right - 60, y + 6, cabinet.vfdRunning(slot) ? 0xFF60E060 : DIM));
        y += ROW;
        if(ac) {
            lines.add(new Line(Component.translatable("powergrid.gui.controls.drive_rated", String.format("%.0f", cabinet.driveRatedVolts(slot)), String.format("%.1f", cabinet.driveRatedHz(slot))), left + 12, y + 6, TEXT));
            button(Component.literal("-"), left + 150, y, 14, b -> send(ControlsPayload.DRIVE_VOLTS, s, Math.round(cabinet.driveRatedVolts(s) * 10) - step(10)));
            button(Component.literal("+"), left + 166, y, 14, b -> send(ControlsPayload.DRIVE_VOLTS, s, Math.round(cabinet.driveRatedVolts(s) * 10) + step(10)));
            button(Component.literal("-"), left + 186, y, 14, b -> send(ControlsPayload.DRIVE_HZ, s, Math.round(cabinet.driveRatedHz(s) * 10) - step(1)));
            button(Component.literal("+"), left + 202, y, 14, b -> send(ControlsPayload.DRIVE_HZ, s, Math.round(cabinet.driveRatedHz(s) * 10) + step(1)));
        }
        int rx = ac ? left + 230 : left + 12;
        lines.add(new Line(Component.translatable("powergrid.gui.controls.drive_ramp", String.format("%.1f", cabinet.driveRamp(slot)), unit), rx, y + 6, TEXT));
        button(Component.literal("-"), rx + 96, y, 14, b -> send(ControlsPayload.DRIVE_RAMP, s, Math.round(cabinet.driveRamp(s) * 10) - step(10)));
        button(Component.literal("+"), rx + 112, y, 14, b -> send(ControlsPayload.DRIVE_RAMP, s, Math.round(cabinet.driveRamp(s) * 10) + step(10)));
        y += ROW;
        var out = Component.translatable(cabinet.vfdRunning(slot) ? "powergrid.gui.controls.drive_running" : "powergrid.gui.controls.drive_stopped",
                String.format("%.1f", ac ? cabinet.driveOutputHz(slot) : cabinet.driveOutputVolts(slot)), unit,
                String.format("%.0f", cabinet.driveOutputVolts(slot)), String.format("%.1f", cabinet.driveOutputAmps(slot)), String.format("%.0f", cabinet.driveInputVolts(slot)));
        lines.add(new Line(out, left + 12, y + 6, cabinet.vfdRunning(slot) ? 0xFF60E060 : DIM));
        y += ROW;
        return y;
    }

    /** The rows under a contactor, control relay, timer relay or voltage monitor: its settings, its state and its rung. */
    /** A protective relay's two rows: its function and the breaker it protects; its pickup, delay and what it is doing. */
    private int protectionRows(ControlsCabinetBlockEntity cabinet, int slot, int left, int right, int y) {
        int s = slot;
        var p = cabinet.protection(slot);
        lines.add(new Line(Component.translatable("powergrid.gui.controls.pr_function", Component.translatable("powergrid.gui.controls.pr_fn_" + p.function)), left + 12, y + 6, TEXT));
        button(Component.literal("<"), left + 150, y, 14, b -> send(ControlsPayload.PR_FUNCTION, s, Math.floorMod(cabinet.protection(s).function - 1, ControlLogic.Protection.FUNCTIONS)));
        button(Component.literal(">"), left + 166, y, 14, b -> send(ControlsPayload.PR_FUNCTION, s, Math.floorMod(cabinet.protection(s).function + 1, ControlLogic.Protection.FUNCTIONS)));
        lines.add(new Line(p.unit > 0 ? Component.translatable("powergrid.gui.controls.pr_unit", p.unit) : Component.translatable("powergrid.gui.controls.pr_unit_none"), left + 190, y + 6, p.unit > 0 ? WIRE : DIM));
        button(Component.literal("<"), left + 280, y, 14, b -> send(ControlsPayload.PR_UNIT, s, cabinet.protection(s).unit - 1));
        button(Component.literal(">"), left + 296, y, 14, b -> send(ControlsPayload.PR_UNIT, s, cabinet.protection(s).unit + 1));
        y += ROW;
        String unitKey = switch(p.function) {
            case ControlLogic.Protection.UNDERVOLTAGE -> "pr_pickup_v";
            case ControlLogic.Protection.REVERSE_POWER -> "pr_pickup_kw";
            default -> "pr_pickup_a";
        };
        lines.add(new Line(Component.translatable("powergrid.gui.controls." + unitKey, p.pickup), left + 12, y + 6, TEXT));
        button(Component.literal("-"), left + 108, y, 14, b -> send(ControlsPayload.PR_PICKUP, s, cabinet.protection(s).pickup - step(p.function == ControlLogic.Protection.REVERSE_POWER ? 1 : 10)));
        button(Component.literal("+"), left + 124, y, 14, b -> send(ControlsPayload.PR_PICKUP, s, cabinet.protection(s).pickup + step(p.function == ControlLogic.Protection.REVERSE_POWER ? 1 : 10)));
        lines.add(new Line(Component.translatable("powergrid.gui.controls.pr_delay", tenths(p.delayTenths)), left + 150, y + 6, TEXT));
        button(Component.literal("-"), left + 230, y, 14, b -> send(ControlsPayload.PR_DELAY, s, cabinet.protection(s).delayTenths - step(10)));
        button(Component.literal("+"), left + 246, y, 14, b -> send(ControlsPayload.PR_DELAY, s, cabinet.protection(s).delayTenths + step(10)));
        String reading = String.format(p.function == ControlLogic.Protection.REVERSE_POWER ? "%.1f" : "%.0f", p.reading);
        Component status;
        int color;
        if(p.unit <= 0) {
            status = Component.translatable("powergrid.gui.controls.pr_status_none");
            color = DIM;
        } else if(p.tripped) {
            status = Component.translatable("powergrid.gui.controls.pr_status_tripped", reading);
            color = 0xFFE06060;
        } else if(p.picked) {
            status = Component.translatable("powergrid.gui.controls.pr_status_picked", reading);
            color = 0xFFF0B020;
        } else {
            status = Component.translatable("powergrid.gui.controls.pr_status_ok", reading);
            color = 0xFF60E060;
        }
        lines.add(new Line(status, left + 270, y + 6, color));
        if(p.tripped)
            button(Component.translatable("powergrid.gui.controls.pr_reset"), right - 60, y, 60, b -> send(ControlsPayload.PR_RESET, s, 0));
        y += ROW;
        return y;
    }

    private int relayRows(ControlsCabinetBlockEntity cabinet, int slot, ControlModule module, int left, int right, int y) {
        int s = slot;
        var status = status(cabinet, slot, module);
        int statusColor = statusColor(cabinet, slot, module);
        if(module.hasRung()) {
            lines.add(new Line(Component.translatable("powergrid.gui.controls.coil", Component.translatable("powergrid.gui.controls.coil_" + cabinet.coil(slot).key)), left + 12, y + 6, TEXT));
            button(Component.literal("<"), left + 108, y, 14, b -> send(ControlsPayload.COIL, s, cabinet.coil(s).ordinal() - 1));
            button(Component.literal(">"), left + 124, y, 14, b -> send(ControlsPayload.COIL, s, cabinet.coil(s).ordinal() + 1));
        }
        switch(module) {
            case CONTACTOR -> {
                lines.add(new Line(Component.translatable("powergrid.gui.controls.poles", cabinet.poles(slot)), left + 150, y + 6, TEXT));
                if(cabinet.poles(slot) > 1)
                    button(Component.translatable("powergrid.gui.controls.pole_off"), left + 200, y, 56, b -> send(ControlsPayload.REMOVE_POLE, s, 0));
                lines.add(new Line(status, right - 110, y + 6, statusColor));
                y += ROW;
                if(cabinet.overloadFitted(slot)) {
                    var ol = cabinet.overload(slot);
                    lines.add(new Line(Component.translatable("powergrid.gui.controls.overload_fla", tenths(ol.flaTenths)), left + 12, y + 6, TEXT));
                    button(Component.literal("-"), left + 132, y, 14, b -> send(ControlsPayload.FLA, s, cabinet.overload(s).flaTenths - step(10)));
                    button(Component.literal("+"), left + 148, y, 14, b -> send(ControlsPayload.FLA, s, cabinet.overload(s).flaTenths + step(10)));
                    if(ol.tripped)
                        button(Component.translatable("powergrid.gui.controls.overload_reset"), left + 170, y, 50, b -> send(ControlsPayload.RESET_OL, s, 0));
                    else
                        lines.add(new Line(Component.translatable("powergrid.gui.controls.overload_heat", Math.round(100 * ol.heat / ControlLogic.Overload.TRIP)), left + 172, y + 6, DIM));
                    button(Component.translatable("powergrid.gui.controls.remove"), right - 60, y, 60, b -> send(ControlsPayload.REMOVE_OVERLOAD, s, 0));
                } else {
                    lines.add(new Line(Component.translatable("powergrid.gui.controls.no_overload"), left + 12, y + 6, DIM));
                }
                y += ROW;
            }
            case CONTROL_RELAY -> {
                lines.add(new Line(status, right - 110, y + 6, statusColor));
                y += ROW;
            }
            case TIMER_RELAY -> {
                var timer = cabinet.timer(slot);
                lines.add(new Line(Component.translatable("powergrid.gui.controls.timer_mode", Component.translatable("powergrid.gui.controls.timer_" + timer.mode.key)), left + 150, y + 6, TEXT));
                button(Component.literal("<"), left + 250, y, 14, b -> send(ControlsPayload.TIMER_MODE, s, cabinet.timer(s).mode.ordinal() - 1));
                button(Component.literal(">"), left + 266, y, 14, b -> send(ControlsPayload.TIMER_MODE, s, cabinet.timer(s).mode.ordinal() + 1));
                y += ROW;
                lines.add(new Line(Component.translatable("powergrid.gui.controls.timer_time", tenths(timer.tenths)), left + 12, y + 6, TEXT));
                button(Component.literal("-"), left + 108, y, 14, b -> send(ControlsPayload.TIMER_TIME, s, cabinet.timer(s).tenths - step(10)));
                button(Component.literal("+"), left + 124, y, 14, b -> send(ControlsPayload.TIMER_TIME, s, cabinet.timer(s).tenths + step(10)));
                lines.add(new Line(status, right - 110, y + 6, statusColor));
                y += ROW;
            }
            case VOLTAGE_MONITOR -> {
                var m = cabinet.monitor(slot);
                lines.add(new Line(Component.translatable("powergrid.gui.controls.vm_nominal", m.nominal), left + 12, y + 6, TEXT));
                button(Component.literal("<"), left + 92, y, 14, b -> send(ControlsPayload.VM_NOMINAL, s, ControlLogic.Monitor.nominalIndex(cabinet.monitor(s).nominal) - 1));
                button(Component.literal(">"), left + 108, y, 14, b -> send(ControlsPayload.VM_NOMINAL, s, ControlLogic.Monitor.nominalIndex(cabinet.monitor(s).nominal) + 1));
                lines.add(new Line(Component.translatable("powergrid.gui.controls.vm_under", m.underPercent), left + 130, y + 6, TEXT));
                button(Component.literal("-"), left + 196, y, 14, b -> send(ControlsPayload.VM_UNDER, s, cabinet.monitor(s).underPercent - step(1)));
                button(Component.literal("+"), left + 212, y, 14, b -> send(ControlsPayload.VM_UNDER, s, cabinet.monitor(s).underPercent + step(1)));
                lines.add(new Line(Component.translatable("powergrid.gui.controls.vm_over", m.overPercent), left + 236, y + 6, TEXT));
                button(Component.literal("-"), left + 302, y, 14, b -> send(ControlsPayload.VM_OVER, s, cabinet.monitor(s).overPercent - step(1)));
                button(Component.literal("+"), left + 318, y, 14, b -> send(ControlsPayload.VM_OVER, s, cabinet.monitor(s).overPercent + step(1)));
                y += ROW;
                lines.add(new Line(Component.translatable("powergrid.gui.controls.vm_delay", tenths(m.delayTenths)), left + 12, y + 6, TEXT));
                button(Component.literal("-"), left + 92, y, 14, b -> send(ControlsPayload.VM_DELAY, s, cabinet.monitor(s).delayTenths - step(10)));
                button(Component.literal("+"), left + 108, y, 14, b -> send(ControlsPayload.VM_DELAY, s, cabinet.monitor(s).delayTenths + step(10)));
                int seq = cabinet.monitorSequenceMode(slot);
                lines.add(new Line(Component.translatable("powergrid.gui.controls.vm_sequence", Component.translatable("powergrid.gui.controls.vm_seq_" + seq)), left + 130, y + 6, TEXT));
                button(Component.literal("<"), left + 226, y, 14, b -> send(ControlsPayload.VM_SEQ, s, Math.floorMod(cabinet.monitorSequenceMode(s) - 1, 3)));
                button(Component.literal(">"), left + 242, y, 14, b -> send(ControlsPayload.VM_SEQ, s, Math.floorMod(cabinet.monitorSequenceMode(s) + 1, 3)));
                lines.add(new Line(status, right - 120, y + 6, statusColor));
                y += ROW;
                int mode = cabinet.monitorMode(slot), criteria = cabinet.monitorCriteria(slot);
                lines.add(new Line(Component.translatable("powergrid.gui.controls.vm_mode", Component.translatable("powergrid.gui.controls.vm_mode_" + mode)), left + 12, y + 6, TEXT));
                button(Component.literal("<"), left + 112, y, 14, b -> send(ControlsPayload.VM_MODE, s, 1 - cabinet.monitorMode(s)));
                button(Component.literal(">"), left + 128, y, 14, b -> send(ControlsPayload.VM_MODE, s, 1 - cabinet.monitorMode(s)));
                lines.add(new Line(Component.translatable("powergrid.gui.controls.vm_trips_on"), left + 150, y + 6, DIM));
                int[] bits = {ControlLogic.Monitor.UNDER, ControlLogic.Monitor.OVER, ControlLogic.Monitor.LOSS};
                String[] keys = {"vm_crit_under", "vm_crit_over", "vm_crit_loss"};
                for(int i = 0; i < 3; ++i) {
                    int bit = bits[i];
                    boolean on = (criteria & bit) != 0;
                    button(Component.translatable("powergrid.gui.controls." + keys[i]).copy().append(on ? " ✓" : " ✗"), left + 200 + i * 60, y, 56,
                            b -> send(ControlsPayload.VM_CRITERIA, s, cabinet.monitorCriteria(s) ^ bit));
                }
                y += ROW;
            }
            default -> {}
        }
        if(module.hasRung()) {
            var rung = cabinet.rung(slot);
            var error = cabinet.rungError(slot);
            var shown = rung.isEmpty() ? Component.translatable("powergrid.gui.controls.rung_empty") : Component.literal(cabinet.tagOf(slot) + " = " + (rung.length() > 44 ? rung.substring(0, 42) + "..." : rung));
            lines.add(new Line(shown, left + 12, y + 6, rung.isEmpty() ? DIM : error.isEmpty() ? WIRE : 0xFFE06060));
            button(Component.translatable("powergrid.gui.controls.rung_edit"), right - 60, y, 60,
                    b -> Minecraft.getInstance().setScreen(new RungEditScreen(pos, s, cabinet.tagOf(s), cabinet.rung(s), cabinet.rungError(s))));
            y += ROW;
            if(!error.isEmpty()) {
                lines.add(new Line(Component.literal(error.length() > 60 ? error.substring(0, 58) + "..." : error), left + 24, y + 6, 0xFFE06060));
                y += ROW;
            }
        }
        return y;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var cabinet = cabinet();
        if(cabinet == null) {
            onClose();
            return;
        }
        if(keyOf(cabinet) != key)
            rebuildWidgets();
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.fill(panelX, panelY, panelX + PANEL_W, panelY + panelH, PANEL_BG);
        graphics.renderOutline(panelX, panelY, PANEL_W, panelH, PANEL_EDGE);
        graphics.drawString(font, title, panelX + PADDING, panelY + PADDING, 0xFFFFFF);
        graphics.enableScissor(panelX, contentTop, panelX + PANEL_W, contentTop + contentH);
        for(var line : lines)
            graphics.drawString(font, line.text, line.x, line.y - scroll, line.color);
        boolean inside = mouseY >= contentTop && mouseY < contentTop + contentH;
        for(var child : children()) {
            if(child instanceof Button button)
                button.render(graphics, inside ? mouseX : -1, inside ? mouseY : -1, partialTick);
        }
        graphics.disableScissor();
        if(contentFull > contentH) {
            int track = contentH, thumb = Math.max(10, track * contentH / contentFull);
            int thumbY = contentTop + (track - thumb) * scroll / Math.max(1, contentFull - contentH);
            graphics.fill(panelX + PANEL_W - 5, contentTop, panelX + PANEL_W - 2, contentTop + track, 0xFF303034);
            graphics.fill(panelX + PANEL_W - 5, thumbY, panelX + PANEL_W - 2, thumbY + thumb, 0xFF8A8A92);
        }
        graphics.drawString(font, Component.translatable("powergrid.gui.controls.hint"), panelX + PADDING, panelY + panelH - PADDING - 6, DIM);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Nothing: the panel is drawn over the world so the cabinet stays in view.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
