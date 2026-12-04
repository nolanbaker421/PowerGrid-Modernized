package com.nolanbaker.pgmodernized.conduit;

import com.nolanbaker.pgmodernized.registry.ModDataComponents;
import com.nolanbaker.pgmodernized.util.ShockDamage;
import com.nolanbaker.pgmodernized.util.SubLevelStick;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.nolanbaker.pgmodernized.util.BodySpace;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.ImaginaryWireEndpoint;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.PlayerUtilities;

import java.util.ArrayList;
import java.util.List;

/**
 * The hand bender. Tap a leg of a laid run to grab it at that point. Then either tap a block face
 * where the leg should go: it slides so the tube rests on that face, where the click landed
 * along it, on the pixel grid, the legs either side growing or shrinking to follow, a leg that
 * shrinks to nothing going and its corners merging, a push across a neighbour on another axis
 * putting in a new leg and a new corner, so an offset, a kick or a saddle is a grab and a tap.
 * Or tap a point on another leg of the same run: the tube is drawn straight between the two
 * points, a diagonal in place of the corners between; the legs underneath stay as laid, so the
 * hitbox follows the corners. Tap the grabbed leg again, or sneak-use in the air, to let go. The
 * stubs into the knockouts never move; bend the next leg.
 * <p>
 * An offset, a short jog between two legs the same way, is grabbed as one piece: tap a jog, or
 * either long leg within a few pixels of it. A tap on a face then slides the whole offset along
 * the run to where the tap landed, the leg before growing and the leg after shrinking, so the
 * jog keeps its shape; see {@link Offsets}.
 * <p>
 * Sneak-click a diagonal to take it out. Sneak-click any other leg to cut the run there into two
 * runs, each open at the cut, a cut within two pixels of a corner made at the corner; the wires
 * pulled through it come out and drop. A mistake costs the bad piece, which the wire cutters
 * take, not the whole run. Bending or cutting a run drops its diagonals.
 */
public class ConduitBenderItem extends Item {
    private static final String GRAB_ID = "GrabId", GRAB_UUID = "GrabUuid", GRAB_LEG = "GrabLeg", GRAB_PX = "GrabPx", STANDOFF = "Standoff", GRAB_DIAG = "GrabDiag", GRAB_OFFSET = "GrabOffset";
    /** The furthest a moved leg can be held off the face it is put on, in pixels. */
    public static final int MAX_STANDOFF = 16;
    /** A cut this close to a corner, in pixels, is made at the corner. */
    private static final int CORNER_SNAP_PX = 2;

    public ConduitBenderItem(Properties properties) {
        super(properties);
    }

    // ------------------------------------------------------------------ the grab

    private static CompoundTag tag(ItemStack stack) {
        var tag = stack.get(ModDataComponents.CONDUIT_BENDER.get());
        return tag == null ? new CompoundTag() : tag.copy();
    }

    private static void store(ItemStack stack, CompoundTag tag) {
        if(tag.isEmpty())
            stack.remove(ModDataComponents.CONDUIT_BENDER.get());
        else
            stack.set(ModDataComponents.CONDUIT_BENDER.get(), tag);
    }

    /** Whether a leg is grabbed. */
    public static boolean holding(ItemStack stack) {
        return stack.getItem() instanceof ConduitBenderItem && tag(stack).contains(GRAB_ID);
    }

    public static int grabbedLeg(ItemStack stack) {
        return tag(stack).getInt(GRAB_LEG);
    }

    /** Pixels along the grabbed leg of the point the grab was made at. */
    public static int grabbedPx(ItemStack stack) {
        return tag(stack).getInt(GRAB_PX);
    }

    /** How far off the face a moved leg lands, in pixels: set by scrolling with a leg grabbed, zero on a fresh grab. */
    public static int standoff(ItemStack stack) {
        return Math.max(0, Math.min(MAX_STANDOFF, tag(stack).getInt(STANDOFF)));
    }

    /** The diagonal grabbed, by its first leg, or -1 when the grab is a leg. */
    public static int grabbedDiagonal(ItemStack stack) {
        var tag = tag(stack);
        return tag.contains(GRAB_DIAG) ? tag.getInt(GRAB_DIAG) : -1;
    }

    /** The offset grabbed, or null when the grab is a leg or a diagonal. Works on both sides. */
    @Nullable
    public static Offsets.Offset grabbedOffset(ItemStack stack) {
        var tag = tag(stack);
        return tag.contains(GRAB_OFFSET) ? new Offsets.Offset(tag.getInt(GRAB_LEG), tag.getInt(GRAB_OFFSET)) : null;
    }

