package com.nolanbaker.pgmodernized.registry;

import com.nolanbaker.pgmodernized.conduit.gang.GangCover;
import com.nolanbaker.pgmodernized.device.lock.LockItem;
import com.nolanbaker.pgmodernized.device.lock.LockKind;
import com.nolanbaker.pgmodernized.conduit.gang.GangCoverItem;
import com.nolanbaker.pgmodernized.conduit.gang.GangDeviceItem;
import com.nolanbaker.pgmodernized.conduit.gang.GangDevice;
import com.nolanbaker.pgmodernized.radio.CellCardItem;
import com.nolanbaker.pgmodernized.device.gear.GearComponentItem;
import com.nolanbaker.pgmodernized.device.gear.GearKind;
import com.nolanbaker.pgmodernized.device.helm.RadioRemoteItem;
import com.nolanbaker.pgmodernized.rail.RailShoeItem;
import com.nolanbaker.pgmodernized.chain.CableChainItem;
import net.minecraft.world.item.Rarity;
import com.nolanbaker.pgmodernized.conduit.ConduitCover;
import com.nolanbaker.pgmodernized.conduit.ConduitCoverItem;
import com.nolanbaker.pgmodernized.conduit.ConduitSize;
import com.nolanbaker.pgmodernized.conduit.BuildingWireItem;
import com.nolanbaker.pgmodernized.conduit.ConduitBenderItem;
import com.nolanbaker.pgmodernized.conduit.ConduitItem;
import com.nolanbaker.pgmodernized.conduit.FlexConduitItem;
import com.nolanbaker.pgmodernized.device.controls.ControlAccessory;
import com.nolanbaker.pgmodernized.device.controls.ControlModule;
import com.nolanbaker.pgmodernized.device.controls.PanelDevice;
import com.nolanbaker.pgmodernized.conduit.WireGauge;
import com.nolanbaker.pgmodernized.device.breaker.BreakerFrame;
import com.nolanbaker.pgmodernized.device.breaker.BreakerItem;
import com.nolanbaker.pgmodernized.device.breaker.BreakerLockItem;
import com.nolanbaker.pgmodernized.device.breaker.BusBarItem;
import com.nolanbaker.pgmodernized.network.Cat6CableItem;
import com.nolanbaker.pgmodernized.radio.AlignmentScopeItem;
import com.nolanbaker.pgmodernized.radio.CoaxCableItem;
import com.nolanbaker.pgmodernized.radio.MeterAntennaItem;
import com.tterrag.registrate.util.entry.ItemEntry;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.nolanbaker.pgmodernized.PowerGridModernized.REGISTRATE;

