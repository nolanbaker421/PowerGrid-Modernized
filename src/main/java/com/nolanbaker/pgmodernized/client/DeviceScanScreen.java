package com.nolanbaker.pgmodernized.client;

import com.nolanbaker.pgmodernized.device.controls.plc.DeviceScan;
import com.nolanbaker.pgmodernized.network.packets.DeviceScanPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The PLC's scan of its networks, refreshed every second while the screen is open. Every device
 * is a header line, closed until clicked, so a big plant reads as a list of names; a search box
 * narrows the list to the devices, tags and methods whose text contains what is typed, and opens
 * the matches. First the controls network: every station, redstone port, fire alarm panel, drive
 * and HMI on the controls jack with the PLC tags that reach it, each with its live value and
 * whether the program may write it; click a tag for a Tag block on the parent's canvas,
 * right-click a writable one for a Set tag block. Then the computer devices on the PC jack, the
 * way an OpenComputers analyzer reads a component: alias, type, position, every method with its
 * signature and what it does, the read methods with their live value; click one for a Device
 * call block.
 */
public class DeviceScanScreen extends Screen {
    private static final int PADDING = 8, ROW = 11, TITLE_H = 18, HINT_H = 14, SEARCH_W = 150;
    private static final int PANEL_BG = 0xF0202024, PANEL_EDGE = 0xFF606068, TEXT = 0xFFE8E8E8, DIM = 0xFF9A9A9A, VALUE = 0xFFE0C060,
            HEAD = 0xFF80C8FF, READ = 0xFF80E080, SECTION = 0xFFFFD080, HOVER = 0x30FFFFFF;
    private static final String HEAD_KEY = "head:";

    /** The screen the server's answers go to, while one is open. */
    @Nullable
    private static DeviceScanScreen open;

    /**
     * One line of the list. A header row's key names the device it opens and closes; a method
     * row carries the alias and method a click drops onto the canvas; a tag row the tag and
     * whether it reads and writes. The key groups the rows of one item for the hover, and the
     * doc is the tooltip.
     */
    private record Row(String text, int color, @Nullable String key, @Nullable String alias, @Nullable String method,
                       @Nullable String tag, boolean read, boolean write, @Nullable String doc) {
        static Row plain(String text, int color) {
            return new Row(text, color, null, null, null, null, false, false, null);
        }

        static Row head(String text, String id) {
            return new Row(text, HEAD, HEAD_KEY + id, null, null, null, false, false, null);
        }

        boolean isHead() {
            return key != null && key.startsWith(HEAD_KEY);
        }

        /** The text a search looks through: the line, and a tag or method's name. */
        String searchable() {
            return text + " " + (tag == null ? "" : tag) + (method == null ? "" : method);
        }
    }

    private final PlcGraphScreen parent;
    private final BlockPos pos;
    private final List<Row> rows = new ArrayList<>();
    /** The devices whose tags or methods are shown, by header id. */
    private final Set<String> expanded = new HashSet<>();
    private String search = "";
    @Nullable
    private EditBox searchBox;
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
        searchBox = new EditBox(font, panelX + panelW - PADDING - SEARCH_W, panelY + PADDING - 3, SEARCH_W, 14,
                Component.translatable("powergrid.gui.controls.plc_scan_search"));
        searchBox.setMaxLength(40);
        searchBox.setHint(Component.translatable("powergrid.gui.controls.plc_scan_search").withStyle(s -> s.withColor(0x707078)));
        searchBox.setValue(search);
        searchBox.setResponder(text -> {
            search = text;
            rebuild();
        });
        addRenderableWidget(searchBox);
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

    private static String text(String key) {
        return Component.translatable("powergrid.gui.controls." + key).getString();
    }

    private static String at(CompoundTag tag) {
        if(!tag.contains("Pos"))
            return "";
        var p = tag.getIntArray("Pos");
        return p.length == 3 ? "  at " + p[0] + " " + p[1] + " " + p[2] : "";
    }

