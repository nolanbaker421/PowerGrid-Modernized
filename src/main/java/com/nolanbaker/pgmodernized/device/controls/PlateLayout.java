package com.nolanbaker.pgmodernized.device.controls;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The mounting plate inside a controls cabinet: the geometry of what stands on it. Rails, ducts
 * and modules are rectangles in 16ths of the head's north frame (x to the viewer's left, y up),
 * an extension's section offset by the block's {@code sectionOffset}. The cabinet keeps positions
 * in eighths of a 16th, so the layout screen's half-pixel snap and the old fixed slots' pitch of
 * 2.75 both land on whole numbers; the helpers here take and give eighths where they say so and
 * 16ths otherwise.
 * <p>
 * A DIN rail is {@code {x1, x2, y}}: its ends and its centre line, {@link #RAIL_H} tall. A module
 * clips onto a rail with its foot {@link #RAIL_DROP} under the rail's centre line, stands
 * {@link #MODULE_H} tall and {@link #moduleW} wide for its width in slots, and must lie within the
 * rail's ends. A duct is {@code {x1, y1, x2, y2}}, {@link #DUCT_W} across whichever way it runs.
 * Nothing on the plate may overlap anything else, and everything must lie within one section's
 * inner area, {@link #INNER_X1}..{@link #INNER_X2} by {@link #INNER_Y1}..{@link #INNER_Y2} at the
 * section's offset.
 */
public final class PlateLayout {
    /** Eighths of a 16th: the unit positions are stored in. */
    public static final int E = 8;
    public static final double MODULE_H = ControlsCabinetBlock.MODULE_H, RAIL_H = 1.0, RAIL_DROP = 2.0, DUCT_W = 1.25, MIN_LEN = 1.0;
    public static final int RAIL_DROP_E = (int) (RAIL_DROP * E);
    /** The plate inside a section's walls. */
    public static final double INNER_X1 = 2.6, INNER_X2 = 13.4, INNER_Y1 = 1.6, INNER_Y2 = 14.4;
    private static final double TOL = 1e-6;

    private PlateLayout() {}

    /** A module's width across the plate for its width in slots: a slot's pitch less the gap between neighbours. */
    public static double moduleW(int width) {
        return width * ControlsCabinetBlock.RAIL_PITCH - 0.4;
    }

    /** The rails every section starts with: one under each of the old fixed rows, the width of the plate. */
    public static List<int[]> defaultRails(Vec3 off) {
        var rails = new ArrayList<int[]>();
        for(double footY : new double[] {ControlsCabinetBlock.UPPER_RAIL_Y, ControlsCabinetBlock.LOWER_RAIL_Y})
            rails.add(new int[] {eighths(INNER_X1 + off.x), eighths(INNER_X2 + off.x), eighths(footY + RAIL_DROP + off.y)});
        return rails;
    }

    /** The ducts every section starts with: one between the rows and one along the floor. */
    public static List<int[]> defaultDucts(Vec3 off) {
        var ducts = new ArrayList<int[]>();
        ducts.add(new int[] {eighths(INNER_X1 + off.x), eighths(8.25 + off.y), eighths(INNER_X2 + off.x), eighths(9.5 + off.y)});
        ducts.add(new int[] {eighths(INNER_X1 + off.x), eighths(1.75 + off.y), eighths(INNER_X2 + off.x), eighths(3.0 + off.y)});
        return ducts;
    }

    /** Where a module in the old fixed layout stood: the centre of slot {@code slot}'s body, a drive's spanning its tail slot too. Eighths. */
    public static int legacyX(int slot, int width, Vec3 off) {
        int column = slot % ControlsCabinetBlock.RAIL_COLS;
        double left = ControlsCabinetBlock.RAIL_X2 - (column + 1) * ControlsCabinetBlock.RAIL_PITCH;
        return eighths(left + ControlsCabinetBlock.RAIL_PITCH / 2 * (2 - width) + off.x);
    }

    /** The foot of a module in the old fixed layout: the upper or the lower row of its section. Eighths. */
    public static int legacyY(int slot, Vec3 off) {
        int local = slot % ControlsCabinetBlock.RAIL;
        return eighths((local / ControlsCabinetBlock.RAIL_COLS == 0 ? ControlsCabinetBlock.UPPER_RAIL_Y : ControlsCabinetBlock.LOWER_RAIL_Y) + off.y);
    }

    public static int eighths(double v) {
        return (int) Math.round(v * E);
    }

    /** A rail's rectangle, 16ths. */
    public static double[] railRect(int[] r) {
        return new double[] {r[0] / (double) E, r[2] / (double) E - RAIL_H / 2, r[1] / (double) E, r[2] / (double) E + RAIL_H / 2};
    }

    /** A duct's rectangle, 16ths. */
    public static double[] ductRect(int[] d) {
        return new double[] {d[0] / (double) E, d[1] / (double) E, d[2] / (double) E, d[3] / (double) E};
    }

    /** A module's body with its centre at {@code cx} and its foot at {@code foot} (eighths), 16ths. */
    public static double[] moduleRect(int cx, int foot, int width) {
        double w = moduleW(width), x = cx / (double) E, y = foot / (double) E;
        return new double[] {x - w / 2, y, x + w / 2, y + MODULE_H};
    }

    /** Whether two rectangles share any area; edges touching do not count. */
    public static boolean overlaps(double[] a, double[] b) {
        return a[0] < b[2] - TOL && b[0] < a[2] - TOL && a[1] < b[3] - TOL && b[1] < a[3] - TOL;
    }

    public static boolean contains(double[] rect, double x, double y) {
        return x >= rect[0] && x <= rect[2] && y >= rect[1] && y <= rect[3];
    }

    /** Whether a rectangle lies within the plate of the section at {@code off}. */
    public static boolean inside(double[] rect, Vec3 off) {
        return rect[0] >= INNER_X1 + off.x - TOL && rect[2] <= INNER_X2 + off.x + TOL && rect[1] >= INNER_Y1 + off.y - TOL && rect[3] <= INNER_Y2 + off.y + TOL;
    }

    /** Whether a rail at those eighths runs under a module body: the module's foot a rail drop below its centre line, both its edges within the rail's ends. */
    public static boolean carries(int[] rail, double[] module, int foot) {
        return rail[2] - RAIL_DROP_E == foot && rail[0] / (double) E <= module[0] + TOL && rail[1] / (double) E >= module[2] - TOL;
    }
}
