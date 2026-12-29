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
 * Draws one panel device as 22 mm panel hardware standing proud of a face, in a block's north
 * frame: round bezels and chrome rings built from twelve-sided prisms, a yellow-collared red
 * mushroom for an E-stop, a bat toggle, domed caps and lenses that glow when lit, knobs with
 * pointers over tick marks, meter faces with needles, dark windows with digits, and a legend
 * plate under a labelled device. Shared by the cabinet door and the control stations.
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

    /** The hardware's colours: black and grey bezels, chrome rings, a meter's cream face, an E-stop's yellow collar. */
    private static final int BEZEL = 0x1E2022, BEZEL_GREY = 0x303236, CHROME = 0xC8CCD0, CHROME_DARK = 0x9A9EA4, FACE = 0xF0EDE4, YELLOW = 0xE8D020, POINTER = 0xF0F0F0;

    /** @param config the device's setting (see {@link ControlsCabinetBlockEntity#configOf}): a rotary switch's positions, a gauge's full scale */
    public static void device(PoseStack ms, MultiBufferSource buffer, int light,
                              PanelDevice device, int stateValue, int config, int colorIndex, boolean powered, int backlit, String label, double labelWidth,
                              double x, double y, double door) {
        int rgb = ControlsCabinetBlockEntity.LED_COLORS[Math.floorMod(colorIndex, ControlsCabinetBlockEntity.LED_COLORS.length)];
        int capLight = backlit == 1 ? LightTexture.FULL_BRIGHT : light;
        int capColor = backlit == 0 ? dim(rgb) : rgb;
        if(!label.isEmpty())
            legend(ms, buffer, light, label, x, y - 1.95, labelWidth, door);
        switch(device) {
            case E_STOP -> {
                // A yellow collar, a black ring, and the red mushroom head with its dome, pushed in when latched.
                prism(ms, buffer, light, x, y, door - 0.25, door, 1.45, YELLOW);
                prism(ms, buffer, light, x, y, door - 0.35, door - 0.25, 1.15, BEZEL);
                double head = stateValue != 0 ? door - 0.8 : door - 1.2;
                prism(ms, buffer, light, x, y, head, door - 0.35, 1.0, 0xC81E1E);
                prism(ms, buffer, light, x, y, head - 0.15, head, 0.78, 0xE03030);
            }
            case TOGGLE -> {
                boolean on = stateValue != 0;
                prism(ms, buffer, light, x, y, door - 0.3, door, 1.2, BEZEL);
                int nut = on || backlit == 1 ? capColor : CHROME;
                prism(ms, buffer, on || backlit == 1 ? capLight : light, x, y, door - 0.45, door - 0.3, 0.85, nut);
                // The bat lever stands out of the face, tipped up when on.
                ms.pushPose();
                ms.translate(x / 16, y / 16, (door - 0.45) / 16);
                ms.mulPose(Axis.XP.rotationDegrees(on ? 30 : -30));
                box(ms, buffer, light, -0.17, -0.17, -1.0, 0.17, 0.17, 0, CHROME_DARK);
                box(ms, buffer, light, -0.24, -0.24, -1.15, 0.24, 0.24, -0.95, CHROME);
                ms.popPose();
            }
            case MOMENTARY -> pushButton(ms, buffer, light, capLight, x, y, door, stateValue != 0, capColor);
            case UP, DOWN -> {
                double cap = pushButton(ms, buffer, light, capLight, x, y, door, stateValue != 0, backlit < 0 ? BEZEL_GREY : capColor);
                // The arrow: a stem and a head, white, standing just off the cap.
                double tip = device == PanelDevice.UP ? 1 : -1;
                box(ms, buffer, light, x - 0.12, y - 0.4, cap - 0.08, x + 0.12, y + 0.4, cap, POINTER);
                box(ms, buffer, light, x - 0.45, y + tip * 0.15 - 0.12, cap - 0.08, x + 0.45, y + tip * 0.15 + 0.12, cap, POINTER);
                box(ms, buffer, light, x - 0.28, y + tip * 0.33 - 0.12, cap - 0.08, x + 0.28, y + tip * 0.33 + 0.12, cap, POINTER);
            }
            case BUZZER -> {
                boolean on = stateValue != 0 && (System.currentTimeMillis() / 200) % 2 == 0;
                prism(ms, buffer, light, x, y, door - 0.5, door, 1.35, BEZEL_GREY);
                prism(ms, buffer, light, x, y, door - 0.6, door - 0.5, 1.1, BEZEL);
                for(int i = -1; i <= 1; ++i)
                    box(ms, buffer, on ? LightTexture.FULL_BRIGHT : light, x - 0.7, y + i * 0.5 - 0.1, door - 0.68, x + 0.7, y + i * 0.5 + 0.1, door - 0.6, on ? 0xF08030 : 0x101214);
            }
            case SELECTOR -> {
                prism(ms, buffer, light, x, y, door - 0.3, door, 1.25, BEZEL);
                ticks(ms, buffer, light, x, y, door - 0.3, 1.05, -40, 40, 2, 0.06, CHROME_DARK);
                prism(ms, buffer, light, x, y, door - 0.8, door - 0.3, 0.85, 0x2A2C30);
                // The left position is the viewer's left, which is +x here.
                pointer(ms, buffer, light, x, y, stateValue != 0 ? 40 : -40, door - 0.8, 0.22, 0.05, 0.75, POINTER);
            }
            case LED -> {
                boolean lit = stateValue != 0;
                int lensLight = lit ? LightTexture.FULL_BRIGHT : light;
                prism(ms, buffer, light, x, y, door - 0.3, door, 1.1, BEZEL);
                prism(ms, buffer, light, x, y, door - 0.38, door - 0.3, 0.9, CHROME);
                prism(ms, buffer, lensLight, x, y, door - 0.8, door - 0.38, 0.72, lit ? rgb : dim(rgb));
                prism(ms, buffer, lensLight, x, y, door - 0.92, door - 0.8, 0.5, lit ? lighten(rgb) : dim(rgb));
            }
            case DIAL -> {
                prism(ms, buffer, light, x, y, door - 0.3, door, 1.25, BEZEL);
                ticks(ms, buffer, light, x, y, door - 0.3, 1.05, -135, 135, 5, 0.06, CHROME_DARK);
                prism(ms, buffer, light, x, y, door - 1.0, door - 0.3, 0.9, 0x404448);
                prism(ms, buffer, light, x, y, door - 1.1, door - 1.0, 0.75, 0x50545A);
                // The mark sweeps 270 degrees, from the viewer's lower left at 0 to lower right at 100.
                float angle = 270 * stateValue / 100f - 135;   // +z rotation reads clockwise to the viewer, who looks along +z
                pointer(ms, buffer, light, x, y, angle, door - 1.1, 0.2, 0.25, 0.85, POINTER);
            }
            case DISPLAY -> {
                box(ms, buffer, light, x - 1.45, y - 1.0, door - 0.25, x + 1.45, y + 1.0, door, BEZEL_GREY);
                box(ms, buffer, light, x - 1.3, y - 0.85, door - 0.32, x + 1.3, y + 0.85, door - 0.25, 0x101214);
                if(powered)
                    digits(ms, buffer, x, y, stateValue, door);
            }
            case SLIDER -> {
                box(ms, buffer, light, x - 1.0, y - 1.4, door - 0.3, x + 1.0, y + 1.4, door, BEZEL_GREY);
                box(ms, buffer, light, x - 0.85, y - 1.25, door - 0.34, x + 0.85, y + 1.25, door - 0.3, BEZEL);
                box(ms, buffer, light, x - 0.15, y - 1.1, door - 0.45, x + 0.15, y + 1.1, door - 0.34, 0x0C0E10);
                double hy = y + (Math.max(0, Math.min(100, stateValue)) / 100.0 - 0.5) * 2.0;
                box(ms, buffer, light, x - 0.6, hy - 0.22, door - 0.9, x + 0.6, hy + 0.22, door - 0.34, CHROME);
                box(ms, buffer, light, x - 0.6, hy - 0.05, door - 0.95, x + 0.6, hy + 0.05, door - 0.9, BEZEL_GREY);
            }
            case KNOB -> {
                prism(ms, buffer, light, x, y, door - 0.3, door, 1.2, BEZEL);
                ticks(ms, buffer, light, x, y, door - 0.3, 1.0, -135, 135, 5, 0.06, CHROME_DARK);
                prism(ms, buffer, light, x, y, door - 0.95, door - 0.3, 0.85, 0x505458);
                prism(ms, buffer, light, x, y, door - 1.05, door - 0.95, 0.7, 0x5C6066);
                float angle = 270 * Math.max(0, Math.min(100, stateValue)) / 100f - 135;
                pointer(ms, buffer, light, x, y, angle, door - 1.05, 0.12, 0.1, 0.8, POINTER);
            }
            case ROTARY -> {
                prism(ms, buffer, light, x, y, door - 0.3, door, 1.3, BEZEL);
                int positions = ControlsCabinetBlockEntity.rotaryPositions(config);
                float sweep = positions <= 2 ? 60 : 120;
                ticks(ms, buffer, light, x, y, door - 0.3, 1.12, -sweep / 2, sweep / 2, positions, 0.08, CHROME_DARK);
                prism(ms, buffer, light, x, y, door - 0.6, door - 0.3, 1.0, 0x404448);
                float angle = -sweep / 2 + sweep * Math.max(0, Math.min(positions - 1, stateValue)) / (positions - 1);
                ms.pushPose();
                ms.translate(x / 16, y / 16, 0);
                ms.mulPose(Axis.ZP.rotationDegrees(angle));
                box(ms, buffer, light, -0.22, -0.3, door - 1.0, 0.22, 0.9, door - 0.6, POINTER);
                ms.popPose();
            }
            case KEY -> {
                prism(ms, buffer, light, x, y, door - 0.3, door, 1.1, BEZEL);
                prism(ms, buffer, light, x, y, door - 0.65, door - 0.3, 0.75, 0x8A8D90);
                ms.pushPose();
                ms.translate(x / 16, y / 16, 0);
                ms.mulPose(Axis.ZP.rotationDegrees(stateValue != 0 ? 90 : 0));
                box(ms, buffer, light, -0.12, -0.5, door - 0.7, 0.12, 0.5, door - 0.65, 0x101214);
                ms.popPose();
                if(stateValue != 0)
                    prism(ms, buffer, LightTexture.FULL_BRIGHT, x - 0.8, y + 0.8, door - 0.5, door - 0.3, 0.18, 0x40E050);
            }
            case GAUGE -> {
                prism(ms, buffer, light, x, y, door - 0.3, door, 1.45, BEZEL);
                prism(ms, buffer, light, x, y, door - 0.5, door - 0.3, 1.25, FACE);
                ticks(ms, buffer, light, x, y, door - 0.5, 1.0, -120, 120, 5, 0.1, BEZEL_GREY);
                ticks(ms, buffer, light, x, y, door - 0.5, 1.05, -105, 105, 8, 0.04, 0x707478);
                double frac = powered ? Math.max(0, Math.min(1, stateValue / (double) ControlsCabinetBlockEntity.gaugeFullScale(config))) : 0;
                pointer(ms, buffer, light, x, y, (float) (-120 + 240 * frac), door - 0.55, 0.14, -0.15, 1.0, 0xD02020);
                prism(ms, buffer, light, x, y, door - 0.75, door - 0.5, 0.16, BEZEL_GREY);
            }
            case BAR_GAUGE -> {
                box(ms, buffer, light, x - 1.45, y - 0.8, door - 0.3, x + 1.45, y + 0.8, door, BEZEL_GREY);
                box(ms, buffer, light, x - 1.3, y - 0.6, door - 0.34, x + 1.3, y + 0.6, door - 0.3, BEZEL);
                box(ms, buffer, light, x - 1.25, y - 0.45, door - 0.4, x + 1.25, y + 0.45, door - 0.34, 0x0C0E10);
                double frac = powered ? Math.max(0, Math.min(1, stateValue / (double) ControlsCabinetBlockEntity.gaugeFullScale(config))) : 0;
                if(frac > 0)   // fills from the viewer's left, which is +x
                    box(ms, buffer, LightTexture.FULL_BRIGHT, x + 1.25 - 2.5 * frac, y - 0.35, door - 0.5, x + 1.25, y + 0.35, door - 0.4, frac > 0.9 ? 0xE04040 : 0x40D050);
            }
            case HOOTER -> {
                boolean on = stateValue != 0 && (System.currentTimeMillis() / 300) % 2 == 0;
                prism(ms, buffer, light, x, y, door - 0.5, door, 1.4, BEZEL_GREY);
                prism(ms, buffer, light, x, y, door - 0.8, door - 0.5, 1.1, BEZEL);
                for(int i = -1; i <= 1; ++i)
                    for(int j = -1; j <= 1; ++j)
                        box(ms, buffer, on ? LightTexture.FULL_BRIGHT : light, x + i * 0.6 - 0.15, y + j * 0.6 - 0.15, door - 0.9, x + i * 0.6 + 0.15, y + j * 0.6 + 0.15, door - 0.8, on ? 0xF0C030 : 0x101214);
            }
            case CLOCK -> {
                prism(ms, buffer, light, x, y, door - 0.3, door, 1.4, BEZEL_GREY);
                prism(ms, buffer, light, x, y, door - 0.5, door - 0.3, 1.2, FACE);
                ticks(ms, buffer, light, x, y, door - 0.5, 0.95, 0, 270, 4, 0.1, BEZEL_GREY);
                ticks(ms, buffer, light, x, y, door - 0.5, 1.0, 0, 330, 12, 0.04, 0x707478);
                var level = Minecraft.getInstance().level;
                long time = level == null ? 0 : level.getDayTime() % 24000;
                float minutes = 360f * (time % 1000) / 1000f;
                float hours = 360f * (float) (((time / 1000.0) + 6) % 12) / 12f;
                pointer(ms, buffer, light, x, y, hours, door - 0.55, 0.14, -0.1, 0.55, BEZEL);
                pointer(ms, buffer, light, x, y, minutes, door - 0.6, 0.12, -0.1, 0.85, BEZEL);
                prism(ms, buffer, light, x, y, door - 0.72, door - 0.5, 0.14, 0xD02020);
            }
        }
    }

    /**
     * A 22 mm push button: a black bezel, a chrome ring and the coloured cap with its dome, sunk
     * when pressed. Returns the z of the cap's front, for lettering on it.
     */
    private static double pushButton(PoseStack ms, MultiBufferSource buffer, int light, int capLight, double x, double y, double door, boolean pressed, int capColor) {
        prism(ms, buffer, light, x, y, door - 0.3, door, 1.2, BEZEL);
        prism(ms, buffer, light, x, y, door - 0.38, door - 0.3, 1.0, CHROME);
        double cap = pressed ? door - 0.65 : door - 0.95;
        prism(ms, buffer, capLight, x, y, cap, door - 0.38, 0.8, capColor);
        prism(ms, buffer, capLight, x, y, cap - 0.12, cap, 0.62, capColor);
        return cap - 0.12;
    }

    /**
     * A bar from a centre, turned {@code angle} degrees from straight up (positive reads clockwise
     * to the viewer), reaching from {@code from} to {@code to} 16ths out, standing 0.12 proud of z.
     */
    private static void pointer(PoseStack ms, MultiBufferSource buffer, int light, double x, double y, float angle, double z, double width, double from, double to, int rgb) {
        ms.pushPose();
        ms.translate(x / 16, y / 16, 0);
        ms.mulPose(Axis.ZP.rotationDegrees(angle));
        box(ms, buffer, light, -width / 2, from, z - 0.12, width / 2, to, z, rgb);
        ms.popPose();
    }

    /** {@code n} tick marks on a face at z, at radius r, evenly from {@code a0} to {@code a1} degrees; a mark is {@code w} wide and twice as long. */
    private static void ticks(PoseStack ms, MultiBufferSource buffer, int light, double x, double y, double z, double r, float a0, float a1, int n, double w, int rgb) {
        for(int i = 0; i < n; ++i) {
            float angle = n == 1 ? (a0 + a1) / 2 : a0 + (a1 - a0) * i / (n - 1);
            pointer(ms, buffer, light, x, y, angle, z, w, r - w, r + w, rgb);
        }
    }

    private static int lighten(int rgb) {
        int r = (rgb >> 16 & 0xFF), g = (rgb >> 8 & 0xFF), b = (rgb & 0xFF);
        return (r + (255 - r) * 2 / 5) << 16 | (g + (255 - g) * 2 / 5) << 8 | (b + (255 - b) * 2 / 5);
    }

    private static final int SIDES = 12;

    /**
     * A twelve-sided prism standing on a face of the north frame, round enough for a bezel or a
     * lens: its front cap at z1 and its sides back to z2, no back (it sits on something). A flat
     * edge faces up, down, left and right.
     */
    public static void prism(PoseStack ms, MultiBufferSource buffer, int light, double cx, double cy, double z1, double z2, double r, int rgb) {
        VertexConsumer c = buffer.getBuffer(net.minecraft.client.renderer.RenderType.entitySolid(WHITE));
        var pose = ms.last();
        int rr = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        float fz = (float) (z1 / 16), bz = (float) (z2 / 16), ox = (float) (cx / 16), oy = (float) (cy / 16), fr = (float) (r / 16);
        float[] px = new float[SIDES + 1], py = new float[SIDES + 1];
        for(int i = 0; i < SIDES; ++i) {
            double a = Math.PI * 2 * i / SIDES + Math.PI / SIDES;
            px[i] = ox + fr * (float) Math.cos(a);
            py[i] = oy + fr * (float) Math.sin(a);
        }
        px[SIDES] = px[0];
        py[SIDES] = py[0];
        // The cap, a slice of two sides at a time, wound the way the box's north face is: angle decreasing.
        for(int i = 0; i < SIDES; i += 2)
            quad(pose, c, light, rr, g, b, ox, oy, fz, px[i + 2], py[i + 2], fz, px[i + 1], py[i + 1], fz, px[i], py[i], fz, 0, 0, -1);
        for(int i = 0; i < SIDES; ++i) {
            double a = Math.PI * 2 * (i + 0.5) / SIDES + Math.PI / SIDES;
            quad(pose, c, light, rr, g, b, px[i], py[i], fz, px[i + 1], py[i + 1], fz, px[i + 1], py[i + 1], bz, px[i], py[i], bz, (float) Math.cos(a), (float) Math.sin(a), 0);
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

    /** The legend under a device: a small cream plate with dark lettering, centred on (x, y), clipped to the cell. */
    private static void legend(PoseStack ms, MultiBufferSource buffer, int light, String label, double x, double y, double width, double door) {
        if(tooFarForText(ms))
            return;
        Font font = Minecraft.getInstance().font;
        float s = 1 / 192f;
        String text = font.plainSubstrByWidth(label, Math.max(1, (int) ((width - 0.5) / 16 / s)));
        double w = font.width(text) * s * 16 + 0.5;
        box(ms, buffer, light, x - w / 2, y - 0.36, door - 0.06, x + w / 2, y + 0.36, door, FACE);
        ms.pushPose();
        ms.translate(x / 16, y / 16, (door - 0.1) / 16);
        ms.scale(-s, -s, s);
        font.drawInBatch(text, -font.width(text) / 2f, -4.5f, 0x202020, false, ms.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, light);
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

    /**
     * A whole texture on a rectangle facing out of the north frame at depth z, read as the viewer
     * does: its left edge at x2, its top at y2. The texture is a file of its own, not an atlas sprite.
     */
    public static void face(PoseStack ms, MultiBufferSource buffer, int light, double x1, double y1, double x2, double y2, double z, net.minecraft.resources.ResourceLocation texture) {
        VertexConsumer c = buffer.getBuffer(net.minecraft.client.renderer.RenderType.entitySolid(texture));
        var pose = ms.last();
        float ax = (float) (x1 / 16), ay = (float) (y1 / 16), bx = (float) (x2 / 16), by = (float) (y2 / 16), fz = (float) (z / 16);
        vertex(pose, c, light, 255, 255, 255, ax, ay, fz, 1, 1, 0, 0, -1);
        vertex(pose, c, light, 255, 255, 255, ax, by, fz, 1, 0, 0, 0, -1);
        vertex(pose, c, light, 255, 255, 255, bx, by, fz, 0, 0, 0, 0, -1);
        vertex(pose, c, light, 255, 255, 255, bx, ay, fz, 0, 1, 0, 0, -1);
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
