package com.nolanbaker.pgmodernized.network.packets;

import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import com.nolanbaker.pgmodernized.device.controls.PanelDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.nolanbaker.pgmodernized.PowerGridModernized.asResource;

/**
 * Client lays out a controls cabinet's face from the layout screen. Positions are in half-16ths of
 * the head's north frame, as the cabinet stores them.
 * <ul>
 * <li>{@link #MOVE_DEVICE}: cell {@code a} to ({@code b}, {@code c}).
 * <li>{@link #MOVE_TEXT}: text {@code a} to ({@code b}, {@code c}).
 * <li>{@link #ADD_LINE}: a mimic line from ({@code a}, {@code b}) to ({@code c}, {@code d}) in colour {@code e}.
 * <li>{@link #REMOVE_LINE}: the line with exactly those ends.
 * <li>{@link #ADD_TEXT}: lettering at ({@code a}, {@code b}), colour {@code c}, size {@code d}, the words in {@code text}.
 * <li>{@link #EDIT_TEXT}: text {@code a} gets colour {@code c}, size {@code d} and the words.
 * <li>{@link #REMOVE_TEXT}: text {@code a} comes off.
 * <li>{@link #PLACE_DEVICE}: a device of kind {@code a} (ordinal) from the player's inventory goes on at ({@code b}, {@code c}).
 * <li>{@link #REMOVE_DEVICE}: cell {@code a}'s device comes off into the player's inventory.
 * <li>{@link #ROTATE_DEVICE}: cell {@code a} turns to {@code b} quarter turns clockwise.
 * <li>{@link #SIZE_DEVICE}: cell {@code a} takes size {@code b} (an index into the cabinet's sizes).
 * </ul>
 */
public record ControlsLayoutPayload(BlockPos pos, int action, int a, int b, int c, int d, int e, String text) implements CustomPacketPayload {
    public static final int MOVE_DEVICE = 0, MOVE_TEXT = 1, ADD_LINE = 2, REMOVE_LINE = 3, ADD_TEXT = 4, EDIT_TEXT = 5, REMOVE_TEXT = 6, PLACE_DEVICE = 7, REMOVE_DEVICE = 8,
            ROTATE_DEVICE = 9, SIZE_DEVICE = 10;
    public static final int MAX_TEXT = ControlsCabinetBlockEntity.PlateText.MAX_LENGTH;
    public static final Type<ControlsLayoutPayload> TYPE = new Type<>(asResource("controls_layout"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ControlsLayoutPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos);
                buf.writeVarInt(p.action);
                buf.writeVarInt(p.a);
                buf.writeVarInt(p.b);
                buf.writeVarInt(p.c);
                buf.writeVarInt(p.d);
                buf.writeVarInt(p.e);
                buf.writeUtf(p.text, MAX_TEXT * 4);
            },
            buf -> new ControlsLayoutPayload(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(MAX_TEXT * 4)));

    public static ControlsLayoutPayload of(BlockPos pos, int action, int a, int b, int c) {
        return new ControlsLayoutPayload(pos, action, a, b, c, 0, 0, "");
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ControlsLayoutPayload p, IPayloadContext context) {
        var player = context.player();
        var level = player.level();
        if(!level.isLoaded(p.pos) || player.distanceToSqr(p.pos.getCenter()) > 64)
            return;
        if(!(level.getBlockEntity(p.pos) instanceof ControlsCabinetBlockEntity cabinet))
            return;
        var words = p.text.length() > MAX_TEXT ? p.text.substring(0, MAX_TEXT) : p.text;
        switch(p.action) {
            case MOVE_DEVICE -> cabinet.moveDevice(p.a, p.b / 2.0, p.c / 2.0);
            case MOVE_TEXT -> cabinet.moveText(p.a, p.b / 2.0, p.c / 2.0);
            case ADD_LINE -> cabinet.addLine(p.a, p.b, p.c, p.d, p.e);
            case REMOVE_LINE -> cabinet.removeLineAt(p.a, p.b, p.c, p.d);
            case ADD_TEXT -> cabinet.addText(p.a / 2.0, p.b / 2.0, words, p.c, p.d, player);
            case EDIT_TEXT -> cabinet.setText(p.a, words, p.c, p.d);
            case REMOVE_TEXT -> cabinet.setText(p.a, "", 0, 0);
            case PLACE_DEVICE -> {
                var device = PanelDevice.fromOrdinal(p.a);
                if(device != null)
                    cabinet.placeFromInventory(device, p.b / 2.0, p.c / 2.0, player);
            }
            case REMOVE_DEVICE -> cabinet.removeDevice(p.a, player, true);
            case ROTATE_DEVICE -> cabinet.setDeviceRotation(p.a, p.b);
            case SIZE_DEVICE -> cabinet.setDeviceSize(p.a, p.b);
            default -> {}
        }
    }
}
