package com.nolanbaker.pgmodernized.device.breaker;

/**
 * A high-voltage switchgear section: the same lineup section with a draw-out breaker that is
 * racked in and out by hand and closed and opened only by its coils, a computer or a PLC, and a
 * Cat6 jack on the door that puts it on the controls network as {@code powergrid_switchgear}.
 * The 3-pole frame in the door is its trip unit: its rating and curve are the breaker's.
 */
public class HvSwitchgearBlock extends SwitchgearBlock {
    public HvSwitchgearBlock(Properties properties) {
        super(properties, true);
    }

    @Override
    public boolean hv() {
        return true;
    }
}
