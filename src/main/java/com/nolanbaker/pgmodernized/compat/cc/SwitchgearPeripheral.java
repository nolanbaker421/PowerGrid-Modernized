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

    /** {state, closed, tripped, locked, current, rating, label, lineup, charged, trip, closeVolts, openVolts, motorVolts, remote}. */
    @LuaFunction
    public Map<String, Object> getInfo() {
        return section.describe();
    }

    /** on, off, tripped, blank, or empty. */
    @LuaFunction
    public String getState() {
        return section.stateName();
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
