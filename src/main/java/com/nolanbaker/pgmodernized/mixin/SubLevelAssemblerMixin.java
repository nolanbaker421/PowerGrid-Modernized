package com.nolanbaker.pgmodernized.mixin;

import com.nolanbaker.pgmodernized.conduit.ConductorEntity;
import com.nolanbaker.pgmodernized.conduit.ConduitRunEntity;
import com.nolanbaker.pgmodernized.conduit.FlexConduitEntity;
import com.nolanbaker.pgmodernized.network.Cat6BlockWireEntity;
import com.nolanbaker.pgmodernized.network.Cat6WireEntity;
import com.nolanbaker.pgmodernized.util.BodyRider;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

/**
 * Power Grid moves the wires of blocks a ship is assembled from, or taken apart into, by walking
 * its electrical networks: every wire that carries current. A conduit run or a Cat6 cable carries
 * none itself (the conductors inside a run do), so Power Grid never sees it, its endpoints stay behind
 * when the blocks move, and the run comes down when the old blocks go. This does for those runs
 * what Power Grid does for its wires, at the same moment: their endpoints are offset into the new
 * coordinates and their legs turned with the blocks, and the entities themselves are set down at
 * the new place: Sable moves only hanging entities with the blocks. Our run types are in Sable's
 * retain-in-sub-level tag so that it does not kick them out of the ship's chunks afterwards.
 * Applied only when Sable is present.
 */
@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
public class SubLevelAssemblerMixin {
    @Inject(method = "moveBlocks", at = @At("HEAD"), remap = false)
    private static void pgm$moveRuns(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform, Iterable<BlockPos> positions, CallbackInfo ci) {
        // Gather first, move after: moving a run re-registers it with its boxes, which edits the very maps walked here.
        var runs = new LinkedHashSet<BaseWireEntity>();
        for(var pos : positions) {
            var behaviour = ElectricBehaviour.get(level, pos, ElectricBehaviour.TYPE);
            if(behaviour == null)
                continue;
            for(var wires : behaviour.getConnections().values())
                for(var wire : wires)
                    // Power Grid handles anything with a current-carrying wire, the pulled conductors among them.
                    if(wire instanceof BodyRider && !(wire instanceof ConductorEntity) && !wire.isRemoved())
                        runs.add(wire);
        }
        // Cat6 cables hang or run between network jacks, which the electrical behaviours know nothing
        // of, and the conductors of a moving run may already stand far from it (Create Aeronautics
        // carries every entity off a ship before it takes the blocks down): one pass over the level.
        var conductors = new HashMap<UUID, List<ConductorEntity>>();
        var cables = new ArrayList<BaseWireEntity>();
        var whips = new ArrayList<FlexConduitEntity>();
        for(var entity : level.getAllEntities()) {
            if(entity.isRemoved())
                continue;
            if(entity instanceof ConductorEntity conductor)
                conductors.computeIfAbsent(conductor.runId(), k -> new ArrayList<>()).add(conductor);
            else if(entity instanceof Cat6WireEntity || entity instanceof Cat6BlockWireEntity)
                cables.add((BaseWireEntity) entity);
            else if(entity instanceof FlexConduitEntity whip && whip.whipHub() != null)
                whips.add(whip);
        }
        // A whip from a run's end only remembers the knockout it hangs to; when that block moves, so does the memory.
        for(var whip : whips) {
            var hub = whip.whipHub();
            if(hub != null && hub.shouldMove(level, positions) == IWireEndpoint.MoveAction.MOVE
                    && hub.makeOffset(level, transform) instanceof BlockWireEndpoint moved)
                whip.setWhipHub(moved);
        }
        for(var cable : cables) {
            var a = cable.getEndpoint1();
            var b = cable.getEndpoint2();
            boolean moveA = a != null && a.shouldMove(level, positions) == IWireEndpoint.MoveAction.MOVE;
            boolean moveB = b != null && b.shouldMove(level, positions) == IWireEndpoint.MoveAction.MOVE;
            if(!moveA && !moveB)
                continue;
            if(cable instanceof Cat6BlockWireEntity) {
                // Carried like a conduit run below; one with a jack that stays behind comes down as it always did.
                if(moveA && moveB)
                    runs.add(cable);
                continue;
            }
            // A hanging cable's ends move each on their own; it hangs itself anew from them every tick.
            cable.dropWire();
            cable.sublevelMove(moveA ? a.makeOffset(level, transform) : a, moveB ? b.makeOffset(level, transform) : b);
            cable.sublevelRotate(transform.getRotation());
        }
        for(var wire : runs) {
            var a = wire.getEndpoint1();
            var b = wire.getEndpoint2();
            if(a == null || b == null)
                continue; // still being laid: comes down as it always did
            boolean moveA = !stays(level, a, positions);
            boolean moveB = !stays(level, b, positions);
            // A flex, or a run whose whip reaches a knockout on another body, has ends that move each on
            // their own. A rigid run with an end that stays behind comes down as it always did.
            boolean loose = wire instanceof FlexConduitEntity || wire instanceof ConduitRunEntity run && run.isWhipped();
            if(loose ? !moveA && !moveB : !moveA || !moveB)
                continue;
            var oldA = a.getExactPosition(level);
            var oldB = b.getExactPosition(level);
            var oldAPos = a instanceof BlockWireEndpoint block ? block.getPos() : null;
            var oldBPos = b instanceof BlockWireEndpoint block ? block.getPos() : null;
            wire.sublevelMove(moveA ? a.makeOffset(level, transform) : a, moveB ? b.makeOffset(level, transform) : b);
            // A run's legs and its place belong with its first end's body; a flex has no legs and hangs itself from its ends.
            boolean body = moveA && !(wire instanceof FlexConduitEntity);
            if(body) {
                wire.sublevelRotate(transform.getRotation());
                carry(wire, transform, oldA, oldB);
            }
            if(wire instanceof ConduitRunEntity run)
                for(var conductor : conductors.getOrDefault(run.getUUID(), List.of())) {
                    moveConductor(level, transform, positions, conductor, oldAPos, oldBPos);
                    if(body)
                        carry(conductor, transform, oldA, oldB);
                    conductor.runMoved(run);
                }
        }
    }

