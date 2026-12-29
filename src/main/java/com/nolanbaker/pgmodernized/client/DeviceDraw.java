package com.nolanbaker.pgmodernized.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import com.nolanbaker.pgmodernized.device.controls.PanelDevice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Draws one panel device as little coloured boxes standing proud of a face, in a block's north
 * frame: a yellow-collared red mushroom for an E-stop, a rocker, a green cap, a knob with a
 * position bar, a bezelled lens that glows when lit, a dial with a mark, and a dark window with
 * digits. Shared by the cabinet door and the control stations.
 */
public final class DeviceDraw {
    private DeviceDraw() {}

    /**
     * @param x      centre of the device in 16ths of the north frame (+x is the viewer's left)
     * @param y      centre in 16ths
     * @param door   the face the device stands on, in 16ths of z; the device is drawn towards -z
     */
    /**
     * @param backlit -1 for a device with no backlight wired, else 0 or 1 for the wired output's state
     * @param label   text drawn under the device, empty for none, clipped to {@code labelWidth} 16ths
     */
    public static void device(PoseStack ms, MultiBufferSource buffer, int light,
                              PanelDevice device, int stateValue, int colorIndex, boolean powered, int backlit, String label, double labelWidth,
                              double x, double y, double door) {
        device(ms, buffer, light, device, stateValue, ControlsCabinetBlockEntity.defaultConfig(device), colorIndex, powered, backlit, label, labelWidth, x, y, door);
    }

    /**
     * A device turned {@code quarterTurns} clockwise, as the viewer sees it, and drawn
     * {@code scale} times its usual size about its own centre, otherwise as {@link #device}. The
     * depth it stands proud of the face is not scaled.
     */
    public static void device(PoseStack ms, MultiBufferSource buffer, int light,
                              PanelDevice device, int stateValue, int config, int colorIndex, boolean powered, int backlit, String label, double labelWidth,
                              double x, double y, double door, int quarterTurns, double scale) {
        int turn = quarterTurns & 3;
        if(turn == 0 && scale == 1) {
            device(ms, buffer, light, device, stateValue, config, colorIndex, powered, backlit, label, labelWidth, x, y, door);
            return;
        }
        ms.pushPose();
        ms.translate(x / 16, y / 16, door / 16);
        if(turn != 0)
            ms.mulPose(Axis.ZP.rotationDegrees(90 * turn));
        if(scale != 1)
            ms.scale((float) scale, (float) scale, 1);
        ms.translate(-x / 16, -y / 16, -door / 16);
        device(ms, buffer, light, device, stateValue, config, colorIndex, powered, backlit, label, labelWidth, x, y, door);
        ms.popPose();
    }

