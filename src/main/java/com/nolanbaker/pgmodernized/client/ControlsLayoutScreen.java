package com.nolanbaker.pgmodernized.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nolanbaker.pgmodernized.PowerGridModernized;
import com.nolanbaker.pgmodernized.device.controls.ControlModule;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import com.nolanbaker.pgmodernized.device.controls.MimicMarkerItem;
import com.nolanbaker.pgmodernized.device.controls.PanelDevice;
import com.nolanbaker.pgmodernized.device.controls.PlateLayout;
import com.nolanbaker.pgmodernized.network.packets.ControlsLayoutPastePayload;
import com.nolanbaker.pgmodernized.network.packets.ControlsLayoutPayload;
import com.nolanbaker.pgmodernized.network.packets.ControlsPlatePayload;
import com.nolanbaker.pgmodernized.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;

/**
 * A controls cabinet, desk or panel laid out with the mouse, on two tabs. The <b>Face</b> tab is
 * the door drawn to scale: devices dragged where they go (off the face to take them back), lines
 * drawn by click and drag, lettering typed in with a size and a colour, snap to the pixel grid,
 * undo; new devices come from the palette on the right, which lists the device items in the
 * player's inventory, one used per drop, and a second row of buttons turns the selected device,
 * steps its size, and copies the whole layout to a clipboard kept for the session. The
 * <b>Plate</b> tab is the mounting plate behind the door: DIN rails and wiring ducts laid by press
 * and drag, moved and stretched by their ends, and the modules from the inventory palette dragged
 * onto the rails and along them, with the ducts open so the wiring runs show where they go.
 * Everything is sent to the server as it happens and drawn back
 * from the cabinet's own data, so what the screen shows is what the cabinet shows.
 */
public class ControlsLayoutScreen extends Screen {
    private static final int PAD = 8, TOOLBAR_H = 20, PALETTE_W = 118, PALETTE_ROW = 20, STATUS_H = 12;
    private static final int PANEL_BG = 0xE0202024, PANEL_EDGE = 0xFF606068, TEXT = 0xFFE8E8E8, DIM = 0xFF9A9A9A, ACCENT = 0xFFF0B020;
    private static final int PLATE_EDGE = 0xFF3A3A3E, SEAM = 0x38000000, GRID = 0x16000000, STRIPE = 0xFF202022, WALL = 0xFF2E2E32;
    /** The trim stripe as the renderer draws it: its inset from the door's edge and its width, in 16ths. */
    private static final double STRIPE_INSET = 0.8, STRIPE_W = 0.35;
    /** Lettering sizes, as the renderer draws them. */
    static final float[] TEXT_SCALES = {1 / 192f, 1 / 128f, 1 / 88f};
    private static final double DOOR = ControlsCabinetBlock.DOOR_Z;
    private static final int MAX_UNDO = 64;
    private static final ResourceLocation PLATE = ResourceLocation.fromNamespaceAndPath(PowerGridModernized.MOD_ID, "block/cabinet_plate");
    /** How near to a rail's or a duct's end a press takes hold of the end rather than the whole, 16ths. */
    private static final double HANDLE = 0.7;

    private enum Tab { FACE, PLATE }

    private enum Tool { SELECT, LINE, TEXT, RAIL, DUCT }

    private enum DragKind { DEVICE, TEXT, NEW_DEVICE, LINE, MODULE, NEW_MODULE, RAIL, RAIL_END, DUCT, DUCT_END, NEW_RAIL, NEW_DUCT }

    private static final class Drag {
        final DragKind kind;
        final int index;
        @Nullable final PanelDevice device;
        @Nullable final ControlModule module;
        /** Which end of a rail or duct is held: 0 its first, 1 its second. */
        final int end;
        /** Where the pointer took hold relative to the thing's anchor, in 16ths; the first corner for a new line, rail or duct. */
        final double offX, offY;
        double x, y;
        boolean moved;

        Drag(DragKind kind, int index, @Nullable PanelDevice device, @Nullable ControlModule module, int end, double offX, double offY, double x, double y) {
            this.kind = kind;
            this.index = index;
            this.device = device;
            this.module = module;
            this.end = end;
            this.offX = offX;
            this.offY = offY;
            this.x = x;
            this.y = y;
        }

        Drag(DragKind kind, int index, double offX, double offY, double x, double y) {
            this(kind, index, null, null, 0, offX, offY, x, y);
        }
    }

    /** A row of the palette: a device or a module item kind, and how many the player carries. */
    private record PaletteEntry(@Nullable PanelDevice device, @Nullable ControlModule module, int count) {}

    private final BlockPos pos;
    @Nullable private ControlsCabinetBlock block;
    private int panelX, panelY, panelW, panelH;
    private int faceX, faceY, faceW, faceH;
    private int paletteX, paletteY, paletteH;
    /** The face in the head's north frame, 16ths: x runs to the viewer's left. */
    private double minX, maxX = 14, minY, maxY = 15, scale = 10;
    private Tab tab = Tab.FACE;
    private Tool tool = Tool.SELECT;
    private int color;
    private boolean snapWhole;
    private int selDevice = -1, selText = -1, selLine = -1;
    private int selModule = -1, selRail = -1, selDuct = -1;
    @Nullable private Drag drag;
    private final Deque<Runnable> undo = new ArrayDeque<>();
    private final List<PaletteEntry> palette = new ArrayList<>();
    /** The first palette row shown; the wheel over the palette moves it. */
    private int paletteScroll;
    private Button toolSelect, toolLine, toolText, toolRail, toolDuct, colorButton, snapButton, tabFace, tabPlate, rotateButton, sizeButton, copyButton, pasteButton;
    /** The last layout copied, for the session: devices with their places, turns, sizes, labels and colours, the lettering and the lines. */
    @Nullable private static CompoundTag clipboard;
    /** A note in the status bar for a few seconds, and when the palette should be read again after a paste. */
    @Nullable private Component notice;
    private long noticeUntil, refreshPaletteAt;
    // The lettering editor: a field and its buttons, shown while a text is being written or changed.
    @Nullable private EditBox textField;
    private Button textColor, textSize, textOk, textDelete;
    private int editingText = -1, editColor, editSize = 1;
    private double editX, editY;
    private boolean editing;

    public ControlsLayoutScreen(BlockPos pos) {
        super(Component.translatable("powergrid.gui.layout.title"));
        this.pos = pos;
    }