    private boolean matches(String text) {
        return search.isEmpty() || text.toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT));
    }

    /**
     * A device's header and its detail rows go into the list by the rules: with no search, the
     * header always, the details only while the device is open; with a search, the device only
     * when its header or a detail matches, and then every detail if the header matched or just
     * the matching ones, open regardless.
     */
    private boolean place(String id, String head, List<Row> details) {
        boolean searching = !search.isEmpty();
        boolean headMatch = matches(head);
        List<Row> shown;
        if(!searching)
            shown = expanded.contains(id) ? details : List.of();
        else if(headMatch)
            shown = details;
        else {
            shown = new ArrayList<>();
            String matchedKey = null;
            for(var row : details) {
                // A description line follows its tag or method row and shares its key: it comes along with a match.
                if(matches(row.searchable()) || (row.key != null && row.key.equals(matchedKey))) {
                    shown.add(row);
                    matchedKey = row.key;
                } else
                    matchedKey = null;
            }
            if(shown.isEmpty())
                return false;
        }
        boolean open = !shown.isEmpty() || (!searching && expanded.contains(id));
        rows.add(Row.head((open ? "[-] " : "[+] ") + head, id));
        rows.addAll(shown);
        return true;
    }

    /** A section of tag groups: a header a group, under it a line a tag with its value and a dim line with what it is. */
    private void tagSection(String listName, String titleKey, String emptyKey) {
        rows.add(Row.plain(text(titleKey), SECTION));
        var groups = report.getList(listName, Tag.TAG_COMPOUND);
        int shown = 0;
        for(int i = 0; i < groups.size(); ++i) {
            var g = groups.getCompound(i);
            String head = g.getString("Name");
            String label = g.getString("Label");
            if(!label.isEmpty())
                head += "  \"" + label + "\"";
            head += at(g);
            var details = new ArrayList<Row>();
            var tags = g.getList("Tags", Tag.TAG_COMPOUND);
            for(int k = 0; k < tags.size(); ++k) {
                var t = tags.getCompound(k);
                String desc = t.getString("Desc");
                if(!t.contains("Name")) {
                    details.add(Row.plain("      " + desc, DIM));
                    continue;
                }
                String name = t.getString("Name");
                boolean read = t.contains("Value"), write = t.getBoolean("Write");
                String line = "      " + name + (read ? " = " + t.getString("Value") : "") + (write ? read ? "  (writable)" : "  (write only)" : "");
                String key = "tag:" + name;
                String doc = name + ": " + desc + "\n" + (read && write ? "Reads and writes." : write ? "Write only." : "Read only.");
                details.add(new Row(line, read ? READ : write ? VALUE : TEXT, key, null, null, name, read, write, doc));
                if(!desc.isEmpty())
                    details.add(new Row("          " + desc, DIM, key, null, null, name, read, write, doc));
            }
            if(place("ctl:" + head, head, details))
                ++shown;
        }
        if(shown == 0)
            rows.add(Row.plain("  " + text(groups.isEmpty() ? emptyKey : "plc_scan_no_match"), DIM));
    }

    /** Rows from the report: the cabinet and controls sections, a header a device and a line a tag with its value; then the computer section the same way by method. */
    private void rebuild() {
        rows.clear();
        if(report == null)
            return;
        tagSection("Cabinet", "plc_scan_cabinet", "plc_scan_cabinet");
        rows.add(Row.plain("", TEXT));
        tagSection("Controls", "plc_scan_controls", "plc_scan_controls_none");
        rows.add(Row.plain("", TEXT));
        rows.add(Row.plain(text("plc_scan_computer"), SECTION));
        var devices = report.getList("Devices", Tag.TAG_COMPOUND);
        int shown = 0;
        for(int i = 0; i < devices.size(); ++i) {
            var d = devices.getCompound(i);
            String alias = d.getString("Alias");
            String head = alias + "  (" + d.getString("Type") + ")" + at(d);
            var details = new ArrayList<Row>();
            var methods = d.getList("Methods", Tag.TAG_COMPOUND);
            for(int k = 0; k < methods.size(); ++k) {
                var m = methods.getCompound(k);
                String name = m.getString("Name"), doc = m.getString("Doc");
                String signature = DeviceScan.signature(doc);
                String line = "      " + name + (signature.isEmpty() ? "()" : signature);
                boolean read = m.contains("Value");
                if(read)
                    line += " = " + m.getString("Value");
                String key = alias + "." + name;
                details.add(new Row(line, read ? READ : TEXT, key, alias, name, null, read, false, doc));
                String description = DeviceScan.description(doc);
                if(!description.isEmpty())
                    details.add(new Row("          " + description, DIM, key, alias, name, null, read, false, doc));
            }
            if(place("dev:" + alias, head, details))
                ++shown;
        }
        if(shown == 0)
            rows.add(Row.plain("  " + text(devices.isEmpty() ? "plc_scan_none" : "plc_scan_no_match"), DIM));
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
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), panelW - PADDING * 2 - SEARCH_W - 8), panelX + PADDING, panelY + PADDING, 0xFFFFFF);
        String hint = text(report == null ? "plc_scan_waiting" : "plc_scan_hint");
        graphics.drawString(font, font.plainSubstrByWidth(hint, panelW - PADDING * 2), panelX + PADDING, listBottom + 6, DIM);
        var hovered = rowAt(mouseX, mouseY);
        graphics.enableScissor(panelX, listTop, panelX + panelW, listBottom);
        int maxWidth = panelW - PADDING * 2 - 6;
        for(int i = 0; i < rows.size(); ++i) {
            int y = listTop + i * ROW - scroll;
            if(y + ROW < listTop || y > listBottom)
                continue;
            var row = rows.get(i);
            if(hovered != null && hovered.key != null && hovered.key.equals(row.key))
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
        var row = rowAt(mouseX, mouseY);
        if(row != null && row.key != null && (button == 0 || button == 1)) {
            if(row.isHead()) {
                String id = row.key.substring(HEAD_KEY.length());
                if(!expanded.remove(id))
                    expanded.add(id);
                rebuild();
                return true;
            }
            if(row.method != null && button == 0) {
                parent.addDeviceCall(row.alias, row.method, row.doc == null ? "" : row.doc);
                Minecraft.getInstance().setScreen(parent);
                return true;
            }
            if(row.tag != null) {
                // A left click reads the tag when it can be read; a right click, or a write-only tag, sets it.
                boolean set = button == 1 ? row.write : !row.read;
                if(button == 1 && !row.write)
                    return true;
                parent.addTag(row.tag, set);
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