    /** @param config the device's setting (see {@link ControlsCabinetBlockEntity#configOf}): a rotary switch's positions, a gauge's full scale */
    public static void device(PoseStack ms, MultiBufferSource buffer, int light,
                              PanelDevice device, int stateValue, int config, int colorIndex, boolean powered, int backlit, String label, double labelWidth,
                              double x, double y, double door) {
        int rgb = ControlsCabinetBlockEntity.LED_COLORS[Math.floorMod(colorIndex, ControlsCabinetBlockEntity.LED_COLORS.length)];
        int capLight = backlit == 1 ? LightTexture.FULL_BRIGHT : light;
        int capColor = backlit == 0 ? dim(rgb) : rgb;
        if(!label.isEmpty())
            labelText(ms, buffer, label, x, y - 1.95, labelWidth, door);
        switch(device) {
            case E_STOP -> {
                box(ms, buffer, light, x - 1.4, y - 1.4, door - 0.4, x + 1.4, y + 1.4, door, 0xE8D020);
                double head = stateValue != 0 ? door - 0.7 : door - 1.1;
                box(ms, buffer, light, x - 0.9, y - 0.9, head, x + 0.9, y + 0.9, door - 0.4, 0xD02020);
            }
            case TOGGLE -> {
                box(ms, buffer, light, x - 1.3, y - 1.3, door - 0.3, x + 1.3, y + 1.3, door, 0x303236);
                double off = stateValue != 0 ? 0.5 : -0.5;
                box(ms, buffer, capLight, x - 0.8, y + off - 0.5, door - 0.7, x + 0.8, y + off + 0.5, door - 0.3, stateValue != 0 ? capColor : backlit == 1 ? capColor : 0x808488);
            }
            case MOMENTARY -> {
                box(ms, buffer, light, x - 1.2, y - 1.2, door - 0.3, x + 1.2, y + 1.2, door, 0x202224);
                double cap = stateValue != 0 ? door - 0.5 : door - 0.9;
                box(ms, buffer, capLight, x - 0.8, y - 0.8, cap, x + 0.8, y + 0.8, door - 0.3, capColor);
            }
            case UP, DOWN -> {
                box(ms, buffer, light, x - 1.2, y - 1.2, door - 0.3, x + 1.2, y + 1.2, door, 0x202224);
                double cap = stateValue != 0 ? door - 0.5 : door - 0.9;
                box(ms, buffer, capLight, x - 0.8, y - 0.8, cap, x + 0.8, y + 0.8, door - 0.3, backlit < 0 ? 0x303236 : capColor);
                // The arrow: a stem and a head, white, standing just off the cap.
                double tip = device == PanelDevice.UP ? 1 : -1;
                box(ms, buffer, light, x - 0.12, y - 0.45, cap - 0.08, x + 0.12, y + 0.45, cap, 0xF0F0F0);
                box(ms, buffer, light, x - 0.5, y + tip * 0.2 - 0.12, cap - 0.08, x + 0.5, y + tip * 0.2 + 0.12, cap, 0xF0F0F0);
                box(ms, buffer, light, x - 0.3, y + tip * 0.4 - 0.12, cap - 0.08, x + 0.3, y + tip * 0.4 + 0.12, cap, 0xF0F0F0);
            }
            case BUZZER -> {
                boolean on = stateValue != 0 && (System.currentTimeMillis() / 200) % 2 == 0;
                box(ms, buffer, light, x - 1.3, y - 1.3, door - 0.5, x + 1.3, y + 1.3, door, 0x202224);
                box(ms, buffer, light, x - 1.0, y - 1.0, door - 0.7, x + 1.0, y + 1.0, door - 0.5, 0x404448);
                for(int i = -1; i <= 1; ++i)
                    box(ms, buffer, on ? LightTexture.FULL_BRIGHT : light, x - 0.7, y + i * 0.55 - 0.12, door - 0.8, x + 0.7, y + i * 0.55 + 0.12, door - 0.7, on ? 0xF08030 : 0x101214);
            }
            case SELECTOR -> {
                box(ms, buffer, light, x - 1.2, y - 1.2, door - 0.3, x + 1.2, y + 1.2, door, 0x202224);
                box(ms, buffer, light, x - 0.9, y - 0.9, door - 0.6, x + 0.9, y + 0.9, door - 0.3, 0x404448);
                double bar = (1 - stateValue) * 0.6;   // left position is the viewer's left, which is +x here
                box(ms, buffer, light, x + bar - 0.25, y - 0.8, door - 0.9, x + bar + 0.25, y + 0.8, door - 0.6, 0xF0F0F0);
            }
            case LED -> {
                boolean lit = stateValue != 0;
                box(ms, buffer, light, x - 1.0, y - 1.0, door - 0.3, x + 1.0, y + 1.0, door, 0x202224);
                box(ms, buffer, lit ? LightTexture.FULL_BRIGHT : light, x - 0.6, y - 0.6, door - 0.6, x + 0.6, y + 0.6, door - 0.3, lit ? rgb : dim(rgb));
            }
            case DIAL -> {
                box(ms, buffer, light, x - 1.2, y - 1.2, door - 0.3, x + 1.2, y + 1.2, door, 0x202224);
                box(ms, buffer, light, x - 0.9, y - 0.9, door - 0.7, x + 0.9, y + 0.9, door - 0.3, 0x404448);
                // The mark sweeps 270 degrees, from the viewer's lower left at 0 to lower right at 100.
                float angle = 270 * stateValue / 100f - 135;   // +z rotation reads clockwise to the viewer, who looks along +z
                ms.pushPose();
                ms.translate(x / 16, y / 16, 0);
                ms.mulPose(Axis.ZP.rotationDegrees(angle));
                box(ms, buffer, light, -0.2, 0.25, door - 1.0, 0.2, 0.9, door - 0.7, 0xF0F0F0);
                ms.popPose();
            }
            case DISPLAY -> {
                box(ms, buffer, light, x - 1.45, y - 1.0, door - 0.3, x + 1.45, y + 1.0, door, 0x101214);
                if(powered)
                    digits(ms, buffer, x, y, stateValue, door);
            }
            case SLIDER -> {
                box(ms, buffer, light, x - 1.0, y - 1.4, door - 0.3, x + 1.0, y + 1.4, door, 0x202224);
                box(ms, buffer, light, x - 0.15, y - 1.1, door - 0.45, x + 0.15, y + 1.1, door - 0.3, 0x101214);
                double hy = y + (Math.max(0, Math.min(100, stateValue)) / 100.0 - 0.5) * 2.0;
                box(ms, buffer, light, x - 0.6, hy - 0.22, door - 0.9, x + 0.6, hy + 0.22, door - 0.3, 0xD8D8D8);
                box(ms, buffer, light, x - 0.6, hy - 0.05, door - 0.95, x + 0.6, hy + 0.05, door - 0.9, 0x303236);
            }
            case KNOB -> {
                box(ms, buffer, light, x - 1.2, y - 1.2, door - 0.3, x + 1.2, y + 1.2, door, 0x202224);
                box(ms, buffer, light, x - 0.85, y - 0.85, door - 0.9, x + 0.85, y + 0.85, door - 0.3, 0x505458);
                float angle = 270 * Math.max(0, Math.min(100, stateValue)) / 100f - 135;
                ms.pushPose();
                ms.translate(x / 16, y / 16, 0);
                ms.mulPose(Axis.ZP.rotationDegrees(angle));
                box(ms, buffer, light, -0.12, 0.1, door - 1.0, 0.12, 0.85, door - 0.9, 0xF0F0F0);
                ms.popPose();
            }
            case ROTARY -> {
                box(ms, buffer, light, x - 1.3, y - 1.3, door - 0.3, x + 1.3, y + 1.3, door, 0x202224);
                box(ms, buffer, light, x - 1.0, y - 1.0, door - 0.6, x + 1.0, y + 1.0, door - 0.3, 0x404448);
                int positions = ControlsCabinetBlockEntity.rotaryPositions(config);
                float sweep = positions <= 2 ? 60 : 120;
                float angle = -sweep / 2 + sweep * Math.max(0, Math.min(positions - 1, stateValue)) / (positions - 1);
                ms.pushPose();
                ms.translate(x / 16, y / 16, 0);
                ms.mulPose(Axis.ZP.rotationDegrees(angle));
                box(ms, buffer, light, -0.22, -0.3, door - 1.0, 0.22, 0.9, door - 0.6, 0xF0F0F0);
                ms.popPose();
            }
            case KEY -> {
                box(ms, buffer, light, x - 1.1, y - 1.1, door - 0.3, x + 1.1, y + 1.1, door, 0x202224);
                box(ms, buffer, light, x - 0.75, y - 0.75, door - 0.6, x + 0.75, y + 0.75, door - 0.3, 0x8A8D90);
                ms.pushPose();
                ms.translate(x / 16, y / 16, 0);
                ms.mulPose(Axis.ZP.rotationDegrees(stateValue != 0 ? 90 : 0));
                box(ms, buffer, light, -0.12, -0.5, door - 0.7, 0.12, 0.5, door - 0.6, 0x101214);
                ms.popPose();
                if(stateValue != 0)
                    box(ms, buffer, LightTexture.FULL_BRIGHT, x - 0.95, y + 0.75, door - 0.5, x - 0.65, y + 1.0, door - 0.3, 0x40E050);
            }
            case GAUGE -> {
                box(ms, buffer, light, x - 1.45, y - 1.45, door - 0.3, x + 1.45, y + 1.45, door, 0x202224);
                box(ms, buffer, light, x - 1.2, y - 1.2, door - 0.5, x + 1.2, y + 1.2, door - 0.3, 0xF0EDE4);
                for(int i = 0; i <= 4; ++i) {
                    ms.pushPose();
                    ms.translate(x / 16, y / 16, 0);
                    ms.mulPose(Axis.ZP.rotationDegrees(-120 + 60 * i));
                    box(ms, buffer, light, -0.05, 0.9, door - 0.55, 0.05, 1.1, door - 0.5, 0x303236);
                    ms.popPose();
                }
                double frac = powered ? Math.max(0, Math.min(1, stateValue / (double) ControlsCabinetBlockEntity.gaugeFullScale(config))) : 0;
                ms.pushPose();
                ms.translate(x / 16, y / 16, 0);
                ms.mulPose(Axis.ZP.rotationDegrees((float) (-120 + 240 * frac)));
                box(ms, buffer, light, -0.07, -0.15, door - 0.7, 0.07, 1.0, door - 0.55, 0xD02020);
                ms.popPose();
                box(ms, buffer, light, x - 0.15, y - 0.15, door - 0.75, x + 0.15, y + 0.15, door - 0.55, 0x303236);
            }
            case BAR_GAUGE -> {
                box(ms, buffer, light, x - 1.45, y - 0.8, door - 0.3, x + 1.45, y + 0.8, door, 0x202224);
                box(ms, buffer, light, x - 1.25, y - 0.45, door - 0.4, x + 1.25, y + 0.45, door - 0.3, 0x101214);
                double frac = powered ? Math.max(0, Math.min(1, stateValue / (double) ControlsCabinetBlockEntity.gaugeFullScale(config))) : 0;
                if(frac > 0)   // fills from the viewer's left, which is +x
                    box(ms, buffer, LightTexture.FULL_BRIGHT, x + 1.25 - 2.5 * frac, y - 0.35, door - 0.5, x + 1.25, y + 0.35, door - 0.4, frac > 0.9 ? 0xE04040 : 0x40D050);
            }
            case HOOTER -> {
                boolean on = stateValue != 0 && (System.currentTimeMillis() / 300) % 2 == 0;
                box(ms, buffer, light, x - 1.4, y - 1.4, door - 0.5, x + 1.4, y + 1.4, door, 0x303236);
                box(ms, buffer, light, x - 1.1, y - 1.1, door - 0.8, x + 1.1, y + 1.1, door - 0.5, 0x202224);
                for(int i = -1; i <= 1; ++i)
                    for(int j = -1; j <= 1; ++j)
                        box(ms, buffer, on ? LightTexture.FULL_BRIGHT : light, x + i * 0.6 - 0.15, y + j * 0.6 - 0.15, door - 0.9, x + i * 0.6 + 0.15, y + j * 0.6 + 0.15, door - 0.8, on ? 0xF0C030 : 0x101214);
            }
            case CLOCK -> {
                box(ms, buffer, light, x - 1.4, y - 1.4, door - 0.3, x + 1.4, y + 1.4, door, 0x303236);
                box(ms, buffer, light, x - 1.15, y - 1.15, door - 0.5, x + 1.15, y + 1.15, door - 0.3, 0xF0EDE4);
                for(int i = 0; i < 4; ++i) {
                    ms.pushPose();
                    ms.translate(x / 16, y / 16, 0);
                    ms.mulPose(Axis.ZP.rotationDegrees(90 * i));
                    box(ms, buffer, light, -0.06, 0.85, door - 0.55, 0.06, 1.05, door - 0.5, 0x303236);
                    ms.popPose();
                }
                var level = Minecraft.getInstance().level;
                long time = level == null ? 0 : level.getDayTime() % 24000;
                float minutes = 360f * (time % 1000) / 1000f;
                float hours = 360f * (float) (((time / 1000.0) + 6) % 12) / 12f;
                for(int hand = 0; hand < 2; ++hand) {
                    ms.pushPose();
                    ms.translate(x / 16, y / 16, 0);
                    ms.mulPose(Axis.ZP.rotationDegrees(hand == 0 ? hours : minutes));
                    box(ms, buffer, light, -0.07, -0.1, door - 0.65, 0.07, hand == 0 ? 0.55 : 0.85, door - 0.55, 0x202224);
                    ms.popPose();
                }
                box(ms, buffer, light, x - 0.12, y - 0.12, door - 0.7, x + 0.12, y + 0.12, door - 0.55, 0xD02020);
            }
        }
    }

