package com.nolanbaker.pgmodernized.client;

import com.nolanbaker.pgmodernized.conduit.ConductorColors;
import com.nolanbaker.pgmodernized.conduit.splice.ISpliceHost;
import com.nolanbaker.pgmodernized.conduit.splice.ISpliceReadings;
import com.nolanbaker.pgmodernized.conduit.splice.SplicePoint;
import com.nolanbaker.pgmodernized.conduit.trough.ITroughSection;
import com.nolanbaker.pgmodernized.conduit.trough.TroughGeometry;
import com.nolanbaker.pgmodernized.device.breaker.BreakerPanelBlockEntity;
import com.nolanbaker.pgmodernized.device.breaker.BreakerState;
import com.nolanbaker.pgmodernized.device.breaker.PanelLayout;
import com.nolanbaker.pgmodernized.device.controls.CabinetLayout;
import com.nolanbaker.pgmodernized.device.controls.ControlModule;
import com.nolanbaker.pgmodernized.device.controls.PanelDevice;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import com.nolanbaker.pgmodernized.network.packets.SplicePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Splice editor for any {@link ISpliceHost}, drawn as the panel schematic it is. The knockouts
 * with runs stand in two columns, left and right, each with a pin per pulled conductor. Between
 * them the host's own terminals are laid out the way the box is built: a breaker panel as its
 * main, its two columns of breakers with a lug pin on the outer edge of each space, and a neutral
 * bar on the left and a ground bar on the right with a landing slot per wire; a controls cabinet
 * as its DIN rail, the modules side by side with their terminals above and below each one, a
 * wireway between one rail and the next, and the door's cells under it; anything else as a plain
 * column. Wires run orthogonally through a duct down each side and the horizontal raceways (a
 * gutter above and below, and the wireways between rails), every wire in a lane of its own, so
 * nothing crosses that does not have to. On a cabinet, a module or a door cell is clickable and
 * opens its settings: this is the cabinet's one screen.
 * <p>
 * Click a pin, then another, to draw a splice; click the pair again to remove it. Right-click a
 * pulled wire's pin to cycle its colour, shift and right-click to label it. Click a knockout's
 * name to land all its pulled conductors on the points of the same number. The block entity is
 * the source of truth; the screen only sends requests.
 */
public class SpliceScreen extends Screen {
    private static final int PIN = 8, PITCH = 11, PADDING = 10, HUB_W = 100, DUCT_W = 46, LANE = 4, GUTTER_H = 30, TITLE_H = 16, HINT_H = 14;
    private static final int COL_W = 42, ROW_H = 12, BUS_GAP = 14, BAR_W = 10, BAR_GAP = 10, MAIN_H = 20, BAR_SLOT = 6;
    private static final int MOD_W = 112, MOD_ROW = 11;
    private static final int PANEL_BG = 0xF0202225, PANEL_BORDER = 0xFF5A5E66, TEXT = 0xFFE8E8E8, DIM = 0xFF9A9A9A, LINE = 0xFFE0C060;
    private static final int GLOW = 0xFFFFF4A0, CHAIN = 0xFFFFA040, LABEL = 0xFFE8D060;
    private static final int BOX_FILL = 0xFF2A2D32, BOX_EMPTY = 0xFF232528, BOX_BORDER = 0xFF4A4E56, DUCT_FILL = 0xFF191B1E, BUS_FILL = 0xFF3A3326;
    private static final int ON_FILL = 0xFF2C4A30, OFF_FILL = 0xFF383B40, TRIPPED_FILL = 0xFF5A2A2A;

    /** Which duct a pin's wires use: the one it faces. */
    private enum Side { LEFT, RIGHT }

    /**
     * A pin's wires leave sideways toward its duct, or, with {@code raceway} set, straight up or
     * down into that horizontal raceway (0 the top gutter, the wireways between rails after it,
     * the bottom gutter last). {@code label} is the short terminal number drawn beside a rail pin.
     */
    private record Pin(int terminal, int x, int y, int w, int h, int rgb, boolean usable, boolean conductor, Component name, Side duct, boolean bar, int raceway, @Nullable String label) {
        Pin(int terminal, int x, int y, int w, int h, int rgb, boolean usable, boolean conductor, Component name, Side duct, boolean bar) {
            this(terminal, x, y, w, h, rgb, usable, conductor, name, duct, bar, -1, null);
        }

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }

        boolean vertical() {
            return raceway >= 0;
        }

        int cx() {
            return x + w / 2;
        }

