package com.nolanbaker.pgmodernized.conduit.cord;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/** Three bare terminal nodes: every cord plugged into the end lands on the same three, which joins them. */
public class CordEndBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    public CordEndBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(CordEndBlock.TERMINALS);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        var nema = getBlockState().hasProperty(CordEndBlock.NEMA) ? getBlockState().getValue(CordEndBlock.NEMA) : Nema.N5_20;
        Lang.builder().translate("gui.nema.cord_end", nema.label).style(ChatFormatting.GRAY).forGoggles(tooltip);
        return true;
    }
}
