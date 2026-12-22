package com.nolanbaker.pgmodernized.compat.sta;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Create: Split the Atom, when it is installed: the plant a Reactor Instrument Module reads.
 * Nothing here names a class of that mod; {@link StaProbe} does, and is only ever loaded behind
 * {@link #LOADED}. A module's link is a block position; its probe memory is an opaque object
 * made here and handed back on every read, so the cabinet keeps one per slot without knowing
 * what it is.
 */
public final class StaCompat {
    private StaCompat() {}

    public static final String MOD_ID = "sta";
    public static final boolean LOADED = ModList.get().isLoaded(MOD_ID);

    /** Whether a module item may be linked to the block there: a plant block that mod's own instruments read, or one of its System Links. */
    public static boolean measurable(Level level, BlockPos pos) {
        return LOADED && StaProbe.measurable(level, pos);
    }

    /** A probe's memory for one module, kept with the slot; null without the mod. */
    @Nullable
    public static Object newProbe() {
        return LOADED ? StaProbe.newMemory() : null;
    }

    /** One reading of the linked system by tag part; see {@link StaProbe#read}. NaN without the mod. */
    public static double read(Level level, @Nullable BlockPos link, @Nullable Object probe, String what, BlockPos cabinet) {
        return LOADED ? StaProbe.read(level, link, probe, what, cabinet) : Double.NaN;
    }

    /** Whether the link is a reactor vessel, whose rods a SCRAM drops. */
    public static boolean isReactor(Level level, @Nullable BlockPos link) {
        return LOADED && link != null && StaProbe.isReactor(level, link);
    }

    /** Drops every control rod of the linked reactor; false when the link is not a reactor. */
    public static boolean scram(Level level, @Nullable BlockPos link) {
        return LOADED && link != null && StaProbe.scram(level, link);
    }

    /** Tag part and description for every channel and alarm the linked system has right now; empty when nothing answers. */
    public static List<String[]> tags(Level level, @Nullable BlockPos link, @Nullable Object probe) {
        return LOADED && link != null ? StaProbe.tags(level, link, probe) : List.of();
    }
}
