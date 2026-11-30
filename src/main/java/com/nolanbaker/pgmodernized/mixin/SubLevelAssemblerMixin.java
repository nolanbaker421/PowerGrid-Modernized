package com.nolanbaker.pgmodernized.mixin;

import com.nolanbaker.pgmodernized.conduit.ConductorEntity;
import com.nolanbaker.pgmodernized.conduit.ConduitRunEntity;
import com.nolanbaker.pgmodernized.util.BodyRider;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashSet;

/**
 * Power Grid moves the wires of blocks a ship is assembled from, or taken apart into, by walking
 * its electrical networks: every wire that carries current. A conduit run or a Cat6 route carries
 * none itself (the conductors inside do), so Power Grid never sees it, its endpoints stay behind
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
        for(var wire : runs) {
            var a = wire.getEndpoint1();
            var b = wire.getEndpoint2();
            // A run still being laid, or one with a block end that stays behind, is not carried: it comes down as it always did.
            if(a == null || b == null || stays(level, a, positions) || stays(level, b, positions))
                continue;
            wire.sublevelMove(a.makeOffset(level, transform), b.makeOffset(level, transform));
            wire.sublevelRotate(transform.getRotation());
            carry(wire, transform);
            if(wire instanceof ConduitRunEntity run)
                // Power Grid moves the conductors' ends and turns their legs; their place in the world is ours to move.
                for(var conductor : run.conductors())
                    if(!conductor.isRemoved()) {
                        carry(conductor, transform);
                        conductor.runMoved(run);
                    }
        }
    }

    /** Sable moves hanging entities with the blocks and nothing else: the run's own place goes along here. */
    private static void carry(BaseWireEntity wire, SubLevelAssemblyHelper.AssemblyTransform transform) {
        wire.setPos(transform.apply(wire.position()));
        wire.setOldPosAndRot();
        if(wire instanceof BlockWireEntity block)
            block.bakeBoundingBoxes();
    }

    /** A block end outside the moved blocks stays put; an end on another run moves with it. */
    private static boolean stays(ServerLevel level, IWireEndpoint endpoint, Iterable<BlockPos> positions) {
        return endpoint instanceof BlockWireEndpoint && endpoint.shouldMove(level, positions) != IWireEndpoint.MoveAction.MOVE;
    }
}
