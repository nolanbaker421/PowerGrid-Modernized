package com.nolanbaker.pgmodernized.conduit.cord;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;

/**
 * A cord endpoint with a third pole: Power Grid's auto endpoint carries two terminals, which is a
 * cord's line and neutral or two lines; a NEMA 14 receptacle has a neutral besides its two lines.
 * The third terminal rides here only until the cord entity is made, which keeps it itself: Power
 * Grid reads endpoints back from disk by their type, as plain auto endpoints.
 */
public class NemaCordEndpoint extends AutoCordEndpoint {
    private final int terminal3;

    public NemaCordEndpoint(BlockPos pos, int terminal1, int terminal2, int terminal3, Vec3 placement, Direction plugFacing) {
        super(pos, terminal1, terminal2, placement, plugFacing);
        this.terminal3 = terminal3;
    }

    /** The third pole's terminal, or -1 for a two-pole receptacle. */
    public int terminal3() {
        return terminal3;
    }

    public BlockWireEndpoint getEndpoint3() {
        return new BlockWireEndpoint(getPosition(), terminal3);
    }
}
