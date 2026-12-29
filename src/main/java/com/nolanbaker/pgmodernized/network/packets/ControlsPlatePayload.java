package com.nolanbaker.pgmodernized.network.packets;

import com.nolanbaker.pgmodernized.device.controls.ControlModule;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.nolanbaker.pgmodernized.PowerGridModernized.asResource;

/**
 * Client lays out a controls cabinet's mounting plate from the layout screen's Plate tab.
 * Positions are in eighths of a 16th of the head's north frame, as the cabinet stores them
 * (see {@code PlateLayout}).
 * <ul>
 * <li>{@link #ADD_RAIL}: a DIN rail from {@code a} to {@code b} on the line {@code c}.
 * <li>{@link #MOVE_RAIL}: rail {@code a} now runs from {@code b} to {@code c} on the line {@code d}; its modules ride along.
 * <li>{@link #REMOVE_RAIL}: rail {@code a} comes off, if nothing stands on it.
 * <li>{@link #ADD_DUCT}: a wiring duct over ({@code a}, {@code b})..({@code c}, {@code d}).
 * <li>{@link #MOVE_DUCT}: duct {@code a} now lies over ({@code b}, {@code c})..({@code d}, {@code e}).
 * <li>{@link #REMOVE_DUCT}: duct {@code a} comes off.
 * <li>{@link #PLACE_MODULE}: a module of kind {@code a} (ordinal) from the player's inventory goes on, centred at {@code b} with its foot at {@code c}.
 * <li>{@link #MOVE_MODULE}: slot {@code a}'s module stands centred at {@code b} with its foot at {@code c}.
 * <li>{@link #REMOVE_MODULE}: slot {@code a}'s module comes off into the player's inventory.
 * </ul>
 * The cabinet refuses anything that would leave the plate, overlap, or stand off a rail, and tells the player why.
 */
public record ControlsPlatePayload(BlockPos pos, int action, int a, int b, int c, int d, int e) implements CustomPacketPayload {
    public static final int ADD_RAIL = 0, MOVE_RAIL = 1, REMOVE_RAIL = 2, ADD_DUCT = 3, MOVE_DUCT = 4, REMOVE_DUCT = 5, PLACE_MODULE = 6, MOVE_MODULE = 7, REMOVE_MODULE = 8;
    public static final Type<ControlsPlatePayload> TYPE = new Type<>(asResource("controls_plate"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ControlsPlatePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos);
                buf.writeVarInt(p.action);
                buf.writeInt(p.a);
                buf.writeInt(p.b);
                buf.writeInt(p.c);
                buf.writeInt(p.d);
                buf.writeInt(p.e);
            },
            buf -> new ControlsPlatePayload(buf.readBlockPos(), buf.readVarInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt()));

    public static ControlsPlatePayload of(BlockPos pos, int action, int a, int b, int c) {
        return new ControlsPlatePayload(pos, action, a, b, c, 0, 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ControlsPlatePayload p, IPayloadContext context) {
        var player = context.player();
        var level = player.level();
        if(!level.isLoaded(p.pos) || player.distanceToSqr(p.pos.getCenter()) > 64)
            return;
        if(!(level.getBlockEntity(p.pos) instanceof ControlsCabinetBlockEntity cabinet))
            return;
        switch(p.action) {
            case ADD_RAIL -> cabinet.addRail(p.a, p.b, p.c, player);
            case MOVE_RAIL -> cabinet.setRail(p.a, p.b, p.c, p.d, player);
            case REMOVE_RAIL -> cabinet.removeRail(p.a, player);
            case ADD_DUCT -> cabinet.addDuct(p.a, p.b, p.c, p.d, player);
            case MOVE_DUCT -> cabinet.setDuct(p.a, p.b, p.c, p.d, p.e, player);
            case REMOVE_DUCT -> cabinet.removeDuct(p.a, player);
            case PLACE_MODULE -> {
                var module = ControlModule.fromOrdinal(p.a);
                if(module != null)
                    cabinet.placeModuleFromInventory(module, p.b, p.c, player);
            }
            case MOVE_MODULE -> cabinet.moveModule(p.a, p.b, p.c, player);
            case REMOVE_MODULE -> cabinet.removeModule(p.a, player, true);
            default -> {}
        }
    }
}
