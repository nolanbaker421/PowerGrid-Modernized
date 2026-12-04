package com.nolanbaker.pgmodernized.client;

import com.nolanbaker.pgmodernized.conduit.ConduitBenderItem;
import com.nolanbaker.pgmodernized.conduit.ConduitRunEntity;
import com.nolanbaker.pgmodernized.conduit.Offsets;
import com.nolanbaker.pgmodernized.util.BodySpace;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.patryk3211.powergrid.utility.PlayerUtilities;

/**
 * With the bender in hand, the leg of the run under the crosshair gets a yellow outline, so it
 * is plain which leg a tap will grab. A grabbed leg keeps an orange outline with a marker at the
 * grab point; while the crosshair is on a block face a green outline shows where the next tap
 * would put the leg, and on another leg of the same run a green line shows the diagonal it
 * would make. An offset is outlined whole, under the crosshair and when grabbed, with a green
 * outline where a tap on a face would slide it to.
 */
public final class BenderOverlay {
    private BenderOverlay() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if(event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS)
            return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var level = mc.level;
        if(player == null || level == null)
            return;
        var stack = player.getMainHandItem();
        if(!(stack.getItem() instanceof ConduitBenderItem))
            return;
        AABB held = null, ghost = null, hover = null;
        net.minecraft.world.phys.Vec3 mark = null, mark2 = null, to = null;
        var grabbed = ConduitBenderItem.grabbed(level, stack);
        ConduitRunEntity.Diagonal heldDiag = null;
        if(grabbed != null && ConduitBenderItem.grabbedDiagonal(stack) >= 0) {
            for(var d : grabbed.diagonals())
                if(d.legA() == ConduitBenderItem.grabbedDiagonal(stack))
                    heldDiag = d;
            if(heldDiag != null) {
                mark = BodySpace.world(grabbed, ConduitBenderItem.pointOnLeg(grabbed, heldDiag.legA(), heldDiag.pxA()));
                mark2 = BodySpace.world(grabbed, ConduitBenderItem.pointOnLeg(grabbed, heldDiag.legB(), heldDiag.pxB()));
            }
        } else if(grabbed != null && ConduitBenderItem.grabbedOffset(stack) != null) {
            var o = ConduitBenderItem.grabbedOffset(stack);
            var offset = Offsets.find(grabbed, o.first(), o.last());
            if(offset != null && offset.last() < grabbed.boundingBoxes.size()) {
                held = Offsets.box(grabbed, offset);
                if(mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                    int d = Offsets.slide(grabbed, offset, hit.getLocation());
                    if(d != 0) {
                        var along = net.minecraft.world.phys.Vec3.atLowerCornerOf(grabbed.segments.get(offset.first()).direction.getNormal()).scale(d / 16.0);
                        ghost = held.move(along);
                    }
                }
            }
        } else if(grabbed != null) {
            int leg = ConduitBenderItem.grabbedLeg(stack);
            if(leg < grabbed.boundingBoxes.size()) {
                held = grabbed.legBox(leg);
                mark = BodySpace.world(grabbed, ConduitBenderItem.pointOnLeg(grabbed, leg, ConduitBenderItem.grabbedPx(stack)));
                if(mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                    var shift = ConduitBenderItem.targetShift(grabbed, leg, hit, ConduitBenderItem.standoff(stack));
                    if(shift != null && !shift.equals(Vec3i.ZERO))
                        ghost = held.move(shift.getX() / 16.0, shift.getY() / 16.0, shift.getZ() / 16.0);
                }
            }
        }
        if(mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof ConduitRunEntity run) {
            var eye = player.getEyePosition();
            var far = eye.add(player.getLookAngle().scale(PlayerUtilities.getReachDistance(player) + 1));
            var leg = run.segmentAt(eye, far);
            if(leg != null && leg.index() < run.boundingBoxes.size()) {
                hover = run.legBox(leg.index());
                var overDiag = run.diagonalOver(leg.index());
                // A tap here would grab the offset whole, unless a leg of this run is already grabbed,
                // when it makes a diagonal to the point.
                var offset = overDiag == null && (run != grabbed || ConduitBenderItem.grabbedOffset(stack) != null)
                        ? Offsets.at(run, leg.index(), ConduitBenderItem.pxAlong(run, leg.index(), leg.point())) : null;
                if(offset != null && offset.last() < run.boundingBoxes.size())
                    hover = Offsets.box(run, offset);
                if(heldDiag != null && run == grabbed && overDiag != null && overDiag.legA() == heldDiag.legA()) {
                    // On the grabbed diagonal: the nearer end would move to where the crosshair falls along it.
                    double t = ConduitBenderItem.alongDiagonal(run, heldDiag, eye, far);
                    int distA = run.runPixels(heldDiag.legA(), heldDiag.pxA()), distB = run.runPixels(heldDiag.legB(), heldDiag.pxB());
                    var where = ConduitBenderItem.legAtRunPixels(run, (int) Math.round(distA + t * (distB - distA)));
                    to = BodySpace.world(run, ConduitBenderItem.pointOnLeg(run, where[0], where[1]));
                    mark = t <= 0.5 ? mark2 : mark;
                    hover = null;
                } else if(heldDiag != null && run == grabbed && overDiag == null) {
                    int px = ConduitBenderItem.pxAlong(run, leg.index(), leg.point());
                    int at = run.runPixels(leg.index(), px);
                    boolean startEnd = Math.abs(at - run.runPixels(heldDiag.legA(), heldDiag.pxA())) <= Math.abs(at - run.runPixels(heldDiag.legB(), heldDiag.pxB()));
                    var from = startEnd ? mark2 : mark;
                    var end = BodySpace.world(run, ConduitBenderItem.pointOnLeg(run, leg.index(), px));
                    to = end;
                    mark = from;
                } else if(mark != null && heldDiag == null && run == grabbed && leg.index() != ConduitBenderItem.grabbedLeg(stack))
                    to = BodySpace.world(run, ConduitBenderItem.pointOnLeg(run, leg.index(), ConduitBenderItem.pxAlong(run, leg.index(), leg.point())));
            }
        }
        if(held == null && ghost == null && hover == null && mark == null)
            return;
        var camera = event.getCamera().getPosition();
        var poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        var buffer = mc.renderBuffers().bufferSource();
        var lines = buffer.getBuffer(RenderType.lines());
        if(hover != null && !hover.equals(held))
            LevelRenderer.renderLineBox(poseStack, lines, hover, 1f, 0.85f, 0.2f, 1f);
        if(held != null)
            LevelRenderer.renderLineBox(poseStack, lines, held, 1f, 0.55f, 0.1f, 1f);
        if(ghost != null)
            LevelRenderer.renderLineBox(poseStack, lines, ghost, 0.3f, 1f, 0.4f, 1f);
        double m = 1.5 / 16;
        if(mark2 != null)
            LevelRenderer.renderLineBox(poseStack, lines, new AABB(mark2.x - m, mark2.y - m, mark2.z - m, mark2.x + m, mark2.y + m, mark2.z + m), 1f, 0.55f, 0.1f, 1f);
        if(mark != null) {
            LevelRenderer.renderLineBox(poseStack, lines, new AABB(mark.x - m, mark.y - m, mark.z - m, mark.x + m, mark.y + m, mark.z + m), 1f, 0.55f, 0.1f, 1f);
            if(to != null)
                line(poseStack, lines, mark, to, 0.3f, 1f, 0.4f);
        }
        buffer.endBatch(RenderType.lines());
        poseStack.popPose();
    }

    private static void line(com.mojang.blaze3d.vertex.PoseStack poseStack, com.mojang.blaze3d.vertex.VertexConsumer lines,
                             net.minecraft.world.phys.Vec3 a, net.minecraft.world.phys.Vec3 b, float r, float g, float bl) {
        var n = b.subtract(a);
        if(n.lengthSqr() < 1e-8)
            return;
        n = n.normalize();
        var pose = poseStack.last();
        lines.addVertex(pose, (float) a.x, (float) a.y, (float) a.z).setColor(r, g, bl, 1f).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
        lines.addVertex(pose, (float) b.x, (float) b.y, (float) b.z).setColor(r, g, bl, 1f).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