    /** A straight line on a face at depth z of the north frame, between two points in 16ths, {@code width} 16ths thick. */
    public static void line(PoseStack ms, MultiBufferSource buffer, int light, double x1, double y1, double x2, double y2, double z, double width, int rgb) {
        double dx = x2 - x1, dy = y2 - y1;
        double length = Math.sqrt(dx * dx + dy * dy);
        if(length < 0.01)
            return;
        ms.pushPose();
        ms.translate((x1 + x2) / 32, (y1 + y2) / 32, 0);
        ms.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        box(ms, buffer, light, -length / 2 - width / 2, -width / 2, z - 0.1, length / 2 + width / 2, width / 2, z, rgb);
        ms.popPose();
    }

    /** A rectangular outline on a face, {@code width} 16ths thick. */
    public static void frame(PoseStack ms, MultiBufferSource buffer, int light, double x1, double y1, double x2, double y2, double z, double width, int rgb) {
        box(ms, buffer, light, x1, y1, z - 0.1, x2, y1 + width, z, rgb);
        box(ms, buffer, light, x1, y2 - width, z - 0.1, x2, y2, z, rgb);
        box(ms, buffer, light, x1, y1, z - 0.1, x1 + width, y2, z, rgb);
        box(ms, buffer, light, x2 - width, y1, z - 0.1, x2, y2, z, rgb);
    }

