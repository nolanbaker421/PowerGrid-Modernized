package com.nolanbaker.pgmodernized.conduit.tray;

import com.nolanbaker.pgmodernized.network.Cat6BlockWireEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A tray block's lanes: which Cat6 cable lies in each of the ten. A cable cut or picked up gives
 * its lane back the next time the lanes are asked about, and a tray broken drops every cable in
 * it.
 */
public class CableTrayBlockEntity extends SmartBlockEntity {
    /** Lane index to the Cat6 cable lying in it. */
    private final Map<Integer, UUID> lanes = new HashMap<>();

    public CableTrayBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    /** Drops lanes whose cable is gone. */
    private void sweep() {
        if(!(level instanceof ServerLevel server) || lanes.isEmpty())
            return;
        boolean changed = lanes.values().removeIf(id -> {
            var cable = server.getEntity(id);
            return cable == null || cable.isRemoved();
        });
        if(changed)
            setChanged();
    }

    public int lanesUsed() {
        sweep();
        return lanes.size();
    }

    public boolean laneFree(int lane) {
        sweep();
        return !lanes.containsKey(lane);
    }

    public void takeLane(int lane, UUID cable) {
        lanes.put(lane, cable);
        setChanged();
    }

    /** Kills every cable lying in the tray; the lanes are then all free. */
    public void dropCables() {
        if(!(level instanceof ServerLevel server))
            return;
        for(var id : new ArrayList<>(lanes.values()))
            if(server.getEntity(id) instanceof Cat6BlockWireEntity cable && !cable.isRemoved())
                cable.kill();
        lanes.clear();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        var list = new ListTag();
        for(var e : lanes.entrySet()) {
            var c = new CompoundTag();
            c.putInt("Lane", e.getKey());
            c.putUUID("Cable", e.getValue());
            list.add(c);
        }
        tag.put("Lanes", list);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        lanes.clear();
        for(var t : tag.getList("Lanes", Tag.TAG_COMPOUND)) {
            var c = (CompoundTag) t;
            if(c.hasUUID("Cable"))
                lanes.put(c.getInt("Lane"), c.getUUID("Cable"));
        }
    }
}
