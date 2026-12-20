package com.nolanbaker.pgmodernized;

import com.nolanbaker.pgmodernized.rack.SableHooks;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.common.conditions.ICondition;
import com.mojang.serialization.MapCodec;
import com.nolanbaker.pgmodernized.fork.AcForkCondition;
import com.nolanbaker.pgmodernized.fork.ForkHooks;
import net.neoforged.fml.config.ModConfig;
import com.nolanbaker.pgmodernized.inspector.VillageInjector;
import com.nolanbaker.pgmodernized.inspector.Inspections;
import com.nolanbaker.pgmodernized.client.BreakerPanelModels;
import com.nolanbaker.pgmodernized.client.BreakerPlacementOutline;
import com.nolanbaker.pgmodernized.client.HelmClientHandler;
import com.nolanbaker.pgmodernized.client.Cat6Preview;
import com.nolanbaker.pgmodernized.client.ConduitPreview;
import com.nolanbaker.pgmodernized.compat.cc.CCBridge;
import com.nolanbaker.pgmodernized.compat.oc.OCBridge;
import com.nolanbaker.pgmodernized.network.packets.ModPackets;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.nolanbaker.pgmodernized.registry.ModBlocks;
import com.nolanbaker.pgmodernized.registry.ModDataComponents;
import com.nolanbaker.pgmodernized.registry.ModEntities;
import com.nolanbaker.pgmodernized.registry.ModItems;
import com.nolanbaker.pgmodernized.registry.ModValues;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import dev.architectury.platform.Platform;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.patryk3211.powergrid.AbstractPowerGridRegistrate;
import org.patryk3211.powergrid.forge.ElectricProperties;
import org.patryk3211.powergrid.forge.ForgePowerGridRegistrate;
import org.slf4j.Logger;
import com.nolanbaker.pgmodernized.util.WireGuard;
import org.slf4j.LoggerFactory;

@Mod(PowerGridModernized.MOD_ID)
public class PowerGridModernized {
    public static final String MOD_ID = "powergrid_modernized";
    public static final Logger LOGGER = LoggerFactory.getLogger("PowerGrid: Modernized");

    public static final ResourceKey<CreativeModeTab> MAIN_TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, asResource("main"));
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    /** Data condition that keeps the AC-only recipes and loot off stock Power Grid. */
    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS = DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MOD_ID);

    static {
        CONDITIONS.register("ac_fork", () -> AcForkCondition.CODEC);
    }

    /** Power Grid's registrate flavour so our items get the same electrical tooltips as its own blocks. */
    public static final AbstractPowerGridRegistrate REGISTRATE = ForgePowerGridRegistrate.create(MOD_ID)
            .defaultCreativeTab(MAIN_TAB)
            .setTooltipModifierFactory(item ->
                    new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
                            .andThen(TooltipModifier.mapNull(ElectricProperties.create(item))));

    public PowerGridModernized(IEventBus bus, ModContainer container) {
        LOGGER.info("PowerGrid: Modernized loading {}", ForkHooks.get().present() ? "with the powergrid-ac fork" : "on stock Power Grid");

        // Bind the bus before registering anything, as Power Grid does: Registrate parks client hooks
        // such as entity renderers until it knows the bus, and only flushes them on a later registration.
        ((ForgePowerGridRegistrate) REGISTRATE).registerEventListeners(bus);
        container.registerConfig(ModConfig.Type.COMMON, PgmConfig.SPEC);
        ModValues.register();
        ModBlocks.register();
        ModBlockEntities.register();
        ModItems.register();
        ModEntities.register();
        ForkHooks.get().registerContent();
        CONDITIONS.register(bus);
        ModDataComponents.REGISTER.register(bus);
        com.nolanbaker.pgmodernized.registry.ModSounds.REGISTER.register(bus);

        if(Platform.isModLoaded("computercraft")) {
            CCBridge.init(bus);
        }
        SableHooks.install();
        NeoForge.EVENT_BUS.register(WireGuard.class);
        NeoForge.EVENT_BUS.register(Inspections.class);
        NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.conduit.CeilingTileHook.class);
        NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.network.DeviceLabels.class);
        NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.conduit.ConcealedRuns.class);
        NeoForge.EVENT_BUS.register(VillageInjector.class);
        if(FMLEnvironment.dist.isClient()) {
            NeoForge.EVENT_BUS.register(Cat6Preview.class);
            NeoForge.EVENT_BUS.register(ConduitPreview.class);
            NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.client.BenderOverlay.class);
            NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.client.ConduitHandOverlay.class);
            NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.client.BenderScroll.class);
            NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.client.FireAlarmHighlight.class);
            NeoForge.EVENT_BUS.register(BreakerPlacementOutline.class);
            bus.register(com.nolanbaker.pgmodernized.client.StrutHitEffects.class);
            NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.client.CoverageSurvey.class);
            com.nolanbaker.pgmodernized.client.PonderSetup.init();
            NeoForge.EVENT_BUS.register(HelmClientHandler.class);
            NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.client.DeviceDrag.class);
            bus.register(BreakerPanelModels.class);
            bus.register(com.nolanbaker.pgmodernized.client.ChasewayModel.class);
            bus.register(com.nolanbaker.pgmodernized.client.MimicModel.class);
            bus.register(com.nolanbaker.pgmodernized.client.FixtureColors.class);
            bus.register(com.nolanbaker.pgmodernized.client.WallViewKeys.class);
            NeoForge.EVENT_BUS.register(com.nolanbaker.pgmodernized.client.WallView.class);
            ForkHooks.get().registerClient(bus);
        }

        TABS.register("main", () -> CreativeModeTab.builder()
                .icon(() -> new ItemStack(ModBlocks.VFD))
                .title(Component.translatable("itemGroup." + MOD_ID + ".main"))
                .build());
        TABS.register(bus);

        bus.register(PowerGridModernized.class);
    }

    @SubscribeEvent
    public static void commonSetup(FMLCommonSetupEvent event) {
        if(Platform.isModLoaded("opencomputers")) {
            // Swap in the block entity subclasses that are OpenComputers network nodes.
            event.enqueueWork(OCBridge::register);
        }
    }

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        ModPackets.register(event);
    }

    @SubscribeEvent
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        ForkHooks.get().registerCapabilities(event);
        if(Platform.isModLoaded("computercraft")) {
            CCBridge.registerCapabilities(event);
        }
        if(Platform.isModLoaded("opencomputers")) {
            OCBridge.registerCapabilities(event);
        }
    }

    public static ResourceLocation asResource(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
