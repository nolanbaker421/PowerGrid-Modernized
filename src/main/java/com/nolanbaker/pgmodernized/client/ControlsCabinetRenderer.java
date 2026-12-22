package com.nolanbaker.pgmodernized.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nolanbaker.pgmodernized.device.controls.ControlModule;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock;
import net.minecraft.client.renderer.LightTexture;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import static com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock.CELLS;

/**
 * Draws the cabinet's insides and its door, in the block's north frame turned to its facing: two
 * DIN rails a section with the fitted modules on them, each a grey block with its colour band
 * and, for a relay device, a light that shows its contacts; then the door, flat on the front or
 * swung open on a hinge at the viewer's left, with its devices and nameplate riding on it. The
 * devices themselves are {@link DeviceDraw}'s.
 */
public class ControlsCabinetRenderer extends SafeBlockEntityRenderer<ControlsCabinetBlockEntity> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final double DOOR = ControlsCabinetBlock.DOOR_Z;

    public ControlsCabinetRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(ControlsCabinetBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        var state = be.getBlockState();
        if(!(state.getBlock() instanceof ControlsCabinetBlock block))
            return;
        var facing = ControlsCabinetBlock.facing(state);
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(-(facing.toYRot() + 180)));
        ms.translate(-0.5, -0.5, -0.5);
        if(!be.coverClosed())
            interior(be, ms, buffer, light);
        if(be.hasCover()) {
            // A desk's slope or a panel's plate: the door frame moved onto it, everything on it drawn as on a door.
            ms.pushPose();
            block.poseToDoor(ms);
            door(be, block, ms, buffer, light);
            ms.popPose();
        }
        jackLabels(ms, buffer, light, block.jackLabelY(), block.extendsSideways() ? block.sectionOffset(be.sections() - 1).x : 0);
        ms.popPose();
    }

    private static final float JACK_TEXT = 1 / 176f;
    private static final int JACK_TEXT_COLOR = 0xF0F0F0;

    /**
     * The two jacks' names, lettered on the side faces just above them: PC on the viewer's left
     * (+x), the cabinet's own network, and CONTROLS on the right, the PLC's external port, which
     * a row carries on its last section ({@code controlsDx} along). The faces look along x, so
     * the north-frame text is turned a quarter to face out of each.
     */
    private static void jackLabels(PoseStack ms, MultiBufferSource buffer, int light, double y, double controlsDx) {
        ms.pushPose();
        ms.translate(14.05 / 16, y / 16, 13.4 / 16);
        ms.mulPose(Axis.YP.rotationDegrees(-90));
        DeviceDraw.text(ms, buffer, light, "PC", 0, 0, 0, JACK_TEXT, JACK_TEXT_COLOR, false, 0.5);
        ms.popPose();
        ms.pushPose();
        ms.translate((1.95 + controlsDx) / 16, y / 16, 13.4 / 16);
        ms.mulPose(Axis.YP.rotationDegrees(90));
        DeviceDraw.text(ms, buffer, light, "CONTROLS", 0, 0, 0, JACK_TEXT, JACK_TEXT_COLOR, false, 0.5);
        ms.popPose();
    }

    private static final int RAIL = 0xB8BCC2, MODULE = 0xA8ACB2, MODULE_DARK = 0x60646A, LIGHT_ON = 0x40E060, LIGHT_OFF = 0x303236, LIGHT_FAULT = 0xE04040;
    private static final double RAIL_Z1 = 14.6, RAIL_Z2 = 15.2, MODULE_Z1 = 12.4, MODULE_Z2 = 14.6, MODULE_W = ControlsCabinetBlock.RAIL_PITCH - 0.4;

    /** The rails and the modules on them, a section at a time, a block lower per extension. */
    private static void interior(ControlsCabinetBlockEntity be, PoseStack ms, MultiBufferSource buffer, int light) {
        for(int section = 0; section < be.sections(); ++section) {
            double dy = -16 * section;
            for(double railY : new double[] {ControlsCabinetBlock.UPPER_RAIL_Y, ControlsCabinetBlock.LOWER_RAIL_Y})
                DeviceDraw.box(ms, buffer, light, ControlsCabinetBlock.RAIL_X1, railY + dy + 1.4, RAIL_Z1, ControlsCabinetBlock.RAIL_X2, railY + dy + 2.4, RAIL_Z2, RAIL);
            for(int local = 0; local < ControlsCabinetBlock.RAIL; ++local) {
                int slot = section * ControlsCabinetBlock.RAIL + local;
                var module = be.module(slot);
                if(module == null)
                    continue;
                double x1 = ControlsCabinetBlock.slotX(slot + module.width() - 1) + 0.2, x2 = ControlsCabinetBlock.slotX(slot) + ControlsCabinetBlock.RAIL_PITCH - 0.2;
                double y1 = ControlsCabinetBlock.slotY(slot) + dy, y2 = y1 + ControlsCabinetBlock.MODULE_H;
                DeviceDraw.box(ms, buffer, light, x1, y1, MODULE_Z1, x2, y2, MODULE_Z2, MODULE);
                DeviceDraw.box(ms, buffer, light, x1, y2 - 0.9, MODULE_Z1 - 0.05, x2, y2 - 0.2, MODULE_Z1, moduleColor(module));
                DeviceDraw.box(ms, buffer, light, x1 + 0.3, y1 + 0.3, MODULE_Z1 - 0.05, x2 - 0.3, y1 + 0.9, MODULE_Z1, MODULE_DARK);
                if(module.isRelayDevice()) {
                    boolean fault = (module == ControlModule.CONTACTOR && be.overloadFitted(slot) && be.overload(slot).tripped)
                            || (module == ControlModule.VOLTAGE_MONITOR && be.monitor(slot).fault != 0);
                    DeviceDraw.box(ms, buffer, fault || be.closed(slot) ? LightTexture.FULL_BRIGHT : light, x1 + 0.6, y1 + 1.6, MODULE_Z1 - 0.1, x1 + 1.3, y1 + 2.3, MODULE_Z1,
                            fault ? LIGHT_FAULT : be.closed(slot) ? LIGHT_ON : LIGHT_OFF);
                } else if(module == ControlModule.PROTECTIVE_RELAY) {
                    var p = be.protection(slot);
                    boolean lit = be.isPowered();
                    DeviceDraw.box(ms, buffer, lit ? LightTexture.FULL_BRIGHT : light, x1 + 0.6, y1 + 1.6, MODULE_Z1 - 0.1, x1 + 1.3, y1 + 2.3, MODULE_Z1,
                            !lit ? LIGHT_OFF : p.tripped ? LIGHT_FAULT : p.picked ? 0xF0B020 : LIGHT_ON);
                } else if(module == ControlModule.POWER_SUPPLY || module == ControlModule.PLC || module.commandsDrive()) {
                    boolean on = module.commandsDrive() ? be.vfdRunning(slot) : be.isPowered();
                    DeviceDraw.box(ms, buffer, on ? LightTexture.FULL_BRIGHT : light, x1 + 0.6, y1 + 1.6, MODULE_Z1 - 0.1, x1 + 1.3, y1 + 2.3, MODULE_Z1, on ? LIGHT_ON : LIGHT_OFF);
                }
            }
        }
    }

    /** The colour band on a module's face, the same as on its item. */
    static int moduleColor(ControlModule module) {
        return switch(module) {
            case POWER_SUPPLY -> 0x40C050;
            case DIGITAL_IN -> 0x4080E0;
            case DIGITAL_OUT -> 0xE09030;
            case RELAY -> 0xE0D040;
            case VFD -> 0xA050E0;
            case PLC -> 0x30C0C0;
            case ANALOG_IN -> 0x60B070;
            case ANALOG_OUT -> 0xC08040;
            case CONTACTOR -> 0xE05040;
            case CONTROL_RELAY -> 0xF0C050;
            case TIMER_RELAY -> 0x50A0F0;
            case VOLTAGE_MONITOR -> 0x80E0E0;
            case DRIVE -> 0x9040F0;
            case PROTECTIVE_RELAY -> 0xE040A0;
            case SHIP_INSTRUMENT -> 0x3090E0;
            case REACTOR_INSTRUMENT -> 0xC0E030;
        };
    }

    private static final int DOOR_FACE = 0x6A6E76, DOOR_EDGE = 0x4A4D52, HANDLE = 0xC8CCD0;

    /** Lettering sizes on the face: small, the device-label size; normal; large. */
    private static final float[] TEXT_SCALES = {1 / 192f, 1 / 128f, 1 / 88f};

    /** The door over the head and its extensions: flat on the front, or swung open on a hinge at the viewer's left, its devices with it. */
    private static void door(ControlsCabinetBlockEntity be, ControlsCabinetBlock block, PoseStack ms, MultiBufferSource buffer, int light) {
        var lo = block.sectionOffset(be.sections() - 1);
        // The console's far corner: down the extensions, or along them to the viewer's right, where a row's last section runs to the block's edge.
        double bottom = 1 + lo.y, edge = (block.extendsSideways() && be.sections() > 1 ? 0 : 2) + lo.x;
        ms.pushPose();
        if(be.coverOpen()) {
            ms.translate(14 / 16.0, 0, DOOR / 16);
            ms.mulPose(Axis.YP.rotationDegrees(-110));
            ms.translate(-14 / 16.0, 0, -DOOR / 16);
        }
        if(block.drawsPlate()) {
            DeviceDraw.box(ms, buffer, light, edge, bottom, DOOR, 14, 15, DOOR + 0.6, DOOR_FACE);
            DeviceDraw.box(ms, buffer, light, edge, bottom, DOOR - 0.05, 14, bottom + 0.4, DOOR + 0.6, DOOR_EDGE);
            DeviceDraw.box(ms, buffer, light, edge, 14.6, DOOR - 0.05, 14, 15, DOOR + 0.6, DOOR_EDGE);
            DeviceDraw.box(ms, buffer, light, edge, bottom, DOOR - 0.05, edge + 0.4, 15, DOOR + 0.6, DOOR_EDGE);
            DeviceDraw.box(ms, buffer, light, 13.6, bottom, DOOR - 0.05, 14, 15, DOOR + 0.6, DOOR_EDGE);
            if(!block.fixedPanel())
                DeviceDraw.box(ms, buffer, light, 2.8, 7.6, DOOR - 0.5, 3.4, 8.4, DOOR, HANDLE);
        }
        if(!be.cabinetLabel().isEmpty())
            DeviceDraw.nameplate(ms, buffer, light, be.cabinetLabel(), 7.5, 15.0, 10, DOOR);
        for(int i = 0; i < be.mimicCount(); ++i) {
            var l = be.mimicLine(i);
            DeviceDraw.line(ms, buffer, light, l[0], l[1], l[2], l[3], DOOR - 0.1, 0.35, be.mimicColor(i));
        }
        var start = be.lineStart();
        if(start != null)
            DeviceDraw.box(ms, buffer, light, start[0] - 0.3, start[1] - 0.3, DOOR - 0.2, start[0] + 0.3, start[1] + 0.3, DOOR, 0xF0B020);
        for(int i = 0; i < be.textCount(); ++i) {
            var t = be.text(i);
            double x = be.textX(i), y = be.textY(i);
            if(i == be.movingText())
                DeviceDraw.frame(ms, buffer, light, x - 2.0, y - 0.9, x + 2.0, y + 0.9, DOOR - 0.15, 0.15, 0xF0B020);
            DeviceDraw.text(ms, buffer, light, t.text(), x, y, DOOR - 0.1, TEXT_SCALES[t.size()], be.textRgb(i), false, 0.5);
        }
        for(int cell = 0; cell < be.cells(); ++cell) {
            var device = be.device(cell);
            if(device == null)
                continue;
            double x = be.cellX(cell), y = be.cellY(cell), s = be.scaleOf(cell);
            if(cell == be.movingCell())
                DeviceDraw.frame(ms, buffer, light, x - 1.7 * s, y - 1.7 * s, x + 1.7 * s, y + 1.7 * s, DOOR - 0.15, 0.2, 0xF0B020);
            DeviceDraw.device(ms, buffer, light, device, be.deviceState(cell), be.configOf(cell), be.colorOf(cell), be.isPowered(), be.backlitState(cell), be.labelOf(cell),
                    ControlsCabinetBlock.CELL_W, x, y, DOOR, be.rotationOf(cell), s);
        }
        ms.popPose();
    }
}