    /** A label under a device: tiny white text, centred, clipped to the cell. */
    private static void labelText(PoseStack ms, MultiBufferSource buffer, String label, double x, double y, double width, double door) {
        Font font = Minecraft.getInstance().font;
        float s = 1 / 192f;
        String text = font.plainSubstrByWidth(label, Math.max(1, (int) (width / 16 / s)));
        ms.pushPose();
        ms.translate(x / 16, y / 16, (door - 0.05) / 16);
        ms.scale(-s, -s, s);
        font.drawInBatch(text, -font.width(text) / 2f, -4.5f, 0xF0F0F0, false, ms.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        ms.popPose();
    }

    /**
     * A nameplate on a door's outer face in the north frame: an off-white plate with dark lettering,
     * centred on (x, y), no wider than {@code maxWidth} pixels; {@code face} is the door's outer z.
     */
    public static void nameplate(PoseStack ms, MultiBufferSource buffer, int light, String label, double x, double y, double maxWidth, double face) {
        Font font = Minecraft.getInstance().font;
        float s = 1 / 112f;
        String text = font.plainSubstrByWidth(label, Math.max(1, (int) ((maxWidth - 1) / 16 / s)));
        double w = font.width(text) * s * 16 + 1;
        box(ms, buffer, light, x - w / 2, y - 1.0, face - 0.2, x + w / 2, y + 1.0, face, 0xE8E6DE);
        text(ms, buffer, light, text, x, y, face - 0.25, s, 0x202020, false, 0.5);
    }

    /**
     * Text at (x, y) at depth z of the north frame, facing out (-z), or in (+z) when {@code back};
     * {@code align} is where x falls in the text, 0 for its left edge and 0.5 for its centre.
     */
    public static void text(PoseStack ms, MultiBufferSource buffer, int light, String text, double x, double y, double z, float s, int color, boolean back, double align) {
        if(tooFarForText(ms))
            return;
        Font font = Minecraft.getInstance().font;
        ms.pushPose();
        ms.translate(x / 16, y / 16, z / 16);
        if(back)
            ms.mulPose(Axis.YP.rotationDegrees(180));
        ms.scale(-s, -s, s);
        font.drawInBatch(text, (float) (-font.width(text) * align), -4.5f, color, false, ms.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, light);
        ms.popPose();
    }

    private static int dim(int rgb) {
        int r = (rgb >> 16 & 0xFF) * 3 / 10, g = (rgb >> 8 & 0xFF) * 3 / 10, b = (rgb & 0xFF) * 3 / 10;
        return r << 16 | g << 8 | b;
    }

    /** Lettering is unreadable past a dozen blocks and font draws are the dearest thing a renderer does. */
    private static final double TEXT_RANGE = 12;

    /** Set while a screen draws with these routines: a GUI pose is in pixels, not blocks from the camera. */
    private static int guiDepth;

    public static void beginGui() {
        ++guiDepth;
    }

    public static void endGui() {
        guiDepth = Math.max(0, guiDepth - 1);
    }

    /** The pose of a block or entity renderer is camera-relative, so the origin's distance is the viewer's. */
    static boolean tooFarForText(PoseStack ms) {
        if(guiDepth > 0)
            return false;
        var p = ms.last().pose().transformPosition(new org.joml.Vector3f());
        return p.lengthSquared() > TEXT_RANGE * TEXT_RANGE;
    }

    private static void digits(PoseStack ms, MultiBufferSource buffer, double x, double y, int value, double door) {
        if(tooFarForText(ms))
            return;
        Font font = Minecraft.getInstance().font;
        String text = String.format("%4d", value);
        ms.pushPose();
        ms.translate(x / 16, y / 16, (door - 0.35) / 16);
        float s = 1 / 128f;
        ms.scale(-s, -s, s);
        font.drawInBatch(text, -font.width(text) / 2f, -4.5f, 0x40FF60, false, ms.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        ms.popPose();
    }

    private static final net.minecraft.resources.ResourceLocation WHITE = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    /** The consoles' cream paint, the block models' own texture, so it is on the block atlas. */
    public static final net.minecraft.resources.ResourceLocation PAINT = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.nolanbaker.pgmodernized.PowerGridModernized.MOD_ID, "block/controls_cabinet_side");

    public static net.minecraft.client.renderer.texture.TextureAtlasSprite sprite(net.minecraft.resources.ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS).apply(texture);
    }

