package com.nolanbaker.pgmodernized.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlock;
import com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity;
import com.nolanbaker.pgmodernized.device.breaker.SwitchgearLayout;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws the section's breaker into the door, with the same models the panel uses. */
public class SwitchgearRenderer extends SafeBlockEntityRenderer<SwitchgearBlockEntity> {
    public SwitchgearRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(SwitchgearBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        var state = be.getBlockState();
        if(!(state.getBlock() instanceof SwitchgearBlock))
            return;
        var breaker = be.breaker();
        if(!breaker.installed())
            return;
        var facing = SwitchgearBlock.facing(state);
        var renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(-(facing.toYRot() + 180)));
        ms.translate(-0.5, -0.5, -0.5);
        var box = SwitchgearLayout.BREAKER;
        if(!be.rackedIn())
            ms.translate(0, 0, 1 / 16.0);   // drawn out of the bus: the breaker sits back in its cubicle
        draw(ms, buffer, renderer, breaker.isBlank() ? BreakerPanelModels.get(BreakerPanelModels.BLANK) : BreakerPanelModels.get(breaker.state()), box, light, overlay);
        if(breaker.locked() && !breaker.isBlank())
            draw(ms, buffer, renderer, BreakerPanelModels.get(BreakerPanelModels.LOCK), box, light, overlay);
        ms.popPose();
    }

    /**
     * The cutout buffer is fetched here, right before use: it is not one of the source's fixed buffers,
     * so solid boxes drawn in between (a panel's door, a cell's bus bars) would end it and the next quad
     * would crash with "Not building!".
     */
    private static void draw(PoseStack ms, MultiBufferSource buffer, net.minecraft.client.renderer.block.ModelBlockRenderer renderer,
                             BakedModel model, net.minecraft.world.phys.AABB box, int light, int overlay) {
        var consumer = buffer.getBuffer(RenderType.cutout());
        float w = (float) box.getXsize(), h = (float) box.getYsize(), d = (float) box.getZsize();
        ms.pushPose();
        ms.translate(box.minX / 16, box.minY / 16, box.minZ / 16);
        ms.scale(w / 16, h / 16, d / 16);
        renderer.renderModel(ms.last(), consumer, null, model, 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.cutout());
        ms.popPose();
    }
}