public class ModItems {
    /** Wire stats live in data/powergrid_modernized/powergrid/wire_types/cat6_cable.json. */
    public static final ItemEntry<Cat6CableItem> CAT6_CABLE = REGISTRATE.item("cat6_cable", Cat6CableItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Cat6 Cable")
            .register();

    /** A smart meter's radio: right-click a CT cabinet with it and the cabinet reports over the air. */
    public static final ItemEntry<MeterAntennaItem> METER_ANTENNA = REGISTRATE.item("meter_antenna", MeterAntennaItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Meter Antenna")
            .register();

    /** The devices a gang box takes, by kind. */
    public static final Map<GangDevice, ItemEntry<GangDeviceItem>> GANG_DEVICES = gangDevices();

    private static Map<GangDevice, ItemEntry<GangDeviceItem>> gangDevices() {
        var map = new EnumMap<GangDevice, ItemEntry<GangDeviceItem>>(GangDevice.class);
        for(var device : GangDevice.values()) {
            if(!device.isItem())
                continue;
            map.put(device, REGISTRATE.item("gang_" + device.id(), props -> new GangDeviceItem(props, device))
                    .model(NonNullBiConsumer.noop())
                    .lang(device.label())
                    .register());
        }
        return Collections.unmodifiableMap(map);
    }

    /** One of that device, as an item. */
    public static ItemStack gangDevice(GangDevice device) {
        return GANG_DEVICES.get(device).asStack();
    }

    /** The weatherproof covers that go over a gang box's devices, by kind. */
    public static final Map<GangCover, ItemEntry<GangCoverItem>> GANG_COVERS = gangCovers();

    private static Map<GangCover, ItemEntry<GangCoverItem>> gangCovers() {
        var map = new EnumMap<GangCover, ItemEntry<GangCoverItem>>(GangCover.class);
        for(var cover : GangCover.values()) {
            map.put(cover, REGISTRATE.item(cover.id(), props -> new GangCoverItem(props, cover))
                    .model(NonNullBiConsumer.noop())
                    .lang(cover.label())
                    .register());
        }
        return Collections.unmodifiableMap(map);
    }

    /** One of that cover, as an item. */
    public static ItemStack gangCover(GangCover cover) {
        return GANG_COVERS.get(cover).asStack();
    }

    /** The locks: a padlock for weatherproof covers, a utility lock for CT cabinets. Each is numbered, so they do not stack. */
    public static final Map<LockKind, ItemEntry<LockItem>> LOCKS = locks();

    private static Map<LockKind, ItemEntry<LockItem>> locks() {
        var map = new EnumMap<LockKind, ItemEntry<LockItem>>(LockKind.class);
        for(var kind : LockKind.values()) {
            map.put(kind, REGISTRATE.item(kind.id(), props -> new LockItem(props, kind))
                    .properties(p -> p.stacksTo(1))
                    .model(NonNullBiConsumer.noop())
                    .lang(kind.label())
                    .register());
        }
        return Collections.unmodifiableMap(map);
    }

    /** One of that lock, as an item, not yet numbered. */
    public static ItemStack lock(LockKind kind) {
        return LOCKS.get(kind).asStack();
    }

    /** A key: any key takes any padlock off. */
    public static final ItemEntry<com.nolanbaker.pgmodernized.device.lock.KeyItem> KEY = REGISTRATE.item("key", com.nolanbaker.pgmodernized.device.lock.KeyItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Key")
            .register();

    public static ItemStack key() {
        return KEY.asStack();
    }

    /** Fuse links for the cutouts, by amps. */
    public static final Map<Integer, ItemEntry<com.nolanbaker.pgmodernized.device.pole.FuseLinkItem>> FUSE_LINKS = fuseLinks();

    private static Map<Integer, ItemEntry<com.nolanbaker.pgmodernized.device.pole.FuseLinkItem>> fuseLinks() {
        var map = new java.util.LinkedHashMap<Integer, ItemEntry<com.nolanbaker.pgmodernized.device.pole.FuseLinkItem>>();
        for(int rating : com.nolanbaker.pgmodernized.device.pole.FuseLinkItem.RATINGS) {
            map.put(rating, REGISTRATE.item("fuse_link_" + rating + "a", p -> new com.nolanbaker.pgmodernized.device.pole.FuseLinkItem(p, rating))
                    .model(NonNullBiConsumer.noop())
                    .lang(rating + " A Fuse Link")
                    .register());
        }
        return Collections.unmodifiableMap(map);
    }

    /** One link of that rating, or of the nearest rating above it. */
    public static ItemStack fuseLink(int rating) {
        for(int r : com.nolanbaker.pgmodernized.device.pole.FuseLinkItem.RATINGS)
            if(r >= rating)
                return FUSE_LINKS.get(r).asStack();
        return FUSE_LINKS.get(200).asStack();
    }

    /** The lineman's hot stick: works a cutout from the ground. */
    public static final ItemEntry<com.nolanbaker.pgmodernized.device.pole.HotStickItem> HOT_STICK = REGISTRATE.item("hot_stick", com.nolanbaker.pgmodernized.device.pole.HotStickItem::new)
            .properties(p -> p.stacksTo(1))
            .model(NonNullBiConsumer.noop())
            .lang("Hot Stick")
            .register();

    /** The extension ladder: feet on the ground, top on a pole, climbed by riding it. */
    public static final ItemEntry<com.nolanbaker.pgmodernized.device.pole.ExtensionLadderItem> EXTENSION_LADDER = REGISTRATE.item("extension_ladder", com.nolanbaker.pgmodernized.device.pole.ExtensionLadderItem::new)
            .properties(p -> p.stacksTo(1))
            .model(NonNullBiConsumer.noop())
            .lang("Extension Ladder")
            .register();

    /** A-frame ladders of two, three and four blocks, stood with one click. */
    public static final java.util.Map<Integer, ItemEntry<com.nolanbaker.pgmodernized.device.pole.StepLadderItem>> STEP_LADDERS = new java.util.LinkedHashMap<>();
    static {
        for(int h : new int[] {2, 3, 4})
            STEP_LADDERS.put(h, REGISTRATE.item("step_ladder_" + h, (Item.Properties p) -> new com.nolanbaker.pgmodernized.device.pole.StepLadderItem(p, h))
                    .properties(p -> p.stacksTo(1))
                    .model(NonNullBiConsumer.noop())
                    .lang(h + " m A-Frame Ladder")
                    .register());
    }

    public static ItemEntry<com.nolanbaker.pgmodernized.device.pole.StepLadderItem> stepLadder(int height) {
        return STEP_LADDERS.get(Math.max(2, Math.min(4, height)));
    }

    /** The label maker: types a label once, prints it on anything that takes a name tag. */
    public static final ItemEntry<com.nolanbaker.pgmodernized.device.label.LabelMakerItem> LABEL_MAKER = REGISTRATE.item("label_maker", com.nolanbaker.pgmodernized.device.label.LabelMakerItem::new)
            .properties(p -> p.stacksTo(1))
            .model(NonNullBiConsumer.noop())
            .lang("Label Maker")
            .register();

    /** A 277 V bulb for commercial lighting circuits: Power Grid's bulb physics and models, rated for the higher line. */
    public static final ItemEntry<org.patryk3211.powergrid.electricity.light.bulb.LightBulb> HV_LIGHT_BULB = REGISTRATE.item("hv_light_bulb", org.patryk3211.powergrid.electricity.light.bulb.LightBulb::new)
            .transform(org.patryk3211.powergrid.electricity.light.bulb.LightBulb.setModelNameProvider(() -> state -> net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("powergrid", switch(state) {
                case ON -> "block/lamps/light_bulb_on";
                case BROKEN -> "block/lamps/light_bulb_broken";
                case LIGHT -> "block/lamps/light_bulb_light";
                default -> "block/lamps/light_bulb";
            })))
            .transform(org.patryk3211.powergrid.electricity.light.bulb.LightBulb.setDyedModelNameProvider(() -> state -> net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("powergrid", switch(state) {
                case ON -> "block/lamps/dyed_light_bulb_on";
                case BROKEN -> "block/lamps/dyed_light_bulb_broken";
                case LIGHT -> "block/lamps/dyed_light_bulb_light";
                case BULB -> "block/lamps/dyed_light_bulb_bulb";
                default -> "block/lamps/dyed_light_bulb";
            })))
            .transform(org.patryk3211.powergrid.electricity.light.bulb.LightBulb.setProperties(60, 277, 120, 0.005f))
            .model(NonNullBiConsumer.noop())
            .lang("HV Light Bulb (277 V)")
            .register();

    /** The fixture designer, and the blank a design is built into. The built fixture itself is CUSTOM_FIXTURE below. */
    public static final ItemEntry<com.nolanbaker.pgmodernized.device.fixture.FixtureDesignerItem> FIXTURE_DESIGNER = REGISTRATE.item("fixture_designer", com.nolanbaker.pgmodernized.device.fixture.FixtureDesignerItem::new)
            .properties(p -> p.stacksTo(1))
            .model(NonNullBiConsumer.noop())
            .lang("Fixture Designer")
            .register();
    public static final ItemEntry<Item> FIXTURE_BLANK = REGISTRATE.item("fixture_blank", Item::new)
            .model(NonNullBiConsumer.noop())
            .lang("Fixture Blank")
            .register();

    /** Used on a solid block's face, it sleeves conduit through that block. */
    public static final ItemEntry<com.nolanbaker.pgmodernized.conduit.ChasewayItem> CHASEWAY = REGISTRATE.item("chaseway", com.nolanbaker.pgmodernized.conduit.ChasewayItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Chaseway")
            .register();
    public static final ItemEntry<com.nolanbaker.pgmodernized.device.fixture.CustomFixtureItem> CUSTOM_FIXTURE = ItemEntry.cast(com.nolanbaker.pgmodernized.registry.ModBlocks.CUSTOM_FIXTURE.getSibling(net.minecraft.core.registries.Registries.ITEM));

    /** The installer's boresight scope: sights two antennas in on each other. */
    public static final ItemEntry<AlignmentScopeItem> ALIGNMENT_SCOPE = REGISTRATE.item("alignment_scope", AlignmentScopeItem::new)
            .properties(p -> p.stacksTo(1))
            .model(NonNullBiConsumer.noop())
            .lang("Alignment Scope")
            .register();

    /** The hand bender: slides legs of a laid run, or picks a whole run up with its wires to lay again. */
    public static final ItemEntry<ConduitBenderItem> CONDUIT_BENDER = REGISTRATE.item("conduit_bender", ConduitBenderItem::new)
            .properties(p -> p.stacksTo(1))
            .model(NonNullBiConsumer.noop())
            .lang("Conduit Bender")
            .register();

    /** A SIM for a computer: an OpenComputers card or a pocket computer upgrade that joins a carrier's towers. */
    public static final ItemEntry<CellCardItem> CELL_CARD = REGISTRATE.item("cell_card", CellCardItem::new)
            .properties(p -> p.stacksTo(1))
            .model(NonNullBiConsumer.noop())
            .lang("Cell Card")
            .register();

    /** Coax from a radio to its antenna; stats in data/powergrid_modernized/powergrid/wire_types/coax_cable.json. */
    public static final ItemEntry<CoaxCableItem> COAX_CABLE = REGISTRATE.item("coax_cable", CoaxCableItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Coax Cable")
            .register();

    /** Proof you sat the course. Only found in the Electrical Training Center of a village; the inspector asks for it. */
    public static final ItemEntry<Item> ELECTRICAL_LICENSE = REGISTRATE.item("electrical_license", Item::new)
            .properties(p -> p.stacksTo(1).rarity(Rarity.UNCOMMON))
            .model(NonNullBiConsumer.noop())
            .lang("Electrical License")
            .register();

    /** Offcuts from pulling wire and splicing; village smiths buy it. */
    public static final ItemEntry<Item> COPPER_SCRAP = REGISTRATE.item("copper_scrap", Item::new)
            .model(NonNullBiConsumer.noop())
            .lang("Copper Scrap")
            .register();

    /** The cable chain: a wire item only so the chain entities can carry it; WireGuard routes its clicks. */
    public static final ItemEntry<CableChainItem> CABLE_CHAIN = REGISTRATE.item("cable_chain", CableChainItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Cable Chain")
            .register();

    /** Collector shoe: a crafting part, and the hidden wire type of the rail pickups (wire_types/rail_shoe.json). */
    public static final ItemEntry<RailShoeItem> RAIL_SHOE = REGISTRATE.item("rail_shoe", RailShoeItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Collector Shoe")
            .register();

    /** Breakers: pole count (1, 2, 3), then frame. */
    public static final Map<Integer, Map<BreakerFrame, ItemEntry<BreakerItem>>> BREAKERS;

    /** Blank filler plate for an unused space. */
    /** 1-50 A breakers that also trip on ground-fault current: one, two and three poles, the load neutral on the breaker. */
    public static final ItemEntry<BreakerItem> BREAKER_GFCI = REGISTRATE.item("breaker_50a_gfci", p -> new BreakerItem(p, BreakerFrame.F50, 1, true))
            .model(NonNullBiConsumer.noop())
            .lang("1-50 A GFCI Breaker")
            .register();
    public static final ItemEntry<BreakerItem> BREAKER_GFCI_2P = REGISTRATE.item("breaker_50a_2p_gfci", p -> new BreakerItem(p, BreakerFrame.F50, 2, true))
            .model(NonNullBiConsumer.noop())
            .lang("1-50 A 2-Pole GFCI Breaker")
            .register();
    public static final ItemEntry<BreakerItem> BREAKER_GFCI_3P = REGISTRATE.item("breaker_50a_3p_gfci", p -> new BreakerItem(p, BreakerFrame.F50, 3, true))
            .model(NonNullBiConsumer.noop())
            .lang("1-50 A 3-Pole GFCI Breaker")
            .register();

    /** The GFCI breaker item of that pole count. */
    public static ItemStack gfciBreaker(int poles) {
        return (poles >= 3 ? BREAKER_GFCI_3P : poles == 2 ? BREAKER_GFCI_2P : BREAKER_GFCI).asStack();
    }
    public static final ItemEntry<BreakerItem> BREAKER_BLANK = REGISTRATE.item("breaker_blank", BreakerItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Breaker Blank")
            .register();

    /** Lockout hasp for a breaker handle. */
    public static final ItemEntry<BreakerLockItem> BREAKER_LOCK = REGISTRATE.item("breaker_lock", BreakerLockItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Breaker Lockout")
            .register();

    /** Copper bus bar: a crafting part, and the hidden wire type that joins switchgear sections (wire_types/bus_bar.json). */
    public static final ItemEntry<BusBarItem> BUS_BAR = REGISTRATE.item("bus_bar", BusBarItem::new)
            .model(NonNullBiConsumer.noop())
            .lang("Copper Bus Bar")
            .register();

    /** What goes into a switchgear cell besides bus bars and 3-pole breakers. Fuse sets per rating in {@link #GEAR_FUSES}. */
    public static final ItemEntry<GearComponentItem> NEUTRAL_BAR = gearComponent("neutral_bar", "Neutral Bar", GearKind.NEUTRAL_BAR, 0);
    public static final ItemEntry<GearComponentItem> GEAR_LUGS = gearComponent("gear_lugs", "Lug Block", GearKind.LUGS, 0);
    public static final ItemEntry<GearComponentItem> GEAR_SWITCH = gearComponent("gear_switch", "Switch Unit", GearKind.SWITCH, 0);
    public static final ItemEntry<GearComponentItem> GEAR_CONTACTOR = gearComponent("gear_contactor", "Contactor", GearKind.CONTACTOR, 0);
    public static final ItemEntry<GearComponentItem> GROUND_BAR = gearComponent("ground_bar", "Ground Bar", GearKind.GROUND_BAR, 0);
    public static final ItemEntry<GearComponentItem> GEAR_STARTER = gearComponent("gear_starter", "Combination Starter", GearKind.STARTER, 0);
    public static final ItemEntry<GearComponentItem> GEAR_METER = gearComponent("gear_meter", "Metering Unit", GearKind.METER, 0);
    public static final int[] FUSE_RATINGS = {100, 200, 400, 800};
    public static final Map<Integer, ItemEntry<GearComponentItem>> GEAR_FUSES;

    private static ItemEntry<GearComponentItem> gearComponent(String id, String name, GearKind kind, int rating) {
        return REGISTRATE.item(id, p -> new GearComponentItem(p, kind, rating))
                .model(NonNullBiConsumer.noop())
                .lang(name)
                .register();
    }

    /** A fuse set of that rating, or the nearest rating at or above it. */
    public static ItemStack fuse(int rating) {
        for(int r : FUSE_RATINGS) {
            if(r >= rating)
                return GEAR_FUSES.get(r).asStack();
        }
        return GEAR_FUSES.get(FUSE_RATINGS[FUSE_RATINGS.length - 1]).asStack();
    }

    /** Cover plates for the conduit box: a blank, and the node plate with twelve terminals. */
    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_BLANK = REGISTRATE.item("conduit_cover_blank", p -> new ConduitCoverItem(p, ConduitCover.BLANK))
            .model(NonNullBiConsumer.noop())
            .lang("Blank Cover Plate")
            .register();
    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_NODE = REGISTRATE.item("conduit_cover_node", p -> new ConduitCoverItem(p, ConduitCover.NODE))
            .model(NonNullBiConsumer.noop())
            .lang("Node Cover Plate")
            .register();
    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_LIGHT = REGISTRATE.item("conduit_cover_light", p -> new ConduitCoverItem(p, ConduitCover.LIGHT_OFF))
            .model(NonNullBiConsumer.noop())
            .lang("Light Socket Cover")
            .register();
    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_RECEPTACLE = REGISTRATE.item("conduit_cover_receptacle", p -> new ConduitCoverItem(p, ConduitCover.RECEPTACLE))
            .model(NonNullBiConsumer.noop())
            .lang("Receptacle Cover")
            .register();

    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_SMOKE = REGISTRATE.item("conduit_cover_smoke", p -> new ConduitCoverItem(p, ConduitCover.SMOKE))
            .model(NonNullBiConsumer.noop())
            .lang("Smoke Detector Cover")
            .register();
    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_HORN = REGISTRATE.item("conduit_cover_horn", p -> new ConduitCoverItem(p, ConduitCover.HORN_OFF))
            .model(NonNullBiConsumer.noop())
            .lang("Horn Strobe Cover")
            .register();
    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_HEAT = REGISTRATE.item("conduit_cover_heat", p -> new ConduitCoverItem(p, ConduitCover.HEAT))
            .model(NonNullBiConsumer.noop())
            .lang("Heat Detector Cover")
            .register();
    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_PULL = REGISTRATE.item("conduit_cover_pull", p -> new ConduitCoverItem(p, ConduitCover.PULL))
            .model(NonNullBiConsumer.noop())
            .lang("Pull Station Cover")
            .register();
    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_ROTARY = REGISTRATE.item("conduit_cover_rotary", p -> new ConduitCoverItem(p, ConduitCover.ROTARY_OFF))
            .model(NonNullBiConsumer.noop())
            .lang("Rotary Isolator Cover")
            .register();
    public static final ItemEntry<ConduitCoverItem> CONDUIT_COVER_ROTARY3 = REGISTRATE.item("conduit_cover_rotary3", p -> new ConduitCoverItem(p, ConduitCover.ROTARY3_OFF))
            .model(NonNullBiConsumer.noop())
            .lang("Rotary Changeover Cover")
            .register();

    /** The plate item that comes off a box with that cover. */
    public static ItemStack coverPlate(ConduitCover cover) {
        return switch(cover.itemCover()) {
            case NODE -> CONDUIT_COVER_NODE.asStack();
            case LIGHT_OFF -> CONDUIT_COVER_LIGHT.asStack();
            case RECEPTACLE -> CONDUIT_COVER_RECEPTACLE.asStack();
            case SMOKE -> CONDUIT_COVER_SMOKE.asStack();
            case HORN_OFF -> CONDUIT_COVER_HORN.asStack();
            case HEAT -> CONDUIT_COVER_HEAT.asStack();
            case PULL -> CONDUIT_COVER_PULL.asStack();
            case ROTARY_OFF -> CONDUIT_COVER_ROTARY.asStack();
            case ROTARY3_OFF -> CONDUIT_COVER_ROTARY3.asStack();
            default -> CONDUIT_COVER_BLANK.asStack();
        };
    }

    /** A door for a breaker panel that hides its breakers. */
    public static final ItemEntry<Item> PANEL_COVER = REGISTRATE.item("panel_cover", Item::new)
            .model(NonNullBiConsumer.noop())
            .lang("Panel Cover")
            .register();

    /** Conduit per trade size, laid like block wire. Wire stats in wire_types/conduit_<size>.json. */
    public static final Map<ConduitSize, ItemEntry<ConduitItem>> CONDUIT;
    /** Flexible conduit, 1/2", 3/4" and 1": a whip from one knockout straight to another, on any two bodies, or from a run's end. */
    public static final Map<ConduitSize, ItemEntry<FlexConduitItem>> CONDUIT_FLEX;
    public static final ItemEntry<FlexConduitItem> CONDUIT_FLEX_ONE;
    /** NEMA cords, 5-20, 6-20, 14-20 and 14-50: Power Grid cords with a plug that fits only its own receptacle, lying on the floor between. */
    public static final Map<com.nolanbaker.pgmodernized.conduit.cord.Nema, ItemEntry<com.nolanbaker.pgmodernized.conduit.cord.NemaCordItem>> NEMA_CORD;
    /** The two refrigerant lines of a split system, laid like conduit between a condenser and an air handler. */
    public static final Map<com.nolanbaker.pgmodernized.device.hvac.LineKind, ItemEntry<com.nolanbaker.pgmodernized.device.hvac.LineSetItem>> LINE_SET;
    /** What clips onto a controls cabinet's rail, and what mounts in its door. */
    public static final ItemEntry<RadioRemoteItem> RADIO_REMOTE;
    public static final Map<ControlModule, ItemEntry<ControlModule.ModuleItem>> CONTROL_MODULES;
    public static final Map<ControlAccessory, ItemEntry<ControlAccessory.AccessoryItem>> CONTROL_ACCESSORIES;
    /** The controls cabinet's door with its six device cells, fitted like a panel cover. */
    public static final ItemEntry<Item> CONTROLS_CABINET_DOOR;
    /** Turns a door's key switches. */
    public static final ItemEntry<Item> CONTROL_KEY;
    /** Moves door devices and draws mimic lines. */
    public static final ItemEntry<com.nolanbaker.pgmodernized.device.controls.MimicMarkerItem> MIMIC_MARKER;
    public static final Map<PanelDevice, ItemEntry<PanelDevice.DeviceItem>> PANEL_DEVICES;

    /** THHN building wire per gauge. Wire stats in wire_types/wire_<gauge>.json. */
    public static final Map<WireGauge, ItemEntry<BuildingWireItem>> BUILDING_WIRE;

    static {
        var fuses = new LinkedHashMap<Integer, ItemEntry<GearComponentItem>>();
        for(int rating : FUSE_RATINGS)
            fuses.put(rating, gearComponent("gear_fuse_" + rating, rating + " A Fuse Set", GearKind.FUSE, rating));
        GEAR_FUSES = Collections.unmodifiableMap(fuses);
        var breakers = new LinkedHashMap<Integer, Map<BreakerFrame, ItemEntry<BreakerItem>>>();
        for(int poles = 1; poles <= 3; ++poles) {
            var byFrame = new EnumMap<BreakerFrame, ItemEntry<BreakerItem>>(BreakerFrame.class);
            for(var frame : BreakerFrame.values()) {
                final int p = poles;
                String id = "breaker_" + frame.id() + (poles == 1 ? "" : "_" + poles + "p");
                String name = frame.label() + (poles == 1 ? " Breaker" : " " + poles + "-Pole Breaker");
                byFrame.put(frame, REGISTRATE.item(id, props -> new BreakerItem(props, frame, p))
                        .model(NonNullBiConsumer.noop())
                        .lang(name)
                        .register());
            }
            breakers.put(poles, Collections.unmodifiableMap(byFrame));
        }
        BREAKERS = Collections.unmodifiableMap(breakers);

        var conduit = new EnumMap<ConduitSize, ItemEntry<ConduitItem>>(ConduitSize.class);
        for(var size : ConduitSize.values()) {
            conduit.put(size, REGISTRATE.item("conduit_" + size.id(), p -> new ConduitItem(p, size))
                    .model(NonNullBiConsumer.noop())
                    .lang(size.label() + " Conduit")
                    .register());
        }
        CONDUIT = Collections.unmodifiableMap(conduit);
        var flex = new EnumMap<ConduitSize, ItemEntry<FlexConduitItem>>(ConduitSize.class);
        for(var size : new ConduitSize[] {ConduitSize.HALF, ConduitSize.THREE_QUARTER, ConduitSize.ONE}) {
            flex.put(size, REGISTRATE.item("conduit_flex_" + size.id(), p -> new FlexConduitItem(p, size))
                    .model(NonNullBiConsumer.noop())
                    .lang(size.label() + " Flexible Conduit")
                    .register());
        }
        CONDUIT_FLEX = Collections.unmodifiableMap(flex);
        CONDUIT_FLEX_ONE = flex.get(ConduitSize.ONE);
        var cords = new EnumMap<com.nolanbaker.pgmodernized.conduit.cord.Nema, ItemEntry<com.nolanbaker.pgmodernized.conduit.cord.NemaCordItem>>(com.nolanbaker.pgmodernized.conduit.cord.Nema.class);
        for(var nema : com.nolanbaker.pgmodernized.conduit.cord.Nema.values()) {
            cords.put(nema, REGISTRATE.item(nema.cordId(), p -> new com.nolanbaker.pgmodernized.conduit.cord.NemaCordItem(p, nema))
                    .model(NonNullBiConsumer.noop())
                    .lang("NEMA " + nema.label + " Cord")
                    .register());
        }
        NEMA_CORD = Collections.unmodifiableMap(cords);
        var lines = new EnumMap<com.nolanbaker.pgmodernized.device.hvac.LineKind, ItemEntry<com.nolanbaker.pgmodernized.device.hvac.LineSetItem>>(com.nolanbaker.pgmodernized.device.hvac.LineKind.class);
        for(var kind : com.nolanbaker.pgmodernized.device.hvac.LineKind.values()) {
            lines.put(kind, REGISTRATE.item(kind.id(), p -> new com.nolanbaker.pgmodernized.device.hvac.LineSetItem(p, kind))
                    .model(NonNullBiConsumer.noop())
                    .lang(kind.label())
                    .register());
        }
        LINE_SET = Collections.unmodifiableMap(lines);
        RADIO_REMOTE = REGISTRATE.item("radio_remote", RadioRemoteItem::new)
                .model(NonNullBiConsumer.noop())
                .lang("Radio Remote")
                .register();

        var modules = new EnumMap<ControlModule, ItemEntry<ControlModule.ModuleItem>>(ControlModule.class);
        String[] moduleNames = {"24 V Power Supply Module", "8-Channel Input Module", "8-Channel Output Module", "2-Channel Relay Module", "VFD Control Module", "PLC Module", "4-Channel Analog Input Module", "4-Channel Analog Output Module",
                "Contactor", "Control Relay", "Timer Relay", "Voltage Monitor", "Drive Module", "Protective Relay", "Ship Instrument Module", "Reactor Instrument Module"};
        for(var module : ControlModule.values()) {
            modules.put(module, REGISTRATE.item(module.id(), p -> new ControlModule.ModuleItem(p, module))
                    .model(NonNullBiConsumer.noop())
                    .lang(moduleNames[module.ordinal()])
                    .register());
        }
        CONTROL_MODULES = Collections.unmodifiableMap(modules);
        var accessories = new EnumMap<ControlAccessory, ItemEntry<ControlAccessory.AccessoryItem>>(ControlAccessory.class);
        String[] accessoryNames = {"Contactor Pole", "Overload Relay"};
        for(var accessory : ControlAccessory.values()) {
            accessories.put(accessory, REGISTRATE.item(accessory.id(), p -> new ControlAccessory.AccessoryItem(p, accessory))
                    .model(NonNullBiConsumer.noop())
                    .lang(accessoryNames[accessory.ordinal()])
                    .register());
        }
        CONTROL_ACCESSORIES = Collections.unmodifiableMap(accessories);
        CONTROLS_CABINET_DOOR = REGISTRATE.item("controls_cabinet_door", Item::new)
                .model(NonNullBiConsumer.noop())
                .lang("Controls Cabinet Door")
                .register();
        CONTROL_KEY = REGISTRATE.item("control_key", Item::new)
                .model(NonNullBiConsumer.noop())
                .lang("Control Key")
                .register();
        MIMIC_MARKER = REGISTRATE.item("mimic_marker", com.nolanbaker.pgmodernized.device.controls.MimicMarkerItem::new)
                .properties(p -> p.stacksTo(1))
                .model(NonNullBiConsumer.noop())
                .lang("Mimic Marker")
                .register();
        var devices = new EnumMap<PanelDevice, ItemEntry<PanelDevice.DeviceItem>>(PanelDevice.class);
        String[] deviceNames = {"E-Stop Button", "Toggle Button", "Momentary Button", "Selector Switch", "Pilot Light", "Number Display", "Speed Dial", "Up Button", "Down Button", "Buzzer",
                "Slider", "Rotary Knob", "Rotary Switch", "Key Switch", "Round Gauge", "Linear Gauge", "Hooter", "Panel Clock"};
        for(var device : PanelDevice.values()) {
            devices.put(device, REGISTRATE.item(device.id(), p -> new PanelDevice.DeviceItem(p, device))
                    .model(NonNullBiConsumer.noop())
                    .lang(deviceNames[device.ordinal()])
                    .register());
        }
        PANEL_DEVICES = Collections.unmodifiableMap(devices);

        var wires = new EnumMap<WireGauge, ItemEntry<BuildingWireItem>>(WireGauge.class);
        for(var gauge : WireGauge.values()) {
            wires.put(gauge, REGISTRATE.item(gauge.id(), p -> new BuildingWireItem(p, gauge))
                    .model(NonNullBiConsumer.noop())
                    .lang(gauge.label() + " THHN Wire")
                    .register());
        }
        BUILDING_WIRE = Collections.unmodifiableMap(wires);
    }

    /** One breaker item of the given frame and pole count, or an empty stack if none exists. */
    public static ItemStack breaker(BreakerFrame frame, int poles) {
        var byFrame = BREAKERS.get(Math.max(1, poles));
        var entry = byFrame == null ? null : byFrame.get(frame);
        return entry == null ? ItemStack.EMPTY : entry.asStack();
    }

    public static ItemStack blank() {
        return BREAKER_BLANK.asStack();
    }

    public static void register() {}
}
