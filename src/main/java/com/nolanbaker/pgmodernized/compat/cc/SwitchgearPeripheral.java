package com.nolanbaker.pgmodernized.compat.cc;

import com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** A switchgear section: its breaker's state, current and rating, the spring and coils of its operator, and remote close and open. */
public class SwitchgearPeripheral implements IPeripheral {
    private final SwitchgearBlockEntity section;

    public SwitchgearPeripheral(SwitchgearBlockEntity section) {
        this.section = section;
    }

    /** {state, closed, tripped, locked, current, rating, label, lineup, hv, racked, charged, trip, closeVolts, openVolts, motorVolts, remote}. */
    @LuaFunction
    public Map<String, Object> getInfo() {
        return section.describe();
    }

    /** on, off, tripped, racked_out, blank, or empty. */
    @LuaFunction
    public String getState() {
        return section.stateName();
    }

    /** Whether the breaker's poles reach the bus: always on a plain section, once racked in on an HV one. */
    @LuaFunction
    public boolean isRackedIn() {
        return section.rackedIn();
    }

    /** HV only: racks an open breaker onto the bus. True when it moved. */
    @LuaFunction(mainThread = true)
    public boolean rackIn() {
        return section.rack(true, null);
    }

    /** HV only: draws an open breaker out of the bus. True when it moved. */
    @LuaFunction(mainThread = true)
    public boolean rackOut() {
        return section.rack(false, null);
    }

    @LuaFunction
    public boolean isClosed() {
        return section.breaker().closed();
    }

    @LuaFunction
    public boolean isTripped() {
        return section.breaker().state() == com.nolanbaker.pgmodernized.device.breaker.BreakerState.TRIPPED;
    }

    @LuaFunction
    public boolean isLocked() {
        return section.breaker().locked();
    }

    /** Whether the closing spring is charged: a remote close needs it. */
    @LuaFunction
    public boolean isCharged() {
        return section.actuator().charged();
    }

    /** Current (A) through the hottest pole. */
    @LuaFunction
    public double getCurrent() {
        return section.breaker().current();
    }

    /** RMS volts of bus L1 against the neutral bus. */
    @LuaFunction
    public double getVoltage() {
        return section.busVolts();
    }

    /** Real power through the breaker, kW, positive from bus to load. */
    @LuaFunction
    public double getPower() {
        return section.powerKw();
    }

    /** Trip rating (A); 0 with no breaker. */
    @LuaFunction
    public int getRating() {
        return section.breaker().isBreaker() ? section.breaker().rating() : 0;
    }

    @LuaFunction
    public String getLabel() {
        return section.breaker().label();
    }

    /** Sections sharing this bus. */
    @LuaFunction
    public int getLineupSize() {
        return section.lineupSize();
    }

    /** shunt or undervoltage: what the trip coil does. */
    @LuaFunction
    public String getTripMode() {
        return section.actuator().trip().key();
    }

    /** Closes the breaker like a pulse on the close coil: needs a charged spring and no lock or trip command. True when it closed. */
    @LuaFunction(mainThread = true)
    public boolean close() {
        return section.commandClose();
    }

    /** Opens the breaker like the trip coil. True when it opened. */
    @LuaFunction(mainThread = true)
    public boolean open() {
        return section.commandOpen();
    }

    @Override
    public @NotNull String getType() {
        return "powergrid_switchgear";
    }

    @Override
    public boolean equals(@Nullable IPeripheral other) {
        return other instanceof SwitchgearPeripheral p && p.section == section;
    }
}
