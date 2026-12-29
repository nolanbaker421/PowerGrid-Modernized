package com.nolanbaker.pgmodernized.network.packets;

import com.nolanbaker.pgmodernized.device.controls.ControlLogic;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.nolanbaker.pgmodernized.PowerGridModernized.asResource;

/**
 * Client edits a controls cabinet from its screen.
 * @param action {@link #WIRE} wires cell {@code a} to channel index {@code b} (slot * 8 + channel, or -1);
 *               {@link #COLOR} gives the light in cell {@code a} colour {@code b};
 *               {@link #REMOVE_DEVICE} takes the device out of cell {@code a};
 *               {@link #REMOVE_MODULE} takes the module off rail slot {@code a};
 *               the rest set a relay device in slot {@code a}: {@link #COIL} its coil voltage (ordinal),
 *               {@link #FLA} its overload's full-load amps in tenths, {@link #RESET_OL} resets the overload,
 *               {@link #TIMER_MODE} and {@link #TIMER_TIME} (tenths of a second), {@link #VM_NOMINAL} (index into
 *               the nominal volts), {@link #VM_UNDER} and {@link #VM_OVER} (percent), {@link #VM_DELAY} (tenths),
 *               {@link #VM_SEQ} (0 off, 1 L1 L2 L3, 2 L1 L3 L2), {@link #REMOVE_POLE} and {@link #REMOVE_OVERLOAD};
 *               a protective relay's {@link #PR_FUNCTION}, {@link #PR_UNIT} (Q number), {@link #PR_PICKUP}, {@link #PR_DELAY}
 *               (tenths) and {@link #PR_RESET}.
 */
public record ControlsPayload(BlockPos pos, int action, int a, int b) implements CustomPacketPayload {
    public static final int WIRE = 0, COLOR = 1, REMOVE_DEVICE = 2, REMOVE_MODULE = 3, BACKLIGHT = 4;
    public static final int COIL = 5, FLA = 6, RESET_OL = 7, TIMER_MODE = 8, TIMER_TIME = 9, VM_NOMINAL = 10, VM_UNDER = 11, VM_OVER = 12, VM_DELAY = 13, VM_SEQ = 14,
            REMOVE_POLE = 15, REMOVE_OVERLOAD = 16, DRIVE_VOLTS = 17, DRIVE_HZ = 18, DRIVE_RAMP = 19, VM_MODE = 20, VM_CRITERIA = 21, PSU_VOLTS = 22, DRIVE_MODE = 23,
            PR_FUNCTION = 24, PR_UNIT = 25, PR_PICKUP = 26, PR_DELAY = 27, PR_RESET = 28, STATION_ID = 29;
    public static final Type<ControlsPayload> TYPE = new Type<>(asResource("controls"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ControlsPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ControlsPayload::pos,
            ByteBufCodecs.VAR_INT, ControlsPayload::action,
            ByteBufCodecs.VAR_INT, ControlsPayload::a,
            ByteBufCodecs.VAR_INT, ControlsPayload::b,
            ControlsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ControlsPayload payload, IPayloadContext context) {
        var player = context.player();
        var level = player.level();
        if(!level.isLoaded(payload.pos) || player.distanceToSqr(payload.pos.getCenter()) > 64)
            return;
        if(!(level.getBlockEntity(payload.pos) instanceof ControlsCabinetBlockEntity cabinet))
            return;
        switch(payload.action) {
            case WIRE -> cabinet.setWire(payload.a, payload.b);
            case COLOR -> cabinet.setColor(payload.a, payload.b);
            case REMOVE_DEVICE -> cabinet.removeDevice(payload.a, player);
            case REMOVE_MODULE -> cabinet.removeModule(payload.a, player);
            case BACKLIGHT -> cabinet.setBacklight(payload.a, payload.b);
            case COIL -> cabinet.setCoil(payload.a, payload.b);
            case FLA -> cabinet.setFla(payload.a, payload.b);
            case RESET_OL -> cabinet.resetOverload(payload.a, player);
            case TIMER_MODE -> cabinet.setTimer(payload.a, payload.b, cabinet.timer(payload.a).tenths);
            case TIMER_TIME -> cabinet.setTimer(payload.a, cabinet.timer(payload.a).mode.ordinal(), payload.b);
            case VM_NOMINAL, VM_UNDER, VM_OVER, VM_DELAY, VM_SEQ -> {
                var m = cabinet.monitor(payload.a);
                int nominal = m.nominal, under = m.underPercent, over = m.overPercent, delay = m.delayTenths, seq = cabinet.monitorSequenceMode(payload.a);
                switch(payload.action) {
                    case VM_NOMINAL -> nominal = ControlLogic.Monitor.NOMINALS[Math.floorMod(payload.b, ControlLogic.Monitor.NOMINALS.length)];
                    case VM_UNDER -> under = payload.b;
                    case VM_OVER -> over = payload.b;
                    case VM_DELAY -> delay = payload.b;
                    default -> seq = payload.b;
                }
                cabinet.setMonitor(payload.a, nominal, under, over, delay, seq);
            }
            case DRIVE_VOLTS, DRIVE_HZ, DRIVE_RAMP -> cabinet.setDrive(payload.a, payload.action - DRIVE_VOLTS, payload.b);
            case VM_MODE -> cabinet.setMonitorMode(payload.a, payload.b, cabinet.monitorCriteria(payload.a));
            case VM_CRITERIA -> cabinet.setMonitorMode(payload.a, cabinet.monitorMode(payload.a), payload.b);
            case PSU_VOLTS -> cabinet.setPsuVolts(payload.a, payload.b);
            case STATION_ID -> cabinet.setStationId(payload.a, payload.b);
            case DRIVE_MODE -> cabinet.setDriveMode(payload.a, payload.b);
            case REMOVE_POLE -> cabinet.removePole(payload.a);
            case REMOVE_OVERLOAD -> cabinet.removeOverload(payload.a);
            case PR_FUNCTION, PR_UNIT, PR_PICKUP, PR_DELAY -> {
                var p = cabinet.protection(payload.a);
                int function = p.function, unit = p.unit, pickup = p.pickup, delay = p.delayTenths;
                switch(payload.action) {
                    case PR_FUNCTION -> function = payload.b;
                    case PR_UNIT -> unit = payload.b;
                    case PR_PICKUP -> pickup = payload.b;
                    default -> delay = payload.b;
                }
                cabinet.setProtection(payload.a, function, unit, pickup, delay);
            }
            case PR_RESET -> cabinet.resetProtection(payload.a);
            default -> {}
        }
    }
}