    @Nullable
    private ControlsCabinetBlockEntity cabinet() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof ControlsCabinetBlockEntity cabinet ? cabinet : null;
    }

    // ------------------------------------------------------------------ geometry

    private double guiX(double x) {
        return faceX + (maxX - x) * scale;
    }

    private double guiY(double y) {
        return faceY + (maxY - y) * scale;
    }

    private double faceXAt(double gx) {
        return maxX - (gx - faceX) / scale;
    }

    private double faceYAt(double gy) {
        return maxY - (gy - faceY) / scale;
    }

    private boolean onFace(double gx, double gy) {
        return gx >= faceX && gx < faceX + faceW && gy >= faceY && gy < faceY + faceH;
    }

    private boolean onPalette(double gx, double gy) {
        return gx >= paletteX && gx < paletteX + PALETTE_W && gy >= paletteY && gy < paletteY + paletteH;
    }

    private double snap(double v) {
        return snapWhole ? Math.round(v) : Math.round(v * 2) / 2.0;
    }

    private static int half(double v) {
        return (int) Math.round(v * 2);
    }

    private static int eighths(double v) {
        return PlateLayout.eighths(v);
    }

    private Vec3 sectionOffset(int section) {
        return block == null ? new Vec3(0, -16.0 * section, 0) : block.sectionOffset(section);
    }

    @Override
    protected void init() {
        super.init();
        var cabinet = cabinet();
        if(cabinet == null)
            return;
        block = cabinet.getBlockState().getBlock() instanceof ControlsCabinetBlock b ? b : null;
        var lo = sectionOffset(cabinet.sections() - 1);
        minX = 2 + lo.x;
        minY = 1 + lo.y;
        panelW = Math.min(width - 2 * PAD, 640);
        panelH = Math.min(height - 2 * PAD, 420);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        int toolbars = 2 * TOOLBAR_H + 4;
        int availW = panelW - PALETTE_W - 3 * PAD, availH = panelH - toolbars - STATUS_H - 4 * PAD - 12;
        scale = Math.max(3, Math.floor(Math.min(availW / (maxX - minX), availH / (maxY - minY))));
        faceW = (int) ((maxX - minX) * scale);
        faceH = (int) ((maxY - minY) * scale);
        faceX = panelX + PAD + (availW - faceW) / 2;
        faceY = panelY + PAD + 12 + toolbars + PAD + (availH - faceH) / 2;
        paletteX = panelX + panelW - PAD - PALETTE_W;
        paletteY = panelY + PAD + 12 + toolbars + PAD;
        paletteH = panelH - (paletteY - panelY) - PAD - STATUS_H - PAD;
        int x = panelX + PAD, y = panelY + PAD + 12;
        toolSelect = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.select"), b -> setTool(Tool.SELECT)).bounds(x, y, 50, TOOLBAR_H).build());
        x += 54;
        toolLine = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.line"), b -> setTool(Tool.LINE)).bounds(x, y, 44, TOOLBAR_H).build());
        toolRail = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.rail"), b -> setTool(Tool.RAIL)).bounds(x, y, 44, TOOLBAR_H).build());
        x += 48;
        toolText = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.text"), b -> setTool(Tool.TEXT)).bounds(x, y, 44, TOOLBAR_H).build());
        toolDuct = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.duct"), b -> setTool(Tool.DUCT)).bounds(x, y, 44, TOOLBAR_H).build());
        x += 48;
        colorButton = addRenderableWidget(Button.builder(colorName(color), b -> {
            color = (color + 1) % MimicMarkerItem.COLORS.length;
            colorButton.setMessage(colorName(color));
        }).bounds(x, y, 70, TOOLBAR_H).build());
        x += 74;
        snapButton = addRenderableWidget(Button.builder(snapName(), b -> {
            snapWhole = !snapWhole;
            snapButton.setMessage(snapName());
        }).bounds(x, y, 70, TOOLBAR_H).build());
        x += 74;
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.undo"), b -> undo()).bounds(x, y, 44, TOOLBAR_H).build());
        x += 48;
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.back"), b -> onClose()).bounds(x, y, 44, TOOLBAR_H).build());
        // The second row: the selected device's turn and size, the clipboard, and the two tabs.
        x = panelX + PAD;
        y += TOOLBAR_H + 4;
        rotateButton = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.rotate"), b -> rotateSelected()).bounds(x, y, 50, TOOLBAR_H).build());
        x += 54;
        sizeButton = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.size"), b -> resizeSelected(1)).bounds(x, y, 44, TOOLBAR_H).build());
        x += 48;
        copyButton = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.copy"), b -> copyLayout()).bounds(x, y, 44, TOOLBAR_H).build());
        x += 48;
        pasteButton = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.paste"), b -> pasteLayout()).bounds(x, y, 44, TOOLBAR_H).build());
        x += 56;
        tabFace = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.face"), b -> setTab(Tab.FACE)).bounds(x, y, 44, TOOLBAR_H).build());
        x += 48;
        tabPlate = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.plate"), b -> setTab(Tab.PLATE)).bounds(x, y, 44, TOOLBAR_H).build());
        // A desk or a panel has no plate to open: its tab stays away.
        tabPlate.visible = !cabinet.fixedPanel();
        if(!tabPlate.visible)
            tab = Tab.FACE;
        // The lettering editor sits over the bottom of the face while it is open.
        int ey = panelY + panelH - PAD - STATUS_H - PAD - 22;
        textField = new EditBox(font, panelX + PAD, ey, 150, 18, Component.translatable("powergrid.gui.layout.text"));
        textField.setMaxLength(ControlsCabinetBlockEntity.PlateText.MAX_LENGTH);
        addRenderableWidget(textField);
        textColor = addRenderableWidget(Button.builder(colorName(editColor), b -> {
            editColor = (editColor + 1) % MimicMarkerItem.COLORS.length;
            textColor.setMessage(colorName(editColor));
        }).bounds(panelX + PAD + 154, ey, 60, 18).build());
        textSize = addRenderableWidget(Button.builder(sizeName(editSize), b -> {
            editSize = (editSize + 1) % 3;
            textSize.setMessage(sizeName(editSize));
        }).bounds(panelX + PAD + 218, ey, 50, 18).build());
        textOk = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.ok"), b -> finishText()).bounds(panelX + PAD + 272, ey, 36, 18).build());
        textDelete = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.delete"), b -> {
            if(editingText >= 0)
                removeText(editingText);
            closeEditor();
        }).bounds(panelX + PAD + 312, ey, 48, 18).build());
        showEditor(editing);
        updateTools();
        refreshPalette();
    }

    private Component colorName(int index) {
        return MimicMarkerItem.colorName(index);
    }

    private Component snapName() {
        return Component.translatable(snapWhole ? "powergrid.gui.layout.snap_whole" : "powergrid.gui.layout.snap_half");
    }

    private static Component sizeName(int size) {
        return Component.translatable("powergrid.gui.layout.size_" + size);
    }

    private void setTool(Tool tool) {
        this.tool = tool;
        updateTools();
    }

    private void setTab(Tab tab) {
        this.tab = tab;
        tool = Tool.SELECT;
        select(-1, -1, -1);
        selectPlate(-1, -1, -1);
        drag = null;
        closeEditor();
        paletteScroll = 0;
        refreshPalette();
        updateTools();
    }

    private void updateTools() {
        boolean face = tab == Tab.FACE;
        toolSelect.active = tool != Tool.SELECT;
        toolLine.active = tool != Tool.LINE;
        toolText.active = tool != Tool.TEXT;
        toolRail.active = tool != Tool.RAIL;
        toolDuct.active = tool != Tool.DUCT;
        toolLine.visible = toolText.visible = colorButton.visible = face;
        rotateButton.visible = sizeButton.visible = copyButton.visible = pasteButton.visible = face;
        toolRail.visible = toolDuct.visible = !face;
        tabFace.active = !face;
        tabPlate.active = face;
    }

    /** The items in the player's inventory the open tab can fit: device items on the face, module items on the plate. */
    private void refreshPalette() {
        palette.clear();
        var player = Minecraft.getInstance().player;
        if(player == null)
            return;
        var inventory = player.getInventory();
        if(tab == Tab.FACE) {
            var counts = new EnumMap<PanelDevice, Integer>(PanelDevice.class);
            for(int i = 0; i < inventory.getContainerSize(); ++i) {
                var stack = inventory.getItem(i);
                var device = PanelDevice.DeviceItem.of(stack);
                if(device != null)
                    counts.merge(device, stack.getCount(), Integer::sum);
            }
            counts.forEach((device, n) -> palette.add(new PaletteEntry(device, null, n)));
        } else {
            var counts = new EnumMap<ControlModule, Integer>(ControlModule.class);
            for(int i = 0; i < inventory.getContainerSize(); ++i) {
                var stack = inventory.getItem(i);
                var module = ControlModule.ModuleItem.of(stack);
                if(module != null)
                    counts.merge(module, stack.getCount(), Integer::sum);
            }
            counts.forEach((module, n) -> palette.add(new PaletteEntry(null, module, n)));
        }
        paletteScroll = Math.max(0, Math.min(paletteScroll, palette.size() - visibleRows()));
    }

    private int visibleRows() {
        return Math.max(1, (paletteH - 12) / PALETTE_ROW);
    }

    private static Component paletteName(PaletteEntry entry) {
        if(entry.device != null)
            return Component.translatable("item.powergrid_modernized." + entry.device.id());
        return moduleName(entry.module);
    }

    private static Component moduleName(@Nullable ControlModule module) {
        return module == null ? Component.empty() : ModItems.CONTROL_MODULES.get(module).asStack().getHoverName();
    }

    // ------------------------------------------------------------------ the lettering editor

    private void showEditor(boolean show) {
        editing = show;
        if(textField == null)
            return;
        textField.visible = show;
        textColor.visible = show;
        textSize.visible = show;
        textOk.visible = show;
        textDelete.visible = show && editingText >= 0;
        if(show) {
            textColor.setMessage(colorName(editColor));
            textSize.setMessage(sizeName(editSize));
            setFocused(textField);
            textField.setFocused(true);
        } else {
            textField.setFocused(false);
            setFocused(null);
        }
    }

    private void openEditor(int index, double x, double y) {
        var cabinet = cabinet();
        if(cabinet == null || textField == null)
            return;
        editingText = index;
        editX = x;
        editY = y;
        if(index >= 0 && index < cabinet.textCount()) {
            var t = cabinet.text(index);
            textField.setValue(t.text());
            editColor = t.color();
            editSize = t.size();
        } else {
            textField.setValue("");
            editColor = color;
            editSize = 1;
        }
        showEditor(true);
    }

    private void closeEditor() {
        editingText = -1;
        showEditor(false);
    }

    private void finishText() {
        var cabinet = cabinet();
        if(cabinet == null || textField == null)
            return;
        var words = textField.getValue().strip();
        if(editingText >= 0 && editingText < cabinet.textCount()) {
            var old = cabinet.text(editingText);
            int i = editingText;
            if(words.isEmpty()) {
                removeText(i);
            } else {
                send(new ControlsLayoutPayload(pos, ControlsLayoutPayload.EDIT_TEXT, i, 0, editColor, editSize, 0, words));
                remember(() -> send(new ControlsLayoutPayload(pos, ControlsLayoutPayload.EDIT_TEXT, i, 0, old.color(), old.size(), 0, old.text())));
            }
        } else if(!words.isEmpty()) {
            int at = cabinet.textCount();
            send(new ControlsLayoutPayload(pos, ControlsLayoutPayload.ADD_TEXT, half(editX), half(editY), editColor, editSize, 0, words));
            remember(() -> send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.REMOVE_TEXT, at, 0, 0)));
        }
        closeEditor();
    }

    private void removeText(int i) {
        var cabinet = cabinet();
        if(cabinet == null || i < 0 || i >= cabinet.textCount())
            return;
        var t = cabinet.text(i);
        send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.REMOVE_TEXT, i, 0, 0));
        remember(() -> send(new ControlsLayoutPayload(pos, ControlsLayoutPayload.ADD_TEXT, t.x(), t.y(), t.color(), t.size(), 0, t.text())));
        if(selText == i)
            selText = -1;
    }

    // ------------------------------------------------------------------ edits on the face

    private void send(ControlsLayoutPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    private void send(ControlsPlatePayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    private void remember(Runnable inverse) {
        undo.push(inverse);
        while(undo.size() > MAX_UNDO)
            undo.removeLast();
    }

    private void undo() {
        var step = undo.poll();
        if(step != null)
            step.run();
    }

    private void moveDevice(ControlsCabinetBlockEntity cabinet, int cell, double x, double y) {
        double ox = cabinet.cellX(cell), oy = cabinet.cellY(cell);
        send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.MOVE_DEVICE, cell, half(x), half(y)));
        remember(() -> send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.MOVE_DEVICE, cell, half(ox), half(oy))));
    }

    private void moveText(ControlsCabinetBlockEntity cabinet, int i, double x, double y) {
        double ox = cabinet.textX(i), oy = cabinet.textY(i);
        send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.MOVE_TEXT, i, half(x), half(y)));
        remember(() -> send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.MOVE_TEXT, i, half(ox), half(oy))));
    }

    /** The selected device turns a quarter clockwise. */
    private void rotateSelected() {
        var cabinet = cabinet();
        if(cabinet == null)
            return;
        if(selDevice < 0 || cabinet.device(selDevice) == null) {
            say(Component.translatable("powergrid.gui.layout.pick_device"));
            return;
        }
        int cell = selDevice, old = cabinet.rotationOf(cell), now = (old + 1) & 3;
        send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.ROTATE_DEVICE, cell, now, 0));
        remember(() -> send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.ROTATE_DEVICE, cell, old, 0)));
    }

    /** The selected device steps through the sizes: {@code step} +1 goes up and round to the smallest, -1 goes down and stops. */
    private void resizeSelected(int step) {
        var cabinet = cabinet();
        if(cabinet == null)
            return;
        if(selDevice < 0 || cabinet.device(selDevice) == null) {
            say(Component.translatable("powergrid.gui.layout.pick_device"));
            return;
        }
        int cell = selDevice, old = cabinet.sizeOf(cell), n = ControlsCabinetBlockEntity.DEVICE_SCALES.length;
        int now = step > 0 ? (old + 1) % n : Math.max(0, old - 1);
        if(now == old)
            return;
        send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.SIZE_DEVICE, cell, now, 0));
        remember(() -> send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.SIZE_DEVICE, cell, old, 0)));
    }

    /** The whole face goes to the clipboard: every device's kind, cell, place, turn, size, label and colour, the lettering and the lines. */
    private void copyLayout() {
        var cabinet = cabinet();
        if(cabinet == null)
            return;
        var tag = new CompoundTag();
        var devices = new ListTag();
        for(int cell = 0; cell < cabinet.cells(); ++cell) {
            var device = cabinet.device(cell);
            if(device == null)
                continue;
            var c = new CompoundTag();
            c.putInt("Cell", cell);
            c.putInt("Kind", device.ordinal());
            c.putInt("X", half(cabinet.cellX(cell)));
            c.putInt("Y", half(cabinet.cellY(cell)));
            c.putInt("Rot", cabinet.rotationOf(cell));
            c.putInt("Size", cabinet.sizeOf(cell));
            c.putString("Label", cabinet.labelOf(cell));
            c.putInt("Color", cabinet.colorOf(cell));
            devices.add(c);
        }
        tag.put("Devices", devices);
        var texts = new ListTag();
        for(int i = 0; i < cabinet.textCount(); ++i) {
            var t = cabinet.text(i);
            var c = new CompoundTag();
            c.putInt("X", t.x());
            c.putInt("Y", t.y());
            c.putInt("C", t.color());
            c.putInt("S", t.size());
            c.putString("T", t.text());
            texts.add(c);
        }
        tag.put("Texts", texts);
        var mimic = new int[cabinet.mimicCount() * 5];
        for(int i = 0; i < cabinet.mimicCount(); ++i) {
            var l = cabinet.mimicLine(i);
            for(int k = 0; k < 4; ++k)
                mimic[i * 5 + k] = half(l[k]);
            mimic[i * 5 + 4] = cabinet.mimicColorIndex(i);
        }
        tag.putIntArray("Mimic", mimic);
        clipboard = tag;
        say(Component.translatable("powergrid.gui.layout.copied", devices.size(), texts.size(), cabinet.mimicCount()));
    }

    /** The clipboard is laid over this face; the server says what it could place. The undo history does not reach back past a paste. */
    private void pasteLayout() {
        if(clipboard == null) {
            say(Component.translatable("powergrid.gui.layout.nothing_copied"));
            return;
        }
        PacketDistributor.sendToServer(new ControlsLayoutPastePayload(pos, clipboard.copy()));
        undo.clear();
        refreshPaletteAt = System.currentTimeMillis() + 600;
        say(Component.translatable("powergrid.gui.layout.pasted"));
    }

    private void say(Component what) {
        notice = what;
        noticeUntil = System.currentTimeMillis() + 4000;
    }

    private void removeDevice(ControlsCabinetBlockEntity cabinet, int cell) {
        var device = cabinet.device(cell);
        if(device == null)
            return;
        double ox = cabinet.cellX(cell), oy = cabinet.cellY(cell);
        send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.REMOVE_DEVICE, cell, 0, 0));
        remember(() -> send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.PLACE_DEVICE, device.ordinal(), half(ox), half(oy))));
        if(selDevice == cell)
            selDevice = -1;
    }

    private void placeDevice(ControlsCabinetBlockEntity cabinet, PanelDevice device, double x, double y) {
        int cell = cabinet.freeCell();
        send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.PLACE_DEVICE, device.ordinal(), half(x), half(y)));
        if(cell >= 0)
            remember(() -> send(ControlsLayoutPayload.of(pos, ControlsLayoutPayload.REMOVE_DEVICE, cell, 0, 0)));
    }

    private void addLine(double x1, double y1, double x2, double y2) {
        int a = half(x1), b = half(y1), c = half(x2), d = half(y2), e = color;
        send(new ControlsLayoutPayload(pos, ControlsLayoutPayload.ADD_LINE, a, b, c, d, e, ""));
        remember(() -> send(new ControlsLayoutPayload(pos, ControlsLayoutPayload.REMOVE_LINE, a, b, c, d, 0, "")));
    }

    private void removeLine(ControlsCabinetBlockEntity cabinet, int i) {
        if(i < 0 || i >= cabinet.mimicCount())
            return;
        var l = cabinet.mimicLine(i);
        int colorIndex = cabinet.mimicColorIndex(i);
        int a = half(l[0]), b = half(l[1]), c = half(l[2]), d = half(l[3]);
        send(new ControlsLayoutPayload(pos, ControlsLayoutPayload.REMOVE_LINE, a, b, c, d, 0, ""));
        remember(() -> send(new ControlsLayoutPayload(pos, ControlsLayoutPayload.ADD_LINE, a, b, c, d, colorIndex, "")));
        if(selLine == i)
            selLine = -1;
    }

    // ------------------------------------------------------------------ edits on the plate (positions in 16ths here, eighths on the wire)

    private void addRail(double x1, double x2, double y) {
        var cabinet = cabinet();
        if(cabinet == null)
            return;
        int at = cabinet.railCount();
        send(ControlsPlatePayload.of(pos, ControlsPlatePayload.ADD_RAIL, eighths(x1), eighths(x2), eighths(y)));
        remember(() -> send(ControlsPlatePayload.of(pos, ControlsPlatePayload.REMOVE_RAIL, at, 0, 0)));
    }

    private void setRail(ControlsCabinetBlockEntity cabinet, int i, double x1, double x2, double y) {
        var old = cabinet.rail(i);
        send(new ControlsPlatePayload(pos, ControlsPlatePayload.MOVE_RAIL, i, eighths(x1), eighths(x2), eighths(y), 0));
        remember(() -> send(new ControlsPlatePayload(pos, ControlsPlatePayload.MOVE_RAIL, i, eighths(old[0]), eighths(old[1]), eighths(old[2]), 0)));
    }

    private void removeRail(ControlsCabinetBlockEntity cabinet, int i) {
        if(i < 0 || i >= cabinet.railCount())
            return;
        var old = cabinet.rail(i);
        send(ControlsPlatePayload.of(pos, ControlsPlatePayload.REMOVE_RAIL, i, 0, 0));
        remember(() -> send(ControlsPlatePayload.of(pos, ControlsPlatePayload.ADD_RAIL, eighths(old[0]), eighths(old[1]), eighths(old[2]))));
        if(selRail == i)
            selRail = -1;
    }

    private void addDuct(double x1, double y1, double x2, double y2) {
        var cabinet = cabinet();
        if(cabinet == null)
            return;
        int at = cabinet.ductCount();
        send(new ControlsPlatePayload(pos, ControlsPlatePayload.ADD_DUCT, eighths(x1), eighths(y1), eighths(x2), eighths(y2), 0));
        remember(() -> send(ControlsPlatePayload.of(pos, ControlsPlatePayload.REMOVE_DUCT, at, 0, 0)));
    }

    private void setDuct(ControlsCabinetBlockEntity cabinet, int i, double x1, double y1, double x2, double y2) {
        var old = cabinet.duct(i);
        send(new ControlsPlatePayload(pos, ControlsPlatePayload.MOVE_DUCT, i, eighths(x1), eighths(y1), eighths(x2), eighths(y2)));
        remember(() -> send(new ControlsPlatePayload(pos, ControlsPlatePayload.MOVE_DUCT, i, eighths(old[0]), eighths(old[1]), eighths(old[2]), eighths(old[3]))));
    }

    private void removeDuct(ControlsCabinetBlockEntity cabinet, int i) {
        if(i < 0 || i >= cabinet.ductCount())
            return;
        var old = cabinet.duct(i);
        send(ControlsPlatePayload.of(pos, ControlsPlatePayload.REMOVE_DUCT, i, 0, 0));
        remember(() -> send(new ControlsPlatePayload(pos, ControlsPlatePayload.ADD_DUCT, eighths(old[0]), eighths(old[1]), eighths(old[2]), eighths(old[3]), 0)));
        if(selDuct == i)
            selDuct = -1;
    }

    private void moveModule(ControlsCabinetBlockEntity cabinet, int slot, double cx, double foot) {
        double ox = cabinet.moduleX(slot), oy = cabinet.moduleY(slot);
        send(ControlsPlatePayload.of(pos, ControlsPlatePayload.MOVE_MODULE, slot, eighths(cx), eighths(foot)));
        remember(() -> send(ControlsPlatePayload.of(pos, ControlsPlatePayload.MOVE_MODULE, slot, eighths(ox), eighths(oy))));
    }

    /** The slot the cabinet will give the next module of that kind, as it picks them: the first free one, a drive needing a free one beside it on its row. */
    private static int predictedSlot(ControlsCabinetBlockEntity cabinet, ControlModule module) {
        for(int slot = 0; slot < cabinet.slots(); ++slot) {
            if(cabinet.module(slot) != null || cabinet.isTail(slot))
                continue;
            if(module.width() == 1)
                return slot;
            if(slot % ControlsCabinetBlock.RAIL_COLS < ControlsCabinetBlock.RAIL_COLS - 1 && slot + 1 < cabinet.slots() && cabinet.module(slot + 1) == null)
                return slot;
        }
        return -1;
    }

    private void placeModule(ControlsCabinetBlockEntity cabinet, ControlModule module, double cx, double foot) {
        int slot = predictedSlot(cabinet, module);
        send(ControlsPlatePayload.of(pos, ControlsPlatePayload.PLACE_MODULE, module.ordinal(), eighths(cx), eighths(foot)));
        if(slot >= 0)
            remember(() -> send(ControlsPlatePayload.of(pos, ControlsPlatePayload.REMOVE_MODULE, slot, 0, 0)));
    }

    private void removeModule(ControlsCabinetBlockEntity cabinet, int slot) {
        var module = cabinet.module(slot);
        if(module == null)
            return;
        double ox = cabinet.moduleX(slot), oy = cabinet.moduleY(slot);
        send(ControlsPlatePayload.of(pos, ControlsPlatePayload.REMOVE_MODULE, slot, 0, 0));
        remember(() -> send(ControlsPlatePayload.of(pos, ControlsPlatePayload.PLACE_MODULE, module.ordinal(), eighths(ox), eighths(oy))));
        if(selModule == slot)
            selModule = -1;
    }

    /**
     * A module let go over the plate: onto the rail under the pointer, centred at {@code cx} to the
     * snap and kept within the rail's ends; {@code slot} is the module moved, or -1 with
     * {@code module} the kind fitted fresh from the palette.
     */
    private void dropModule(ControlsCabinetBlockEntity cabinet, int slot, @Nullable ControlModule module, double cx, double y) {
        var kind = slot >= 0 ? cabinet.module(slot) : module;
        if(kind == null)
            return;
        int r = cabinet.railFor(cx, y);
        if(r < 0) {
            say(Component.translatable("powergrid.gui.layout.needs_rail"));
            return;
        }
        var rail = cabinet.rail(r);
        double w = PlateLayout.moduleW(kind.width());
        cx = Math.max(rail[0] + w / 2, Math.min(rail[1] - w / 2, cx));
        double foot = rail[2] - PlateLayout.RAIL_DROP;
        if(slot >= 0)
            moveModule(cabinet, slot, cx, foot);
        else
            placeModule(cabinet, kind, cx, foot);
    }

    // ------------------------------------------------------------------ hit testing, in 16ths

    private int deviceAt(ControlsCabinetBlockEntity cabinet, double x, double y) {
        return cabinet.cellAt(x, y);
    }

    private int textAt(ControlsCabinetBlockEntity cabinet, double x, double y) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for(int i = 0; i < cabinet.textCount(); ++i) {
            var t = cabinet.text(i);
            double w = textWidth(t), h = 9 * TEXT_SCALES[t.size()] * 16;
            double dx = Math.abs(cabinet.textX(i) - x), dy = Math.abs(cabinet.textY(i) - y);
            if(dx > w / 2 + 0.4 || dy > h / 2 + 0.4)
                continue;
            double d = dx * dx + dy * dy;
            if(d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private double textWidth(ControlsCabinetBlockEntity.PlateText t) {
        return font.width(t.text()) * TEXT_SCALES[t.size()] * 16;
    }

    private int lineAt(ControlsCabinetBlockEntity cabinet, double x, double y, double reach) {
        int best = -1;
        double bestD = reach;
        for(int i = 0; i < cabinet.mimicCount(); ++i) {
            var l = cabinet.mimicLine(i);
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

    private int paletteRowAt(double gx, double gy) {
        if(!onPalette(gx, gy) || gy < paletteY + 12)
            return -1;
        int row = paletteScroll + (int) ((gy - paletteY - 12) / PALETTE_ROW);
        return row >= 0 && row < palette.size() && row < paletteScroll + visibleRows() ? row : -1;
    }

    /** Whether a duct runs across (true) or up and down. */
    private static boolean across(double[] d) {
        return d[2] - d[0] >= d[3] - d[1];
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if(super.mouseClicked(mouseX, mouseY, button))
            return true;
        var cabinet = cabinet();
        if(cabinet == null)
            return false;
        if(editing) {
            // A click anywhere but the editor's own widgets ends the edit.
            finishText();
            return true;
        }
        if(tab == Tab.PLATE)
            return plateClicked(cabinet, mouseX, mouseY, button);
        if(button == 0) {
            int row = paletteRowAt(mouseX, mouseY);
            if(row >= 0) {
                var device = palette.get(row).device;
                drag = new Drag(DragKind.NEW_DEVICE, -1, device, null, 0, 0, 0, faceXAt(mouseX), faceYAt(mouseY));
                return true;
            }
            if(!onFace(mouseX, mouseY))
                return false;
            double x = faceXAt(mouseX), y = faceYAt(mouseY);
            switch(tool) {
                case SELECT -> {
                    int cell = deviceAt(cabinet, x, y);
                    if(cell >= 0) {
                        select(cell, -1, -1);
                        drag = new Drag(DragKind.DEVICE, cell, x - cabinet.cellX(cell), y - cabinet.cellY(cell), x, y);
                        return true;
                    }
                    int text = textAt(cabinet, x, y);
                    if(text >= 0) {
                        select(-1, text, -1);
                        drag = new Drag(DragKind.TEXT, text, x - cabinet.textX(text), y - cabinet.textY(text), x, y);
                        return true;
                    }
                    int line = lineAt(cabinet, x, y, 0.7);
                    select(-1, -1, line);
                }
                case LINE -> drag = new Drag(DragKind.LINE, -1, snap(x), snap(y), snap(x), snap(y));
                case TEXT -> openEditor(-1, snap(x), snap(y));
                default -> {}
            }
            return true;
        }
        if(button == 1 && onFace(mouseX, mouseY)) {
            double x = faceXAt(mouseX), y = faceYAt(mouseY);
            int text = textAt(cabinet, x, y);
            if(text >= 0) {
                select(-1, text, -1);
                openEditor(text, cabinet.textX(text), cabinet.textY(text));
                return true;
            }
            int line = lineAt(cabinet, x, y, 0.7);
            if(line >= 0) {
                removeLine(cabinet, line);
                return true;
            }
            int cell = deviceAt(cabinet, x, y);
            if(cell >= 0) {
                select(cell, -1, -1);
                return true;
            }
            select(-1, -1, -1);
            return true;
        }
        return false;
    }

    /** A press on the Plate tab: a module from the palette, an end of the selected rail or duct, a module, a rail, a duct, or the start of a new rail or duct. */
    private boolean plateClicked(ControlsCabinetBlockEntity cabinet, double mouseX, double mouseY, int button) {
        if(button == 0) {
            int row = paletteRowAt(mouseX, mouseY);
            if(row >= 0) {
                drag = new Drag(DragKind.NEW_MODULE, -1, null, palette.get(row).module, 0, 0, 0, faceXAt(mouseX), faceYAt(mouseY));
                return true;
            }
        }
        if(!onFace(mouseX, mouseY))
            return false;
        double x = faceXAt(mouseX), y = faceYAt(mouseY);
        if(button == 1) {
            selectPlate(cabinet.moduleAt(x, y), cabinet.railAt(x, y), cabinet.ductAt(x, y));
            return true;
        }
        if(button != 0)
            return false;
        switch(tool) {
            case SELECT -> {
                if(selRail >= 0 && selRail < cabinet.railCount()) {
                    var r = cabinet.rail(selRail);
                    if(Math.abs(y - r[2]) < HANDLE + 0.2) {
                        for(int end = 0; end < 2; ++end) {
                            if(Math.abs(x - r[end]) < HANDLE) {
                                drag = new Drag(DragKind.RAIL_END, selRail, null, null, end, 0, 0, x, y);
                                return true;
                            }
                        }
                    }
                }
                if(selDuct >= 0 && selDuct < cabinet.ductCount()) {
                    var d = cabinet.duct(selDuct);
                    boolean along = across(d);
                    double mid = along ? (d[1] + d[3]) / 2 : (d[0] + d[2]) / 2;
                    if(Math.abs((along ? y : x) - mid) < HANDLE + 0.2) {
                        for(int end = 0; end < 2; ++end) {
                            double at = along ? d[end * 2] : d[end * 2 + 1];
                            if(Math.abs((along ? x : y) - at) < HANDLE) {
                                drag = new Drag(DragKind.DUCT_END, selDuct, null, null, end, 0, 0, x, y);
                                return true;
                            }
                        }
                    }
                }
                int slot = cabinet.moduleAt(x, y);
                if(slot >= 0) {
                    selectPlate(slot, -1, -1);
                    drag = new Drag(DragKind.MODULE, slot, x - cabinet.moduleX(slot), y - cabinet.moduleY(slot), x, y);
                    return true;
                }
                int r = cabinet.railAt(x, y);
                if(r >= 0) {
                    selectPlate(-1, r, -1);
                    var rail = cabinet.rail(r);
                    drag = new Drag(DragKind.RAIL, r, x - rail[0], y - rail[2], x, y);
                    return true;
                }
                int d = cabinet.ductAt(x, y);
                if(d >= 0) {
                    selectPlate(-1, -1, d);
                    var duct = cabinet.duct(d);
                    // Held by its first corner along its run and its centre line across it, so the centre line stays on the snap.
                    drag = across(duct) ? new Drag(DragKind.DUCT, d, x - duct[0], y - (duct[1] + duct[3]) / 2, x, y)
                            : new Drag(DragKind.DUCT, d, x - (duct[0] + duct[2]) / 2, y - duct[1], x, y);
                    return true;
                }
                selectPlate(-1, -1, -1);
            }
            case RAIL -> drag = new Drag(DragKind.NEW_RAIL, -1, snap(x), snap(y), snap(x), snap(y));
            case DUCT -> drag = new Drag(DragKind.NEW_DUCT, -1, snap(x), snap(y), snap(x), snap(y));
            default -> {}
        }
        return true;
    }

    private void select(int device, int text, int line) {
        selDevice = device;
        selText = text;
        selLine = line;
    }

    private void selectPlate(int module, int rail, int duct) {
        selModule = module;
        selRail = rail;
        selDuct = duct;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if(drag != null) {
            drag.x = faceXAt(mouseX);
            drag.y = faceYAt(mouseY);
            drag.moved = true;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if(onPalette(mouseX, mouseY)) {
            int max = Math.max(0, palette.size() - visibleRows());
            paletteScroll = Math.max(0, Math.min(max, paletteScroll - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        var d = drag;
        if(d == null)
            return super.mouseReleased(mouseX, mouseY, button);
        drag = null;
        var cabinet = cabinet();
        if(cabinet == null)
            return true;
        boolean inside = onFace(mouseX, mouseY);
        switch(d.kind) {
            case DEVICE -> {
                if(!inside && d.moved && farOff(mouseX, mouseY))
                    removeDevice(cabinet, d.index);
                else if(d.moved)
                    moveDevice(cabinet, d.index, snap(d.x - d.offX), snap(d.y - d.offY));
            }
            case TEXT -> {
                if(d.moved)
                    moveText(cabinet, d.index, snap(d.x - d.offX), snap(d.y - d.offY));
            }
            case NEW_DEVICE -> {
                if(inside && d.device != null) {
                    placeDevice(cabinet, d.device, snap(d.x), snap(d.y));
                    refreshPalette();
                }
            }
            case LINE -> {
                double x2 = snap(d.x), y2 = snap(d.y);
                if(Math.abs(x2 - d.offX) >= 0.5 || Math.abs(y2 - d.offY) >= 0.5)
                    addLine(d.offX, d.offY, x2, y2);
            }
            case MODULE -> {
                if(!inside && d.moved && farOff(mouseX, mouseY))
                    removeModule(cabinet, d.index);
                else if(d.moved)
                    dropModule(cabinet, d.index, null, snap(d.x - d.offX), d.y - d.offY + PlateLayout.MODULE_H / 2);
            }
            case NEW_MODULE -> {
                if(inside && d.module != null) {
                    dropModule(cabinet, -1, d.module, snap(d.x), d.y);
                    refreshPalette();
                }
            }
            case RAIL -> {
                if(d.moved && d.index < cabinet.railCount()) {
                    var r = draggedRail(cabinet.rail(d.index), d);
                    setRail(cabinet, d.index, r[0], r[1], r[2]);
                }
            }
            case RAIL_END -> {
                if(d.moved && d.index < cabinet.railCount()) {
                    var r = draggedRail(cabinet.rail(d.index), d);
                    setRail(cabinet, d.index, r[0], r[1], r[2]);
                }
            }
            case DUCT, DUCT_END -> {
                if(d.moved && d.index < cabinet.ductCount()) {
                    var duct = draggedDuct(cabinet.duct(d.index), d);
                    setDuct(cabinet, d.index, duct[0], duct[1], duct[2], duct[3]);
                }
            }
            case NEW_RAIL -> {
                double x1 = Math.min(d.offX, snap(d.x)), x2 = Math.max(d.offX, snap(d.x));
                if(x2 - x1 >= PlateLayout.MIN_LEN)
                    addRail(x1, x2, d.offY);
            }
            case NEW_DUCT -> {
                var rect = newDuct(d);
                if(rect != null)
                    addDuct(rect[0], rect[1], rect[2], rect[3]);
            }
        }
        return true;
    }

    /** The duct a press-and-drag lays: along whichever way the pointer went further, a duct's width across, or null for one too short. */
    private double[] newDuct(Drag d) {
        double ex = snap(d.x), ey = snap(d.y), w = PlateLayout.DUCT_W;
        if(Math.abs(ex - d.offX) >= Math.abs(ey - d.offY)) {
            double x1 = Math.min(d.offX, ex), x2 = Math.max(d.offX, ex);
            return x2 - x1 < PlateLayout.MIN_LEN ? null : new double[] {x1, d.offY - w / 2, x2, d.offY + w / 2};
        }
        double y1 = Math.min(d.offY, ey), y2 = Math.max(d.offY, ey);
        return y2 - y1 < PlateLayout.MIN_LEN ? null : new double[] {d.offX - w / 2, y1, d.offX + w / 2, y2};
    }

    /** Where a rail being dragged, whole or by an end, would lie now. */
    private double[] draggedRail(double[] r, Drag d) {
        if(d.kind == DragKind.RAIL) {
            double x1 = snap(d.x - d.offX);
            return new double[] {x1, x1 + r[1] - r[0], snap(d.y - d.offY)};
        }
        double x = snap(d.x);
        return d.end == 0 ? new double[] {Math.min(x, r[1] - PlateLayout.MIN_LEN), r[1], r[2]} : new double[] {r[0], Math.max(x, r[0] + PlateLayout.MIN_LEN), r[2]};
    }

    /** Where a duct being dragged, whole or by an end, would lie now. */
    private double[] draggedDuct(double[] duct, Drag d) {
        double w = PlateLayout.DUCT_W;
        boolean along = across(duct);
        if(d.kind == DragKind.DUCT) {
            if(along) {
                double x1 = snap(d.x - d.offX), cy = snap(d.y - d.offY);
                return new double[] {x1, cy - w / 2, x1 + duct[2] - duct[0], cy + w / 2};
            }
            double cx = snap(d.x - d.offX), y1 = snap(d.y - d.offY);
            return new double[] {cx - w / 2, y1, cx + w / 2, y1 + duct[3] - duct[1]};
        }
        if(along) {
            double x = snap(d.x);
            return d.end == 0 ? new double[] {Math.min(x, duct[2] - PlateLayout.MIN_LEN), duct[1], duct[2], duct[3]}
                    : new double[] {duct[0], duct[1], Math.max(x, duct[0] + PlateLayout.MIN_LEN), duct[3]};
        }
        double y = snap(d.y);
        return d.end == 0 ? new double[] {duct[0], Math.min(y, duct[3] - PlateLayout.MIN_LEN), duct[2], duct[3]}
                : new double[] {duct[0], duct[1], duct[2], Math.max(y, duct[1] + PlateLayout.MIN_LEN)};
    }

    /** Dropped well clear of the face, not just over its frame. */
    private boolean farOff(double gx, double gy) {
        return gx < faceX - 12 || gx >= faceX + faceW + 12 || gy < faceY - 12 || gy >= faceY + faceH + 12;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if(editing) {
            if(keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                finishText();
                return true;
            }
            if(keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeEditor();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        var cabinet = cabinet();
        if(cabinet != null) {
            if(keyCode == GLFW.GLFW_KEY_Z && hasControlDown()) {
                undo();
                return true;
            }
            double step = snapWhole ? 1 : 0.5;
            double dx = keyCode == GLFW.GLFW_KEY_LEFT ? step : keyCode == GLFW.GLFW_KEY_RIGHT ? -step : 0;   // +x is the viewer's left
            double dy = keyCode == GLFW.GLFW_KEY_UP ? step : keyCode == GLFW.GLFW_KEY_DOWN ? -step : 0;
            if(tab == Tab.PLATE) {
                if(keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                    if(selModule >= 0)
                        removeModule(cabinet, selModule);
                    else if(selRail >= 0)
                        removeRail(cabinet, selRail);
                    else if(selDuct >= 0)
                        removeDuct(cabinet, selDuct);
                    return true;
                }
                if(dx != 0 || dy != 0) {
                    if(selModule >= 0 && cabinet.module(selModule) != null) {
                        if(dx != 0)
                            moveModule(cabinet, selModule, cabinet.moduleX(selModule) + dx, cabinet.moduleY(selModule));
                    } else if(selRail >= 0 && selRail < cabinet.railCount()) {
                        var r = cabinet.rail(selRail);
                        setRail(cabinet, selRail, r[0] + dx, r[1] + dx, r[2] + dy);
                    } else if(selDuct >= 0 && selDuct < cabinet.ductCount()) {
                        var d = cabinet.duct(selDuct);
                        setDuct(cabinet, selDuct, d[0] + dx, d[1] + dy, d[2] + dx, d[3] + dy);
                    }
                    return true;
                }
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
            if(keyCode == GLFW.GLFW_KEY_R) {
                rotateSelected();
                return true;
            }
            if(keyCode == GLFW.GLFW_KEY_EQUAL || keyCode == GLFW.GLFW_KEY_KP_ADD) {
                resizeSelected(1);
                return true;
            }
            if(keyCode == GLFW.GLFW_KEY_MINUS || keyCode == GLFW.GLFW_KEY_KP_SUBTRACT) {
                resizeSelected(-1);
                return true;
            }
            if(keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if(selDevice >= 0)
                    removeDevice(cabinet, selDevice);
                else if(selText >= 0)
                    removeText(selText);
                else if(selLine >= 0)
                    removeLine(cabinet, selLine);
                return true;
            }
            if(dx != 0 || dy != 0) {
                if(selDevice >= 0 && cabinet.device(selDevice) != null)
                    moveDevice(cabinet, selDevice, cabinet.cellX(selDevice) + dx, cabinet.cellY(selDevice) + dy);
                else if(selText >= 0 && selText < cabinet.textCount())
                    moveText(cabinet, selText, cabinet.textX(selText) + dx, cabinet.textY(selText) + dy);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var cabinet = cabinet();
        if(cabinet == null) {
            onClose();
            return;
        }
        if(refreshPaletteAt != 0 && System.currentTimeMillis() >= refreshPaletteAt) {
            refreshPaletteAt = 0;
            refreshPalette();
        }
        graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        graphics.renderOutline(panelX, panelY, panelW, panelH, PANEL_EDGE);
        graphics.drawString(font, title, panelX + PAD, panelY + PAD, 0xFFFFFF);
        var count = tab == Tab.FACE
                ? Component.translatable("powergrid.gui.layout.count", fitted(cabinet), cabinet.cells(), cabinet.textCount(), ControlsCabinetBlockEntity.MAX_TEXTS, cabinet.mimicCount(), ControlsCabinetBlockEntity.MAX_MIMIC)
                : Component.translatable("powergrid.gui.layout.plate_count", fittedModules(cabinet), cabinet.slots(), cabinet.railCount(), cabinet.ductCount());
        graphics.drawString(font, count, panelX + panelW - PAD - font.width(count), panelY + PAD, DIM);
        if(tab == Tab.FACE)
            drawFace(graphics, cabinet, mouseX, mouseY);
        else
            drawPlate(graphics, cabinet, mouseX, mouseY);
        drawPalette(graphics, mouseX, mouseY);
        graphics.drawString(font, status(cabinet, mouseX, mouseY), panelX + PAD, panelY + panelH - PAD - STATUS_H + 2, DIM);
        // The widgets go in front of the face's boxes, which sit well above the panel in depth.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popPose();
    }

    private static int fitted(ControlsCabinetBlockEntity cabinet) {
        int n = 0;
        for(int cell = 0; cell < cabinet.cells(); ++cell)
            if(cabinet.device(cell) != null)
                ++n;
        return n;
    }

    private static int fittedModules(ControlsCabinetBlockEntity cabinet) {
        int n = 0;
        for(int slot = 0; slot < cabinet.slots(); ++slot)
            if(cabinet.module(slot) != null)
                ++n;
        return n;
    }

    /** The faint pixel grid and the seams between blocks, for lining things up. */
    private void drawGrid(GuiGraphics graphics) {
        for(int x = (int) Math.ceil(minX); x <= maxX; ++x) {
            int gx = (int) Math.round(guiX(x));
            graphics.fill(gx, faceY, gx + 1, faceY + faceH, x % 16 == 0 ? SEAM : GRID);
        }
        for(int y = (int) Math.ceil(minY); y <= maxY; ++y) {
            int gy = (int) Math.round(guiY(y));
            graphics.fill(faceX, gy, faceX + faceW, gy + 1, y % 16 == 0 ? SEAM : GRID);
        }
    }

    private void drawFace(GuiGraphics graphics, ControlsCabinetBlockEntity cabinet, int mouseX, int mouseY) {
        graphics.fill(faceX - 2, faceY - 2, faceX + faceW + 2, faceY + faceH + 2, PLATE_EDGE);
        // The door's paint, a block of texture to a block of face, then its trim stripe.
        var paint = DeviceDraw.sprite(DeviceDraw.PAINT);
        int tile = Math.max(1, (int) Math.round(16 * scale));
        graphics.enableScissor(faceX, faceY, faceX + faceW, faceY + faceH);
        for(int gy = faceY; gy < faceY + faceH; gy += tile)
            for(int gx = faceX; gx < faceX + faceW; gx += tile)
                graphics.blit(gx, gy, 0, tile, tile, paint);
        graphics.disableScissor();
        int inset = (int) Math.round(STRIPE_INSET * scale), width = Math.max(1, (int) Math.round(STRIPE_W * scale));
        int sx1 = faceX + inset, sy1 = faceY + inset, sx2 = faceX + faceW - inset, sy2 = faceY + faceH - inset;
        graphics.fill(sx1, sy1, sx2, sy1 + width, STRIPE);
        graphics.fill(sx1, sy2 - width, sx2, sy2, STRIPE);
        graphics.fill(sx1, sy1, sx1 + width, sy2, STRIPE);
        graphics.fill(sx2 - width, sy1, sx2, sy2, STRIPE);
        drawGrid(graphics);
        // The face's own drawing, with the renderer's own routines under a pose that maps the north frame onto the screen.
        var ms = graphics.pose();
        var buffer = graphics.bufferSource();
        int light = LightTexture.FULL_BRIGHT;
        Lighting.setupForFlatItems();
        DeviceDraw.beginGui();
        ms.pushPose();
        ms.translate(faceX + maxX * scale, faceY + maxY * scale, 300);
        ms.scale((float) (-16 * scale), (float) (-16 * scale), (float) (-16 * scale));
        for(int i = 0; i < cabinet.mimicCount(); ++i) {
            var l = cabinet.mimicLine(i);
            DeviceDraw.line(ms, buffer, light, l[0], l[1], l[2], l[3], DOOR - 0.1, 0.35, cabinet.mimicColor(i));
            if(i == selLine)
                DeviceDraw.line(ms, buffer, light, l[0], l[1], l[2], l[3], DOOR - 0.02, 0.7, 0xF0B020);   // behind the line, a halo
        }
        var d = drag;
        if(d != null && d.kind == DragKind.LINE) {
            double x2 = snap(d.x), y2 = snap(d.y);
            DeviceDraw.line(ms, buffer, light, d.offX, d.offY, x2, y2, DOOR - 0.3, 0.35, MimicMarkerItem.COLORS[color]);
        }
        for(int i = 0; i < cabinet.textCount(); ++i) {
            var t = cabinet.text(i);
            double x = cabinet.textX(i), y = cabinet.textY(i);
            if(d != null && d.kind == DragKind.TEXT && d.index == i) {
                x = snap(d.x - d.offX);
                y = snap(d.y - d.offY);
            }
            if(i == selText) {
                double w = textWidth(t) / 2 + 0.4, h = 9 * TEXT_SCALES[t.size()] * 8 + 0.4;
                DeviceDraw.frame(ms, buffer, light, x - w, y - h, x + w, y + h, DOOR - 0.2, 0.15, ACCENT & 0xFFFFFF);
            }
            DeviceDraw.text(ms, buffer, light, t.text(), x, y, DOOR - 0.25, TEXT_SCALES[t.size()], cabinet.textRgb(i), false, 0.5);
        }
        for(int cell = 0; cell < cabinet.cells(); ++cell) {
            var device = cabinet.device(cell);
            if(device == null)
                continue;
            double x = cabinet.cellX(cell), y = cabinet.cellY(cell), s = cabinet.scaleOf(cell);
            if(d != null && d.kind == DragKind.DEVICE && d.index == cell) {
                x = snap(d.x - d.offX);
                y = snap(d.y - d.offY);
            }
            if(cell == selDevice)
                DeviceDraw.frame(ms, buffer, light, x - 1.7 * s, y - 1.7 * s, x + 1.7 * s, y + 1.7 * s, DOOR - 0.15, 0.2, ACCENT & 0xFFFFFF);
            DeviceDraw.device(ms, buffer, light, device, cabinet.deviceState(cell), cabinet.configOf(cell), cabinet.colorOf(cell), cabinet.isPowered(), cabinet.backlitState(cell), cabinet.labelOf(cell),
                    ControlsCabinetBlock.CELL_W, x, y, DOOR, cabinet.rotationOf(cell), s);
        }
        if(d != null && d.kind == DragKind.NEW_DEVICE && d.device != null && onFace(mouseX, mouseY))
            DeviceDraw.device(ms, buffer, light, d.device, 0, ControlsCabinetBlockEntity.defaultConfig(d.device), 0, false, -1, "", ControlsCabinetBlock.CELL_W, snap(d.x), snap(d.y), DOOR);
        ms.popPose();
        graphics.flush();
        DeviceDraw.endGui();
        Lighting.setupFor3DItems();
    }

    /**
     * The mounting plate behind the door: the walls dark, the orange plate of each section, and
     * on it the ducts, the rails and the modules as the renderer draws them, with the selection
     * framed in the accent colour and whatever is being dragged shown where it would land.
     */
    private void drawPlate(GuiGraphics graphics, ControlsCabinetBlockEntity cabinet, int mouseX, int mouseY) {
        graphics.fill(faceX - 2, faceY - 2, faceX + faceW + 2, faceY + faceH + 2, PLATE_EDGE);
        graphics.fill(faceX, faceY, faceX + faceW, faceY + faceH, WALL);
        var plate = DeviceDraw.sprite(PLATE);
        int tile = Math.max(1, (int) Math.round(16 * scale));
        for(int s = 0; s < cabinet.sections(); ++s) {
            var off = sectionOffset(s);
            int gx1 = (int) Math.round(guiX(PlateLayout.INNER_X2 + off.x)), gx2 = (int) Math.round(guiX(PlateLayout.INNER_X1 + off.x));
            int gy1 = (int) Math.round(guiY(PlateLayout.INNER_Y2 + off.y)), gy2 = (int) Math.round(guiY(PlateLayout.INNER_Y1 + off.y));
            graphics.enableScissor(gx1, gy1, gx2, gy2);
            int ox = (int) Math.round(guiX(16 + off.x)), oy = (int) Math.round(guiY(16 + off.y));
            for(int gy = oy; gy < gy2; gy += tile)
                for(int gx = ox; gx < gx2; gx += tile)
                    graphics.blit(gx, gy, 0, tile, tile, plate);
            graphics.disableScissor();
        }
        drawGrid(graphics);
        var ms = graphics.pose();
        var buffer = graphics.bufferSource();
        int light = LightTexture.FULL_BRIGHT;
        Lighting.setupForFlatItems();
        DeviceDraw.beginGui();
        ms.pushPose();
        // Depth runs the other way from the face: the plate at 15 sits at the back, the modules' fronts nearest the viewer.
        ms.translate(faceX + maxX * scale, faceY + maxY * scale, 300 + 15.2 * scale);
        ms.scale((float) (-16 * scale), (float) (-16 * scale), (float) (-16 * scale));
        var d = drag;
        int accent = ACCENT & 0xFFFFFF;
        for(int i = 0; i < cabinet.ductCount(); ++i) {
            var duct = cabinet.duct(i);
            if(d != null && d.moved && d.index == i && (d.kind == DragKind.DUCT || d.kind == DragKind.DUCT_END))
                duct = draggedDuct(duct, d);
            ControlsCabinetRenderer.duct(ms, buffer, light, duct[0], duct[1], duct[2], duct[3], false);
            if(i == selDuct) {
                DeviceDraw.frame(ms, buffer, light, duct[0] - 0.2, duct[1] - 0.2, duct[2] + 0.2, duct[3] + 0.2, ControlsCabinetRenderer.DUCT_Z1 - 0.25, 0.15, accent);
                handles(ms, buffer, light, duct, across(duct), ControlsCabinetRenderer.DUCT_Z1 - 0.3);
            }
        }
        for(int i = 0; i < cabinet.railCount(); ++i) {
            var rail = cabinet.rail(i);
            if(d != null && d.moved && d.index == i && (d.kind == DragKind.RAIL || d.kind == DragKind.RAIL_END))
                rail = draggedRail(rail, d);
            ControlsCabinetRenderer.rail(ms, buffer, light, rail[0], rail[1], rail[2]);
            if(i == selRail) {
                var rect = new double[] {rail[0], rail[2] - PlateLayout.RAIL_H / 2, rail[1], rail[2] + PlateLayout.RAIL_H / 2};
                DeviceDraw.frame(ms, buffer, light, rect[0] - 0.2, rect[1] - 0.2, rect[2] + 0.2, rect[3] + 0.2, ControlsCabinetRenderer.RAIL_Z1 - 0.25, 0.15, accent);
                handles(ms, buffer, light, rect, true, ControlsCabinetRenderer.RAIL_Z1 - 0.3);
            }
        }
        for(int slot = 0; slot < cabinet.slots(); ++slot) {
            var box = cabinet.moduleBox(slot);
            if(box == null)
                continue;
            if(d != null && d.moved && d.kind == DragKind.MODULE && d.index == slot) {
                double w = box[2] - box[0], cx = snap(d.x - d.offX), foot = d.y - d.offY;
                int r = cabinet.railFor(cx, foot + PlateLayout.MODULE_H / 2);
                if(r >= 0)
                    foot = cabinet.rail(r)[2] - PlateLayout.RAIL_DROP;
                box = new double[] {cx - w / 2, foot, cx + w / 2, foot + PlateLayout.MODULE_H};
            }
            if(slot == selModule)
                DeviceDraw.frame(ms, buffer, light, box[0] - 0.25, box[1] - 0.25, box[2] + 0.25, box[3] + 0.25, ControlsCabinetRenderer.MODULE_Z1 - 0.3, 0.2, accent);
            ControlsCabinetRenderer.module(cabinet, slot, ms, buffer, light, box[0], box[1], box[2], box[3]);
        }
        // The wiring as the cabinet shows it, the ducts open so the runs inside are in view.
        CabinetWiring.draw(ms, buffer, light, CabinetWiring.of(cabinet).interior);
        if(d != null && onFace(mouseX, mouseY)) {
            switch(d.kind) {
                case NEW_MODULE -> {
                    if(d.module != null) {
                        double w = PlateLayout.moduleW(d.module.width()), cx = snap(d.x), foot = d.y - PlateLayout.MODULE_H / 2;
                        int r = cabinet.railFor(cx, d.y);
                        if(r >= 0)
                            foot = cabinet.rail(r)[2] - PlateLayout.RAIL_DROP;
                        DeviceDraw.box(ms, buffer, light, cx - w / 2, foot, ControlsCabinetRenderer.MODULE_Z1, cx + w / 2, foot + PlateLayout.MODULE_H, ControlsCabinetRenderer.MODULE_Z2, 0xC8CAC6);
                        DeviceDraw.face(ms, buffer, light, cx - w / 2, foot, cx + w / 2, foot + PlateLayout.MODULE_H, ControlsCabinetRenderer.MODULE_Z1 - 0.01, ControlsCabinetRenderer.face(d.module));
                    }
                }
                case NEW_RAIL -> {
                    double x1 = Math.min(d.offX, snap(d.x)), x2 = Math.max(d.offX, snap(d.x));
                    if(x2 > x1)
                        ControlsCabinetRenderer.rail(ms, buffer, light, x1, x2, d.offY);
                }
                case NEW_DUCT -> {
                    var rect = newDuct(d);
                    if(rect != null)
                        ControlsCabinetRenderer.duct(ms, buffer, light, rect[0], rect[1], rect[2], rect[3], false);
                }
                default -> {}
            }
        }
        ms.popPose();
        graphics.flush();
        DeviceDraw.endGui();
        Lighting.setupFor3DItems();
    }

    /** The grab handles at a rail's or a duct's ends: small accent blocks the pointer takes hold of to stretch it. */
    private static void handles(PoseStack ms, MultiBufferSource buffer, int light, double[] rect, boolean along, double z) {
        int accent = ACCENT & 0xFFFFFF;
        if(along) {
            double cy = (rect[1] + rect[3]) / 2;
            DeviceDraw.box(ms, buffer, light, rect[0] - 0.35, cy - 0.45, z - 0.1, rect[0] + 0.15, cy + 0.45, z, accent);
            DeviceDraw.box(ms, buffer, light, rect[2] - 0.15, cy - 0.45, z - 0.1, rect[2] + 0.35, cy + 0.45, z, accent);
        } else {
            double cx = (rect[0] + rect[2]) / 2;
            DeviceDraw.box(ms, buffer, light, cx - 0.45, rect[1] - 0.35, z - 0.1, cx + 0.45, rect[1] + 0.15, z, accent);
            DeviceDraw.box(ms, buffer, light, cx - 0.45, rect[3] - 0.15, z - 0.1, cx + 0.45, rect[3] + 0.35, z, accent);
        }
    }

    private void drawPalette(GuiGraphics graphics, int mouseX, int mouseY) {
        boolean face = tab == Tab.FACE;
        graphics.fill(paletteX, paletteY, paletteX + PALETTE_W, paletteY + paletteH, 0xFF2A2A30);
        graphics.renderOutline(paletteX, paletteY, PALETTE_W, paletteH, PANEL_EDGE);
        graphics.drawString(font, Component.translatable(face ? "powergrid.gui.layout.palette" : "powergrid.gui.layout.palette_modules"), paletteX + 4, paletteY + 2, DIM);
        if(palette.isEmpty()) {
            int y = paletteY + 16;
            for(var line : font.split(Component.translatable(face ? "powergrid.gui.layout.palette_empty" : "powergrid.gui.layout.palette_modules_empty"), PALETTE_W - 8)) {
                graphics.drawString(font, line, paletteX + 4, y, DIM);
                y += 10;
            }
            return;
        }
        int hover = paletteRowAt(mouseX, mouseY), rows = visibleRows();
        boolean scrolls = palette.size() > rows;
        int textW = PALETTE_W - 46 - (scrolls ? 4 : 0);
        var ms = graphics.pose();
        var buffer = graphics.bufferSource();
        if(face) {
            Lighting.setupForFlatItems();
            DeviceDraw.beginGui();
        }
        for(int row = paletteScroll; row < Math.min(palette.size(), paletteScroll + rows); ++row) {
            int y = paletteY + 12 + (row - paletteScroll) * PALETTE_ROW;
            var entry = palette.get(row);
            if(row == hover)
                graphics.fill(paletteX + 1, y, paletteX + PALETTE_W - 1, y + PALETTE_ROW, 0x40FFFFFF);
            if(entry.device != null) {
                ms.pushPose();
                ms.translate(paletteX + 11, y + PALETTE_ROW / 2.0, 300);
                float s = 4.5f;
                ms.scale(-16 * s, -16 * s, -16 * s);
                DeviceDraw.device(ms, buffer, LightTexture.FULL_BRIGHT, entry.device, 0, ControlsCabinetBlockEntity.defaultConfig(entry.device), 0, false, -1, "", ControlsCabinetBlock.CELL_W, 0, 0, 1);
                ms.popPose();
                graphics.flush();
            } else if(entry.module != null) {
                graphics.renderItem(ModItems.CONTROL_MODULES.get(entry.module).asStack(), paletteX + 3, y + 2);
            }
            var shown = font.plainSubstrByWidth(paletteName(entry).getString(), textW);
            graphics.drawString(font, shown, paletteX + 22, y + 6, TEXT);
            var n = "x" + entry.count;
            graphics.drawString(font, n, paletteX + PALETTE_W - 4 - (scrolls ? 4 : 0) - font.width(n), y + 6, DIM);
        }
        if(face) {
            DeviceDraw.endGui();
            Lighting.setupFor3DItems();
        }
        if(scrolls) {
            // A scrollbar down the right edge: the thumb as long a part of the track as the rows shown are of the list.
            int trackY = paletteY + 12, trackH = paletteH - 14, barX = paletteX + PALETTE_W - 4;
            graphics.fill(barX, trackY, barX + 2, trackY + trackH, 0xFF18181C);
            int thumbH = Math.max(6, trackH * rows / palette.size());
            int thumbY = trackY + (trackH - thumbH) * paletteScroll / Math.max(1, palette.size() - rows);
            graphics.fill(barX, thumbY, barX + 2, thumbY + thumbH, DIM);
        }
    }

    private Component status(ControlsCabinetBlockEntity cabinet, int mouseX, int mouseY) {
        if(notice != null && System.currentTimeMillis() < noticeUntil)
            return notice;
        if(editing)
            return Component.translatable("powergrid.gui.layout.hint_text");
        if(drag != null) {
            return Component.translatable(switch(drag.kind) {
                case DEVICE -> "powergrid.gui.layout.hint_drag_device";
                case LINE -> "powergrid.gui.layout.hint_drag_line";
                case MODULE, NEW_MODULE -> "powergrid.gui.layout.hint_drag_module";
                case RAIL, RAIL_END, NEW_RAIL -> "powergrid.gui.layout.hint_drag_rail";
                case DUCT, DUCT_END, NEW_DUCT -> "powergrid.gui.layout.hint_drag_duct";
                default -> "powergrid.gui.layout.hint_drag";
            });
        }
        if(onFace(mouseX, mouseY)) {
            double x = faceXAt(mouseX), y = faceYAt(mouseY);
            if(tab == Tab.PLATE) {
                int slot = cabinet.moduleAt(x, y);
                if(slot >= 0 && cabinet.module(slot) != null)
                    return Component.translatable("powergrid.gui.layout.over_module", slot + 1, moduleName(cabinet.module(slot)),
                            String.format("%.1f", cabinet.moduleX(slot)), String.format("%.1f", cabinet.moduleY(slot) + PlateLayout.RAIL_DROP));
                int r = cabinet.railAt(x, y);
                if(r >= 0) {
                    var rail = cabinet.rail(r);
                    return Component.translatable("powergrid.gui.layout.over_rail", String.format("%.1f", rail[0]), String.format("%.1f", rail[1]), String.format("%.1f", rail[2]));
                }
                int d = cabinet.ductAt(x, y);
                if(d >= 0) {
                    var duct = cabinet.duct(d);
                    return Component.translatable("powergrid.gui.layout.over_duct", String.format("%.1f", duct[0]), String.format("%.1f", duct[1]), String.format("%.1f", duct[2]), String.format("%.1f", duct[3]));
                }
                var key = switch(tool) {
                    case RAIL -> "powergrid.gui.layout.hint_tool_rail";
                    case DUCT -> "powergrid.gui.layout.hint_tool_duct";
                    default -> "powergrid.gui.layout.hint_tool_plate_select";
                };
                return Component.translatable(key, String.format("%.1f", snap(x)), String.format("%.1f", snap(y)));
            }
            int cell = deviceAt(cabinet, x, y);
            if(cell >= 0 && cabinet.device(cell) != null)
                return Component.translatable("powergrid.gui.layout.over_device", "D" + (cell + 1), Component.translatable("item.powergrid_modernized." + cabinet.device(cell).id()),
                        String.format("%.1f", cabinet.cellX(cell)), String.format("%.1f", cabinet.cellY(cell)), cabinet.rotationOf(cell) * 90,
                        String.format("%.1f", cabinet.scaleOf(cell)));
            int text = textAt(cabinet, x, y);
            if(text >= 0)
                return Component.translatable("powergrid.gui.layout.over_text", cabinet.text(text).text());
            if(lineAt(cabinet, x, y, 0.7) >= 0)
                return Component.translatable("powergrid.gui.layout.over_line");
            return Component.translatable("powergrid.gui.layout.hint_tool_" + tool.name().toLowerCase(), String.format("%.1f", snap(x)), String.format("%.1f", snap(y)));
        }
        return Component.translatable(tab == Tab.PLATE ? "powergrid.gui.layout.hint_plate" : "powergrid.gui.layout.hint");
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Nothing: the panel is drawn over the world so the console stays in view.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(new SpliceScreen(pos));
    }
}
