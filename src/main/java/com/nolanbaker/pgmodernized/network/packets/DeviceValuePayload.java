package com.nolanbaker.pgmodernized.network.packets;

import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import com.nolanbaker.pgmodernized.device.controls.StationBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.nolanbaker.pgmodernized.PowerGridModernized.asResource;

/**
 * Client works a door device that is dragged rather than clicked: a dial, slider, knob, selector
 * or rotary switch on a controls cabinet's door or a control station. {@link #STEP} nudges it by
 * one step in {@code value}'s direction (a click, or the scroll wheel); {@link #SET} puts it at
 * {@code value}, a percent or a position, as the drag goes.
 */
public record DeviceValuePayload(BlockPos pos, int cell, int action, int value) implements CustomPacketPayload {
    public static final int STEP = 0, SET = 1;
    public static final Type<DeviceValuePayload> TYPE = new Type<>(asResource("device_value"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeviceValuePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, DeviceValuePayload::pos,
            ByteBufCodecs.VAR_INT, DeviceValuePayload::cell,
            ByteBufCodecs.VAR_INT, DeviceValuePayload::action,
            ByteBufCodecs.VAR_INT, DeviceValuePayload::value,
            DeviceValuePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DeviceValuePayload payload, IPayloadContext context) {
        var player = context.player();
        var level = player.level();
        if(!level.isLoaded(payload.pos) || player.distanceToSqr(payload.pos.getCenter()) > 64)
            return;
        var be = level.getBlockEntity(payload.pos);
        if(be instanceof ControlsCabinetBlockEntity cabinet)
            cabinet.deviceInput(payload.cell, payload.action, payload.value, player);
        else if(be instanceof StationBlockEntity station)
            station.deviceInput(payload.cell, payload.action, payload.value, player);
    }
}
