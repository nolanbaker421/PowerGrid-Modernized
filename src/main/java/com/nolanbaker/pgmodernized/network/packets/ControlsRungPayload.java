package com.nolanbaker.pgmodernized.network.packets;

import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.nolanbaker.pgmodernized.PowerGridModernized.asResource;

/** Client writes the rung that closes a contactor's, relay's or timer's coil in a controls cabinet's rail slot. */
public record ControlsRungPayload(BlockPos pos, int slot, String rung) implements CustomPacketPayload {
    public static final int MAX_LENGTH = 200;
    public static final Type<ControlsRungPayload> TYPE = new Type<>(asResource("controls_rung"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ControlsRungPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ControlsRungPayload::pos,
            ByteBufCodecs.VAR_INT, ControlsRungPayload::slot,
            ByteBufCodecs.stringUtf8(MAX_LENGTH * 4), ControlsRungPayload::rung,
            ControlsRungPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ControlsRungPayload payload, IPayloadContext context) {
        var player = context.player();
        var level = player.level();
        if(!level.isLoaded(payload.pos) || player.distanceToSqr(payload.pos.getCenter()) > 64)
            return;
        if(level.getBlockEntity(payload.pos) instanceof ControlsCabinetBlockEntity cabinet)
            cabinet.setRung(payload.slot, payload.rung);
    }
}
