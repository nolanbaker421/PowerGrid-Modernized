package com.nolanbaker.pgmodernized.compat.oc;

import com.nolanbaker.pgmodernized.device.breaker.BreakerState;
import com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity;
import li.cil.oc.api.machine.Arguments;
import li.cil.oc.api.machine.Callback;
import li.cil.oc.api.machine.Context;
import li.cil.oc.api.network.Environment;
import li.cil.oc.api.network.Message;
import li.cil.oc.api.network.Node;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Switchgear section that plugs straight into OpenComputers cables as component "powergrid_switchgear". */
public class OCSwitchgearBlockEntity extends SwitchgearBlockEntity implements Environment {
    private final Node ocNode = OCNodeSupport.create(this, "powergrid_switchgear");

    public OCSwitchgearBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void tick() {
        super.tick();
        OCNodeSupport.tick(this, ocNode);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        OCNodeSupport.remove(ocNode);
    }

    @Override
    public void remove() {
        super.remove();
        OCNodeSupport.remove(ocNode);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        OCNodeSupport.load(tag, registries, ocNode, clientPacket);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        OCNodeSupport.save(tag, registries, ocNode, clientPacket);
    }

    @Override public Node node() { return ocNode; }
    @Override public void onConnect(Node node) {}
    @Override public void onDisconnect(Node node) {}
    @Override public void onMessage(Message message) {}

    private static Object[] result(Object... values) {
        return values;
    }

    @Callback(direct = true, doc = "function():table -- {state, closed, tripped, locked, current, rating, label, lineup, charged, trip, closeVolts, openVolts, motorVolts, remote}.")
    public Object[] getInfo(Context context, Arguments args) {
        return result(describe());
    }

    @Callback(direct = true, doc = "function():boolean -- Whether the breaker's poles reach the bus: always on a plain section, once racked in on an HV one.")
    public Object[] isRackedIn(Context context, Arguments args) {
        return result(rackedIn());
    }

    @Callback(doc = "function():boolean -- HV only: racks an open breaker onto the bus. True when it moved.")
    public Object[] rackIn(Context context, Arguments args) {
        return result(rack(true, null));
    }

    @Callback(doc = "function():boolean -- HV only: draws an open breaker out of the bus. True when it moved.")
    public Object[] rackOut(Context context, Arguments args) {
        return result(rack(false, null));
    }

    @Callback(direct = true, doc = "function():string -- on, off, tripped, racked_out, blank, or empty.")
    public Object[] getState(Context context, Arguments args) {
        return result(stateName());
    }

    @Callback(direct = true, doc = "function():boolean -- Whether the breaker is closed.")
    public Object[] isClosed(Context context, Arguments args) {
        return result(breaker().closed());
    }

    @Callback(direct = true, doc = "function():boolean -- Whether the breaker has tripped.")
    public Object[] isTripped(Context context, Arguments args) {
        return result(breaker().state() == BreakerState.TRIPPED);
    }

    @Callback(direct = true, doc = "function():boolean -- Whether a lockout is on the handle.")
    public Object[] isLocked(Context context, Arguments args) {
        return result(breaker().locked());
    }

    @Callback(direct = true, doc = "function():boolean -- Whether the closing spring is charged: a remote close needs it.")
    public Object[] isCharged(Context context, Arguments args) {
        return result(actuator().charged());
    }

    @Callback(direct = true, doc = "function():number -- Current (A) through the hottest pole.")
    public Object[] getCurrent(Context context, Arguments args) {
        return result((double) breaker().current());
    }

    @Callback(direct = true, doc = "function():number -- RMS volts of bus L1 against the neutral bus.")
    public Object[] getVoltage(Context context, Arguments args) {
        return result(busVolts());
    }

    @Callback(direct = true, doc = "function():number -- Real power through the breaker, kW, positive from bus to load.")
    public Object[] getPower(Context context, Arguments args) {
        return result(powerKw());
    }

    @Callback(direct = true, doc = "function():number -- Trip rating (A); 0 with no breaker.")
    public Object[] getRating(Context context, Arguments args) {
        return result((double) (breaker().isBreaker() ? breaker().rating() : 0));
    }

    @Callback(direct = true, doc = "function():string -- The breaker's label.")
    public Object[] getLabel(Context context, Arguments args) {
        return result(breaker().label());
    }

    @Callback(direct = true, doc = "function():number -- Sections sharing this bus.")
    public Object[] getLineupSize(Context context, Arguments args) {
        return result(lineupSize());
    }

    @Callback(direct = true, doc = "function():string -- shunt or undervoltage: what the trip coil does.")
    public Object[] getTripMode(Context context, Arguments args) {
        return result(actuator().trip().key());
    }

    @Callback(doc = "function():boolean -- Closes the breaker like a pulse on the close coil: needs a charged spring and no lock or trip command. True when it closed.")
    public Object[] close(Context context, Arguments args) {
        return result(commandClose());
    }

    @Callback(doc = "function():boolean -- Opens the breaker like the trip coil. True when it opened.")
    public Object[] open(Context context, Arguments args) {
        return result(commandOpen());
    }
}
