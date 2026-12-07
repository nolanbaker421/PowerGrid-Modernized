package com.nolanbaker.pgmodernized.network.packets;

import com.nolanbaker.pgmodernized.client.DeviceScanScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.nolanbaker.pgmodernized.PowerGridModernized.asResource;

/** Server answers a {@link DeviceScanPayload} with the report {@code DeviceScan.report} built. */
public record DeviceScanResultPayload(BlockPos pos, CompoundTag report) implements CustomPacketPayload {
    public static final Type<DeviceScanResultPayload> TYPE = new Type<>(asResource("device_scan_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeviceScanResultPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, DeviceScanResultPayload::pos,
            ByteBufCodecs.COMPOUND_TAG, DeviceScanResultPayload::report,
            DeviceScanResultPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client only; the screen class is never touched on a server. */
    public static void handle(DeviceScanResultPayload payload, IPayloadContext context) {
        DeviceScanScreen.receive(payload.pos, payload.report);
    }
}
