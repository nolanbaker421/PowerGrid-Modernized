package com.nolanbaker.pgmodernized.client;

import com.mojang.blaze3d.platform.Lighting;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import com.nolanbaker.pgmodernized.device.controls.MimicMarkerItem;
import com.nolanbaker.pgmodernized.device.controls.PanelDevice;
import com.nolanbaker.pgmodernized.network.packets.ControlsLayoutPastePayload;
import com.nolanbaker.pgmodernized.network.packets.ControlsLayoutPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The face of a controls cabinet, desk or panel drawn to scale, laid out with the mouse: devices
 * dragged where they go (off the face to take them back), lines drawn by click and drag, lettering
 * typed in with a size and a colour, snap to the pixel grid, undo. New devices come from the
 * palette on the right, which lists the device items in the player's inventory; one is used per
 * drop. A second row of buttons turns the selected device a quarter at a time, steps its size,
 * and copies the whole layout to a clipboard kept for the session, to paste onto another console.
 * Everything is sent to the server as it happens and drawn back from the cabinet's own data, so
 * what the screen shows is what the face shows.
 */
public class ControlsLayoutScreen extends Screen {
    private static final int PAD = 8, TOOLBAR_H = 20, PALETTE_W = 118, PALETTE_ROW = 20, STATUS_H = 12;
    private static final int PANEL_BG = 0xE0202024, PANEL_EDGE = 0xFF606068, TEXT = 0xFFE8E8E8, DIM = 0xFF9A9A9A, ACCENT = 0xFFF0B020;
    private static final int PLATE_EDGE = 0xFF3A3A3E, SEAM = 0x38000000, GRID = 0x16000000, STRIPE = 0xFF202022;
    /** The trim stripe as the renderer draws it: its inset from the door's edge and its width, in 16ths. */
    private static final double STRIPE_INSET = 0.8, STRIPE_W = 0.35;
    /** Lettering sizes, as the renderer draws them. */
    static final float[] TEXT_SCALES = {1 / 192f, 1 / 128f, 1 / 88f};
    private static final double DOOR = ControlsCabinetBlock.DOOR_Z;
    private static final int MAX_UNDO = 64;

    private enum Tool { SELECT, LINE, TEXT }

    private enum DragKind { DEVICE, TEXT, NEW_DEVICE, LINE }

    private static final class Drag {
        final DragKind kind;
        final int index;
        @Nullable final PanelDevice device;
        /** Where the pointer took hold relative to the thing's anchor, in 16ths; the line's first end for LINE. */
        final double offX, offY;
        double x, y;
        boolean moved;

        Drag(DragKind kind, int index, @Nullable PanelDevice device, double offX, double offY, double x, double y) {
            this.kind = kind;
            this.index = index;
            this.device = device;
            this.offX = offX;
            this.offY = offY;
            this.x = x;
            this.y = y;
        }
    }

    private final BlockPos pos;
    private int panelX, panelY, panelW, panelH;
    private int faceX, faceY, faceW, faceH;
    private int paletteX, paletteY, paletteH;
    /** The face in the head's north frame, 16ths: x runs to the viewer's left. */
    private double minX, maxX = 14, minY, maxY = 15, scale = 10;
    private Tool tool = Tool.SELECT;
    private int color;
    private boolean snapWhole;
    private int selDevice = -1, selText = -1, selLine = -1;
    @Nullable private Drag drag;
    private final Deque<Runnable> undo = new ArrayDeque<>();
    private final List<Map.Entry<PanelDevice, Integer>> palette = new ArrayList<>();
    private Button toolSelect, toolLine, toolText, colorButton, snapButton;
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