    /**
     * A box in 16ths of the north frame skinned in a block texture: each face shows the texture from
     * its own corner, a pixel of face to a pixel of texture, stretched on a face wider than the texture.
     */
    public static void tbox(PoseStack ms, MultiBufferSource buffer, int light, double x1, double y1, double z1, double x2, double y2, double z2, net.minecraft.resources.ResourceLocation texture) {
        var sprite = sprite(texture);
        VertexConsumer c = buffer.getBuffer(net.minecraft.client.renderer.RenderType.entitySolid(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS));
        float ax = (float) (x1 / 16), ay = (float) (y1 / 16), az = (float) (z1 / 16);
        float bx = (float) (x2 / 16), by = (float) (y2 / 16), bz = (float) (z2 / 16);
        float w = (float) (x2 - x1) / 16, h = (float) (y2 - y1) / 16, d = (float) (z2 - z1) / 16;
        var pose = ms.last();
        tquad(pose, c, light, sprite, w, h, ax, ay, az, ax, by, az, bx, by, az, bx, ay, az, 0, 0, -1);
        tquad(pose, c, light, sprite, w, h, bx, ay, bz, bx, by, bz, ax, by, bz, ax, ay, bz, 0, 0, 1);
        tquad(pose, c, light, sprite, d, h, ax, ay, bz, ax, by, bz, ax, by, az, ax, ay, az, -1, 0, 0);
        tquad(pose, c, light, sprite, d, h, bx, ay, az, bx, by, az, bx, by, bz, bx, ay, bz, 1, 0, 0);
        tquad(pose, c, light, sprite, w, d, ax, by, az, ax, by, bz, bx, by, bz, bx, by, az, 0, 1, 0);
        tquad(pose, c, light, sprite, w, d, ax, ay, bz, ax, ay, az, bx, ay, az, bx, ay, bz, 0, -1, 0);
    }