    private static void grabOffset(ItemStack stack, ConduitRunEntity run, Offsets.Offset o) {
        grab(stack, run, o.first(), 0);
        var tag = tag(stack);
        tag.putInt(GRAB_OFFSET, o.last());
        store(stack, tag);
    }

    private static void grabDiagonal(ItemStack stack, ConduitRunEntity run, int leg, ConduitRunEntity.Diagonal d) {
        grab(stack, run, leg, 0);
        var tag = tag(stack);
        tag.putInt(GRAB_DIAG, d.legA());
        store(stack, tag);
    }

    public static void setStandoff(ItemStack stack, int pixels) {
        var tag = tag(stack);
        tag.putInt(STANDOFF, Math.max(0, Math.min(MAX_STANDOFF, pixels)));
        store(stack, tag);
    }

    /** The run whose leg is grabbed, if it is still there with that leg. Works on both sides. */
    @Nullable
    public static ConduitRunEntity grabbed(Level level, ItemStack stack) {
        var tag = tag(stack);
        if(!tag.contains(GRAB_ID) || !tag.hasUUID(GRAB_UUID))
            return null;
        var entity = level.getEntity(tag.getInt(GRAB_ID));
        if(entity instanceof ConduitRunEntity run && !run.isRemoved() && run.getUUID().equals(tag.getUUID(GRAB_UUID)) && tag.getInt(GRAB_LEG) < run.segments.size())
            return run;
        return null;
    }

    private static void grab(ItemStack stack, ConduitRunEntity run, int leg, int px) {
        var tag = tag(stack);
        tag.putInt(GRAB_ID, run.getId());
        tag.putUUID(GRAB_UUID, run.getUUID());
        tag.putInt(GRAB_LEG, leg);
        tag.putInt(GRAB_PX, px);
        tag.remove(STANDOFF);
        tag.remove(GRAB_DIAG);
        tag.remove(GRAB_OFFSET);
        store(stack, tag);
    }

    public static void release(ItemStack stack) {
        var tag = tag(stack);
        tag.remove(GRAB_ID);
        tag.remove(GRAB_UUID);
        tag.remove(GRAB_LEG);
        tag.remove(GRAB_PX);
        tag.remove(STANDOFF);
        tag.remove(GRAB_DIAG);
        tag.remove(GRAB_OFFSET);
        store(stack, tag);
    }

    // ------------------------------------------------------------------ on a run

