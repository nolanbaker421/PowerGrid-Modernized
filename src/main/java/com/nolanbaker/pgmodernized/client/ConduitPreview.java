package com.nolanbaker.pgmodernized.client;

import com.nolanbaker.pgmodernized.util.BodySpace;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.companion.SableCompanion;
import org.joml.Quaternionf;
import com.nolanbaker.pgmodernized.conduit.ConduitConnection;
import com.nolanbaker.pgmodernized.conduit.ConduitItem;
import com.nolanbaker.pgmodernized.conduit.ConduitSupply;
import com.nolanbaker.pgmodernized.conduit.ConduitRunEntity;
import com.nolanbaker.pgmodernized.conduit.FlexConduitEntity;
import com.nolanbaker.pgmodernized.conduit.FlexConduitItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.compat.sable.SableUtils;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import com.nolanbaker.pgmodernized.conduit.Knockouts;
import com.nolanbaker.pgmodernized.conduit.RunReshape;
import com.nolanbaker.pgmodernized.conduit.WallClearance;
import com.nolanbaker.pgmodernized.conduit.splice.ISpliceHost;
import net.createmod.catnip.data.Pair;
import net.createmod.catnip.render.DefaultSuperRenderTypeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntityEndpoint;
import org.patryk3211.powergrid.electricity.wire.BlockWireRenderer;
import org.patryk3211.powergrid.electricity.wire.registry.WireItemEntry;
import org.patryk3211.powergrid.electricity.wire.registry.WireRegistry;
import org.patryk3211.powergrid.utility.BlockTrace;
import org.patryk3211.powergrid.utility.PlacementOverlay;

/**
 * In-world preview of the pending conduit run, like the Cat6 and Power Grid wire previews: the
 * route the run would take from the pending end to the block, run or knockout under the
 * crosshair, green where it can be laid and red where it cannot, with the conduit needed shown
 * on the overlay. Registered on the game event bus on the client only.
 */
public final class ConduitPreview {
    private static final int OK = 0x80AAFFAA;
    private static final int BAD = 0x80FFAAAA;
    private static int directColor = OK;

    private static boolean render;
    private static WireItemEntry item;
    private static Pair<BlockTrace.TraceState, BlockTrace.TraceResult> trace;
    private static Vec3 origin;
    private static ItemStack stackUsed = ItemStack.EMPTY;
    /** A knockout-to-knockout piece within a metre: drawn straight, no trace. */
    @Nullable
    private static Vec3 directFrom, directTo;
    /** The knockout stubs placement adds before and after the traced path. */
    private static List<BlockWireEntity.Point> prefix = List.of(), suffix = List.of();
    /** A concealed run's legs, when the pending knockout and the one under the cursor would be joined through the wall. */
    @Nullable
    private static List<BlockWireEntity.Point> concealed;

    private ConduitPreview() {}

