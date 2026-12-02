package com.nolanbaker.pgmodernized.client;

import com.nolanbaker.pgmodernized.device.breaker.PanelExtensionBlock;
import com.nolanbaker.pgmodernized.device.breaker.BreakerItem;
import com.nolanbaker.pgmodernized.device.breaker.BreakerPanelBlock;
import com.nolanbaker.pgmodernized.device.breaker.BreakerPanelBlockEntity;
import com.nolanbaker.pgmodernized.device.breaker.PanelLayout;
import com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlock;
import com.nolanbaker.pgmodernized.device.breaker.SwitchgearBlockEntity;
import com.nolanbaker.pgmodernized.device.breaker.SwitchgearLayout;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;

/**
 * While a breaker or blank is in hand and the crosshair is on a panel, every space that breaker
 * would fit is outlined (a multi-pole breaker as the whole span it would take) and the one under
 * the crosshair is drawn bright, so it is clear where the breaker will go. A panel on a Sable
 * body is outlined where the body holds it this frame, turned with it; its block position is the
 * body's own plot coordinate, far from where it is seen.
 */
public final class BreakerPlacementOutline {
    private BreakerPlacementOutline() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if(event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)
            return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var level = mc.level;
        if(player == null || level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return;
        if(!(player.getMainHandItem().getItem() instanceof BreakerItem item))
            return;
        var pos = hit.getBlockPos();
        var state = level.getBlockState(pos);
        if(state.getBlock() instanceof SwitchgearBlock && level.getBlockEntity(pos) instanceof SwitchgearBlockEntity section) {
            if(!section.canInstall(item))
                return;
            var camera = event.getCamera().getPosition();
            var poseStack = event.getPoseStack();
            var buffer = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
            poseStack.pushPose();
            anchor(poseStack, pos, camera, partialTick(event));
            var box = toWorld(SwitchgearLayout.BREAKER, SwitchgearBlock.facing(state)).inflate(0.002);
            LevelRenderer.renderLineBox(poseStack, buffer, box, 1f, 0.95f, 0.3f, 1f);
            poseStack.popPose();
            mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
            return;
        }
        // An extension shows the head's spaces, from the head's position.
        if(state.getBlock() instanceof PanelExtensionBlock) {
            var headPos = PanelExtensionBlock.headPos(level, pos);
            if(headPos == null)
                return;
            pos = headPos;
            state = level.getBlockState(pos);
        }
        if(!(state.getBlock() instanceof BreakerPanelBlock) || !(level.getBlockEntity(pos) instanceof BreakerPanelBlockEntity be))
            return;

        var spec = be.spec();
        var facing = BreakerPanelBlock.facing(state);
        int hovered = PanelLayout.slotAt(spec, facing, hit.getDirection(), hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()), be.slotCount());
        int rows = item.isBlank() ? 1 : item.poles() * item.frame().rows();

        var poseStack = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        var buffer = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        poseStack.pushPose();
        anchor(poseStack, pos, camera, partialTick(event));
        for(int slot = BreakerPanelBlockEntity.MAIN; slot < be.slotCount(); ++slot) {
            if(!be.canInstall(slot, item))
                continue;
            var box = toWorld(PanelLayout.breakerBox(spec, slot, slot == BreakerPanelBlockEntity.MAIN ? 1 : rows), facing).inflate(0.002);
            boolean bright = slot == hovered;
            LevelRenderer.renderLineBox(poseStack, buffer, box, 1f, bright ? 0.95f : 0.8f, bright ? 0.3f : 0.2f, bright ? 1f : 0.35f);
        }
        poseStack.popPose();
        mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
    }

    private static float partialTick(RenderLevelStageEvent event) {
        return event.getPartialTick().getGameTimeDeltaPartialTick(true);
    }

    /**
     * Puts the pose at the block's corner, relative to the camera. On a Sable body the corner is
     * where the body's render pose holds it this frame, and the pose turns with the body, so the
     * block-local boxes drawn after this land on the panel as it is seen.
     */
    private static void anchor(PoseStack poseStack, BlockPos pos, Vec3 camera, float partialTick) {
        var body = SableCompanion.INSTANCE.getContainingClient(pos);
        if(body == null) {
            poseStack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            return;
        }
        var pose = body.renderPose(partialTick);
        var where = pose.transformPosition(new Vec3(pos.getX(), pos.getY(), pos.getZ()));
        var q = pose.orientation();
        poseStack.translate(where.x - camera.x, where.y - camera.y, where.z - camera.z);
        poseStack.mulPose(new Quaternionf((float) q.x(), (float) q.y(), (float) q.z(), (float) q.w()));
    }

    /** North-frame pixel box to a block-local box in blocks, rotated to the panel's facing. */
    private static AABB toWorld(AABB px, Direction facing) {
        var a = PanelLayout.fromNorthFrame(new Vec3(px.minX, px.minY, px.minZ), facing).scale(1 / 16.0);
        var b = PanelLayout.fromNorthFrame(new Vec3(px.maxX, px.maxY, px.maxZ), facing).scale(1 / 16.0);
        return new AABB(a, b);
    }
}
