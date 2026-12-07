package com.nolanbaker.pgmodernized.conduit;

import com.nolanbaker.pgmodernized.conduit.splice.DeviceSpliceHost;
import com.nolanbaker.pgmodernized.conduit.splice.IDeviceSpliceHost;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/**
 * One knockout, four studs. Whenever the set of wires pulled through the run changes, the first
 * four are spliced to L1, L2, L3 and N in that order, leaving every splice the player made alone,
 * so a run that ends here leaves as hanging wire with nothing to edit.
 */
public class ConduitTerminalBlockEntity extends ElectricBlockEntity implements IDeviceSpliceHost, IHaveGoggleInformation {
    private DeviceSpliceHost deviceHubs;
    private int landedKey = -1;
    /** Set on loading a save without the key: adopt the run as landed instead of landing it again. */
    private boolean adoptLanded;

    public ConduitTerminalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(20);
    }

    @Override
    public DeviceSpliceHost deviceHubs() {
        if(deviceHubs == null)
            deviceHubs = new DeviceSpliceHost(this, ConduitTerminalBlock.LAYOUT);
        return deviceHubs;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        deviceHubs().buildCircuit(builder);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Override
    public ConduitSize maxConduit() {
        return ConduitSize.ONE;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(level == null || level.isClientSide)
            return;
        deviceHubs().lazyTick();
        var run = hubRun(0);
        int key = 0;
        if(run != null) {
            for(var conductor : run.conductors())
                key |= 1 << conductor.slot();
        }
        if(key != landedKey) {
            // A world saved before the key was kept lands nothing on its first look: the splices it has are the player's.
            boolean adopt = adoptLanded;
            adoptLanded = false;
            landedKey = key;
            if(key != 0 && !adopt)
                splices().landNew(0);
        }
    }

    // ---- persistence ----

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        deviceHubs().write(tag, registries, clientPacket);
        tag.putInt("LandedKey", landedKey);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        deviceHubs().write(tag, registries, false);
        tag.putInt("LandedKey", landedKey);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        deviceHubs().read(tag, registries, clientPacket);
        if(tag.contains("LandedKey"))
            landedKey = tag.getInt("LandedKey");
        else
            adoptLanded = !splices().list().isEmpty();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        Lang.builder().translate("gui.conduit_terminal.title").style(ChatFormatting.GRAY).forGoggles(tooltip);
        deviceHubs().addGoggleLines(tooltip, isPlayerSneaking);
        return true;
    }
}