    /** @param ue the face's extent along u in texture widths, {@code ve} along v; past 1 the texture is stretched */
    private static void tquad(PoseStack.Pose pose, VertexConsumer c, int light, net.minecraft.client.renderer.texture.TextureAtlasSprite sprite, float ue, float ve,
                              float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4,
                              float nx, float ny, float nz) {
        float u1 = sprite.getU(0), u2 = sprite.getU(Math.min(1, ue)), v1 = sprite.getV(0), v2 = sprite.getV(Math.min(1, ve));
        vertex(pose, c, light, 255, 255, 255, x1, y1, z1, u1, v1, nx, ny, nz);
        vertex(pose, c, light, 255, 255, 255, x2, y2, z2, u1, v2, nx, ny, nz);
        vertex(pose, c, light, 255, 255, 255, x3, y3, z3, u2, v2, nx, ny, nz);
        vertex(pose, c, light, 255, 255, 255, x4, y4, z4, u2, v1, nx, ny, nz);
    }

    /**
     * A box in 16ths of the north frame, every face lit flat in one colour. The buffer is fetched
     * for every box: a text draw in between switches the immediate buffer source to another render
     * type, and a consumer held across that is no longer building.
     */
    public static void box(PoseStack ms, MultiBufferSource buffer, int light, double x1, double y1, double z1, double x2, double y2, double z2, int rgb) {
        VertexConsumer c = buffer.getBuffer(net.minecraft.client.renderer.RenderType.entitySolid(WHITE));
        float ax = (float) (x1 / 16), ay = (float) (y1 / 16), az = (float) (z1 / 16);
        float bx = (float) (x2 / 16), by = (float) (y2 / 16), bz = (float) (z2 / 16);
        var pose = ms.last();
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        quad(pose, c, light, r, g, b, ax, ay, az, ax, by, az, bx, by, az, bx, ay, az, 0, 0, -1);
        quad(pose, c, light, r, g, b, bx, ay, bz, bx, by, bz, ax, by, bz, ax, ay, bz, 0, 0, 1);
        quad(pose, c, light, r, g, b, ax, ay, bz, ax, by, bz, ax, by, az, ax, ay, az, -1, 0, 0);
        quad(pose, c, light, r, g, b, bx, ay, az, bx, by, az, bx, by, bz, bx, ay, bz, 1, 0, 0);
        quad(pose, c, light, r, g, b, ax, by, az, ax, by, bz, bx, by, bz, bx, by, az, 0, 1, 0);
        quad(pose, c, light, r, g, b, ax, ay, bz, ax, ay, az, bx, ay, az, bx, ay, bz, 0, -1, 0);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer c, int light, int r, int g, int b,
                             float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4,
                             float nx, float ny, float nz) {
        vertex(pose, c, light, r, g, b, x1, y1, z1, 0, 0, nx, ny, nz);
        vertex(pose, c, light, r, g, b, x2, y2, z2, 0, 1, nx, ny, nz);
        vertex(pose, c, light, r, g, b, x3, y3, z3, 1, 1, nx, ny, nz);
        vertex(pose, c, light, r, g, b, x4, y4, z4, 1, 0, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer c, int light, int r, int g, int b, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        c.addVertex(pose, x, y, z).setColor(r, g, b, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
