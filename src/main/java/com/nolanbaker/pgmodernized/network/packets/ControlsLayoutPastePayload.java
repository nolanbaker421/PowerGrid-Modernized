package com.nolanbaker.pgmodernized.network.packets;

import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.nolanbaker.pgmodernized.PowerGridModernized.asResource;

/**
 * Client pastes a whole console layout copied from another (or the same) console in the layout
 * screen: the lettering and the lines replace what is there, and every device in the copy goes
 * where it was, moving a device of the same kind the console already has or fitting one from the
 * player's inventory. The layout is the compound the screen built from the copied console's data;
 * see {@link ControlsCabinetBlockEntity#pasteLayout}.
 */
public record ControlsLayoutPastePayload(BlockPos pos, CompoundTag layout) implements CustomPacketPayload {
    public static final Type<ControlsLayoutPastePayload> TYPE = new Type<>(asResource("controls_layout_paste"));
    public static final StreamCodec<ByteBuf, ControlsLayoutPastePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ControlsLayoutPastePayload::pos,
            ByteBufCodecs.COMPOUND_TAG, ControlsLayoutPastePayload::layout,
            ControlsLayoutPastePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ControlsLayoutPastePayload p, IPayloadContext context) {
        var player = context.player();
        var level = player.level();
        if(!level.isLoaded(p.pos) || player.distanceToSqr(p.pos.getCenter()) > 64)
            return;
        if(level.getBlockEntity(p.pos) instanceof ControlsCabinetBlockEntity cabinet)
            cabinet.pasteLayout(p.layout, player);
    }
}
