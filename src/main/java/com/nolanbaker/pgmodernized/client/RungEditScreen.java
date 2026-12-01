package com.nolanbaker.pgmodernized.client;

import com.nolanbaker.pgmodernized.network.packets.ControlsRungPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The one line of ladder that closes a coil: {@code (D1 | K1.13) & !D2} for a start/stop seal-in.
 * Enter applies, Escape goes back; the names it may use are listed under the box.
 */
public class RungEditScreen extends Screen {
    private static final int PANEL_W = 400, PANEL_H = 124;
    private static final int PANEL_BG = 0xE0202024, PANEL_EDGE = 0xFF606068, DIM = 0xFF9A9A9A;

    private final BlockPos pos;
    private final int slot;
    private final String tag;
    private final String current;
    private final String error;
    private EditBox field;
    private int panelX, panelY;

    public RungEditScreen(BlockPos pos, int slot, String tag, String current, String error) {
        super(Component.translatable("powergrid.gui.controls.rung_title", tag));
        this.pos = pos;
        this.slot = slot;
        this.tag = tag;
        this.current = current;
        this.error = error;
    }

    @Override
    protected void init() {
        super.init();
        panelX = (width - PANEL_W) / 2;
        panelY = (height - PANEL_H) / 2;
        field = new EditBox(font, panelX + 10 + font.width(tag + " = "), panelY + 20, PANEL_W - 20 - font.width(tag + " = "), 16, title);
        field.setMaxLength(ControlsRungPayload.MAX_LENGTH);
        field.setValue(current);
        addRenderableWidget(field);
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.controls.apply"), b -> apply())
                .bounds(panelX + 10, panelY + PANEL_H - 28, 85, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.splice.label_clear"), b -> {
            PacketDistributor.sendToServer(new ControlsRungPayload(pos, slot, ""));
            onClose();
        }).bounds(panelX + 100, panelY + PANEL_H - 28, 85, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("powergrid.gui.controls.back"), b -> onClose())
                .bounds(panelX + PANEL_W - 95, panelY + PANEL_H - 28, 85, 18).build());
        setInitialFocus(field);
    }

    private void apply() {
        PacketDistributor.sendToServer(new ControlsRungPayload(pos, slot, field.getValue().strip()));
        onClose();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(new ControlsCabinetScreen(pos));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if(keyCode == 257 || keyCode == 335) {
            apply();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(panelX, panelY, panelX + PANEL_W, panelY + PANEL_H, PANEL_BG);
        graphics.renderOutline(panelX, panelY, PANEL_W, PANEL_H, PANEL_EDGE);
        graphics.drawString(font, title, panelX + 10, panelY + 7, 0xFFFFFF);
        graphics.drawString(font, tag + " =", panelX + 10, panelY + 24, 0xFFE0C060);
        int y = panelY + 42;
        if(!error.isEmpty()) {
            graphics.drawString(font, Component.literal(error), panelX + 10, y, 0xFFE06060);
            y += 12;
        }
        graphics.drawString(font, Component.translatable("powergrid.gui.controls.rung_hint_1"), panelX + 10, y, DIM);
        graphics.drawString(font, Component.translatable("powergrid.gui.controls.rung_hint_2"), panelX + 10, y + 11, DIM);
        graphics.drawString(font, Component.translatable("powergrid.gui.controls.rung_hint_3"), panelX + 10, y + 22, DIM);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
