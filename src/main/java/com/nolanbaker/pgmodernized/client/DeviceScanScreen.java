package com.nolanbaker.pgmodernized.client;

import com.nolanbaker.pgmodernized.device.controls.plc.DeviceScan;
import com.nolanbaker.pgmodernized.network.packets.DeviceScanPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The PLC's scan of the cabinet's internal network, the way an OpenComputers analyzer reads a
 * component: every device by alias, type and position, every method with its signature and what
 * it does, and the live value of each read method, refreshed every second while the screen is
 * open. Click a method and a Device call block for it lands on the parent's canvas.
 */
public class DeviceScanScreen extends Screen {
    private static final int PADDING = 8, ROW = 11, TITLE_H = 18, HINT_H = 14;
    private static final int PANEL_BG = 0xF0202024, PANEL_EDGE = 0xFF606068, TEXT = 0xFFE8E8E8, DIM = 0xFF9A9A9A, VALUE = 0xFFE0C060,
            HEAD = 0xFF80C8FF, READ = 0xFF80E080, HOVER = 0x30FFFFFF;

    /** The screen the server's answers go to, while one is open. */
    @Nullable
    private static DeviceScanScreen open;

    /** One line of the list; a method row carries what a click drops onto the canvas and its full documentation for the tooltip. */
    private record Row(String text, int color, @Nullable String alias, @Nullable String method, @Nullable String doc) {}

    private final PlcGraphScreen parent;
    private final BlockPos pos;
    private final List<Row> rows = new ArrayList<>();
    @Nullable
    private CompoundTag report;
    private int ticks;
    private int panelX, panelY, panelW, panelH, listTop, listBottom, scroll;

    public DeviceScanScreen(PlcGraphScreen parent, BlockPos pos) {
        super(Component.translatable("powergrid.gui.controls.plc_scan_title"));
        this.parent = parent;
        this.pos = pos;
    }

    /** A report from the server: taken by the open scan of that cabinet, dropped otherwise. */
    public static void receive(BlockPos pos, CompoundTag report) {
        var screen = open;
        if(screen != null && screen.pos.equals(pos)) {
            screen.report = report;
            screen.rebuild();
        }
    }

    @Override
    protected void init() {
        super.init();
        open = this;
        panelW = Math.min(width - 16, 520);
        panelH = height - 16;
        panelX = (width - panelW) / 2;
        panelY = 8;
        listTop = panelY + PADDING + TITLE_H;
        listBottom = panelY + panelH - PADDING - HINT_H - 22;
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.controls.back"), b -> onClose())
                .bounds(panelX + PADDING, panelY + panelH - PADDING - 18, 60, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.controls.plc_scan_refresh"), b -> request())
                .bounds(panelX + PADDING + 64, panelY + panelH - PADDING - 18, 60, 18).build());
        if(report == null)
            request();
        else
            rebuild();
    }

    private void request() {
        PacketDistributor.sendToServer(new DeviceScanPayload(pos));
    }

    @Override
    public void tick() {
        super.tick();
        if(++ticks % 20 == 0)
            request();
    }

    /** Rows from the report: a header a device, then one line a method with its value, and its description under it. */
    private void rebuild() {
        rows.clear();
        if(report == null)
            return;
        var devices = report.getList("Devices", Tag.TAG_COMPOUND);
        for(int i = 0; i < devices.size(); ++i) {
            var d = devices.getCompound(i);
            String alias = d.getString("Alias");
            String head = alias + "  (" + d.getString("Type") + ")";
            if(d.contains("Pos")) {
                var p = d.getIntArray("Pos");
                if(p.length == 3)
                    head += "  at " + p[0] + " " + p[1] + " " + p[2];
            }
            if(i > 0)
                rows.add(new Row("", TEXT, null, null, null));
            rows.add(new Row(head, HEAD, null, null, null));
            var methods = d.getList("Methods", Tag.TAG_COMPOUND);
            for(int k = 0; k < methods.size(); ++k) {
                var m = methods.getCompound(k);
                String name = m.getString("Name"), doc = m.getString("Doc");
                String signature = DeviceScan.signature(doc);
                String line = "  " + name + (signature.isEmpty() ? "()" : signature);
                boolean read = m.contains("Value");
                if(read)
                    line += " = " + m.getString("Value");
                rows.add(new Row(line, read ? READ : TEXT, alias, name, doc));
                String description = DeviceScan.description(doc);
                if(!description.isEmpty())
                    rows.add(new Row("      " + description, DIM, alias, name, doc));
            }
        }
        setScroll(scroll);
    }

    private int listHeight() {
        return listBottom - listTop;
    }

    private void setScroll(int value) {
        scroll = Math.max(0, Math.min(Math.max(0, rows.size() * ROW - listHeight()), value));
    }

    @Nullable
    private Row rowAt(double mouseX, double mouseY) {
        if(mouseX < panelX + PADDING || mouseX >= panelX + panelW - PADDING || mouseY < listTop || mouseY >= listBottom)
            return null;
        int index = ((int) mouseY - listTop + scroll) / ROW;
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        graphics.renderOutline(panelX, panelY, panelW, panelH, PANEL_EDGE);
        graphics.drawString(font, title, panelX + PADDING, panelY + PADDING, 0xFFFFFF);
        String hint = Component.translatable(report == null ? "powergrid.gui.controls.plc_scan_waiting"
                : rows.isEmpty() ? "powergrid.gui.controls.plc_scan_none" : "powergrid.gui.controls.plc_scan_hint").getString();
        graphics.drawString(font, font.plainSubstrByWidth(hint, panelW - PADDING * 2), panelX + PADDING, listBottom + 6, DIM);
        var hovered = rowAt(mouseX, mouseY);
        graphics.enableScissor(panelX, listTop, panelX + panelW, listBottom);
        int maxWidth = panelW - PADDING * 2 - 6;
        for(int i = 0; i < rows.size(); ++i) {
            int y = listTop + i * ROW - scroll;
            if(y + ROW < listTop || y > listBottom)
                continue;
            var row = rows.get(i);
            if(hovered != null && row.method != null && hovered.method != null && row.alias.equals(hovered.alias) && row.method.equals(hovered.method))
                graphics.fill(panelX + PADDING - 2, y - 1, panelX + panelW - PADDING, y + ROW - 1, HOVER);
            graphics.drawString(font, font.plainSubstrByWidth(row.text, maxWidth), panelX + PADDING, y, row.color);
        }
        graphics.disableScissor();
        int full = rows.size() * ROW;
        if(full > listHeight()) {
            int track = listHeight();
            int thumb = Math.max(10, track * track / full);
            int thumbY = listTop + (track - thumb) * scroll / (full - track);
            graphics.fill(panelX + panelW - 5, listTop, panelX + panelW - 2, listBottom, 0xFF303034);
            graphics.fill(panelX + panelW - 5, thumbY, panelX + panelW - 2, thumbY + thumb, 0xFF808088);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if(hovered != null && hovered.doc != null && !hovered.doc.isEmpty())
            graphics.renderTooltip(font, font.split(Component.literal(hovered.doc), 260), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if(button == 0) {
            var row = rowAt(mouseX, mouseY);
            if(row != null && row.alias != null && row.method != null) {
                parent.addDeviceCall(row.alias, row.method);
                Minecraft.getInstance().setScreen(parent);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        setScroll(scroll - (int) Math.signum(scrollY) * ROW * 3);
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void removed() {
        super.removed();
        if(open == this)
            open = null;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
