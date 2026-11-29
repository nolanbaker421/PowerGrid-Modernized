package com.nolanbaker.pgmodernized.conduit.cord;

import net.minecraft.util.StringRepresentable;

/**
 * NEMA plug and receptacle configurations the mod carries. A cord of one fits a receptacle of the
 * same, and Power Grid's own copper cord, a 5-15, fits a 5-20R as it does in the real world.
 */
public enum Nema implements StringRepresentable {
    /** 125 V, 20 A, two poles: line and neutral. */
    N5_20("5_20", "5-20", 2, 20, 0.125f),
    /** 250 V, 20 A, two poles: two lines. */
    N6_20("6_20", "6-20", 2, 20, 0.125f),
    /** 125/250 V, 20 A, three poles: two lines and a neutral. */
    N14_20("14_20", "14-20", 3, 20, 0.14f),
    /** 125/250 V, 50 A, three poles: two lines and a neutral; the range and RV plug. */
    N14_50("14_50", "14-50", 3, 50, 0.18f);

    public final String id, label;
    public final int poles, amps;
    public final float thickness;

    Nema(String id, String label, int poles, int amps, float thickness) {
        this.id = id;
        this.label = label;
        this.poles = poles;
        this.amps = amps;
        this.thickness = thickness;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public String cordId() {
        return "nema_" + id + "_cord";
    }

    /** Whether a cord of {@code plug} goes into a receptacle of this configuration; null is Power Grid's copper cord, a 5-15. */
    public boolean accepts(Nema plug) {
        return plug == null ? this == N5_20 : plug == this;
    }
}
