package com.nolanbaker.pgmodernized.compat.sta;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.multyfora.sta.instrument.Alarm;
import net.multyfora.sta.instrument.Channel;
import net.multyfora.sta.instrument.SystemLinkBlockEntity;
import net.multyfora.sta.instrument.SystemProbe;
import net.multyfora.sta.instrument.SystemReading;
import net.multyfora.sta.radiation.RadiationExposure;
import net.multyfora.sta.reactor.ReactorFaults;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.multyfora.sta.instrument.Channel.*;

/**
 * The side of {@link StaCompat} that names Split the Atom's classes. Its instruments read any
 * plant block through one probe that returns a reading of a system kind (reactor, steam
 * generator, turbine, pump, and so on) with that kind's channels and alarms; this module reads
 * the same probe at the block it was linked to, or takes the reading a System Link block holds,
 * and keeps it for half a second since a probe surveys the whole system. Server side only.
 */
final class StaProbe {
    private StaProbe() {}

    /** Ticks a reading is kept before the plant is asked again. */
    private static final int REFRESH = 10;

    /** One module's memory: the probe's own, the last reading and when it was taken. */
    static final class Memory {
        final SystemProbe.Memory probe = new SystemProbe.Memory();
        @Nullable
        SystemReading reading;
        long tick = Long.MIN_VALUE;
    }

    static Object newMemory() {
        return new Memory();
    }

    static boolean measurable(Level level, BlockPos pos) {
        return SystemProbe.measurable(level, pos) || level.getBlockEntity(pos) instanceof SystemLinkBlockEntity;
    }

    /** The linked system's reading, at most {@link #REFRESH} ticks old; null when the link is unloaded or answers nothing. */
    @Nullable
    static SystemReading reading(Level level, BlockPos link, @Nullable Object memory) {
        if(!(memory instanceof Memory m) || !level.isLoaded(link))
            return null;
        long now = level.getGameTime();
        if(m.tick == Long.MIN_VALUE || now - m.tick >= REFRESH || now < m.tick) {
            m.tick = now;
            m.reading = level.getBlockEntity(link) instanceof SystemLinkBlockEntity be ? be.reading() : SystemProbe.probe(level, link, link, m.probe);
        }
        return m.reading;
    }

    /**
     * One reading by tag part. The empty part is 1 while the link answers; RAD the dose rate in
     * grays an hour at the link, or at the cabinet when there is none; KIND the system kind's
     * number; FAULT 1 while any red alarm is up; ALARM the worst alarm's number plus one, 0 for
     * none; a channel's own name its value; an alarm's own name 1 or 0; and TEMP, PRESS, RODS,
     * FLOW, POWER (or MW), LEVEL and RPM the nearest channel the system has. NaN otherwise.
     */
    static double read(Level level, @Nullable BlockPos link, @Nullable Object memory, String what, BlockPos cabinet) {
        if(what.equals("RAD")) {
            var at = link != null ? link : cabinet;
            return level instanceof ServerLevel server ? RadiationExposure.dosePerHourAt(server, Vec3.atCenterOf(at)) : Double.NaN;
        }
        if(link == null)
            return what.isEmpty() ? 0 : Double.NaN;
        var reading = reading(level, link, memory);
        if(what.isEmpty())
            return reading == null ? 0 : 1;
        if(reading == null)
            return Double.NaN;
        switch(what) {
            case "KIND" -> {
                return reading.kind().ordinal();
            }
            case "FAULT" -> {
                return reading.anyFault() ? 1 : 0;
            }
            case "ALARM" -> {
                var worst = reading.worst();
                return worst == null ? 0 : worst.ordinal() + 1;
            }
            default -> {}
        }
        var channel = channelFor(reading, what);
        if(channel != null)
            return reading.value(channel);
        var alarm = alarmNamed(what);
        if(alarm != null && reading.kind().alarms().contains(alarm))
            return reading.active(alarm) ? 1 : 0;
        return Double.NaN;
    }

    @Nullable
    private static Channel channelNamed(String name) {
        try {
            return Channel.valueOf(name);
        } catch(IllegalArgumentException e) {
            return null;
        }
    }

    @Nullable
    private static Alarm alarmNamed(String name) {
        try {
            return Alarm.valueOf(name);
        } catch(IllegalArgumentException e) {
            return null;
        }
    }

    /** A channel by its own name, or the first the system has of those a short name stands for. */
    @Nullable
    private static Channel channelFor(SystemReading reading, String what) {
        var direct = channelNamed(what);
        if(direct != null)
            return reading.has(direct) ? direct : null;
        List<Channel> stand = switch(what) {
            case "TEMP" -> List.of(CORE_TEMPERATURE, TEMPERATURE, INLET_TEMPERATURE, BASIN_TEMPERATURE, FUEL_TEMPERATURE);
            case "PRESS" -> List.of(PRESSURE, INLET_PRESSURE, SHELL_PRESSURE);
            case "RODS" -> List.of(ROD_INSERTION);
            case "FLOW" -> List.of(PRIMARY_FLOW, STEAM_FLOW, COOLANT_FLOW, FEED_FLOW, SPRAY_FLOW, CONDENSING, NET_FLOW);
            case "POWER", "MW" -> List.of(FISSION_POWER, OUTPUT, ELECTRIC_OUTPUT);
            case "LEVEL" -> List.of(COOLANT_LEVEL, WATER_LEVEL, BASIN_LEVEL, HOTWELL, CHARGE);
            case "RPM" -> List.of(SPEED);
            default -> List.of();
        };
        for(var channel : stand)
            if(reading.has(channel))
                return channel;
        return null;
    }

    /** The reactor vessel the link stands for, its controller when it has one, or null. */
    @Nullable
    private static SteelVatBlockEntity vatAt(Level level, BlockPos link) {
        if(!level.isLoaded(link))
            return null;
        var be = level.getBlockEntity(link);
        if(be instanceof SystemLinkBlockEntity l)
            be = level.getBlockEntity(l.target());
        if(!(be instanceof SteelVatBlockEntity vat))
            return null;
        var controller = vat.getControllerBE();
        return controller != null ? controller : vat;
    }

    static boolean isReactor(Level level, BlockPos link) {
        return vatAt(level, link) != null;
    }

    static boolean scram(Level level, BlockPos link) {
        if(!(level instanceof ServerLevel server))
            return false;
        var vat = vatAt(level, link);
        if(vat == null)
            return false;
        ReactorFaults.scram(server, vat);
        return true;
    }

    /** Tag part and a description for the linked system's kind, fault, every channel and every alarm, for the cabinet's scan. */
    static List<String[]> tags(Level level, BlockPos link, @Nullable Object memory) {
        var out = new ArrayList<String[]>();
        var reading = reading(level, link, memory);
        if(reading == null)
            return out;
        out.add(new String[] {"KIND", "the system kind, " + reading.kind().id() + " here"});
        out.add(new String[] {"FAULT", "1 while any red alarm is up"});
        out.add(new String[] {"ALARM", "the worst alarm's number, 0 for none"});
        for(var channel : reading.kind().channels())
            out.add(new String[] {channel.name(), channel.id().replace('_', ' ') + ", " + channel.unit().symbol()});
        for(var alarm : reading.kind().alarms())
            out.add(new String[] {alarm.name(), "1 while " + alarm.id().replace('_', ' ')});
        return out;
    }
}
