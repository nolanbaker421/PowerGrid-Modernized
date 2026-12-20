package com.nolanbaker.pgmodernized.device.computer;

import com.nolanbaker.pgmodernized.chain.CableChainAnchorBlockEntity;
import com.nolanbaker.pgmodernized.rail.RailCollectorBlockEntity;
import com.nolanbaker.pgmodernized.rail.RailFeedBlockEntity;
import com.nolanbaker.pgmodernized.device.transformer.TransformerBlockEntity;
import com.tterrag.registrate.builders.BlockEntityBuilder.BlockEntityFactory;
import com.nolanbaker.pgmodernized.device.analogio.AnalogIOBlockEntity;
import com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity;
import com.nolanbaker.pgmodernized.device.ctcabinet.CtCabinetBlockEntity;
import com.nolanbaker.pgmodernized.device.gear.GearCellBlockEntity;
import com.nolanbaker.pgmodernized.radio.CoaxHangerBlockEntity;
import com.nolanbaker.pgmodernized.radio.CollectorBlockEntity;
import com.nolanbaker.pgmodernized.radio.RadioBlockEntity;
import com.nolanbaker.pgmodernized.device.meter.ClampMeterBlockEntity;
import com.nolanbaker.pgmodernized.device.meter.LineAmmeterBlockEntity;
import com.nolanbaker.pgmodernized.device.meter.LineVoltmeterBlockEntity;
import com.nolanbaker.pgmodernized.device.vfd.VfdBlockEntity;
import com.nolanbaker.pgmodernized.network.NetworkJackBlockEntity;
import com.nolanbaker.pgmodernized.network.NetworkSwitchBlockEntity;

/**
 * Factories for the computer-facing block entities. Platform code may replace these
 * (before any block entity is created) with subclasses that attach directly to a
 * computer mod's network, e.g. OpenComputers cables.
 */
public final class ComputerBlockEntityFactories {
    public static BlockEntityFactory<AnalogIOBlockEntity> ANALOG_IO = AnalogIOBlockEntity::new;
    public static BlockEntityFactory<VfdBlockEntity> VFD = VfdBlockEntity::new;
    public static BlockEntityFactory<ClampMeterBlockEntity> CLAMP_METER = ClampMeterBlockEntity::new;
    public static BlockEntityFactory<LineVoltmeterBlockEntity> LINE_VOLTMETER = LineVoltmeterBlockEntity::new;
    public static BlockEntityFactory<LineAmmeterBlockEntity> LINE_AMMETER = LineAmmeterBlockEntity::new;
    public static BlockEntityFactory<NetworkJackBlockEntity> NETWORK_JACK = NetworkJackBlockEntity::new;
    public static BlockEntityFactory<NetworkSwitchBlockEntity> NETWORK_SWITCH = NetworkSwitchBlockEntity::new;
    public static BlockEntityFactory<CtCabinetBlockEntity> CT_CABINET = CtCabinetBlockEntity::new;
    public static BlockEntityFactory<TransformerBlockEntity> TRANSFORMER = TransformerBlockEntity::new;
    public static BlockEntityFactory<RailFeedBlockEntity> RAIL_FEED = RailFeedBlockEntity::new;
    public static BlockEntityFactory<RailCollectorBlockEntity> RAIL_COLLECTOR = RailCollectorBlockEntity::new;
    public static BlockEntityFactory<CableChainAnchorBlockEntity> CABLE_CHAIN_ANCHOR = CableChainAnchorBlockEntity::new;
    public static BlockEntityFactory<GearCellBlockEntity> GEAR_CELL = GearCellBlockEntity::new;
    public static BlockEntityFactory<SwitchgearBlockEntity> SWITCHGEAR = SwitchgearBlockEntity::new;
    public static BlockEntityFactory<RadioBlockEntity> RADIO = RadioBlockEntity::new;
    public static BlockEntityFactory<CollectorBlockEntity> COLLECTOR = CollectorBlockEntity::new;
    public static BlockEntityFactory<CoaxHangerBlockEntity> COAX_HANGER = CoaxHangerBlockEntity::new;
    public static BlockEntityFactory<com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlockEntity> FIRE_ALARM_PANEL = com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlockEntity::new;

    public static BlockEntityFactory<RadioBlockEntity> radio() {
        return (type, pos, state) -> RADIO.create(type, pos, state);
    }

    public static BlockEntityFactory<CollectorBlockEntity> collector() {
        return (type, pos, state) -> COLLECTOR.create(type, pos, state);
    }

    public static BlockEntityFactory<CoaxHangerBlockEntity> coaxHanger() {
        return (type, pos, state) -> COAX_HANGER.create(type, pos, state);
    }

    public static BlockEntityFactory<com.nolanbaker.pgmodernized.conduit.fire.FireAlarmPanelBlockEntity> fireAlarmPanel() {
        return (type, pos, state) -> FIRE_ALARM_PANEL.create(type, pos, state);
    }

    public static BlockEntityFactory<GearCellBlockEntity> gearCell() {
        return (type, pos, state) -> GEAR_CELL.create(type, pos, state);
    }

    public static BlockEntityFactory<SwitchgearBlockEntity> switchgear() {
        return (type, pos, state) -> SWITCHGEAR.create(type, pos, state);
    }

    public static BlockEntityFactory<NetworkSwitchBlockEntity> networkSwitch() {
        return (type, pos, state) -> NETWORK_SWITCH.create(type, pos, state);
    }

    public static BlockEntityFactory<LineAmmeterBlockEntity> lineAmmeter() {
        return (type, pos, state) -> LINE_AMMETER.create(type, pos, state);
    }

    public static BlockEntityFactory<NetworkJackBlockEntity> networkJack() {
        return (type, pos, state) -> NETWORK_JACK.create(type, pos, state);
    }

    public static BlockEntityFactory<CtCabinetBlockEntity> ctCabinet() {
        return (type, pos, state) -> CT_CABINET.create(type, pos, state);
    }

    public static BlockEntityFactory<TransformerBlockEntity> transformer() {
        return (type, pos, state) -> TRANSFORMER.create(type, pos, state);
    }

    public static BlockEntityFactory<RailFeedBlockEntity> railFeed() {
        return (type, pos, state) -> RAIL_FEED.create(type, pos, state);
    }

    public static BlockEntityFactory<RailCollectorBlockEntity> railCollector() {
        return (type, pos, state) -> RAIL_COLLECTOR.create(type, pos, state);
    }

    public static BlockEntityFactory<CableChainAnchorBlockEntity> cableChainAnchor() {
        return (type, pos, state) -> CABLE_CHAIN_ANCHOR.create(type, pos, state);
    }

    private ComputerBlockEntityFactories() {}

    public static BlockEntityFactory<AnalogIOBlockEntity> analogIO() {
        return (type, pos, state) -> ANALOG_IO.create(type, pos, state);
    }

    public static BlockEntityFactory<VfdBlockEntity> vfd() {
        return (type, pos, state) -> VFD.create(type, pos, state);
    }

    public static BlockEntityFactory<ClampMeterBlockEntity> clampMeter() {
        return (type, pos, state) -> CLAMP_METER.create(type, pos, state);
    }

    public static BlockEntityFactory<LineVoltmeterBlockEntity> lineVoltmeter() {
        return (type, pos, state) -> LINE_VOLTMETER.create(type, pos, state);
    }
}