    /**
     * Power Grid's own hook moves a conductor's ends and turns its legs, but only while it can see
     * the conductor's wire in its networks. A conductor Create Aeronautics has just teleported out
     * of a ship's plot had its wire unloaded by that teleport, so Power Grid passes it over and the
     * old box takes it down. Any conductor whose ends still sit on the run's old boxes is moved
     * here; one Power Grid already moved is left alone, and the conductor itself refuses a second
     * move in the same tick, whichever hook comes first.
     */
    private static void moveConductor(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform, Iterable<BlockPos> positions, ConductorEntity conductor, @Nullable BlockPos oldAPos, @Nullable BlockPos oldBPos) {
        var c1 = conductor.getEndpoint1();
        var c2 = conductor.getEndpoint2();
        if(!(c1 instanceof BlockWireEndpoint first) || c2 == null)
            return;
        boolean atOldEnds = first.getPos().equals(oldAPos) || first.getPos().equals(oldBPos);
        if(!atOldEnds)
            return;
        // Each end goes with its own block: a whipped run may reach from one body to another.
        var n1 = stays(level, c1, positions) ? c1 : c1.makeOffset(level, transform);
        var n2 = stays(level, c2, positions) ? c2 : c2.makeOffset(level, transform);
        if(n1 == c1 && n2 == c2)
            return;
        if(conductor.getWire() instanceof TransmissionLinePart part) {
            conductor.dropWire();
            part.remove();
        } else {
            conductor.dropWire();
        }
        conductor.sublevelMove(n1, n2);
        conductor.sublevelRotate(transform.getRotation());
    }

    /**
     * The run's own place goes along with the blocks, unless something moved it already. Sable's
     * assembly moves hanging entities and nothing else, so a run assembled into a ship still
     * stands at its old end here. Create Aeronautics takes a ship apart by moving every entity in
     * the ship's plot itself before it calls for the blocks, so such a run already stands in the
     * world, far from its old ends, and moving it again would throw it away.
     */
    private static void carry(BaseWireEntity wire, SubLevelAssemblyHelper.AssemblyTransform transform, @Nullable Vec3 oldA, @Nullable Vec3 oldB) {
        var at = wire.position();
        boolean unmoved = oldA == null || oldB == null || at.distanceToSqr(oldA) < NEAR_END * NEAR_END || at.distanceToSqr(oldB) < NEAR_END * NEAR_END;
        if(unmoved) {
            wire.setPos(transform.apply(at));
            wire.setOldPosAndRot();
        }
        if(wire instanceof BlockWireEntity block)
            block.bakeBoundingBoxes();
    }

    /** A run or conductor starts within this many blocks of the box it leaves. */
    private static final double NEAR_END = 3;

    /** A block or jack end outside the moved blocks stays put; an end on another run moves with it. */
    private static boolean stays(ServerLevel level, IWireEndpoint endpoint, Iterable<BlockPos> positions) {
        return endpoint.shouldMove(level, positions) == IWireEndpoint.MoveAction.STAY;
    }
}