        int cy() {
            return y + h / 2;
        }
    }

    /** A box's label is centred between {@code textLeft} and {@code textRight}, which keep it clear of pins. */
    private record Box(int x, int y, int w, int h, @Nullable Component label, int fill, int border, int textColor, int textLeft, int textRight) {
        Box(int x, int y, int w, int h, @Nullable Component label, int fill, int border, int textColor) {
            this(x, y, w, h, label, fill, border, textColor, x + 1, x + w - 1);
        }
    }

    /** A knockout's header in a hub column, clickable to land its wires. */
    private record Header(int hub, int x, int y, int w, int h, Component label) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    /** A header on the left column is right-aligned to the column and may run left of it; the hit box follows the text. */

    private record Route(int a, int b, int[][] points, int rgb) {}

    /** Free text on the panel: a rail label, a pin number. */
    private record Text(int x, int y, String text, int color) {}

    /** A clickable module or door cell of a controls cabinet: it opens that item's settings. */
    private record Target(int slot, int cell, int x, int y, int w, int h, List<Component> tooltip) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    /** Local layout of the centre column, before it is placed. */
    private static final class Centre {
        int w, h;
        final List<Pin> pins = new ArrayList<>();
        final List<Box> boxes = new ArrayList<>();
        final List<Text> texts = new ArrayList<>();
        final List<Target> targets = new ArrayList<>();
        /** Local y of each wireway inside the centre, between one rail and the next. */
        final List<Integer> raceways = new ArrayList<>();

        Pin pin(int terminal, int x, int y, int w, int h, SplicePoint point, Side duct, boolean bar) {
            var pin = new Pin(terminal, x, y, w, h, point.rgb(), true, false, point.name(), duct, bar);
            pins.add(pin);
            return pin;
        }

        /** A rail terminal: its wires go into a raceway, and it shows its number. A null point is a terminal in use elsewhere, drawn but not usable. */
        Pin railPin(int terminal, int x, int y, @Nullable SplicePoint point, Component fallbackName, int raceway, String label) {
            var pin = point == null ? new Pin(terminal, x, y, PIN, PIN, 0x555555, false, false, fallbackName, Side.LEFT, false, raceway, label)
                    : new Pin(terminal, x, y, PIN, PIN, point.rgb(), true, false, point.name(), Side.LEFT, false, raceway, label);
            pins.add(pin);
            return pin;
        }
    }

    private final BlockPos pos;
    private final List<Pin> pins = new ArrayList<>();
    private final Map<Integer, Pin> pinByTerminal = new HashMap<>();
    private final List<Box> boxes = new ArrayList<>();
    private final List<Header> headers = new ArrayList<>();
    private final List<Component> columnNotes = new ArrayList<>();
    private final List<Text> texts = new ArrayList<>();
    private final List<Target> targets = new ArrayList<>();
    private List<Route> routes = List.of();
    private int panelX, panelY, panelW, panelH, headerHeight;
    /** The panel's scale: 1 until it would be wider than the window, then shrunk to fit it (GitHub #11). */
    private float ui = 1;
    private int ductLX, ductRX, contentTop, contentBottom, gutterTopY, gutterBottomY;
    /** Top y of every horizontal raceway: the top gutter, the wireways between rails, the bottom gutter. */
    private int[] racewayY = new int[0];
    /** The "List view" link of a cabinet, or null. */
    @Nullable
    private Header listLink, layoutLink;
    private int selected = -1;
    private int scroll, scrollMax;
    /** The scrolling part of the panel, between the title block and the hint: the gutters, the hub columns and the centre. */
    private int regionTop, regionBottom;
    /** Frames the host has been missing: a box aboard a ship can be a moment behind the click on the client. */
    private int missing;
    private long layoutKey = -1, splicesKey = -1;

    public SpliceScreen(BlockPos pos) {
        super(Component.translatable("powergrid.gui.splice.title"));
        this.pos = pos;
    }

    @Nullable
    private ISpliceHost host() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof ISpliceHost host && host.splices() != null ? host : null;
    }

    // ------------------------------------------------------------------ keys

    /** Changes whenever a hub gains or loses a run, a run's pulled set or colours change, or the host's own structure does. */
    private static long layoutKey(ISpliceHost host) {
        long key = host.points().size() * 131L + host.hubCount();
        if(host instanceof ControlsCabinetBlockEntity cabinet)
            key = key * 31 + ControlsCabinetScreen.keyOf(cabinet);
        for(int h = 0; h < host.hubCount(); ++h) {
            var run = host.hubRun(h);
            int pulled = 0;
            int colours = 0;
            if(run != null) {
                for(var conductor : run.conductors()) {
                    pulled |= 1 << conductor.slot();
                    colours = colours * 13 + conductor.colorIndex() + 1 + conductor.label().hashCode();
                }
            }
            // Odd multipliers only: a power of two shifts the early hubs' terms clean out of the
            // 64 bits on a twelve-hub box, and their colour changes never redrew.
            key = key * 1_000_003L + (run == null ? 0 : (run.size().ordinal() + 1) * 4096 + pulled);
            key = key * 31 + colours;
        }
        if(host instanceof BreakerPanelBlockEntity panel) {
            key = key * 31 + panel.main().state().ordinal() * 7 + panel.main().rating();
            for(int slot = 0; slot < panel.slotCount(); ++slot) {
                var breaker = panel.breaker(slot);
                key = key * 31 + (breaker.installed() ? 1 : 0) + breaker.state().ordinal() * 2 + breaker.rating() * 8 + breaker.head() * 1024;
            }
        } else if(host instanceof ControlsCabinetBlockEntity cabinet) {
            for(int slot = 0; slot < cabinet.sections() * ControlsCabinetBlock.RAIL; ++slot) {
                var module = cabinet.module(slot);
                key = key * 31 + (module == null ? 0 : module.ordinal() + 1);
            }
        }
        return key;
    }

    private static long splicesKey(ISpliceHost host) {
        long key = 17;
        for(var splice : host.splices().list())
            key = key * 1_000_003L + splice[0] * 65_537L + splice[1];
        return key;
    }

    // ------------------------------------------------------------------ layout

    private void layout(ISpliceHost host) {
        pins.clear();
        pinByTerminal.clear();
        boxes.clear();
        headers.clear();
        columnNotes.clear();
        texts.clear();
        targets.clear();
        listLink = null;
        layoutLink = null;
        layoutKey = layoutKey(host);
        splicesKey = -1;

        headerHeight = 0;
        int readingsWidth = 0;
        if(host instanceof ISpliceReadings readings) {
            for(var line : readings.readings()) {
                readingsWidth = Math.max(readingsWidth, font.width(line));
                headerHeight += 10;
            }
            if(headerHeight > 0)
                headerHeight += 6;
        }

        var left = new ArrayList<Integer>();
        var right = new ArrayList<Integer>();
        for(int h = 0; h < host.hubCount(); ++h) {
            if(host.hubRun(h) != null && host.hubShown(h))
                (side(host, h) == Side.LEFT ? left : right).add(h);
        }
        var points = new HashMap<Integer, SplicePoint>();
        for(var point : host.points())
            points.put(point.terminal(), point);
        var centre = host instanceof BreakerPanelBlockEntity panel ? panelCentre(panel, points)
                : host instanceof ControlsCabinetBlockEntity cabinet ? cabinetCentre(cabinet, points)
                : genericCentre(host, points);

        int contentH = Math.max(Math.max(hubsHeight(host, left), hubsHeight(host, right)), centre.h);
        panelW = Math.max(PADDING * 2 + HUB_W * 2 + DUCT_W * 2 + centre.w, PADDING * 2 + readingsWidth);
        // The panel never outgrows the window: one wider than the window is drawn smaller to fit
        // it, and what does not fit in height scrolls between the title and the hint.
        ui = panelW + 8 > width ? (width - 8) / (float) panelW : 1f;
        int vw = Math.round(width / ui), vh = Math.round(height / ui);
        int fullH = PADDING * 2 + TITLE_H + headerHeight + GUTTER_H + contentH + GUTTER_H + HINT_H;
        panelH = Math.min(vh - 8, fullH);
        panelX = (vw - panelW) / 2;
        panelY = Math.max(4, (vh - panelH) / 2);
        scrollMax = fullH - panelH;
        scroll = Math.max(0, Math.min(scroll, scrollMax));

        gutterTopY = panelY + PADDING + TITLE_H + headerHeight;
        regionTop = gutterTopY;
        regionBottom = panelY + panelH - PADDING - HINT_H;
        contentTop = gutterTopY + GUTTER_H;
        contentBottom = contentTop + contentH;
        gutterBottomY = contentBottom;
        ductLX = panelX + PADDING + HUB_W;
        int centreX = ductLX + DUCT_W;
        ductRX = centreX + centre.w;

        for(var pin : centre.pins)
            addPin(new Pin(pin.terminal, pin.x + centreX, pin.y + contentTop, pin.w, pin.h, pin.rgb, pin.usable, pin.conductor, pin.name, pin.duct, pin.bar, pin.raceway, pin.label));
        for(var box : centre.boxes)
            boxes.add(new Box(box.x + centreX, box.y + contentTop, box.w, box.h, box.label, box.fill, box.border, box.textColor, box.textLeft + centreX, box.textRight + centreX));
        for(var text : centre.texts)
            texts.add(new Text(text.x + centreX, text.y + contentTop, text.text, text.color));
        for(var target : centre.targets)
            targets.add(new Target(target.slot, target.cell, target.x + centreX, target.y + contentTop, target.w, target.h, target.tooltip));
        racewayY = new int[centre.raceways.size() + 2];
        racewayY[0] = gutterTopY;
        for(int i = 0; i < centre.raceways.size(); ++i)
            racewayY[i + 1] = contentTop + centre.raceways.get(i);
        racewayY[racewayY.length - 1] = gutterBottomY;
        if(host instanceof ControlsCabinetBlockEntity) {
            var label = Component.translatable("powergrid.gui.splice.list_view");
            listLink = new Header(-1, panelX + panelW - PADDING - font.width(label), panelY + PADDING, font.width(label), 10, label);
            var layout = Component.translatable("powergrid.gui.splice.layout_view");
            layoutLink = new Header(-1, listLink.x - 12 - font.width(layout), panelY + PADDING, font.width(layout), 10, layout);
        }
        placeHubs(host, left, Side.LEFT, panelX + PADDING, contentTop);
        placeHubs(host, right, Side.RIGHT, ductRX + DUCT_W, contentTop);
        if(left.isEmpty() && right.isEmpty())
            columnNotes.add(Component.translatable("powergrid.gui.splice.no_runs"));
    }

    private void addPin(Pin pin) {
        pins.add(pin);
        pinByTerminal.put(pin.terminal, pin);
    }

    /** Which side of the screen a knockout's column goes: where the knockout is on the box, as the viewer sees it. */
    private static Side side(ISpliceHost host, int hub) {
        if(host instanceof BreakerPanelBlockEntity) {
            if(hub >= PanelLayout.EXTRA_HUB_BASE)
                return hub < PanelLayout.EXTRA_HUB_BASE + 2 ? Side.LEFT : Side.RIGHT;
            if(hub < PanelLayout.HUB_COUNT)
                return hub < 4 || (hub >= PanelLayout.EDGE_HUBS && hub < PanelLayout.EDGE_HUBS + 2) ? Side.LEFT : Side.RIGHT;
            int local = (hub - PanelLayout.HUB_COUNT) % PanelLayout.EXT_HUBS;
            return local == 4 || local == 5 ? Side.LEFT : Side.RIGHT;
        }
        if(host instanceof ControlsCabinetBlockEntity) {
            if(hub < ControlsCabinetBlock.HUB_COUNT)
                return hub < 4 || hub == 8 || hub == 9 ? Side.LEFT : Side.RIGHT;
            int local = (hub - ControlsCabinetBlock.HUB_COUNT) % CabinetLayout.EXT_HUBS;
            return local == 6 || local == 7 ? Side.LEFT : Side.RIGHT;
        }
        if(host instanceof ITroughSection) {
            // Top knockouts and the left end on the left, bottom knockouts and the right end on the right.
            int local = hub % TroughGeometry.HUBS_PER_SECTION;
            return local < TroughGeometry.BOTTOM_BASE || local == TroughGeometry.LEFT_END ? Side.LEFT : Side.RIGHT;
        }
        return hub % 2 == 0 ? Side.LEFT : Side.RIGHT;
    }

    private static int hubsHeight(ISpliceHost host, List<Integer> hubs) {
        int h = 0;
        for(int hub : hubs) {
            var run = host.hubRun(hub);
            if(run != null)
                h += 12 + Math.max(1, run.conductors().size()) * PITCH + 6;
        }
        return h;
    }

    /** A column of knockouts: a clickable name with the run's size and fill, then a pin per pulled wire, pins toward the duct. */
    private void placeHubs(ISpliceHost host, List<Integer> hubs, Side side, int x0, int y0) {
        int y = y0;
        for(int hub : hubs) {
            var run = host.hubRun(hub);
            if(run == null)
                continue;
            var pulled = run.conductors();
            var label = host.hubName(hub).copy().append(Component.literal(" (" + run.size().label() + ", " + pulled.size() + " of " + run.capacity() + ")").withStyle(ChatFormatting.GRAY));
            headers.add(new Header(hub, x0, y, HUB_W + DUCT_W, 10, label));
            y += 12;
            if(pulled.isEmpty()) {
                // Nothing to splice yet; the slot stays so the column reads the same.
                y += PITCH + 6;
                continue;
            }
            pulled.sort((a, b) -> Integer.compare(a.slot(), b.slot()));
            for(var conductor : pulled) {
                int k = conductor.slot();
                int colour = conductor.colorIndex();
                Component name = Component.literal((k + 1) + " ").append(ConductorColors.name(colour)).append(", ").append(conductor.getItem().getDescription());
                if(!conductor.label().isEmpty())
                    name = name.copy().append(Component.literal(" \"" + conductor.label() + "\"").withStyle(ChatFormatting.YELLOW));
                int px = side == Side.LEFT ? x0 + HUB_W - PIN - 2 : x0 + 2;
                addPin(new Pin(host.conductorTerminal(hub, k), px, y + (PITCH - PIN) / 2, PIN, PIN, ConductorColors.rgb(colour), true, true, name, side, false));
                y += PITCH;
            }
            y += 6;
        }
    }

    // ---- centres ----

    /** The breaker panel: main on top, two columns of spaces with lug pins outward, a neutral bar left and a ground bar right. */
    private Centre panelCentre(BreakerPanelBlockEntity panel, Map<Integer, SplicePoint> points) {
        var c = new Centre();
        var spec = panel.spec();
        // A GFCI space carries a second pin on its outer edge; with any fitted, both columns widen by a pin so the
        // rating keeps the room it has in a plain panel instead of being squeezed under the pins (GitHub #5).
        boolean anyGfci = false;
        for(int slot = 0; slot < panel.slotCount(); ++slot)
            anyGfci |= points.get(PanelLayout.gfciNeutralTerminal(spec, slot)) != null;
        int colW = COL_W + (anyGfci ? PIN + 3 : 0);
        int mainX = BAR_W + BAR_GAP, mainW = colW * 2 + BUS_GAP;
        c.w = mainW + 2 * (BAR_W + BAR_GAP);
        int y = 0;

        var main = panel.main();
        Component mainLabel = main.isBreaker()
                ? Component.translatable("powergrid.gui.splice.main").append(" " + main.rating() + " A")
                : Component.translatable("powergrid.gui.splice.main");
        c.boxes.add(new Box(mainX, y, mainW, MAIN_H, mainLabel, main.isBreaker() ? stateFill(main.state()) : BOX_EMPTY, BOX_BORDER, main.isBreaker() ? TEXT : DIM));
        for(int lug = 0; lug < spec.lugs(); ++lug) {
            var point = points.get(spec.lineTerminal(lug));
            if(point == null)
                continue;
            boolean rightSide = lug % 2 == 1;
            int px = rightSide ? mainX + mainW - PIN - 2 : mainX + 2;
            int py = lug < 2 ? y + 2 : y + MAIN_H - PIN - 2;
            c.pin(spec.lineTerminal(lug), px, py, PIN, PIN, point, rightSide ? Side.RIGHT : Side.LEFT, false);
        }
        y += MAIN_H + 6;

        int slots = panel.slotCount();
        int rows = (slots + 1) / 2;
        int rowsTop = y;
        for(int slot = 0; slot < slots; ++slot) {
            var breaker = panel.branch(slot);
            if(breaker.isCovered())
                continue;
            boolean rightCol = PanelLayout.rightColumn(slot);
            int bx = rightCol ? mainX + colW + BUS_GAP : mainX;
            int by = rowsTop + (slot / 2) * ROW_H;
            int span = 1;
            for(int s = slot + 2; s < slots && panel.branch(s).head() == slot; s += 2)
                ++span;
            Component label;
            int fill, text = TEXT;
            if(breaker.isBreaker()) {
                label = Component.literal(breaker.rating() + " A" + (breaker.poles() > 1 ? " " + breaker.poles() + "P" : ""));
                fill = stateFill(breaker.state());
            } else if(breaker.isBlank()) {
                label = Component.literal("-");
                fill = BOX_FILL;
                text = DIM;
            } else {
                label = null;
                fill = BOX_EMPTY;
            }
            // A GFCI space carries two pins on its outer edge; the rating moves over to clear them.
            boolean gfci = points.get(PanelLayout.gfciNeutralTerminal(spec, slot)) != null;
            int reserve = gfci ? 2 * PIN + 5 : PIN + 2;
            c.boxes.add(new Box(bx, by, colW, span * ROW_H - 1, label, fill, BOX_BORDER, text,
                    rightCol ? bx + 1 : bx + reserve, rightCol ? bx + colW - reserve : bx + colW - 1));
        }
        // The bus between the columns.
        c.boxes.add(new Box(mainX + colW + 4, rowsTop, BUS_GAP - 8, rows * ROW_H - 1, null, BUS_FILL, BUS_FILL, TEXT));
        for(int slot = 0; slot < slots; ++slot) {
            int terminal = PanelLayout.branchTerminal(spec, slot);
            var point = points.get(terminal);
            if(point == null)
                continue;
            boolean rightCol = PanelLayout.rightColumn(slot);
            int bx = rightCol ? mainX + colW + BUS_GAP : mainX;
            int by = rowsTop + (slot / 2) * ROW_H;
            c.pin(terminal, rightCol ? bx + colW - PIN - 1 : bx + 1, by + (ROW_H - PIN) / 2, PIN, PIN, point, rightCol ? Side.RIGHT : Side.LEFT, false);
            // A GFCI breaker's load neutral, a white pin beside its hot.
            int neutralTerminal = PanelLayout.gfciNeutralTerminal(spec, slot);
            var neutralPoint = points.get(neutralTerminal);
            if(neutralPoint != null)
                c.pin(neutralTerminal, rightCol ? bx + colW - 2 * PIN - 3 : bx + PIN + 3, by + (ROW_H - PIN) / 2, PIN, PIN, neutralPoint, rightCol ? Side.RIGHT : Side.LEFT, false);
        }
        int rowsH = Math.max(ROW_H, rows * ROW_H - 1);
        var neutral = points.get(spec.neutralTerminal());
        if(neutral != null)
            c.pin(spec.neutralTerminal(), 0, rowsTop, BAR_W, rowsH, neutral, Side.LEFT, true);
        var ground = points.get(PanelLayout.groundTerminal(spec));
        if(ground != null)
            c.pin(PanelLayout.groundTerminal(spec), c.w - BAR_W, rowsTop, BAR_W, rowsH, ground, Side.RIGHT, true);
        c.h = rowsTop + rowsH;
        return c;
    }

    private static int stateFill(BreakerState state) {
        return switch(state) {
            case ON -> ON_FILL;
            case OFF -> OFF_FILL;
            case TRIPPED -> TRIPPED_FILL;
        };
    }

    /** A rail terminal as laid out: which terminal, and the short number printed by it. */
    /** A module's terminal as the splice editor and the cabinet renderer lay it out: along the top or bottom of the module, left to right. */
    record Term(int terminal, String label) {}

    /** The terminals along the top or the bottom of a module, left to right, as on the device. */
    static List<Term> railTerminals(ControlsCabinetBlockEntity cabinet, int slot, boolean top) {
        var module = cabinet.module(slot);
        var out = new ArrayList<Term>();
        if(module == null)
            return out;
        int sc = ControlsCabinetBlockEntity.SLOT_CONTACTS;
        switch(module) {
            case POWER_SUPPLY -> {
                if(top) {
                    out.add(new Term(CabinetLayout.ioTerminal(slot, 0), "L"));
                    out.add(new Term(CabinetLayout.ioTerminal(slot, 1), "N"));
                } else {
                    out.add(new Term(CabinetLayout.ioTerminal(slot, sc), "+"));
                    out.add(new Term(CabinetLayout.ioTerminal(slot, sc + 1), "-"));
                }
            }
            case DIGITAL_IN, DIGITAL_OUT -> {
                for(int ch = top ? 0 : 4; ch < (top ? 4 : 8); ++ch)
                    out.add(new Term(CabinetLayout.ioTerminal(slot, ch), String.valueOf(ch + 1)));
                if(!top && module == ControlModule.DIGITAL_IN)
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 0), "C"));
            }
            case RELAY -> {
                for(int ch = 0; ch < ControlsCabinetBlock.RELAY_CHANNELS; ++ch)
                    out.add(new Term(CabinetLayout.relayTerminal(slot, ch, top ? 0 : 1), (top ? "C" : "N") + (ch + 1)));
            }
            case ANALOG_IN, ANALOG_OUT -> {
                for(int ch = top ? 0 : 2; ch < (top ? 2 : 4); ++ch)
                    out.add(new Term(CabinetLayout.aiTerminal(slot, ch), String.valueOf(ch + 1)));
                if(!top)
                    out.add(new Term(CabinetLayout.ioTerminal(slot, 0), "C"));
            }
            case PLC -> {
                if(top) {
                    out.add(new Term(CabinetLayout.ioTerminal(slot, 0), "+"));
                    out.add(new Term(CabinetLayout.ioTerminal(slot, 1), "-"));
                }
            }
            case CONTACTOR -> {
                for(int p = 0; p < cabinet.poles(slot); ++p)
                    out.add(new Term(CabinetLayout.ioTerminal(slot, top ? p : sc + p), (top ? "L" : "T") + (p + 1)));
                if(top) {
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 0), "A1"));
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 1), "A2"));
                } else {
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 2), "13"));
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 3), "14"));
                }
            }
            case CONTROL_RELAY -> {
                String[] labels = top ? new String[] {"13", "23", "31", "41"} : new String[] {"14", "24", "32", "42"};
                for(int k = 0; k < 4; ++k)
                    out.add(new Term(CabinetLayout.ioTerminal(slot, 2 * k + (top ? 0 : 1)), labels[k]));
                if(top) {
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 0), "A1"));
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 1), "A2"));
                }
            }
            case TIMER_RELAY -> {
                String[] labels = top ? new String[] {"15", "25"} : new String[] {"18", "26"};
                for(int k = 0; k < 2; ++k)
                    out.add(new Term(CabinetLayout.ioTerminal(slot, 2 * k + (top ? 0 : 1)), labels[k]));
                if(top) {
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 0), "A1"));
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 1), "A2"));
                }
            }
            case VOLTAGE_MONITOR -> {
                if(top) {
                    for(int ph = 0; ph < 3; ++ph)
                        out.add(new Term(CabinetLayout.aiTerminal(slot, ph), "L" + (ph + 1)));
                    out.add(new Term(CabinetLayout.aiTerminal(slot, 3), "N"));
                } else {
                    String[] labels = {"11", "14", "21", "22"};
                    for(int k = 0; k < 4; ++k)
                        out.add(new Term(CabinetLayout.ioTerminal(slot, k), labels[k]));
                }
            }
            case DRIVE -> {
                for(int k = 0; k < 3; ++k) {
                    int ch = top ? k : ControlsCabinetBlockEntity.SLOT_CONTACTS + k;
                    var label = cabinet.driveTerminalLabel(slot, ch);
                    if(label != null)
                        out.add(new Term(CabinetLayout.ioTerminal(slot, ch), label));
                }
                controlPins(out, slot + 1, top);
            }
            case VFD -> controlPins(out, slot, top);
            default -> {}
        }
        if(!top && module.onBus()) {
            out.add(new Term(CabinetLayout.busTerminal(slot, 0), "IN"));
            out.add(new Term(CabinetLayout.busTerminal(slot, 1), "OUT"));
        }
        return out;
    }

    /** A drive's or VFD module's control pins: +24, DI1, DI2, DI3 above; +10, AI, COM below. */
    private static void controlPins(List<Term> out, int pinSlot, boolean top) {
        int[] channels = top ? new int[] {ControlsCabinetBlockEntity.CTL_P24, ControlsCabinetBlockEntity.CTL_DI1, ControlsCabinetBlockEntity.CTL_DI2, ControlsCabinetBlockEntity.CTL_DI3}
                : new int[] {ControlsCabinetBlockEntity.CTL_P10, ControlsCabinetBlockEntity.CTL_AI, ControlsCabinetBlockEntity.CTL_COM};
        for(int ch : channels)
            out.add(new Term(CabinetLayout.ioTerminal(pinSlot, ch), ControlsCabinetBlockEntity.controlPinLabel(ch)));
    }

    /** The short code printed on a module's face. */
    static String moduleCode(ControlModule module) {
        return switch(module) {
            case POWER_SUPPLY -> "PSU";
            case DIGITAL_IN -> "DI";
            case DIGITAL_OUT -> "DO";
            case RELAY -> "RLY";
            case VFD -> "VFD";
            case PLC -> "PLC";
            case ANALOG_IN -> "AI";
            case ANALOG_OUT -> "AO";
            case CONTACTOR -> "K";
            case CONTROL_RELAY -> "CR";
            case TIMER_RELAY -> "TR";
            case VOLTAGE_MONITOR -> "VM";
            case DRIVE -> "DRV";
            case PROTECTIVE_RELAY -> "PR";
            case SHIP_INSTRUMENT -> "SHIP";
            case REACTOR_INSTRUMENT -> "RX";
        };
    }

    /** The short code printed on a door device. */
    static String deviceCode(PanelDevice device) {
        return switch(device) {
            case E_STOP -> "E-STOP";
            case TOGGLE -> "TOG";
            case MOMENTARY -> "PB";
            case SELECTOR -> "SEL";
            case LED -> "LED";
            case DISPLAY -> "DISP";
            case DIAL -> "DIAL";
            case UP -> "UP";
            case DOWN -> "DN";
            case BUZZER -> "BUZ";
            case SLIDER -> "SLD";
            case KNOB -> "KNOB";
            case ROTARY -> "ROT";
            case KEY -> "KEY";
            case GAUGE -> "GA";
            case BAR_GAUGE -> "BAR";
            case HOOTER -> "HTR";
            case CLOCK -> "CLK";
        };
    }

    private static final int RAIL_PITCH = 14, MODULE_H = 46, MODULE_MIN_W = 36, RAIL_GAP = 6, CELL_W = 62, CELL_H = 32, CELL_GAP = 4;

    /**
     * The controls cabinet as it is built: for each section a DIN rail of modules side by side,
     * the supply's terminals first, every module with its terminals along its top and bottom
     * edges and its slot number and code on its face; a wireway between one rail and the next;
     * then the door, a row of cells per section. Modules and cells are clickable.
     */
    private Centre cabinetCentre(ControlsCabinetBlockEntity cabinet, Map<Integer, SplicePoint> points) {
        var c = new Centre();
        var placed = new HashSet<Integer>();
        int y = 0;
        int sections = cabinet.sections();
        int rows = sections * ControlsCabinetBlock.RAIL_ROWS;
        for(int row = 0; row < rows; ++row) {
            int section = row / ControlsCabinetBlock.RAIL_ROWS;
            if(row > 0) {
                c.raceways.add(y);
                y += GUTTER_H;
            }
            int above = row, below = row + 1;    // raceway indices: 0 the top gutter, then the wireways, the bottom gutter last
            int x = 0;
            c.texts.add(new Text(0, y, Component.translatable("powergrid.gui.splice.rail", row + 1).getString(), DIM));
            y += 10;
            for(int column = 0; column < ControlsCabinetBlock.RAIL_COLS; ++column) {
                int slot = section * ControlsCabinetBlock.RAIL + (row % ControlsCabinetBlock.RAIL_ROWS) * ControlsCabinetBlock.RAIL_COLS + column;
                var module = cabinet.module(slot);
                var top = railTerminals(cabinet, slot, true);
                var bottom = railTerminals(cabinet, slot, false);
                int across = Math.max(top.size(), bottom.size());
                int span = module == null ? 1 : module.width();
                int w = Math.max(span * MODULE_MIN_W + (span - 1) * RAIL_GAP, across * RAIL_PITCH + 6);
                int fill = module == null ? BOX_EMPTY : BOX_FILL;
                if(module != null && module.isRelayDevice()) {
                    boolean fault = (module == ControlModule.CONTACTOR && cabinet.overloadFitted(slot) && cabinet.overload(slot).tripped)
                            || (module == ControlModule.VOLTAGE_MONITOR && cabinet.monitor(slot).fault != 0);
                    fill = fault ? TRIPPED_FILL : cabinet.closed(slot) ? ON_FILL : OFF_FILL;
                } else if(module != null && module.commandsDrive() && cabinet.vfdRunning(slot)) {
                    fill = ON_FILL;
                }
                c.boxes.add(new Box(x, y, w, MODULE_H, null, fill, BOX_BORDER, TEXT));
                String face = module == null ? String.valueOf(slot + 1) : (slot + 1) + " " + moduleCode(module);
                c.texts.add(new Text(x + (w - font.width(face)) / 2, y + MODULE_H / 2 - 4, face, module == null ? DIM : TEXT));
                var tooltip = new ArrayList<Component>();
                tooltip.add(module == null ? Component.translatable("powergrid.gui.splice.empty_module", slot + 1)
                        : Component.literal((slot + 1) + " ").append(Component.translatable("item.powergrid_modernized." + module.id())));
                if(module != null && module != ControlModule.POWER_SUPPLY)
                    tooltip.add(Component.translatable("powergrid.gui.controls.station_id", cabinet.stationId(slot)).withStyle(ChatFormatting.GRAY));
                if(module != null && module.isRelayDevice())
                    tooltip.add(ControlsCabinetScreen.status(cabinet, slot, module).copy().withStyle(ChatFormatting.GRAY));
                if(module != null && module.commandsDrive())
                    tooltip.add(Component.translatable(cabinet.vfdRunning(slot) ? "powergrid.gui.controls.running" : "powergrid.gui.controls.stopped").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("powergrid.gui.splice.setup_hint").withStyle(ChatFormatting.DARK_GRAY));
                c.targets.add(new Target(slot, -1, x, y, w, MODULE_H, tooltip));
                int tx = x + 3;
                for(var term : top) {
                    c.railPin(term.terminal, tx, y + 2, points.get(term.terminal), Component.literal(term.label), above, term.label);
                    placed.add(term.terminal);
                    tx += RAIL_PITCH;
                }
                tx = x + 3;
                for(var term : bottom) {
                    c.railPin(term.terminal, tx, y + MODULE_H - PIN - 2, points.get(term.terminal), Component.literal(term.label), below, term.label);
                    placed.add(term.terminal);
                    tx += RAIL_PITCH;
                }
                x += w + RAIL_GAP;
                column += span - 1;
            }
            c.w = Math.max(c.w, x - RAIL_GAP);
            y += MODULE_H + 4;
        }
        // The door: its cells in a row per section, a hand-wired device's terminals along the top of its cell, into the wireway above.
        c.raceways.add(y);
        y += GUTTER_H;
        int doorRaceway = rows;
        c.texts.add(new Text(0, y, Component.translatable("powergrid.gui.splice.door").getString(), DIM));
        y += 10;
        // Six to a row, as many rows as the devices need and at least one a section.
        int highest = -1;
        for(int cell = 0; cell < cabinet.cells(); ++cell)
            if(cabinet.device(cell) != null)
                highest = cell;
        int cellRows = Math.max(sections, (highest + ControlsCabinetBlock.CELLS) / ControlsCabinetBlock.CELLS);
        for(int section = 0; section < cellRows; ++section) {
            for(int row = 0; row < 1; ++row) {
                for(int column = 0; column < ControlsCabinetBlock.CELLS; ++column) {
                    int cell = section * ControlsCabinetBlock.CELLS + column;
                    if(cell >= cabinet.cells())
                        break;
                    var device = cabinet.device(cell);
                    int x = column * (CELL_W + CELL_GAP);
                    int tx = x + 3;
                    if(device != null && cabinet.wireOf(cell) == ControlsCabinetBlockEntity.MANUAL) {
                        for(int pin = 0; pin < CabinetLayout.CELL_TERMINALS; ++pin) {
                            var label = ControlsCabinetBlockEntity.cellPinLabel(device, pin);
                            if(label == null)
                                continue;
                            int terminal = CabinetLayout.cellTerminal(cell, pin);
                            c.railPin(terminal, tx, y + 2, points.get(terminal), Component.literal("D" + (cell + 1) + " " + label), doorRaceway, label);
                            placed.add(terminal);
                            tx += RAIL_PITCH;
                        }
                    }
                    if(device != null && ControlsCabinetBlockEntity.hasLamp(device) && cabinet.backlightOf(cell) == ControlsCabinetBlockEntity.MANUAL) {
                        for(int pin = 0; pin < CabinetLayout.LAMP_TERMINALS; ++pin) {
                            int terminal = CabinetLayout.lampTerminal(cell, pin);
                            c.railPin(terminal, tx, y + 2, points.get(terminal), Component.literal("D" + (cell + 1) + " X" + (pin + 1)), doorRaceway, "X" + (pin + 1));
                            placed.add(terminal);
                            tx += RAIL_PITCH;
                        }
                    }
                    int fill = device == null ? BOX_EMPTY : cabinet.deviceState(cell) != 0 && device != PanelDevice.DISPLAY && device != PanelDevice.DIAL ? ON_FILL : BOX_FILL;
                    c.boxes.add(new Box(x, y, CELL_W, CELL_H, null, fill, BOX_BORDER, TEXT));
                    String face = device == null ? String.valueOf(cell + 1) : deviceCode(device);
                    c.texts.add(new Text(x + (CELL_W - font.width(face)) / 2, y + 12, face, device == null ? DIM : TEXT));
                    var label = cabinet.labelOf(cell);
                    if(!label.isEmpty()) {
                        var shown = font.plainSubstrByWidth(label, CELL_W - 4);
                        c.texts.add(new Text(x + (CELL_W - font.width(shown)) / 2, y + 21, shown, LABEL));
                    }
                    var tooltip = new ArrayList<Component>();
                    tooltip.add(device == null ? Component.translatable("powergrid.gui.splice.empty_cell", cell + 1) : Component.translatable("item.powergrid_modernized." + device.id()));
                    if(device != null)
                        tooltip.add(ControlsCabinetScreen.wireNameFor(cabinet, device, cabinet.wireOf(cell)).copy().withStyle(ChatFormatting.GRAY));
                    tooltip.add(Component.translatable("powergrid.gui.splice.setup_hint").withStyle(ChatFormatting.DARK_GRAY));
                    c.targets.add(new Target(-1, cell, x, y, CELL_W, CELL_H, tooltip));
                }
                y += CELL_H + CELL_GAP;
            }
            y += 4;
        }
        c.w = Math.max(c.w, ControlsCabinetBlock.CELLS * (CELL_W + CELL_GAP) - CELL_GAP);
        y = leftovers(c, points, placed, y);
        c.h = y;
        return c;
    }

    /** Points the structured layout did not place, so nothing a host offers is ever unreachable. */
    private int leftovers(Centre c, Map<Integer, SplicePoint> points, Set<Integer> placed, int y) {
        var rest = new ArrayList<SplicePoint>();
        for(var point : points.values())
            if(!placed.contains(point.terminal()))
                rest.add(point);
        if(rest.isEmpty())
            return y;
        rest.sort((a, b) -> Integer.compare(a.terminal(), b.terminal()));
        y += 2;
        c.boxes.add(new Box(0, y, c.w, rest.size() * MOD_ROW + MOD_ROW - 1, Component.translatable("powergrid.gui.splice.other"), BOX_EMPTY, BOX_BORDER, DIM));
        y += MOD_ROW;
        for(var point : rest) {
            c.pin(point.terminal(), 1, y + (MOD_ROW - PIN) / 2, PIN, PIN, point, Side.LEFT, false);
            y += MOD_ROW;
        }
        return y;
    }

    /** Any other host: its points in one column, names beside them, pins toward the left duct. */
    private Centre genericCentre(ISpliceHost host, Map<Integer, SplicePoint> points) {
        var c = new Centre();
        int w = 60;
        for(var point : host.points())
            w = Math.max(w, PIN + 12 + font.width(point.name()));
        c.w = Math.min(170, w);
        int y = 0;
        for(var point : host.points()) {
            c.pin(point.terminal(), 0, y + (PITCH - PIN) / 2, PIN, PIN, point, Side.LEFT, false);
            y += PITCH;
        }
        c.h = Math.max(PITCH, y);
        return c;
    }

    // ------------------------------------------------------------------ routing

    /** Every wire leaves its pin toward its duct, from the edge that faces it. */
    private int exitX(Pin pin) {
        int ductX = pin.duct == Side.LEFT ? ductLX : ductRX;
        return pin.cx() < ductX ? pin.x + pin.w : pin.x;
    }

    /** A rail pin's wire leaves straight up or down, whichever way its raceway lies. */
    private int exitY(Pin pin) {
        return racewayY[pin.raceway] < pin.y ? pin.y : pin.y + pin.h;
    }

    private int racewayLane(int raceway, int lane) {
        int lanesAcross = Math.max(1, (GUTTER_H - 6) / LANE);
        return racewayY[raceway] + 3 + (lane % lanesAcross) * LANE;
    }

    private int ductX(Side duct) {
        return duct == Side.LEFT ? ductLX : ductRX;
    }

    private record Demand(int route, int lo, int hi) {}

    /** Greedy interval colouring: wires whose spans overlap get different lanes, the rest share. */
    private static Map<Integer, Integer> lanes(List<Demand> demands) {
        demands.sort((a, b) -> Integer.compare(a.lo, b.lo));
        var laneEnd = new ArrayList<Integer>();
        var out = new HashMap<Integer, Integer>();
        for(var d : demands) {
            int lane = -1;
            for(int i = 0; i < laneEnd.size(); ++i) {
                if(laneEnd.get(i) < d.lo - 2) {
                    lane = i;
                    break;
                }
            }
            if(lane < 0) {
                lane = laneEnd.size();
                laneEnd.add(d.hi);
            } else {
                laneEnd.set(lane, d.hi);
            }
            out.put(d.route, lane);
        }
        return out;
    }

    private int ductLane(Side duct, int lane) {
        int lanesAcross = Math.max(1, (DUCT_W - 6) / LANE);
        return (duct == Side.LEFT ? ductLX : ductRX) + 3 + (lane % lanesAcross) * LANE;
    }

    /**
     * One wire's plan: a side pin attaches to its duct at a y; a rail pin attaches to its raceway
     * at an x. Two side pins on one duct run down it; on different ducts they cross by the top or
     * bottom gutter. Two rail pins on one raceway run along it; on different raceways they go
     * along the first, down a duct, along the second. A rail pin and a side pin meet through the
     * rail pin's raceway and the side pin's duct.
     */
    private static final class Plan {
        Pin a, b;
        int ya, yb;          // side pins: where they attach to their duct
        int gutter = -1;     // side-side across: which gutter (0 top, last bottom)
        Side via;            // rail-rail across raceways: which duct
    }

    private void route(ISpliceHost host) {
        splicesKey = splicesKey(host);
        var list = host.splices().list();
        var out = new ArrayList<Route>(list.size());
        var barUse = new HashMap<Integer, Integer>();
        var ductDemands = new ArrayList<List<Demand>>(List.of(new ArrayList<>(), new ArrayList<>()));
        var racewayDemands = new ArrayList<List<Demand>>();
        for(int r = 0; r < racewayY.length; ++r)
            racewayDemands.add(new ArrayList<>());
        int last = racewayY.length - 1;
        var plans = new ArrayList<Plan>();
        int mid = (contentTop + contentBottom) / 2;
        int centreMid = (ductLX + DUCT_W + ductRX) / 2;
        for(var splice : list) {
            var a = pinByTerminal.get(splice[0]);
            var b = pinByTerminal.get(splice[1]);
            if(a == null || b == null)
                continue;
            int i = plans.size();
            var plan = new Plan();
            plan.a = a;
            plan.b = b;
            plan.ya = a.vertical() ? exitY(a) : a.bar ? barSlotY(a, barUse) : a.cy();
            plan.yb = b.vertical() ? exitY(b) : b.bar ? barSlotY(b, barUse) : b.cy();
            if(!a.vertical() && !b.vertical()) {
                if(a.duct == b.duct) {
                    ductDemands.get(a.duct.ordinal()).add(new Demand(i, Math.min(plan.ya, plan.yb), Math.max(plan.ya, plan.yb)));
                } else {
                    plan.gutter = (plan.ya + plan.yb) / 2 < mid ? 0 : last;
                    int gy = plan.gutter == 0 ? gutterTopY : gutterBottomY + GUTTER_H;
                    ductDemands.get(a.duct.ordinal()).add(new Demand(i, Math.min(plan.ya, gy), Math.max(plan.ya, gy)));
                    ductDemands.get(b.duct.ordinal()).add(new Demand(i, Math.min(plan.yb, gy), Math.max(plan.yb, gy)));
                    racewayDemands.get(plan.gutter).add(new Demand(i, ductLX, ductRX + DUCT_W));
                }
            } else if(a.vertical() && b.vertical()) {
                if(a.raceway == b.raceway) {
                    racewayDemands.get(a.raceway).add(new Demand(i, Math.min(a.cx(), b.cx()), Math.max(a.cx(), b.cx())));
                } else {
                    plan.via = (a.cx() + b.cx()) / 2 < centreMid ? Side.LEFT : Side.RIGHT;
                    int dx = ductX(plan.via);
                    racewayDemands.get(a.raceway).add(new Demand(i, Math.min(a.cx(), dx), Math.max(a.cx(), dx)));
                    racewayDemands.get(b.raceway).add(new Demand(i, Math.min(b.cx(), dx), Math.max(b.cx(), dx)));
                    int y1 = racewayY[a.raceway], y2 = racewayY[b.raceway];
                    ductDemands.get(plan.via.ordinal()).add(new Demand(i, Math.min(y1, y2), Math.max(y1, y2) + GUTTER_H));
                }
            } else {
                var rail = a.vertical() ? a : b;
                var side = a.vertical() ? b : a;
                int sy = a.vertical() ? plan.yb : plan.ya;
                int dx = ductX(side.duct);
                racewayDemands.get(rail.raceway).add(new Demand(i, Math.min(rail.cx(), dx), Math.max(rail.cx(), dx)));
                int ry = racewayY[rail.raceway];
                ductDemands.get(side.duct.ordinal()).add(new Demand(i, Math.min(sy, ry), Math.max(sy, ry + GUTTER_H)));
            }
            plans.add(plan);
        }
        var laneL = lanes(ductDemands.get(0));
        var laneR = lanes(ductDemands.get(1));
        var racewayLanes = new ArrayList<Map<Integer, Integer>>();
        for(var demands : racewayDemands)
            racewayLanes.add(lanes(demands));
        for(int i = 0; i < plans.size(); ++i) {
            var plan = plans.get(i);
            var a = plan.a;
            var b = plan.b;
            int ya = plan.ya, yb = plan.yb;
            int rgb = a.conductor ? a.rgb : b.conductor ? b.rgb : a.rgb;
            int[][] points;
            if(!a.vertical() && !b.vertical()) {
                if(plan.gutter < 0) {
                    int lx = ductLane(a.duct, (a.duct == Side.LEFT ? laneL : laneR).getOrDefault(i, 0));
                    points = new int[][] {{exitX(a), ya}, {lx, ya}, {lx, yb}, {exitX(b), yb}};
                } else {
                    int lxa = ductLane(a.duct, (a.duct == Side.LEFT ? laneL : laneR).getOrDefault(i, 0));
                    int lxb = ductLane(b.duct, (b.duct == Side.LEFT ? laneL : laneR).getOrDefault(i, 0));
                    int gy = racewayLane(plan.gutter, racewayLanes.get(plan.gutter).getOrDefault(i, 0));
                    points = new int[][] {{exitX(a), ya}, {lxa, ya}, {lxa, gy}, {lxb, gy}, {lxb, yb}, {exitX(b), yb}};
                }
            } else if(a.vertical() && b.vertical()) {
                if(a.raceway == b.raceway) {
                    int gy = racewayLane(a.raceway, racewayLanes.get(a.raceway).getOrDefault(i, 0));
                    points = new int[][] {{a.cx(), ya}, {a.cx(), gy}, {b.cx(), gy}, {b.cx(), yb}};
                } else {
                    int lx = ductLane(plan.via, (plan.via == Side.LEFT ? laneL : laneR).getOrDefault(i, 0));
                    int gya = racewayLane(a.raceway, racewayLanes.get(a.raceway).getOrDefault(i, 0));
                    int gyb = racewayLane(b.raceway, racewayLanes.get(b.raceway).getOrDefault(i, 0));
                    points = new int[][] {{a.cx(), ya}, {a.cx(), gya}, {lx, gya}, {lx, gyb}, {b.cx(), gyb}, {b.cx(), yb}};
                }
            } else {
                var rail = a.vertical() ? a : b;
                var side = a.vertical() ? b : a;
                int ry = a.vertical() ? ya : yb;
                int sy = a.vertical() ? yb : ya;
                int gy = racewayLane(rail.raceway, racewayLanes.get(rail.raceway).getOrDefault(i, 0));
                int lx = ductLane(side.duct, (side.duct == Side.LEFT ? laneL : laneR).getOrDefault(i, 0));
                var path = new int[][] {{rail.cx(), ry}, {rail.cx(), gy}, {lx, gy}, {lx, sy}, {exitX(side), sy}};
                if(!a.vertical()) {
                    // Keep the route's points running from a to b.
                    var reversed = new int[path.length][];
                    for(int k = 0; k < path.length; ++k)
                        reversed[k] = path[path.length - 1 - k];
                    path = reversed;
                }
                points = path;
            }
            out.add(new Route(a.terminal, b.terminal, points, rgb));
        }
        routes = out;
    }

    /** The next free landing slot down a bar, in splice order. */
    private static int barSlotY(Pin bar, Map<Integer, Integer> barUse) {
        int n = barUse.merge(bar.terminal, 1, Integer::sum) - 1;
        return Math.min(bar.y + bar.h - 4, bar.y + 10 + n * BAR_SLOT);
    }

    /** The terminals one splice away from the given one. */
    private static Set<Integer> neighbours(ISpliceHost host, int start) {
        var out = new HashSet<Integer>();
        for(var splice : host.splices().list()) {
            if(splice[0] == start)
                out.add(splice[1]);
            else if(splice[1] == start)
                out.add(splice[0]);
        }
        return out;
    }

    /** Every terminal electrically joined to the given one through splices, including itself. */
    private static Set<Integer> group(ISpliceHost host, int start) {
        var seen = new HashSet<Integer>();
        var queue = new ArrayDeque<Integer>();
        queue.add(start);
        seen.add(start);
        while(!queue.isEmpty()) {
            int t = queue.poll();
            for(var splice : host.splices().list()) {
                int other = splice[0] == t ? splice[1] : splice[1] == t ? splice[0] : -1;
                if(other >= 0 && seen.add(other))
                    queue.add(other);
            }
        }
        return seen;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics graphics, int rawMouseX, int rawMouseY, float partialTick) {
        var host = host();
        if(host == null) {
            // A box aboard a ship can be a moment behind the click on the client: wait a second before giving up.
            if(++missing > 60)
                onClose();
            return;
        }
        missing = 0;
        if(layoutKey != layoutKey(host))
            layout(host);
        if(splicesKey != splicesKey(host))
            route(host);
        super.render(graphics, rawMouseX, rawMouseY, partialTick);
        // Everything below is laid out at the panel's own scale, and the mouse comes along.
        int mouseX = Math.round(rawMouseX / ui), mouseY = Math.round(rawMouseY / ui);
        graphics.pose().pushPose();
        graphics.pose().scale(ui, ui, 1);
        int my = scrolledY(mouseY);

        graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        graphics.renderOutline(panelX, panelY, panelW, panelH, PANEL_BORDER);
        graphics.drawString(font, title, panelX + PADDING, panelY + PADDING, TEXT);
        if(host instanceof ISpliceReadings readings) {
            int ry = panelY + PADDING + 14;
            for(var line : readings.readings()) {
                graphics.drawString(font, line, panelX + PADDING, ry, TEXT);
                ry += 10;
            }
        }
        if(listLink != null)
            graphics.drawString(font, listLink.label, listLink.x, listLink.y, listLink.contains(mouseX, mouseY) ? LINE : 0xFF6FD3E8, false);
        if(layoutLink != null)
            graphics.drawString(font, layoutLink.label, layoutLink.x, layoutLink.y, layoutLink.contains(mouseX, mouseY) ? LINE : 0xFF6FD3E8, false);
        var hint = Component.translatable(selected < 0 ? "powergrid.gui.splice.hint_pick" : "powergrid.gui.splice.hint_second");
        graphics.drawString(font, hint, panelX + PADDING, panelY + panelH - PADDING - 8, DIM);
        if(scrollMax > 0) {
            int track = regionBottom - regionTop, thumb = Math.max(10, track * track / (track + scrollMax));
            int thumbY = regionTop + (track - thumb) * scroll / scrollMax;
            graphics.fill(panelX + panelW - 5, regionTop, panelX + panelW - 2, regionBottom, 0xFF303034);
            graphics.fill(panelX + panelW - 5, thumbY, panelX + panelW - 2, thumbY + thumb, 0xFF8A8A92);
        }

        // The gutters, the hub columns and the centre scroll together between the title and the hint.
        graphics.enableScissor(Math.round(panelX * ui), Math.round(regionTop * ui), Math.round((panelX + panelW) * ui), Math.round(regionBottom * ui));
        graphics.pose().pushPose();
        graphics.pose().translate(0, -scroll, 0);
        // Ducts and raceways: the ways the wires run in.
        graphics.fill(ductLX, gutterTopY, ductLX + DUCT_W, gutterBottomY + GUTTER_H, DUCT_FILL);
        graphics.fill(ductRX, gutterTopY, ductRX + DUCT_W, gutterBottomY + GUTTER_H, DUCT_FILL);
        for(int ry : racewayY)
            graphics.fill(ductLX, ry, ductRX + DUCT_W, ry + GUTTER_H, DUCT_FILL);

        for(var box : boxes) {
            graphics.fill(box.x, box.y, box.x + box.w, box.y + box.h, box.fill);
            graphics.renderOutline(box.x, box.y, box.w, box.h, box.border);
            if(box.label != null) {
                int room = box.textRight - box.textLeft;
                var text = font.plainSubstrByWidth(box.label.getString(), Math.max(8, room));
                int tw = font.width(text);
                graphics.drawString(font, text, box.textLeft + (room - tw) / 2, box.y + Math.max(1, (Math.min(box.h, ROW_H) - 8) / 2), box.textColor, false);
            }
        }
        for(var header : headers) {
            boolean hot = header.contains(mouseX, my);
            boolean leftColumn = header.x < ductLX;
            var text = font.plainSubstrByWidth(header.label.getString(), HUB_W + DUCT_W - 4);
            int tx = leftColumn ? Math.max(panelX + PADDING, header.x + HUB_W - font.width(text)) : header.x;
            graphics.drawString(font, text, tx, header.y, hot ? LINE : 0xFF6FD3E8, false);
        }
        for(var note : columnNotes)
            graphics.drawString(font, note, panelX + PADDING, contentTop, DIM);
        for(var text : texts)
            graphics.drawString(font, text.text, text.x, text.y, text.color, false);
        for(var target : targets)
            if(target.contains(mouseX, my))
                graphics.renderOutline(target.x - 1, target.y - 1, target.w + 2, target.h + 2, LINE);
        // Rail terminal numbers, printed beyond the pin, away from the module's face.
        for(var pin : pins) {
            if(pin.label == null)
                continue;
            boolean up = racewayY[pin.raceway] < pin.y;
            int tw = font.width(pin.label);
            graphics.pose().pushPose();
            graphics.pose().translate(pin.cx() - tw / 4.0, up ? pin.y - 6 : pin.y + pin.h + 1, 0);
            graphics.pose().scale(0.5f, 0.5f, 1);
            graphics.drawString(font, pin.label, 0, 0, pin.usable ? TEXT : DIM, false);
            graphics.pose().popPose();
        }
        if(host instanceof BreakerPanelBlockEntity == false && host instanceof ControlsCabinetBlockEntity == false) {
            // Generic hosts: the point names beside their pins.
            for(var pin : pins) {
                if(!pin.conductor && !pin.bar)
                    graphics.drawString(font, font.plainSubstrByWidth(pin.name.getString(), ductRX - pin.x - PIN - 4), pin.x + PIN + 4, pin.y, TEXT, false);
            }
        }
        // Conductor numbers beside their pins, away from the duct, with the wire's label after the number.
        for(var pin : pins) {
            if(!pin.conductor)
                continue;
            int hub = host.hubOf(pin.terminal);
            var run = hub >= 0 ? host.hubRun(hub) : null;
            var conductor = run == null ? null : run.conductor(host.conductorOf(pin.terminal));
            String number = String.valueOf(host.conductorOf(pin.terminal) + 1);
            String label = conductor == null || conductor.label().isEmpty() ? "" : " " + conductor.label();
            String shown = label.isEmpty() ? number : font.plainSubstrByWidth(number + label, HUB_W - PIN - 8);
            boolean leftColumn = pin.duct == Side.LEFT && pin.cx() < ductLX;
            int tx = leftColumn ? pin.x - 4 - font.width(shown) : pin.x + PIN + 4;
            graphics.drawString(font, number, tx, pin.y, hub >= 0 && pin.usable ? TEXT : DIM, false);
            if(shown.length() > number.length())
                graphics.drawString(font, shown.substring(number.length()), tx + font.width(number), pin.y, LABEL, false);
        }

        // The selected pin, or failing that the hovered one, lights up together with everything it is joined to.
        int focus = selected;
        if(focus < 0) {
            for(var pin : pins) {
                if(pin.usable && pin.contains(mouseX, my))
                    focus = pin.terminal;
            }
        }
        // Everything joined to the pin in focus lights up: what is spliced straight to it in yellow, what is reached through further splices in orange.
        Set<Integer> lit = focus < 0 ? Set.of() : group(host, focus);
        Set<Integer> direct = focus < 0 ? Set.of() : neighbours(host, focus);

        for(var route : routes) {
            boolean touches = route.a == focus || route.b == focus;
            boolean joined = lit.contains(route.a);
            int color = lit.isEmpty() ? 0xFF000000 | shown(route.rgb) : touches ? GLOW : joined ? CHAIN : dim(route.rgb);
            for(int i = 0; i + 1 < route.points.length; ++i)
                line(graphics, route.points[i][0], route.points[i][1], route.points[i + 1][0], route.points[i + 1][1], color);
        }

        for(var pin : pins) {
            boolean glow = lit.contains(pin.terminal) && pin.terminal != focus;
            boolean hot = pin.usable && pin.contains(mouseX, my);
            int outline = pin.terminal == selected ? LINE : glow ? (direct.contains(pin.terminal) ? GLOW : CHAIN) : hot ? 0xFFFFFFFF : 0xFF3A3D42;
            if(pin.bar) {
                graphics.fill(pin.x, pin.y, pin.x + pin.w, pin.y + pin.h, 0xFF000000 | dim(pin.rgb));
                graphics.fill(pin.x + 2, pin.y + 8, pin.x + pin.w - 2, pin.y + pin.h - 2, 0xFF000000 | shown(pin.rgb));
                graphics.drawString(font, pin.name.getString().substring(0, 1), pin.x + 2, pin.y + 1, 0xFF000000, false);
                graphics.renderOutline(pin.x, pin.y, pin.w, pin.h, outline);
                continue;
            }
            if(pin.usable)
                graphics.fill(pin.x, pin.y, pin.x + pin.w, pin.y + pin.h, 0xFF000000 | shown(pin.rgb));
            else
                graphics.fill(pin.x + 2, pin.y + 2, pin.x + pin.w - 2, pin.y + pin.h - 2, 0xFF2A2C30);
            graphics.renderOutline(pin.x - 1, pin.y - 1, pin.w + 2, pin.h + 2, outline);
            if(glow || pin.terminal == selected)
                graphics.renderOutline(pin.x - 2, pin.y - 2, pin.w + 4, pin.h + 4, outline);
        }

        graphics.pose().popPose();
        graphics.disableScissor();
        graphics.pose().popPose();

        // Tooltips are drawn at the window's own scale, where the mouse really is.
        for(var pin : pins) {
            if(pin.contains(mouseX, my)) {
                var lines = new ArrayList<Component>();
                lines.add(pin.name);
                if(pin.usable && pin.conductor) {
                    lines.add(Component.translatable("powergrid.gui.splice.recolor_hint"));
                    lines.add(Component.translatable("powergrid.gui.splice.label_hint"));
                }
                graphics.renderComponentTooltip(font, lines, rawMouseX, rawMouseY);
            }
        }
        for(var header : headers) {
            if(header.contains(mouseX, my))
                graphics.renderComponentTooltip(font, List.of(header.label, Component.translatable("powergrid.gui.splice.land_hint")), rawMouseX, rawMouseY);
        }
        boolean overPin = false;
        for(var pin : pins)
            overPin |= pin.contains(mouseX, my);
        if(!overPin)
            for(var target : targets)
                if(target.contains(mouseX, my))
                    graphics.renderComponentTooltip(font, target.tooltip, rawMouseX, rawMouseY);
    }

    /** A wire colour as drawn: black and brown are lifted off the dark panel, so a black wire is not a hole in it. */
    private static int shown(int rgb) {
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        int lum = (r * 3 + g * 6 + b) / 10;
        if(lum >= 0x60)
            return rgb;
        int lift = 0x60 - lum;
        return Math.min(255, r + lift) << 16 | Math.min(255, g + lift) << 8 | Math.min(255, b + lift);
    }

    /** The same colour out of focus: well under the lit wires, but still clear of the panel behind it. */
    private static int dim(int rgb) {
        int c = shown(rgb);
        int r = (c >> 16 & 0xFF) * 2 / 5 + 0x1a, g = (c >> 8 & 0xFF) * 2 / 5 + 0x1a, b = (c & 0xFF) * 2 / 5 + 0x1a;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** An axis-aligned two-pixel line; anything else falls back to steps. */
    private static void line(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        if(y1 == y2) {
            graphics.fill(Math.min(x1, x2), y1 - 1, Math.max(x1, x2) + 1, y1 + 1, color);
            return;
        }
        if(x1 == x2) {
            graphics.fill(x1 - 1, Math.min(y1, y2), x1 + 1, Math.max(y1, y2) + 1, color);
            return;
        }
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        for(int i = 0; i <= steps; ++i) {
            int x = x1 + (x2 - x1) * i / steps;
            int y = y1 + (y2 - y1) * i / steps;
            graphics.fill(x - 1, y - 1, x + 1, y + 1, color);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        mouseX /= ui;
        mouseY /= ui;
        double my = scrolledY(mouseY);
        if(button == 0) {
            for(var pin : pins) {
                if(!pin.contains(mouseX, my))
                    continue;
                if(!pin.usable)
                    return true;
                if(selected < 0) {
                    selected = pin.terminal;
                } else if(selected == pin.terminal) {
                    selected = -1;
                } else {
                    PacketDistributor.sendToServer(new SplicePayload(pos, SplicePayload.TOGGLE, selected, pin.terminal));
                    selected = -1;
                }
                return true;
            }
            for(var header : headers) {
                if(header.contains(mouseX, my)) {
                    PacketDistributor.sendToServer(new SplicePayload(pos, SplicePayload.LAND, header.hub, 0));
                    selected = -1;
                    return true;
                }
            }
            if(listLink != null && listLink.contains(mouseX, mouseY)) {
                ControlsCabinetScreen.forgetFocus();
                Minecraft.getInstance().setScreen(new ControlsCabinetScreen(pos));
                return true;
            }
            if(layoutLink != null && layoutLink.contains(mouseX, mouseY)) {
                Minecraft.getInstance().setScreen(new ControlsLayoutScreen(pos));
                return true;
            }
            for(var target : targets) {
                if(target.contains(mouseX, my)) {
                    Minecraft.getInstance().setScreen(new ControlsCabinetScreen(pos, target.slot, target.cell));
                    return true;
                }
            }
            selected = -1;
        } else if(button == 1) {
            // Right-click a pulled wire: next colour round the sequence; with shift, a label.
            var host = host();
            for(var pin : pins) {
                if(!pin.contains(mouseX, my) || !pin.usable || !pin.conductor || host == null)
                    continue;
                int hub = host.hubOf(pin.terminal);
                var run = hub < 0 ? null : host.hubRun(hub);
                var conductor = run == null ? null : run.conductor(host.conductorOf(pin.terminal));
                if(conductor != null && hasShiftDown())
                    Minecraft.getInstance().setScreen(new ConductorLabelScreen(pos, pin.terminal, pin.name, conductor.label(), conductor.colorIndex()));
                else if(conductor != null)
                    PacketDistributor.sendToServer(new SplicePayload(pos, SplicePayload.RECOLOR, pin.terminal, (conductor.colorIndex() + 1) % ConductorColors.COUNT));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The mouse's y in the scrolled content, or one far off it while the mouse is outside the scrolling part of the panel. */
    private int scrolledY(double mouseY) {
        return mouseY >= regionTop && mouseY < regionBottom ? (int) mouseY + scroll : Integer.MIN_VALUE / 2;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if(scrollMax <= 0)
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        scroll = (int) Math.max(0, Math.min(scrollMax, scroll - scrollY * 14));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
