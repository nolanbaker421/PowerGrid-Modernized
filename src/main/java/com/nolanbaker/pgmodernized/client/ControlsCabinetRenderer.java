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
 * Draws the cabinet's insides and its door, in the block's north frame turned to its facing: the
 * fitted modules on the rails (the plate, rails and ducts are the block model's), each a light
 * grey block wearing its printed face (name, colour band, terminals, a detail of its kind), with
 * terminal screws standing off it (one a real terminal), the wiring of its splices dropping
 * into the ducts and, for a relay device, a light that shows its contacts; then the door in the shell's cream paint with its black trim stripe, flat on the front
 * or swung open on a hinge at the viewer's left, with its devices and nameplate riding on it. The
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

    private static final int MODULE = 0xC8CAC6, TERMINAL = 0x44464A, OVERLOAD = 0x5A5E64, RESET = 0x3060E0, LIGHT_ON = 0x40E060, LIGHT_OFF = 0x303236, LIGHT_FAULT = 0xE04040;
    public static final double MODULE_Z1 = 12.4, MODULE_Z2 = 14.6;
    /** The plate furniture's colours: the rail's grey and its slots, the duct's grey and its slots. */
    private static final int RAIL = 0xA8AAAE, RAIL_CROWN = 0xC4C6CA, RAIL_SLOT = 0x5A5C60, DUCT = 0x8E9298, DUCT_SLOT = 0x4A4E54, DUCT_BACK = 0x6E7278;
    /** The duct lid's thickness. */
    private static final double LID = 0.22;
    /** How far the rail and the ducts stand off the plate, which sits at 14.8. */
    public static final double RAIL_Z1 = 14.55, RAIL_Z2 = 14.8, DUCT_Z1 = 13.2, DUCT_Z2 = 14.78;

    /** Each module's printed face, a texture of its own under {@code textures/block/module_face}. */
    private static final java.util.EnumMap<ControlModule, ResourceLocation> FACES = new java.util.EnumMap<>(ControlModule.class);

    public static ResourceLocation face(ControlModule module) {
        return FACES.computeIfAbsent(module, m -> ResourceLocation.fromNamespaceAndPath(com.nolanbaker.pgmodernized.PowerGridModernized.MOD_ID, "textures/block/module_face/" + m.id() + ".png"));
    }

    /**
     * What stands on the mounting plate: the wiring ducts, the DIN rails, and on the rails the
     * modules where the cabinet's layout puts them, then the wiring of the splices dropping into
     * the ducts.
     */
    private static void interior(ControlsCabinetBlockEntity be, PoseStack ms, MultiBufferSource buffer, int light) {
        boolean lids = !xray();
        for(int i = 0; i < be.ductCount(); ++i) {
            var d = be.duct(i);
            duct(ms, buffer, light, d[0], d[1], d[2], d[3], lids);
        }
        for(int i = 0; i < be.railCount(); ++i) {
            var r = be.rail(i);
            rail(ms, buffer, light, r[0], r[1], r[2]);
        }
        for(int slot = 0; slot < be.slots(); ++slot) {
            var box = be.moduleBox(slot);
            if(box != null)
                module(be, slot, ms, buffer, light, box[0], box[1], box[2], box[3]);
        }
        CabinetWiring.draw(ms, buffer, light, CabinetWiring.of(be).interior);
    }

    /** A DIN rail from {@code x1} to {@code x2} on the centre line {@code y}: a grey hat section against the plate, its raised crown slotted along its length. */
    public static void rail(PoseStack ms, MultiBufferSource buffer, int light, double x1, double x2, double y) {
        DeviceDraw.box(ms, buffer, light, x1, y - 0.5, RAIL_Z1, x2, y + 0.5, RAIL_Z2, RAIL);
        DeviceDraw.box(ms, buffer, light, x1, y - 0.18, RAIL_Z1 - 0.06, x2, y + 0.18, RAIL_Z1, RAIL_CROWN);
        for(double x = x1 + 0.5; x + 0.3 < x2 - 0.2; x += 1.0)
            DeviceDraw.box(ms, buffer, light, x, y - 0.3, RAIL_Z1 - 0.07, x + 0.3, y + 0.3, RAIL_Z1 - 0.06, RAIL_SLOT);
    }

    /**
     * A wiring duct over {x1, y1, x2, y2}: a grey trough standing off the plate, a back and four
     * walls open to the front, and over it when {@code lid} its lid, slotted across the way it
     * runs. Without the lid the runs inside are in view.
     */
    public static void duct(PoseStack ms, MultiBufferSource buffer, int light, double x1, double y1, double x2, double y2, boolean lid) {
        double t = 0.15, open = DUCT_Z1 + LID;
        DeviceDraw.box(ms, buffer, light, x1, y1, DUCT_Z2 - 0.12, x2, y2, DUCT_Z2, DUCT_BACK);
        DeviceDraw.box(ms, buffer, light, x1, y1, open, x1 + t, y2, DUCT_Z2, DUCT);
        DeviceDraw.box(ms, buffer, light, x2 - t, y1, open, x2, y2, DUCT_Z2, DUCT);
        DeviceDraw.box(ms, buffer, light, x1, y1, open, x2, y1 + t, DUCT_Z2, DUCT);
        DeviceDraw.box(ms, buffer, light, x1, y2 - t, open, x2, y2, DUCT_Z2, DUCT);
        if(!lid)
            return;
        DeviceDraw.box(ms, buffer, light, x1, y1, DUCT_Z1, x2, y2, open, DUCT);
        if(x2 - x1 >= y2 - y1) {
            for(double x = x1 + 0.45; x + 0.3 < x2 - 0.25; x += 0.75)
                DeviceDraw.box(ms, buffer, light, x, y1 + 0.2, DUCT_Z1 - 0.04, x + 0.3, y2 - 0.2, DUCT_Z1, DUCT_SLOT);
        } else {
            for(double y = y1 + 0.45; y + 0.3 < y2 - 0.25; y += 0.75)
                DeviceDraw.box(ms, buffer, light, x1 + 0.2, y, DUCT_Z1 - 0.04, x2 - 0.2, y + 0.3, DUCT_Z1, DUCT_SLOT);
        }
    }

    /**
     * Whether this viewer sees into the ducts: the goggles' wall view on, or wire cutters in
     * either hand. The lids come off and the runs inside show.
     */
    private static boolean xray() {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if(player == null)
            return false;
        if(WallView.visible(player))
            return true;
        var cutters = org.patryk3211.powergrid.collections.ModdedTags.Item.WIRE_CUTTERS.tag;
        var bad = org.patryk3211.powergrid.collections.ModdedTags.Item.BAD_WIRE_CUTTERS.tag;
        return player.getMainHandItem().is(cutters) || player.getMainHandItem().is(bad) || player.getOffhandItem().is(cutters) || player.getOffhandItem().is(bad);
    }

    /**
     * The module in {@code slot} with its body over {x1, y1, x2, y2}: a light grey body wearing
     * its printed face, with a row of terminal screws standing off its top and bottom (one per
     * real terminal), a status light in the face's window, and under a contactor its overload
     * relay when one is fitted.
     */
    public static void module(ControlsCabinetBlockEntity be, int slot, PoseStack ms, MultiBufferSource buffer, int light, double x1, double y1, double x2, double y2) {
        var module = be.module(slot);
        if(module == null)
            return;
        DeviceDraw.box(ms, buffer, light, x1, y1, MODULE_Z1, x2, y2, MODULE_Z2, MODULE);
        DeviceDraw.face(ms, buffer, light, x1, y1, x2, y2, MODULE_Z1 - 0.01, face(module));
        terminals(ms, buffer, light, x1, x2, y2 - 0.75, y2 - 0.25, SpliceScreen.railTerminals(be, slot, true).size());
        terminals(ms, buffer, light, x1, x2, y1 + 0.25, y1 + 0.75, SpliceScreen.railTerminals(be, slot, false).size());
        if(module == ControlModule.CONTACTOR && be.overloadFitted(slot)) {
            // The overload relay clipped under the contactor: a darker block with its blue reset button and amps dial.
            DeviceDraw.box(ms, buffer, light, x1 + 0.2, y1 + 0.85, MODULE_Z1 - 0.3, x2 - 0.2, y1 + 1.55, MODULE_Z1 - 0.01, OVERLOAD);
            DeviceDraw.box(ms, buffer, light, x1 + 0.4, y1 + 1.0, MODULE_Z1 - 0.42, x1 + 0.8, y1 + 1.4, MODULE_Z1 - 0.3, RESET);
            DeviceDraw.box(ms, buffer, light, x2 - 0.9, y1 + 1.0, MODULE_Z1 - 0.36, x2 - 0.4, y1 + 1.4, MODULE_Z1 - 0.3, 0xF0EDE4);
        }
        if(module.isRelayDevice()) {
            boolean fault = (module == ControlModule.CONTACTOR && be.overloadFitted(slot) && be.overload(slot).tripped)
                    || (module == ControlModule.VOLTAGE_MONITOR && be.monitor(slot).fault != 0);
            DeviceDraw.box(ms, buffer, fault || be.closed(slot) ? LightTexture.FULL_BRIGHT : light, x1 + 0.6, y1 + 1.6, MODULE_Z1 - 0.12, x1 + 1.3, y1 + 2.3, MODULE_Z1 - 0.02,
                    fault ? LIGHT_FAULT : be.closed(slot) ? LIGHT_ON : LIGHT_OFF);
        } else if(module == ControlModule.PROTECTIVE_RELAY) {
            var p = be.protection(slot);
            boolean lit = be.isPowered();
            DeviceDraw.box(ms, buffer, lit ? LightTexture.FULL_BRIGHT : light, x1 + 0.6, y1 + 1.6, MODULE_Z1 - 0.12, x1 + 1.3, y1 + 2.3, MODULE_Z1 - 0.02,
                    !lit ? LIGHT_OFF : p.tripped ? LIGHT_FAULT : p.picked ? 0xF0B020 : LIGHT_ON);
        } else if(module == ControlModule.POWER_SUPPLY || module == ControlModule.PLC || module.commandsDrive()) {
            boolean on = module.commandsDrive() ? be.vfdRunning(slot) : be.isPowered();
            DeviceDraw.box(ms, buffer, on ? LightTexture.FULL_BRIGHT : light, x1 + 0.6, y1 + 1.6, MODULE_Z1 - 0.12, x1 + 1.3, y1 + 2.3, MODULE_Z1 - 0.02, on ? LIGHT_ON : LIGHT_OFF);
        }
    }

    /** A row of {@code n} terminal screws across a module's face between y1 and y2, one per real terminal: a dark square standing just proud, its slot lighter. */
    private static void terminals(PoseStack ms, MultiBufferSource buffer, int light, double x1, double x2, double y1, double y2, int n) {
        if(n <= 0)
            return;
        double pitch = (x2 - x1) / n, w = Math.min(0.55, pitch * 0.6);
        for(int i = 0; i < n; ++i) {
            double cx = x1 + pitch * (i + 0.5);
            DeviceDraw.box(ms, buffer, light, cx - w / 2, y1, MODULE_Z1 - 0.12, cx + w / 2, y2, MODULE_Z1, TERMINAL);
            DeviceDraw.box(ms, buffer, light, cx - w / 6, y1 + (y2 - y1) * 0.3, MODULE_Z1 - 0.16, cx + w / 6, y2 - (y2 - y1) * 0.3, MODULE_Z1 - 0.12, 0x9A9CA0);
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

    /** The door's trim stripe, hinge knuckles and handle; the skin itself is the shell's paint texture. */
    private static final int STRIPE = 0x202022, HINGE = 0x2C2C2E, HANDLE = 0x303032, ESCUTCHEON = 0x4A4A4C, LOOM = 0x2A2A2C;
    /** The door skin's thickness, the stripe's inset from the door's edge and its width, the stiffener frame's width and depth behind the skin. */
    private static final double SKIN = 0.6, STRIPE_INSET = 0.8, STRIPE_W = 0.35, STIFFENER_W = 0.8, STIFFENER_D = 0.5;

    /** Lettering sizes on the face: small, the device-label size; normal; large. */
    private static final float[] TEXT_SCALES = {1 / 192f, 1 / 128f, 1 / 88f};

    /** The door over the head and its extensions: flat on the front, or swung open on a hinge at the viewer's left, its devices with it. */
    private static void door(ControlsCabinetBlockEntity be, ControlsCabinetBlock block, PoseStack ms, MultiBufferSource buffer, int light) {
        var lo = block.sectionOffset(be.sections() - 1);
        // The console's far corner: down the extensions, or along them to the viewer's right, where a row's last section runs to the block's edge.
        double bottom = 1 + lo.y, edge = (block.extendsSideways() && be.sections() > 1 ? 0 : 2) + lo.x;
        if(block.drawsPlate() && !block.fixedPanel()) {
            for(double y : new double[] {bottom + 1.5, 12.0})
                DeviceDraw.box(ms, buffer, light, 13.55, y, DOOR - 0.35, 14.25, y + 1.5, DOOR + 0.45, HINGE);
            // A loom on the hinge of every section whose door carries wires, taking them across into the box.
            for(int section : CabinetWiring.of(be).looms) {
                double ly = CabinetWiring.LOOM_Y - 16 * section;
                DeviceDraw.box(ms, buffer, light, 13.3, ly - 0.6, DOOR - 0.3, 14.05, ly + 0.6, DOOR + 0.45, LOOM);
            }
        }
        ms.pushPose();
        if(be.coverOpen()) {
            ms.translate(14 / 16.0, 0, DOOR / 16);
            ms.mulPose(Axis.YP.rotationDegrees(-110));
            ms.translate(-14 / 16.0, 0, -DOOR / 16);
        }
        if(block.drawsPlate()) {
            DeviceDraw.tbox(ms, buffer, light, edge, bottom, DOOR, 14, 15, DOOR + SKIN, DeviceDraw.PAINT);
            DeviceDraw.frame(ms, buffer, light, edge + STRIPE_INSET, bottom + STRIPE_INSET, 14 - STRIPE_INSET, 15 - STRIPE_INSET, DOOR + 0.04, STRIPE_W, STRIPE);
            if(!block.fixedPanel()) {
                // The stiffener frame round the back of the door, seen when it stands open.
                double in = DOOR + SKIN;
                DeviceDraw.tbox(ms, buffer, light, edge, bottom, in, 14, bottom + STIFFENER_W, in + STIFFENER_D, DeviceDraw.PAINT);
                DeviceDraw.tbox(ms, buffer, light, edge, 15 - STIFFENER_W, in, 14, 15, in + STIFFENER_D, DeviceDraw.PAINT);
                DeviceDraw.tbox(ms, buffer, light, edge, bottom, in, edge + STIFFENER_W, 15, in + STIFFENER_D, DeviceDraw.PAINT);
                DeviceDraw.tbox(ms, buffer, light, 14 - STIFFENER_W, bottom, in, 14, 15, in + STIFFENER_D, DeviceDraw.PAINT);
                // The handle on the viewer's right: a dark bar on its escutcheon.
                DeviceDraw.box(ms, buffer, light, edge + 1.1, 6.6, DOOR - 0.15, edge + 2.1, 9.8, DOOR, ESCUTCHEON);
                DeviceDraw.box(ms, buffer, light, edge + 1.3, 6.9, DOOR - 0.6, edge + 1.9, 9.5, DOOR - 0.15, HANDLE);
                // The hand-wired devices' wires across the back of the door to the hinge, seen when it stands open.
                if(be.coverOpen())
                    CabinetWiring.draw(ms, buffer, light, CabinetWiring.of(be).door);
            }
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
