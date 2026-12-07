package com.nolanbaker.pgmodernized.network.packets;

import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.nolanbaker.pgmodernized.PowerGridModernized.asResource;

/** The scan screen asks the cabinet's server side for a fresh look at the devices on its internal network. */
public record DeviceScanPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<DeviceScanPayload> TYPE = new Type<>(asResource("device_scan"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeviceScanPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, DeviceScanPayload::pos,
            DeviceScanPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DeviceScanPayload payload, IPayloadContext context) {
        var player = context.player();
        var level = player.level();
        if(!level.isLoaded(payload.pos) || player.distanceToSqr(payload.pos.getCenter()) > 64)
            return;
        if(!(level.getBlockEntity(payload.pos) instanceof ControlsCabinetBlockEntity cabinet))
            return;
        context.reply(new DeviceScanResultPayload(payload.pos, cabinet.scanDevices()));
    }
}
