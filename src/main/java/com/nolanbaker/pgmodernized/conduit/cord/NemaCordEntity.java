package com.nolanbaker.pgmodernized.conduit.cord;

import com.nolanbaker.pgmodernized.PowerGridModernized;
import com.nolanbaker.pgmodernized.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.CordEntity;
import org.patryk3211.powergrid.electricity.wire.powercord.ICordEndpoint;

import java.util.List;

/**
 * A NEMA cord: Power Grid's power cord with a third pole for the 14 configurations, and a body
 * that lies on the floor between its plugs instead of hanging, snaking as it was thrown down.
 * The third wire's terminals are kept here, since the endpoints come back from disk as plain
 * auto endpoints; a two-pole end leaves the third wire unmade, so a 14 cord into a two-terminal
 * machine carries its two lines and no neutral.
 */
public class NemaCordEntity extends CordEntity {
    private int terminal3a = -1, terminal3b = -1;
    @Nullable
    private ElectricWire wire3;
    private long seed;

    public NemaCordEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    public static NemaCordEntity create(Level level, ICordEndpoint a, ICordEndpoint b, ItemStack item) {
        var entity = new NemaCordEntity(ModEntities.NEMA_CORD.get(), level);
        entity.setItem(item.getItem(), item.getCount());
        entity.seed = level.getRandom().nextLong();
        entity.terminal3a = a instanceof NemaCordEndpoint n ? n.terminal3() : -1;
        entity.terminal3b = b instanceof NemaCordEndpoint n ? n.terminal3() : -1;
        entity.setEndpoint1(a);
        entity.setEndpoint2(b);
        var pa = a.getExactPosition(level);
        var pb = b.getExactPosition(level);
        var entry = entity.getWireEntry();
        float h = entry != null ? entry.horizontalCoefficient() : 1, v = entry != null ? entry.verticalCoefficient() : 1;
        double dx = (pa.x - pb.x) * h, dy = (pa.y - pb.y) * v, dz = (pa.z - pb.z) * h;
        entity.placedLength = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        entity.refreshTerminalPositions();
        entity.setXRot(0);
        entity.setOldPosAndRot();
        entity.reapplyPosition();
        if(entry != null && entry.colorable())
            entity.setColor(0x202020);
        return entity;
    }

    public long seed() {
        return seed;
    }

    public Nema nema() {
        return getItem() instanceof NemaCordItem cord ? cord.nema() : Nema.N5_20;
    }

    /** The cord's body in level space, from the first plug to the second. */
    public List<Vec3> path() {
        return CordPath.points(level(), terminalPos1, terminalPos2, seed, radius());
    }

    public float radius() {
        var entry = getWireEntry();
        return (entry != null ? entry.wireThickness() : nema().thickness) / 2;
    }

    // ---- the third pole ----

    @Nullable
    private static BlockPos posOf(@Nullable Object endpoint) {
        return endpoint instanceof ICordEndpoint cord && cord.getEndpoint1() instanceof BlockWireEndpoint block ? block.getPos() : null;
    }

    @Override
    public void makeWire() {
        super.makeWire();
        if(wire3 != null) {
            wire3.remove();
            wire3 = null;
        }
        var pa = posOf(getEndpoint1());
        var pb = posOf(getEndpoint2());
        if(terminal3a < 0 || terminal3b < 0 || pa == null || pb == null || level().isClientSide || isRemoved())
            return;
        try {
            wire3 = GlobalElectricNetworks.makeConnection(level(), new BlockWireEndpoint(pa, terminal3a), new BlockWireEndpoint(pb, terminal3b), this, new WorldNetworks.ComplexId(getUUID(), 2));
        } catch(RuntimeException e) {
            PowerGridModernized.LOGGER.error("Failed to make a NEMA cord's third wire", e);
        }
    }

    @Override
    public void dropWire() {
        super.dropWire();
        if(wire3 != null) {
            wire3.remove();
            wire3 = null;
        }
    }

    // ---- where it lies ----

    @Override
    protected AABB makeBoundingBox() {
        if(terminalPos1 == null || terminalPos2 == null)
            return super.makeBoundingBox();
        return CordPath.bounds(path(), radius());
    }

    @Override
    public AABB calculateClientBoundingBox() {
        if(terminalPos1 == null || terminalPos2 == null)
            return super.calculateClientBoundingBox();
        return CordPath.bounds(path(), radius());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        nbt.putInt("Terminal3A", terminal3a);
        nbt.putInt("Terminal3B", terminal3b);
        nbt.putLong("Seed", seed);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        terminal3a = nbt.contains("Terminal3A") ? nbt.getInt("Terminal3A") : -1;
        terminal3b = nbt.contains("Terminal3B") ? nbt.getInt("Terminal3B") : -1;
        seed = nbt.getLong("Seed");
    }
}
