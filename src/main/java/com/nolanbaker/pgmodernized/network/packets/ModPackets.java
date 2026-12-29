package com.nolanbaker.pgmodernized.network.packets;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ModPackets {
    private ModPackets() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(SplicePayload.TYPE, SplicePayload.STREAM_CODEC, SplicePayload::handle);
        registrar.playToServer(LoadBankPayload.TYPE, LoadBankPayload.STREAM_CODEC, LoadBankPayload::handle);
        registrar.playToServer(DriveRatingPayload.TYPE, DriveRatingPayload.STREAM_CODEC, DriveRatingPayload::handle);
        registrar.playToServer(HelmKeyPayload.TYPE, HelmKeyPayload.STREAM_CODEC, HelmKeyPayload::handle);
        registrar.playToServer(ConductorLabelPayload.TYPE, ConductorLabelPayload.STREAM_CODEC, ConductorLabelPayload::handle);
        registrar.playToServer(ControlsPayload.TYPE, ControlsPayload.STREAM_CODEC, ControlsPayload::handle);
        registrar.playToServer(ControlsLayoutPayload.TYPE, ControlsLayoutPayload.STREAM_CODEC, ControlsLayoutPayload::handle);
        registrar.playToServer(ControlsLayoutPastePayload.TYPE, ControlsLayoutPastePayload.STREAM_CODEC, ControlsLayoutPastePayload::handle);
        registrar.playToServer(ControlsPlatePayload.TYPE, ControlsPlatePayload.STREAM_CODEC, ControlsPlatePayload::handle);
        registrar.playToServer(ControlsVfdPayload.TYPE, ControlsVfdPayload.STREAM_CODEC, ControlsVfdPayload::handle);
        registrar.playToServer(ControlsGraphPayload.TYPE, ControlsGraphPayload.STREAM_CODEC, ControlsGraphPayload::handle);
        registrar.playToServer(ControlsRungPayload.TYPE, ControlsRungPayload.STREAM_CODEC, ControlsRungPayload::handle);
        registrar.playToServer(HmiLayoutPayload.TYPE, HmiLayoutPayload.STREAM_CODEC, HmiLayoutPayload::handle);
        registrar.playToServer(HmiPressPayload.TYPE, HmiPressPayload.STREAM_CODEC, HmiPressPayload::handle);
        registrar.playToServer(DeviceValuePayload.TYPE, DeviceValuePayload.STREAM_CODEC, DeviceValuePayload::handle);
        registrar.playToServer(StationPayload.TYPE, StationPayload.STREAM_CODEC, StationPayload::handle);
        registrar.playToServer(CellLabelPayload.TYPE, CellLabelPayload.STREAM_CODEC, CellLabelPayload::handle);
        registrar.playToServer(LabelMakerPayload.TYPE, LabelMakerPayload.STREAM_CODEC, LabelMakerPayload::handle);
        registrar.playToServer(FixtureDesignPayload.TYPE, FixtureDesignPayload.STREAM_CODEC, FixtureDesignPayload::handle);
        registrar.playToServer(FixtureBuildPayload.TYPE, FixtureBuildPayload.STREAM_CODEC, FixtureBuildPayload::handle);
        registrar.playToServer(SettingsPayload.TYPE, SettingsPayload.STREAM_CODEC, SettingsPayload::handle);
        registrar.playToServer(BenderStandoffPayload.TYPE, BenderStandoffPayload.STREAM_CODEC, BenderStandoffPayload::handle);
        registrar.playToServer(FireAlarmPayload.TYPE, FireAlarmPayload.STREAM_CODEC, FireAlarmPayload::handle);
        registrar.playToClient(HelmStatePayload.TYPE, HelmStatePayload.STREAM_CODEC, HelmStatePayload::handle);
        registrar.playToServer(DeviceScanPayload.TYPE, DeviceScanPayload.STREAM_CODEC, DeviceScanPayload::handle);
        registrar.playToClient(DeviceScanResultPayload.TYPE, DeviceScanResultPayload.STREAM_CODEC, DeviceScanResultPayload::handle);
    }
}