    /**
     * A tap on a leg: grab it at that point; on the grabbed leg, let go; on another leg of the
     * grabbed run, a diagonal between the two points. Server side.
     */
    public static InteractionResult tap(ConduitRunEntity run, Player player, ItemStack stack) {
        if(run.isNipple())
            return fail(player, "message.conduit.nipple");
        if(run.isConcealed())
            return fail(player, "message.conduit.concealed");
        var leg = legUnder(run, player);
        if(leg == null)
            return fail(player, "message.conduit.bend_miss");
        var held = grabbed(run.level(), stack);
        var over = run.diagonalOver(leg.index());
        if(held == run && grabbedDiagonal(stack) >= 0) {
            // A diagonal is grabbed: a tap on a leg moves its nearer end there; a tap on the diagonal
            // itself shortens it, the nearer end moving to where the tap fell along it.
            if(over != null && over.legA() == grabbedDiagonal(stack))
                return shortenDiagonal(run, player, stack, over);
            if(over == null)
                return moveDiagonalEnd(run, player, stack, leg);
        }
        if(over != null) {
            grabDiagonal(stack, run, leg.index(), over);
            player.displayClientMessage(Lang.translate("message.conduit.diag_grab").style(ChatFormatting.GRAY).component(), true);
            return InteractionResult.SUCCESS;
        }
        int px = pxAlong(run, leg.index(), leg.point());
        var offsetHeld = held == run ? grabbedOffset(stack) : null;
        var offset = Offsets.at(run, leg.index(), px);
        if(offsetHeld != null && offsetHeld.equals(offset)) {
            release(stack);
            player.displayClientMessage(Lang.translate("message.conduit.bend_release").style(ChatFormatting.GRAY).component(), true);
            return InteractionResult.SUCCESS;
        }
        if(held == run && offsetHeld == null && grabbedLeg(stack) == leg.index()) {
            release(stack);
            player.displayClientMessage(Lang.translate("message.conduit.bend_release").style(ChatFormatting.GRAY).component(), true);
            return InteractionResult.SUCCESS;
        }
        if(held == run && offsetHeld == null)
            return diagonalTap(run, player, stack, leg);
        if(offset != null) {
            // An offset is grabbed whole: a tap on a face slides it along the run.
            grabOffset(stack, run, offset);
            player.displayClientMessage(Lang.translate("message.conduit.offset_grab").style(ChatFormatting.GRAY).component(), true);
            return InteractionResult.SUCCESS;
        }
        grab(stack, run, leg.index(), px);
        player.displayClientMessage(Lang.builder().translate("message.conduit.bend_grab", leg.index() + 1).style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    /**
     * A diagonal's ends, tidied: an end at the very end of a leg is the start of the next, so each
     * end has a bit of straight leg on its side, and the run's own ends keep a leg of their own.
     * Null, with a message, when the two points make no diagonal.
     */
    @Nullable
    private static ConduitRunEntity.Diagonal tidyDiagonal(ConduitRunEntity run, Player player, int a, int pa, int b, int pb, @Nullable ConduitRunEntity.Diagonal replacing) {
        var segs = run.segments;
        if(a > b || (a == b && pa > pb)) {
            int swap = a; a = b; b = swap;
            swap = pa; pa = pb; pb = swap;
        }
        if(pb == segs.get(b).gridLength && b + 1 < segs.size()) {
            b += 1;
            pb = 0;
        }
        if(pa == 0 && a > 0) {
            a -= 1;
            pa = segs.get(a).gridLength;
        }
        if(a == b || (b == a + 1 && pa == segs.get(a).gridLength && pb == 0)) {
            fail(player, "message.conduit.diag_same");
            return null;
        }
        if((a == 0 && pa == 0) || (b == segs.size() - 1 && pb == segs.get(b).gridLength)) {
            fail(player, "message.conduit.diag_edge");
            return null;
        }
        for(var d : run.diagonals()) {
            if(d.equals(replacing))
                continue;
            boolean before = b < d.legA() || (b == d.legA() && pb <= d.pxA());
            boolean after = a > d.legB() || (a == d.legB() && pa >= d.pxB());
            if(!before && !after) {
                fail(player, "message.conduit.diag_overlap");
                return null;
            }
        }
        return new ConduitRunEntity.Diagonal(a, pa, b, pb);
    }

    /**
     * Where along a diagonal, 0 at its first end and 1 at its second, the player's look ray passes
     * nearest: the closest point of the diagonal's line to the ray, clamped to the diagonal.
     */
    public static double alongDiagonal(ConduitRunEntity run, ConduitRunEntity.Diagonal d, Vec3 eye, Vec3 look) {
        // The ray comes in the level's coordinates; the legs are in the run's own frame.
        eye = BodySpace.local(run, eye);
        look = BodySpace.local(run, look);
        var p = pointOnLeg(run, d.legA(), d.pxA());
        var q = pointOnLeg(run, d.legB(), d.pxB());
        var u = q.subtract(p);
        var v = look.subtract(eye);
        var w = p.subtract(eye);
        double a = u.dot(u), b = u.dot(v), c = v.dot(v), dd = u.dot(w), e = v.dot(w);
        double denom = a * c - b * b;
        double t = Math.abs(denom) < 1e-9 ? 0 : (b * e - c * dd) / denom;
        return Math.max(0, Math.min(1, t));
    }

    /** The leg and pixels along it at {@code pixels} along the run from its start. */
    public static int[] legAtRunPixels(ConduitRunEntity run, int pixels) {
        int left = Math.max(0, pixels);
        for(int k = 0; k < run.segments.size(); ++k) {
            int len = run.segments.get(k).gridLength;
            if(left <= len || k == run.segments.size() - 1)
                return new int[] {k, Math.min(len, left)};
            left -= len;
        }
        return new int[] {0, 0};
    }

    /** With a diagonal grabbed, a tap on it: the nearer end moves to where the tap fell along it. Server side. */
    private static InteractionResult shortenDiagonal(ConduitRunEntity run, Player player, ItemStack stack, ConduitRunEntity.Diagonal held) {
        var eye = player.getEyePosition();
        var far = eye.add(player.getLookAngle().scale(PlayerUtilities.getReachDistance(player) + 1));
        double t = alongDiagonal(run, held, eye, far);
        int distA = run.runPixels(held.legA(), held.pxA()), distB = run.runPixels(held.legB(), held.pxB());
        int at = (int) Math.round(distA + t * (distB - distA));
        var where = legAtRunPixels(run, at);
        boolean startEnd = t <= 0.5;
        var moved = startEnd ? tidyDiagonal(run, player, where[0], where[1], held.legB(), held.pxB(), held) : tidyDiagonal(run, player, held.legA(), held.pxA(), where[0], where[1], held);
        if(moved == null)
            return InteractionResult.FAIL;
        var list = new ArrayList<>(run.diagonals());
        list.remove(held);
        list.add(moved);
        list.sort(java.util.Comparator.comparingInt(ConduitRunEntity.Diagonal::legA));
        run.setDiagonals(list);
        var point = BodySpace.world(run, pointOnLeg(run, where[0], where[1]));
        run.level().playSound(null, point.x, point.y, point.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.5f, 1.4f);
        player.displayClientMessage(Lang.translate("message.conduit.diag_moved").style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    /** With a diagonal grabbed, a tap on a leg: the end nearer along the run moves to the tap. Server side. */
    private static InteractionResult moveDiagonalEnd(ConduitRunEntity run, Player player, ItemStack stack, ConduitRunEntity.Hit hit) {
        ConduitRunEntity.Diagonal held = null;
        for(var d : run.diagonals())
            if(d.legA() == grabbedDiagonal(stack))
                held = d;
        if(held == null) {
            release(stack);
            return fail(player, "message.conduit.diag_none");
        }
        int k = hit.index(), px = pxAlong(run, k, hit.point());
        int at = run.runPixels(k, px);
        boolean startEnd = Math.abs(at - run.runPixels(held.legA(), held.pxA())) <= Math.abs(at - run.runPixels(held.legB(), held.pxB()));
        var moved = startEnd ? tidyDiagonal(run, player, k, px, held.legB(), held.pxB(), held) : tidyDiagonal(run, player, held.legA(), held.pxA(), k, px, held);
        if(moved == null)
            return InteractionResult.FAIL;
        var list = new ArrayList<>(run.diagonals());
        list.remove(held);
        list.add(moved);
        list.sort(java.util.Comparator.comparingInt(ConduitRunEntity.Diagonal::legA));
        run.setDiagonals(list);
        release(stack);
        run.level().playSound(null, hit.point().x, hit.point().y, hit.point().z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.5f, 1.4f);
        player.displayClientMessage(Lang.translate("message.conduit.diag_moved").style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    /** A sneak-click on a run: the diagonal through that leg comes out if there is one, else the run is cut there. Server side. */
    public static InteractionResult sneakTap(ConduitRunEntity run, Player player, ItemStack stack) {
        if(run.isConcealed())
            return fail(player, "message.conduit.concealed");
        var leg = legUnder(run, player);
        if(leg != null)
            for(var d : run.diagonals())
                if(d.legA() <= leg.index() && leg.index() <= d.legB())
                    return removeDiagonal(run, player, stack);
        return cut(run, player, stack);
    }

    /** Pixels along leg {@code index} of the point of the run nearest {@code point}, clamped to the leg. */
    public static int pxAlong(ConduitRunEntity run, int index, Vec3 point) {
        var seg = run.segments.get(index);
        var along = Vec3.atLowerCornerOf(seg.direction.getNormal());
        int px = (int) Math.round(point.subtract(legStart(run, index)).dot(along) * 16);
        return Math.max(0, Math.min(seg.gridLength, px));
    }

    /** The point {@code px} pixels along leg {@code index}, in the level's coordinates. */
    public static Vec3 pointOnLeg(ConduitRunEntity run, int index, int px) {
        var seg = run.segments.get(index);
        return legStart(run, index).add(Vec3.atLowerCornerOf(seg.direction.getNormal()).scale(px / 16.0));
    }

    /** The second tap, on another leg of the grabbed run: a diagonal from the grab point to this one. Server side. */
    private static InteractionResult diagonalTap(ConduitRunEntity run, Player player, ItemStack stack, ConduitRunEntity.Hit hit) {
        var made = tidyDiagonal(run, player, grabbedLeg(stack), grabbedPx(stack), hit.index(), pxAlong(run, hit.index(), hit.point()), null);
        if(made == null)
            return InteractionResult.FAIL;
        int a = made.legA(), pa = made.pxA();
        var list = new ArrayList<>(run.diagonals());
        list.add(made);
        list.sort(java.util.Comparator.comparingInt(ConduitRunEntity.Diagonal::legA));
        run.setDiagonals(list);
        release(stack);
        var at = BodySpace.world(run, pointOnLeg(run, a, pa));
        run.level().playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.5f, 1.4f);
        player.displayClientMessage(Lang.translate("message.conduit.diag_made").style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    /** The diagonal through the leg under the crosshair comes out. Server side. */
    private static InteractionResult removeDiagonal(ConduitRunEntity run, Player player, ItemStack stack) {
        var leg = legUnder(run, player);
        if(leg == null)
            return fail(player, "message.conduit.bend_miss");
        var list = new ArrayList<>(run.diagonals());
        boolean removed = list.removeIf(d -> d.legA() <= leg.index() && leg.index() <= d.legB());
        if(!removed)
            return fail(player, "message.conduit.diag_none");
        run.setDiagonals(list);
        var at = BodySpace.world(run, leg.point());
        run.level().playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.5f, 1.4f);
        player.displayClientMessage(Lang.translate("message.conduit.diag_removed").style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    /** The second tap, on a block face: the grabbed leg goes there. Server side. */
    public static InteractionResult move(Level level, Player player, ItemStack stack, BlockHitResult hit) {
        var run = grabbed(level, stack);
        if(run == null) {
            release(stack);
            return fail(player, "message.conduit.bend_nothing");
        }
        var offset = grabbedOffset(stack);
        if(offset != null)
            return moveOffset(run, player, stack, offset, hit.getLocation());
        int index = grabbedLeg(stack);
        var shift = targetShift(run, index, hit, standoff(stack));
        if(shift == null)
            return fail(player, "message.conduit.bend_miss");
        if(shift.equals(Vec3i.ZERO)) {
            release(stack);
            player.displayClientMessage(Lang.translate("message.conduit.bend_same").style(ChatFormatting.GRAY).component(), true);
            return InteractionResult.SUCCESS;
        }
        var result = applyShift(run, player, index, shift);
        if(result.consumesAction())
            release(stack);
        return result;
    }

    /**
     * With an offset grabbed, a tap on a face: the offset slides along the run to where the tap
     * landed, as far as the legs either side allow. The run keeps its length, so no sticks change
     * hands. Server side.
     */
    private static InteractionResult moveOffset(ConduitRunEntity run, Player player, ItemStack stack, Offsets.Offset held, Vec3 point) {
        var offset = Offsets.find(run, held.first(), held.last());
        if(offset == null) {
            release(stack);
            return fail(player, "message.conduit.bend_nothing");
        }
        int wanted = Offsets.wanted(run, offset, point);
        if(wanted == 0) {
            release(stack);
            player.displayClientMessage(Lang.translate("message.conduit.bend_same").style(ChatFormatting.GRAY).component(), true);
            return InteractionResult.SUCCESS;
        }
        int d = Offsets.slide(run, offset, point);
        if(d == 0)
            return fail(player, "message.conduit.offset_stuck");
        var pulled = run.conductors();
        run.reshape(new RunReshape.Result(Offsets.slid(run, offset, d), Vec3i.ZERO));
        for(var conductor : pulled)
            conductor.follow(run);
        release(stack);
        var at = Offsets.box(run, offset).getCenter();
        run.level().playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.5f, 1.6f);
        player.displayClientMessage(Lang.builder().translate("message.conduit.offset_moved", Math.abs(d)).style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    /**
     * How far, in pixels on each axis, the leg would move for a tap on that block face: square to
     * the face it comes to rest on the face, a tube's radius and the standoff off it on the pixel
     * grid and never into it; the other way across it goes where the click landed, on the grid.
     * Nothing along its own axis. Works on both sides, so the overlay can show the result first.
     */
    @Nullable
    public static Vec3i targetShift(ConduitRunEntity run, int index, BlockHitResult hit, int standoffPx) {
        if(index < 0 || index >= run.segments.size())
            return null;
        var seg = run.segments.get(index);
        var start = legStart(run, index);
        var face = hit.getDirection();
        var p = hit.getLocation();
        double radius = run.size().tubeThickness() / 2 + standoffPx / 16.0;
        int[] shift = new int[3];
        for(var axis : Direction.Axis.values()) {
            if(axis == seg.direction.getAxis())
                continue;
            double want;
            if(axis == face.getAxis()) {
                boolean positive = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                double plane = hit.getBlockPos().get(axis) + (positive ? 1 : 0);
                double seat = plane + (positive ? radius : -radius);
                // The nearest pixel centre on the far side of the seat from the face.
                long m = positive ? (long) Math.ceil(seat * 16 - 0.5) : (long) Math.floor(seat * 16 - 0.5);
                want = (m + 0.5) / 16;
            } else {
                want = (Math.round(p.get(axis) * 16 - 0.5) + 0.5) / 16;
            }
            shift[axis.ordinal()] = (int) Math.round((want - start.get(axis)) * 16);
        }
        return new Vec3i(shift[0], shift[1], shift[2]);
    }

    /** Where leg {@code index} begins, in the run's own frame: the body's coordinates on a body, where its blocks and the clicks on them are too. */
    private static Vec3 legStart(ConduitRunEntity run, int index) {
        var p = BodySpace.start(run);
        for(int k = 0; k < index; ++k)
            p = p.add(run.segments.get(k).vector());
        return p;
    }

    @Nullable
    private static ConduitRunEntity.Hit legUnder(ConduitRunEntity run, Player player) {
        var eye = player.getEyePosition();
        var far = eye.add(player.getLookAngle().scale(PlayerUtilities.getReachDistance(player) + 1));
        return run.segmentAt(eye, far);
    }

    /**
     * Slides leg {@code index} by {@code shift} pixels, one axis after the other, the legs beside
     * it following; the knockout stubs stay put. Sticks come from, or go back to, the player.
     */
    private static InteractionResult applyShift(ConduitRunEntity run, Player player, int index, Vec3i shift) {
        boolean fixStart = run.getEndpoint1() != null, fixEnd = run.getEndpoint2() != null;
        // Power Grid merges a knockout's stub into a straight first or last leg. Bending that leg
        // keeps the stub's pixels where they are and bends the rest, so the split is made here.
        var legs = new ArrayList<>(run.segments);
        int stubStart = Math.min(Knockouts.STUB_PX, legs.get(0).gridLength);
        int stubEnd = Math.min(Knockouts.STUB_PX, legs.get(legs.size() - 1).gridLength);
        if(fixStart && index == 0 && legs.get(0).gridLength > Knockouts.STUB_PX) {
            var first = legs.get(0);
            legs.set(0, new BlockWireEntity.Point(first.direction, Knockouts.STUB_PX));
            legs.add(1, new BlockWireEntity.Point(first.direction, first.gridLength - Knockouts.STUB_PX));
            index = 1;
        }
        if(fixEnd && index == legs.size() - 1 && legs.get(index).gridLength > Knockouts.STUB_PX) {
            var last = legs.get(index);
            legs.set(index, new BlockWireEntity.Point(last.direction, last.gridLength - Knockouts.STUB_PX));
            legs.add(new BlockWireEntity.Point(last.direction, Knockouts.STUB_PX));
        }
        var legStart = BodySpace.start(run);
        for(int k = 0; k < index; ++k)
            legStart = legStart.add(legs.get(k).vector());
        var plan = plan(legs, index, shift, fixStart, fixEnd);
        if(plan == null) {
            com.nolanbaker.pgmodernized.PowerGridModernized.LOGGER.warn("Bender could not move leg {} of {} by {}", index, legs, shift);
            return fail(player, "message.conduit.bend_lost");
        }
        var points = plan.points();
        var total = plan.startShift();
        var applied = new Vec3(shift.getX() / 16.0, shift.getY() / 16.0, shift.getZ() / 16.0);
        var first = points.get(0);
        var last = points.get(points.size() - 1);
        if(fixStart && (first.direction != run.segments.get(0).direction || first.gridLength < stubStart))
            return fail(player, "message.conduit.bend_stub");
        if(fixEnd && (last.direction != run.segments.get(run.segments.size() - 1).direction || last.gridLength < stubEnd))
            return fail(player, "message.conduit.bend_stub");

        // The run grows or shrinks: sticks come from, or go back to, the player's pockets.
        var entry = run.getWireEntry();
        int wanted = entry == null ? run.getWireCount() : Math.max(1, (int) Math.ceil(RunReshape.totalPixels(points) / 16f * entry.itemsPerMeter()));
        int delta = wanted - run.getWireCount();
        if(delta > 0 && !player.isCreative() && !PlayerUtilities.hasEnoughItems(player, run.getItem(), delta))
            return fail(player, "message.connection_missing_items");

        var pulled = run.conductors();
        run.reshape(new RunReshape.Result(points, total));
        for(var conductor : pulled)
            conductor.follow(run);
        if(!player.isCreative()) {
            if(delta > 0)
                PlayerUtilities.removeItems(player, run.getItem(), delta);
            else if(delta < 0)
                player.getInventory().placeItemBackInInventory(new ItemStack(run.getItem(), -delta));
        }
        run.incrementWireCount(delta);
        var at = BodySpace.world(run, legStart.add(applied));
        run.level().playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.5f, 1.6f);
        int moved = Math.abs(shift.getX()) + Math.abs(shift.getY()) + Math.abs(shift.getZ());
        player.displayClientMessage(Lang.builder().translate("message.conduit.bend_moved", moved).style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    /** The legs after a move, how far the run's start moved, and where the moved leg now sits. */
    public record Plan(List<BlockWireEntity.Point> points, Vec3i startShift, int index) {}

    /**
     * Slides leg {@code index} of {@code legs} by {@code shift} pixels, one axis after the other,
     * the legs beside it following, and finds the leg again after each slide. Null when the leg
     * cannot be found again, which a fold of the legs around it could cause.
     */
    @Nullable
    public static Plan plan(List<BlockWireEntity.Point> legs, int index, Vec3i shift, boolean fixStart, boolean fixEnd) {
        var moving = legs.get(index);
        var legStart = Vec3.ZERO;
        for(int k = 0; k < index; ++k)
            legStart = legStart.add(legs.get(k).vector());
        List<BlockWireEntity.Point> points = legs;
        var total = Vec3i.ZERO;
        var applied = Vec3.ZERO;
        for(var axis : Direction.Axis.values()) {
            int px = shift.get(axis);
            if(px == 0)
                continue;
            var push = Direction.fromAxisAndDirection(axis, px > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
            var result = RunReshape.slide(points, index, push, Math.abs(px), fixStart, fixEnd);
            if(result == null || result.points().isEmpty())
                return null;
            total = total.offset(result.startShift());
            applied = applied.add(Vec3.atLowerCornerOf(push.getNormal()).scale(Math.abs(px) / 16.0));
            points = result.points();
            index = findLeg(points, new Vec3(total.getX() / 16.0, total.getY() / 16.0, total.getZ() / 16.0), legStart.add(applied), moving);
            if(index < 0)
                return null;
        }
        return new Plan(points, total, index);
    }

    /**
     * The leg in {@code points} that is {@code moving}, now lying on the line through
     * {@code expectedStart}: the same way, and its start on that line, whatever its length, since
     * a fold may have lengthened it. -1 when it is gone.
     */
    private static int findLeg(List<BlockWireEntity.Point> points, Vec3 origin, Vec3 expectedStart, BlockWireEntity.Point moving) {
        var along = Vec3.atLowerCornerOf(moving.direction.getNormal());
        var at = origin;
        int best = -1;
        double bestOff = 1e-4;
        for(int i = 0; i < points.size(); ++i) {
            var point = points.get(i);
            if(point.direction == moving.direction) {
                var off = at.subtract(expectedStart);
                double across = off.subtract(along.scale(off.dot(along))).lengthSqr();
                if(across < bestOff) {
                    bestOff = across;
                    best = i;
                }
            }
            at = at.add(point.vector());
        }
        return best;
    }

    /** Sneak-click: the run is cut at the leg under the crosshair into two runs. Server side. */
    public static InteractionResult cut(ConduitRunEntity run, Player player, ItemStack stack) {
        if(run.isNipple())
            return fail(player, "message.conduit.nipple");
        if(run.isConcealed())
            return fail(player, "message.conduit.concealed");
        var leg = legUnder(run, player);
        if(leg == null)
            return fail(player, "message.conduit.bend_miss");
        var segs = run.segments;
        int i = leg.index();
        var seg = segs.get(i);
        var start = legStart(run, i);
        var along = Vec3.atLowerCornerOf(seg.direction.getNormal());
        int t = (int) Math.round(leg.point().subtract(start).dot(along) * 16);
        t = Math.max(0, Math.min(seg.gridLength, t));
        if(t <= CORNER_SNAP_PX)
            t = 0;
        else if(t >= seg.gridLength - CORNER_SNAP_PX)
            t = seg.gridLength;
        if((i == 0 && t == 0) || (i == segs.size() - 1 && t == seg.gridLength))
            return fail(player, "message.conduit.cut_end");
        int before = t, total = 0;
        for(int k = 0; k < segs.size(); ++k) {
            total += segs.get(k).gridLength;
            if(k < i)
                before += segs.get(k).gridLength;
        }
        if((run.getEndpoint1() != null && before < Knockouts.STUB_PX) || (run.getEndpoint2() != null && total - before < Knockouts.STUB_PX))
            return fail(player, "message.conduit.cut_stub");

        var a = new ArrayList<BlockWireEntity.Point>(segs.subList(0, i));
        if(t > 0)
            a.add(new BlockWireEntity.Point(seg.direction, t));
        var b = new ArrayList<BlockWireEntity.Point>();
        if(t < seg.gridLength)
            b.add(new BlockWireEntity.Point(seg.direction, seg.gridLength - t));
        b.addAll(segs.subList(i + 1, segs.size()));
        var cutPoint = start.add(along.scale(t / 16.0));

        // The wires in it come out: a wire cannot be cut and still reach its terminals.
        var conductors = run.conductors();
        ShockDamage.shockAmps(player, run.maxAmps());
        for(var conductor : conductors)
            conductor.kill();

        var entry = run.getWireEntry();
        double perMeter = entry != null ? entry.itemsPerMeter() : 1;
        int count = run.getWireCount();
        int countA = Math.max(1, Math.min(Math.max(1, count - 1), (int) Math.ceil(before / 16.0 * perMeter)));
        int countB = Math.max(1, count - countA);
        var e1 = run.getEndpoint1();
        var e2 = run.getEndpoint2();
        int color = run.getColor();
        var item = run.getItem();
        var origin = BodySpace.start(run);   // the run's own frame: a cut keeps both halves on its body
        var level = run.level();
        run.discard();
        var first = e1 != null && !(e1 instanceof ImaginaryWireEndpoint)
                ? ConduitRunEntity.create(level, e1, new ItemStack(item, countA), a)
                : ConduitRunEntity.create(level, origin, new ItemStack(item, countA), a);
        var second = ConduitRunEntity.create(level, cutPoint, new ItemStack(item, countB), b);
        if(e2 != null && !(e2 instanceof ImaginaryWireEndpoint))
            second.setEndpoint2(e2);
        first.setColor(color);
        second.setColor(color);
        first.ride().inheritAt(run.ride(), first.position());
        second.ride().inheritAt(run.ride(), second.position());
        SubLevelStick.stick(first);
        SubLevelStick.stick(second);
        ((ServerLevel) level).tryAddFreshEntityWithPassengers(first);
        ((ServerLevel) level).tryAddFreshEntityWithPassengers(second);
        ConduitConnection.clear(stack);
        release(stack);
        var snap = BodySpace.world(second, cutPoint);
        level.playSound(null, snap.x, snap.y, snap.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.6f, 1.2f);
        player.displayClientMessage(Lang.builder().translate(conductors.isEmpty() ? "message.conduit.cut_done" : "message.conduit.cut_wires", conductors.size())
                .style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    // ------------------------------------------------------------------ in hand

    /** With a leg grabbed, a tap on a block face moves the leg there. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        var stack = context.getItemInHand();
        if(!holding(stack))
            return InteractionResult.PASS;
        var level = context.getLevel();
        if(level.isClientSide)
            return InteractionResult.SUCCESS;
        var hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside());
        return move(level, context.getPlayer(), stack, hit);
    }

    /** Sneak-use in the air lets go of a grabbed leg. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if(!player.isShiftKeyDown() || !holding(stack))
            return InteractionResultHolder.pass(stack);
        if(!level.isClientSide) {
            release(stack);
            player.displayClientMessage(Lang.translate("message.conduit.bend_release").style(ChatFormatting.GRAY).component(), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        if(holding(stack)) {
            if(grabbedOffset(stack) != null)
                tooltip.add(Lang.translate("bender.holding_offset").style(ChatFormatting.AQUA).component());
            else
                tooltip.add(Lang.builder().translate("bender.holding", grabbedLeg(stack) + 1).style(ChatFormatting.AQUA).component());
            if(standoff(stack) > 0)
                tooltip.add(Lang.builder().translate("message.conduit.bend_standoff", standoff(stack)).style(ChatFormatting.GRAY).component());
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return super.isFoil(stack) || holding(stack);
    }

    private static InteractionResult fail(Player player, String key) {
        player.displayClientMessage(Lang.translate(key).style(ChatFormatting.RED).component(), true);
        return InteractionResult.FAIL;
    }
}
