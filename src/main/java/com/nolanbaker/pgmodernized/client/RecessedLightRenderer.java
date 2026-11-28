package com.nolanbaker.pgmodernized.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nolanbaker.pgmodernized.conduit.gang.GangFrame;
import com.nolanbaker.pgmodernized.device.fixture.RecessedLightBlock;
import com.nolanbaker.pgmodernized.device.fixture.RecessedLightBlockEntity;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/**
 * A recessed light's trim and lens on the face of the block it is set into, drawn as its kind's
 * fixture design at half scale in the block's floor frame, lit by the air in front of the face
 * rather than the inside of the block; and, for goggles with the wall view on, its knockouts
 * inside the block, as an inset gang box shows its own.
 */
public class RecessedLightRenderer extends SafeBlockEntityRenderer<RecessedLightBlockEntity> {
    public RecessedLightRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(RecessedLightBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        var state = be.getBlockState();
        if(!(state.getBlock() instanceof RecessedLightBlock))
            return;
        var level = be.getLevel();
        if(level != null) {
            var inFront = be.getBlockPos().relative(RecessedLightBlock.face(state));
            light = LevelRenderer.getLightColor(level, inFront);
        }
        if(WallView.visible(Minecraft.getInstance().player)) {
            ms.pushPose();
            ms.mulPose(GangFrame.pose(state));
            var xray = XrayDraw.buffer(buffer);
            var m = ms.last().pose();
            for(int h = 0; h < RecessedLightBlock.HUBS.length; ++h) {
                var k = RecessedLightBlock.HUBS[h];
                boolean used = be.hubRun(h) != null;
                XrayDraw.box(m, xray, (k.minX - 0.5) / 16, (k.minY - 0.5) / 16, (k.minZ - 0.5) / 16, (k.maxX + 0.5) / 16, (k.maxY + 0.5) / 16, (k.maxZ + 0.5) / 16,
                        used ? XrayDraw.CHASE : 0xE8E8F0, used ? 0xA0 : 0x60);
            }
            ms.popPose();
        }
        ms.pushPose();
        ms.mulPose(GangFrame.pose(state));
        // Design space at half scale, its mounting plane (y = 32) on the frame's +y face: part px p lands at 0.5 * (p - 16) / 16 + offset.
        ms.translate(0.25, 0.5, 0.25);
        ms.scale(0.5f, 0.5f, 0.5f);
        FixtureDraw.draw(ms, buffer, light, be.design(), be.lit(), null, -1, 0);
        ms.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(RecessedLightBlockEntity be) {
        return false;
    }
}
