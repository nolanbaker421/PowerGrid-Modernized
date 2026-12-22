package com.nolanbaker.pgmodernized.registry;

import com.nolanbaker.pgmodernized.PowerGridModernized;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModDataComponents {
    public static final DeferredRegister.DataComponents REGISTER =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, PowerGridModernized.MOD_ID);

    /** Serialised wire endpoint of the first end chosen while placing a Cat6 cable. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> CAT6_CONNECTION =
            REGISTER.registerComponentType("cat6_connection", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** The plant block a Reactor Instrument Module item was linked to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> MODULE_LINK =
            REGISTER.registerComponentType("module_link", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** The mimic marker's colour. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> MIMIC_MARKER =
            REGISTER.registerComponentType("mimic_marker", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** Position of the first anchor chosen while stringing a cable chain. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> CABLE_CHAIN_CONNECTION =
            REGISTER.registerComponentType("cable_chain_connection", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** A Cell Card's carrier and mode. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> CELL_CARD =
            REGISTER.registerComponentType("cell_card", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** Serialised wire endpoint of the first end chosen while laying a conduit run. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> CONDUIT_CONNECTION =
            REGISTER.registerComponentType("conduit_connection", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** A Conduit Bender's step, and the run it has picked up: its sticks and its wires. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> CONDUIT_BENDER =
            REGISTER.registerComponentType("conduit_bender", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));
    /** Where an extension ladder's feet go, chosen by the first click. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> LADDER_FOOT =
            REGISTER.registerComponentType("ladder_foot", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));
    /** The text a label maker prints. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> LABEL_MAKER =
            REGISTER.registerComponentType("label_maker", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));
    /** A designed fixture, on the designer and on the fixture it builds. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> FIXTURE_DESIGN =
            REGISTER.registerComponentType("fixture_design", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));
    /** A lock's serial number. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> LOCK =
            REGISTER.registerComponentType("lock", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));
}