    @Nullable
    private static ItemStack usedStack(Player player) {
        var main = player.getMainHandItem();
        if(ConduitItem.isConduit(main) && ConduitConnection.has(main))
            return main;
        var off = player.getOffhandItem();
        if(ConduitItem.isConduit(off) && ConduitConnection.has(off))
            return off;
        return null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        render = false;
        directFrom = null;
        directTo = null;
        directColor = OK;
        concealed = null;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var level = mc.level;
        if(player == null || level == null)
            return;
        var stack = usedStack(player);
        if(stack == null)
            return;
        var endpoint = ConduitConnection.get(stack);
        if(endpoint == null)
            return;
        // A pending knockout whose block is gone, or not loaded here, is nothing to preview from.
        if(endpoint instanceof BlockWireEndpoint hub && !hub.isValid(level))
            return;
        stackUsed = stack;
        item = WireRegistry.forItem(level, ConduitSupply.item(stack));
        if(item == null)
            return;
        var target = mc.hitResult;
        if(target == null)
            return;
        if(target.getType() == HitResult.Type.ENTITY) {
            if(!(((EntityHitResult) target).getEntity() instanceof ConduitRunEntity))
                return;
        } else if(target.getType() != HitResult.Type.BLOCK) {
            return;
        }

        var currentPos = BodySpace.local(level, endpoint);
        // The pending end and what is under the crosshair must sit on the same body, or both off
        // one. A rigid run never spans bodies, and a trace from the world towards a block on a
        // ship, which the main level holds as air, floods the tracer and freezes the client
        // (GitHub #10). Flex is the one conduit that crosses bodies, and it is never traced.
        var fromBody = SableCompanion.INSTANCE.getContaining(level, BlockPos.containing(currentPos));
        var hitBody = target instanceof BlockHitResult blockTarget ? SableCompanion.INSTANCE.getContaining(level, blockTarget.getBlockPos())
                : BodySpace.bodyOf(((EntityHitResult) target).getEntity());
        boolean acrossBodies = !BodySpace.same(fromBody, hitBody);
        if(FlexConduitItem.isFlex(stack)) {
            flexPreview(level, player, stack, endpoint, currentPos, target, acrossBodies);
            return;
        }
        if(acrossBodies)
            return;
        Direction continueDir = null;
        if(endpoint instanceof BlockWireEntityEndpoint runEnd) {
            var entity = runEnd.getEntity(level);
            if(entity != null && !entity.segments.isEmpty()) {
                continueDir = runEnd.getEnd()
                        ? entity.segments.get(entity.segments.size() - 1).direction
                        : entity.segments.get(0).direction.getOpposite();
            }
        }

        var hitPoint = target.getLocation();
        ITerminalPlacement hitTerminal = null;
        BlockWireEntity.Point endStub = null;
        if(target instanceof BlockHitResult blockHit) {
            var pos = blockHit.getBlockPos();
            var local = hitPoint.subtract(pos.getX(), pos.getY(), pos.getZ());
            var electric = IElectric.getAt(level, pos);
            boolean onHub = false;
            if(electric != null && level.getBlockEntity(pos) instanceof ISpliceHost host) {
                var state = level.getBlockState(pos);
                int index = electric.terminalIndexAt(state, local);
                if(host.hubAt(index) < 0 && state.getBlock() instanceof com.nolanbaker.pgmodernized.conduit.InsetBlock inset)
                    index = inset.conduitTerminalAt(state, level, pos, local);   // set into a wall: its knockouts are inside, the face stands for them
                if(host.hubAt(index) >= 0) {
                    // A knockout: the run ends on the terminal itself.
                    hitTerminal = electric.terminal(state, index);
                    hitPoint = IElectric.getTerminalPos(level, pos, index);
                    onHub = true;
                    var hubEnd = new BlockWireEndpoint(pos, index);
                    List<BlockWireEntity.Point> throughWall = null;
                    if(endpoint instanceof BlockWireEndpoint start) {
                        if(com.nolanbaker.pgmodernized.conduit.ConduitPlacement.concealedBetween(level, player, start, hubEnd))
                            throughWall = com.nolanbaker.pgmodernized.conduit.ConduitPlacement.concealedPoints(level, start, hubEnd);
                    } else if(com.nolanbaker.pgmodernized.conduit.ConduitPlacement.concealedIntent(level, player, endpoint)) {
                        throughWall = com.nolanbaker.pgmodernized.conduit.ConduitPlacement.concealedFromPoint(level, currentPos, hubEnd);
                    }
                    if(throughWall != null) {
                        var laid = throughWall;
                        if(laid.isEmpty())
                            return;
                        concealed = laid;
                        origin = endpoint instanceof BlockWireEndpoint ? BlockTrace.alignPosition(currentPos) : currentPos;
                        render = true;
                        if(!player.isCreative()) {
                            float length = 0;
                            for(var p : laid)
                                length += p.length();
                            int required = Math.max(Math.round(length * item.itemsPerMeter()), 1);
                            PlacementOverlay.setItemRequirement(ConduitSupply.item(stack), required, ConduitSupply.count(stack) >= required);
                        }
                        return;
                    }
                    if(endpoint instanceof BlockWireEndpoint && com.nolanbaker.pgmodernized.conduit.ConduitPlacement.directBetween(level, currentPos, hitPoint)) {
                        directFrom = currentPos;
                        directTo = hitPoint;
                    }
                    var entryDir = Knockouts.exit(level, new BlockWireEndpoint(pos, index));
                    if(entryDir != null) {
                        // Placement enters a knockout square, through a stub: trace to the stub's outer end.
                        hitPoint = BlockTrace.alignPosition(hitPoint).relative(entryDir, Knockouts.STUB_PX / 16.0);
                        hitTerminal = null;
                        endStub = new BlockWireEntity.Point(entryDir.getOpposite(), Knockouts.STUB_PX);
                    }
                }
            }
            if(!onHub && level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)
                    && com.nolanbaker.pgmodernized.conduit.ConduitPlacement.concealedIntent(level, player, endpoint)) {
                // A wall block with a concealed run pending: the run turns inside it, at its centre.
                var laid = endpoint instanceof BlockWireEndpoint start
                        ? com.nolanbaker.pgmodernized.conduit.ConduitPlacement.concealedToPoint(level, start, pos.getCenter())
                        : com.nolanbaker.pgmodernized.conduit.ConduitPlacement.concealedFromPoint(level, currentPos, new org.patryk3211.powergrid.electricity.wire.ImaginaryWireEndpoint(pos.getCenter()));
                if(laid.isEmpty())
                    return;
                concealed = laid;
                origin = endpoint instanceof BlockWireEndpoint ? BlockTrace.alignPosition(currentPos) : currentPos;
                render = true;
                if(!player.isCreative()) {
                    float length = 0;
                    for(var p : laid)
                        length += p.length();
                    int required = Math.max(Math.round(length * item.itemsPerMeter()), 1);
                    PlacementOverlay.setItemRequirement(ConduitSupply.item(stack), required, ConduitSupply.count(stack) >= required);
                }
                return;
            }
            if(!onHub)
                hitPoint = hitPoint.relative(blockHit.getDirection(), 1 / 32f);
        }
        if(currentPos.distanceTo(hitPoint) > 1000)
            return;
        if(directFrom != null && directTo != null) {
            origin = BlockTrace.alignPosition(directFrom);
            render = true;
            if(!player.isCreative()) {
                int required = Math.max(Math.round((float) directFrom.distanceTo(directTo) * item.itemsPerMeter()), 1);
                PlacementOverlay.setItemRequirement(ConduitSupply.item(stack), required, ConduitSupply.count(stack) >= required);
            }
            return;
        }