    @Override
    protected void init() {
        super.init();
        var cabinet = cabinet();
        if(cabinet == null)
            return;
        var block = cabinet.getBlockState().getBlock() instanceof ControlsCabinetBlock b ? b : null;
        var lo = block == null ? new net.minecraft.world.phys.Vec3(0, -16.0 * (cabinet.sections() - 1), 0) : block.sectionOffset(cabinet.sections() - 1);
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
        x += 48;
        toolText = addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.text"), b -> setTool(Tool.TEXT)).bounds(x, y, 44, TOOLBAR_H).build());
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
        // The second row: the selected device's turn and size, and the clipboard.
        x = panelX + PAD;
        y += TOOLBAR_H + 4;
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.rotate"), b -> rotateSelected()).bounds(x, y, 50, TOOLBAR_H).build());
        x += 54;
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.size"), b -> resizeSelected(1)).bounds(x, y, 44, TOOLBAR_H).build());
        x += 48;
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.copy"), b -> copyLayout()).bounds(x, y, 44, TOOLBAR_H).build());
        x += 48;
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.layout.paste"), b -> pasteLayout()).bounds(x, y, 44, TOOLBAR_H).build());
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

    private void updateTools() {
        toolSelect.active = tool != Tool.SELECT;
        toolLine.active = tool != Tool.LINE;
        toolText.active = tool != Tool.TEXT;
    }

    private void refreshPalette() {
        palette.clear();
        var player = Minecraft.getInstance().player;
        if(player == null)
            return;
        var counts = new EnumMap<PanelDevice, Integer>(PanelDevice.class);
        var inventory = player.getInventory();
        for(int i = 0; i < inventory.getContainerSize(); ++i) {
            var stack = inventory.getItem(i);
            var device = PanelDevice.DeviceItem.of(stack);
            if(device != null)
                counts.merge(device, stack.getCount(), Integer::sum);
        }
        palette.addAll(counts.entrySet());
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

    // ------------------------------------------------------------------ edits

    private void send(ControlsLayoutPayload payload) {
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
        if(!onPalette(gx, gy))
            return -1;
        int row = (int) ((gy - paletteY - 12) / PALETTE_ROW);
        return gy >= paletteY + 12 && row >= 0 && row < palette.size() ? row : -1;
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
        if(button == 0) {
            int row = paletteRowAt(mouseX, mouseY);
            if(row >= 0) {
                var device = palette.get(row).getKey();
                drag = new Drag(DragKind.NEW_DEVICE, -1, device, 0, 0, faceXAt(mouseX), faceYAt(mouseY));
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
                        drag = new Drag(DragKind.DEVICE, cell, null, x - cabinet.cellX(cell), y - cabinet.cellY(cell), x, y);
                        return true;
                    }
                    int text = textAt(cabinet, x, y);
                    if(text >= 0) {
                        select(-1, text, -1);
                        drag = new Drag(DragKind.TEXT, text, null, x - cabinet.textX(text), y - cabinet.textY(text), x, y);
                        return true;
                    }
                    int line = lineAt(cabinet, x, y, 0.7);
                    select(-1, -1, line);
                }
                case LINE -> drag = new Drag(DragKind.LINE, -1, null, snap(x), snap(y), snap(x), snap(y));
                case TEXT -> openEditor(-1, snap(x), snap(y));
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

    private void select(int device, int text, int line) {
        selDevice = device;
        selText = text;
        selLine = line;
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
        }
        return true;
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
            double step = snapWhole ? 1 : 0.5;
            double dx = keyCode == GLFW.GLFW_KEY_LEFT ? step : keyCode == GLFW.GLFW_KEY_RIGHT ? -step : 0;   // +x is the viewer's left
            double dy = keyCode == GLFW.GLFW_KEY_UP ? step : keyCode == GLFW.GLFW_KEY_DOWN ? -step : 0;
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
        var count = Component.translatable("powergrid.gui.layout.count", fitted(cabinet), cabinet.cells(), cabinet.textCount(), ControlsCabinetBlockEntity.MAX_TEXTS, cabinet.mimicCount(), ControlsCabinetBlockEntity.MAX_MIMIC);
        graphics.drawString(font, count, panelX + panelW - PAD - font.width(count), panelY + PAD, DIM);
        drawFace(graphics, cabinet, mouseX, mouseY);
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
        // The pixel grid and the seams between blocks, faint, for lining things up.
        for(int x = (int) Math.ceil(minX); x <= maxX; ++x) {
            int gx = (int) Math.round(guiX(x));
            graphics.fill(gx, faceY, gx + 1, faceY + faceH, x % 16 == 0 ? SEAM : GRID);
        }
        for(int y = (int) Math.ceil(minY); y <= maxY; ++y) {
            int gy = (int) Math.round(guiY(y));
            graphics.fill(faceX, gy, faceX + faceW, gy + 1, y % 16 == 0 ? SEAM : GRID);
        }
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

    private void drawPalette(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(paletteX, paletteY, paletteX + PALETTE_W, paletteY + paletteH, 0xFF2A2A30);
        graphics.renderOutline(paletteX, paletteY, PALETTE_W, paletteH, PANEL_EDGE);
        graphics.drawString(font, Component.translatable("powergrid.gui.layout.palette"), paletteX + 4, paletteY + 2, DIM);
        if(palette.isEmpty()) {
            for(var line : font.split(Component.translatable("powergrid.gui.layout.palette_empty"), PALETTE_W - 8)) {
                graphics.drawString(font, line, paletteX + 4, paletteY + 16, DIM);
            }
            return;
        }
        int hover = paletteRowAt(mouseX, mouseY);
        var ms = graphics.pose();
        var buffer = graphics.bufferSource();
        Lighting.setupForFlatItems();
        DeviceDraw.beginGui();
        for(int row = 0; row < palette.size(); ++row) {
            int y = paletteY + 12 + row * PALETTE_ROW;
            if(y + PALETTE_ROW > paletteY + paletteH)
                break;
            var entry = palette.get(row);
            if(row == hover)
                graphics.fill(paletteX + 1, y, paletteX + PALETTE_W - 1, y + PALETTE_ROW, 0x40FFFFFF);
            ms.pushPose();
            ms.translate(paletteX + 11, y + PALETTE_ROW / 2.0, 300);
            float s = 4.5f;
            ms.scale(-16 * s, -16 * s, -16 * s);
            DeviceDraw.device(ms, buffer, LightTexture.FULL_BRIGHT, entry.getKey(), 0, ControlsCabinetBlockEntity.defaultConfig(entry.getKey()), 0, false, -1, "", ControlsCabinetBlock.CELL_W, 0, 0, 1);
            ms.popPose();
            graphics.flush();
            var name = Component.translatable("item.powergrid_modernized." + entry.getKey().id());
            var shown = font.plainSubstrByWidth(name.getString(), PALETTE_W - 46);
            graphics.drawString(font, shown, paletteX + 22, y + 6, TEXT);
            var n = "x" + entry.getValue();
            graphics.drawString(font, n, paletteX + PALETTE_W - 4 - font.width(n), y + 6, DIM);
        }
        DeviceDraw.endGui();
        Lighting.setupFor3DItems();
    }

    private Component status(ControlsCabinetBlockEntity cabinet, int mouseX, int mouseY) {
        if(notice != null && System.currentTimeMillis() < noticeUntil)
            return notice;
        if(editing)
            return Component.translatable("powergrid.gui.layout.hint_text");
        if(drag != null)
            return Component.translatable(drag.kind == DragKind.DEVICE ? "powergrid.gui.layout.hint_drag_device" : drag.kind == DragKind.LINE ? "powergrid.gui.layout.hint_drag_line" : "powergrid.gui.layout.hint_drag");
        if(onFace(mouseX, mouseY)) {
            double x = faceXAt(mouseX), y = faceYAt(mouseY);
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
        return Component.translatable("powergrid.gui.layout.hint");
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
