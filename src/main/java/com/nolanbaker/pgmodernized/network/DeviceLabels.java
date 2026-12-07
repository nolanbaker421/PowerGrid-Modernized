package com.nolanbaker.pgmodernized.network;

import com.nolanbaker.pgmodernized.util.Labels;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.patryk3211.powergrid.utility.Lang;

/**
 * A name tag or the label maker on any networked device, a line voltmeter, a VFD, a radio, labels
 * it. The label shows in goggles and, on a cabinet's internal network, is the alias the PLC's
 * Device call, Lua and Rungs blocks know the device by, in place of {@code voltmeter1}. Devices
 * that label themselves, the controls cabinet's door, are left to their own handling.
 */
public final class DeviceLabels {
    private DeviceLabels() {}

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        var stack = event.getItemStack();
        if(!Labels.isTag(stack))
            return;
        var player = event.getEntity();
        if(player.isShiftKeyDown() || !player.mayBuild())
            return;
        var level = event.getLevel();
        var pos = event.getPos();
        if(!(level.getBlockEntity(pos) instanceof INetworkJack device) || !device.takesDeviceLabel())
            return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if(level.isClientSide)
            return;
        var jack = device.networkJack();
        String text = Labels.text(stack);
        jack.setLabel(text);
        Labels.consume(player, stack);
        var be = jack.owner();
        be.setChanged();
        if(be instanceof SmartBlockEntity smart)
            smart.sendData();
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6f, 1.4f);
        var name = level.getBlockState(pos).getBlock().getName();
        player.displayClientMessage(jack.label().isEmpty()
                ? Lang.builder().translate("message.device.label_cleared", name).style(ChatFormatting.GRAY).component()
                : Lang.builder().translate("message.device.labelled", name, jack.label()).style(ChatFormatting.GRAY).component(), true);
    }
}
