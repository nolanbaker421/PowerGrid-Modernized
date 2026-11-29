package com.nolanbaker.pgmodernized.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nolanbaker.pgmodernized.conduit.cord.NemaCordEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A NEMA cord as it lies: the path from {@link com.nolanbaker.pgmodernized.conduit.cord.CordPath}
 * drawn as short straight tubes in the cord's colour, each lapping the next so the bends close,
 * lit where each piece is, with a dark plug body at either end.
 */
public class NemaCordRenderer extends EntityRenderer<NemaCordEntity> {
    private static final int PLUG = 0x2A2A2E;

    public NemaCordRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(NemaCordEntity entity) {
        return ResourceLocation.withDefaultNamespace("textures/block/white_wool.png");
    }

    @Override
    public void render(NemaCordEntity entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int light) {
        if(entity.terminalPos1 == null || entity.terminalPos2 == null)
            return;
        var level = entity.level();
        var origin = entity.getPosition(partialTicks);
        var points = entity.path();
        float r = entity.radius();
        float t = r * 2;
        int rgb = entity.getColor() & 0xFFFFFF;
        var consumer = TubeDraw.buffer(buffer);
        var pose = poseStack.last();
        for(int i = 0; i + 1 < points.size(); ++i) {
            var a = points.get(i);
            var b = points.get(i + 1);
            var d = b.subtract(a);
            double len = d.length();
            if(len < 1e-6)
                continue;
            var dir = d.scale(1 / len);
            // Each piece runs half a radius past its ends so the joints close round the bends.
            var from = (i == 0 ? a : a.subtract(dir.scale(r * 0.5))).subtract(origin);
            var to = (i + 2 == points.size() ? b : b.add(dir.scale(r * 0.5))).subtract(origin);
            int here = LevelRenderer.getLightColor(level, BlockPos.containing(a.add(b).scale(0.5)));
            TubeDraw.straight(pose, consumer, here, rgb, from, to, t);
        }
        plug(poseStack, buffer, points.get(0), points.get(Math.min(1, points.size() - 1)), origin, r, LevelRenderer.getLightColor(level, BlockPos.containing(points.get(0))));
        int last = points.size() - 1;
        plug(poseStack, buffer, points.get(last), points.get(Math.max(0, last - 1)), origin, r, LevelRenderer.getLightColor(level, BlockPos.containing(points.get(last))));
    }

    /** A plug body at an end: a short, fatter dark tube from the end back along the cord. */
    private static void plug(PoseStack poseStack, MultiBufferSource buffer, Vec3 end, Vec3 next, Vec3 origin, float r, int light) {
        var d = next.subtract(end);
        double len = d.length();
        if(len < 1e-6)
            return;
        var dir = d.scale(1 / len);
        var a = end.subtract(origin);
        var b = end.add(dir.scale(Math.min(0.22, len))).subtract(origin);
        TubeDraw.straight(poseStack.last(), TubeDraw.buffer(buffer), light, PLUG, a, b, r * 3.2f);
    }
}