        var aligned = endpoint instanceof BlockWireEntityEndpoint ? currentPos : BlockTrace.alignPosition(currentPos);
        origin = aligned;
        var startStubs = new ArrayList<BlockWireEntity.Point>();
        if(endpoint instanceof BlockWireEndpoint hub) {
            // Placement leaves a knockout square, through a stub, and traces from the stub's end.
            var exit = Knockouts.exit(level, hub);
            if(exit != null) {
                startStubs.add(new BlockWireEntity.Point(exit, Knockouts.STUB_PX));
                aligned = aligned.relative(exit, Knockouts.STUB_PX / 16.0);
                continueDir = exit;
            }
        }
        trace = BlockTrace.findPathWithState(level, aligned, hitPoint, hitTerminal, continueDir);
        if(trace == null)
            return;
        prefix = startStubs;
        suffix = endStub != null ? List.of(endStub) : List.of();
        render = true;
        float length = 0;
        for(var p : prefix)
            length += p.length();
        for(var p : suffix)
            length += p.length();
        var points = trace.getSecond();
        if(points != null) {
            for(var p : points.points())
                length += p.length();
        }
        if(!player.isCreative()) {
            int required = Math.max(Math.round(length * item.itemsPerMeter()), 1);
            PlacementOverlay.setItemRequirement(ConduitSupply.item(stack), required, ConduitSupply.count(stack) >= required);
        }
    }

    /**
     * Flex is a straight whip from one knockout to another and is never traced: the preview is a
     * line from the pending knockout to the knockout under the crosshair, whether or not the two
     * are on the same body, red when it is longer than the whip allows.
     */
    private static void flexPreview(Level level, Player player, ItemStack stack, IWireEndpoint endpoint, Vec3 currentPos, HitResult target, boolean acrossBodies) {
        if(!(endpoint instanceof BlockWireEndpoint) || !(target instanceof BlockHitResult blockHit))
            return;
        var pos = blockHit.getBlockPos();
        var electric = IElectric.getAt(level, pos);
        if(electric == null || !(level.getBlockEntity(pos) instanceof ISpliceHost host))
            return;
        var state = level.getBlockState(pos);
        var local = blockHit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        int index = electric.terminalIndexAt(state, local);
        if(host.hubAt(index) < 0)
            return;
        var to = IElectric.getTerminalPos(level, pos, index);
        float length = (float) SableUtils.projectedDistance(level, currentPos, to);
        if(acrossBodies) {
            // Two frames: each end goes to where it is seen, and the line is drawn in the world.
            currentPos = SableCompanion.INSTANCE.projectOutOfSubLevel(level, currentPos);
            to = SableCompanion.INSTANCE.projectOutOfSubLevel(level, to);
        }
        directFrom = currentPos;
        directTo = to;
        directColor = length <= item.maximumLength() ? OK : BAD;
        render = true;
        if(!player.isCreative()) {
            int required = Math.max(1, (int) Math.ceil(length * FlexConduitEntity.SLACK * item.itemsPerMeter()));
            PlacementOverlay.setItemRequirement(ConduitSupply.item(stack), required, ConduitSupply.count(stack) >= required);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if(event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS || !render)
            return;
        var mc = Minecraft.getInstance();
        if(mc.player == null || mc.level == null)
            return;
        var buffer = DefaultSuperRenderTypeBuffer.getInstance();
        var matrixStack = event.getPoseStack();
        var cameraPos = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        if(directFrom != null && directTo != null && item != null) {
            matrixStack.pushPose();
            anchor(matrixStack, directFrom, cameraPos, partialTick);
            TubeDraw.straight(matrixStack.last(), TubeDraw.translucentBuffer(buffer), LightTexture.FULL_BRIGHT, directColor, Vec3.ZERO, directTo.subtract(directFrom), item.wireThickness());
            matrixStack.popPose();
            buffer.draw();
            return;
        }
        if(concealed != null && item != null) {
            matrixStack.pushPose();
            anchor(matrixStack, origin, cameraPos, partialTick);
            XrayDraw.legs(matrixStack.last().pose(), XrayDraw.buffer(buffer), Vec3.ZERO, concealed, item.wireThickness() / 2, OK & 0xFFFFFF, 0x90);
            matrixStack.popPose();
            buffer.draw();
            return;
        }
        if(trace == null || trace.getSecond() == null)
            return;
        matrixStack.pushPose();
        anchor(matrixStack, origin, cameraPos, partialTick);
        var consumer = buffer.getBuffer(RenderType.entityTranslucent(item.texture()));
        var points = trace.getSecond();
        int color = points.reachedTarget() ? OK : BAD;
        var currentPos = Vec3.ZERO;
        var drawn = new ArrayList<>(prefix);
        drawn.addAll(points.points());
        drawn.addAll(suffix);
        for(var p : WallClearance.apply(mc.level, origin, RunReshape.tidy(drawn), ConduitSupply.tubeRadius(stackUsed), true, !suffix.isEmpty())) {
            BlockWireRenderer.renderSegment(matrixStack, consumer, LightTexture.FULL_BRIGHT, color,
                    currentPos, p.direction, item.wireThickness(), p.length(), 0);
            currentPos = currentPos.add(p.vector());
        }
        matrixStack.popPose();
        buffer.draw();
    }

    /**
     * Puts the pose at {@code anchor}, relative to the camera. A point on a Sable body is in the
     * body's own coordinates: the pose goes where the body holds that point this frame and turns
     * with it, as the laid runs are drawn.
     */
    private static void anchor(PoseStack matrixStack, Vec3 anchor, Vec3 cameraPos, float partialTick) {
        var body = SableCompanion.INSTANCE.getContainingClient(anchor);
        if(body == null) {
            matrixStack.translate(anchor.x - cameraPos.x, anchor.y - cameraPos.y, anchor.z - cameraPos.z);
            return;
        }
        var pose = body.renderPose(partialTick);
        var where = pose.transformPosition(anchor);
        var q = pose.orientation();
        matrixStack.translate(where.x - cameraPos.x, where.y - cameraPos.y, where.z - cameraPos.z);
        matrixStack.mulPose(new Quaternionf((float) q.x(), (float) q.y(), (float) q.z(), (float) q.w()));
    }
}
