package com.nolanbaker.pgmodernized.util;

import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.compat.sable.SableUtils;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;

/**
 * Carries a block-laid wire entity (a conduit run, a Cat6 route, a pulled conductor) with the
 * Sable body it was laid on. Power Grid's hanging wires do this for themselves by re-projecting
 * their ends every tick; a block wire never moves on its own, so this remembers where the run was
 * laid in the body's own coordinates and puts the entity at that spot's current world position
 * every tick, on both sides, besides telling Sable to stick it there. The body's rotation is
 * followed by the renderer, which turns the run's segments by the body's orientation about this
 * origin; the entity's own position and boxes stay axis-aligned.
 * <p>
 * A run meets a body three ways. Laid on one, it is created at the body's own coordinates (block
 * positions, terminal positions and click points on a body are all in that space), and is adopted
 * the moment it is made. Carried into one by assembly, the mod's assembler hook moves the
 * entity and its endpoints with the blocks (Sable moves only hanging entities); the ride lets go
 * and finds the body again from the entity's new place. Taken out of one by disassembly, the hook
 * moves it back and the ride lets go for good.
 */
public final class BodyRide {
    @Nullable
    private Vec3 origin;
    private boolean tracked;
    private boolean disabled;
    /** Off a body the question is asked once a second, not every tick: most runs never meet one. */
    private static final int LOOK_EVERY = 20;
    private int lookTimer = (int) (Math.random() * LOOK_EVERY);

    /** For an entity that places itself every tick (a flexible conduit): never ride. */
    public void disable() {
        disabled = true;
        origin = null;
    }

    /** Call every tick, and once right after the entity is created so its recorded block position is the world one. */
    public void tick(BlockWireEntity entity) {
        if(disabled)
            return;
        var level = entity.level();
        if(origin == null) {
            if(++lookTimer < LOOK_EVERY)
                return;
            lookTimer = 0;
            if(!adopt(entity))
                return;
        }
        var subLevel = SableCompanion.INSTANCE.getContaining(level, origin);
        if(subLevel == null)
            return; // the body is unloaded or gone: stay where we are
        var world = SableCompanion.INSTANCE.projectOutOfSubLevel(level, origin);
        if(world == null)
            return;
        if(world.distanceToSqr(entity.position()) > 1e-8)
            entity.setPos(world);   // the entity's box follows; the legs' boxes are relative to it and stand
        if(!tracked) {
            entity.setOldPosAndRot();
            SableUtils.PROXY.setSubLevelTracking(entity, subLevel);
            tracked = true;
        }
    }

    /**
     * Looks for the body now, without waiting for the timer: the entity's position is in a body's
     * own coordinates, whether it was just laid there or carried there by assembly. True when a
     * body was found; the server then tells the clients, whose renderer needs the origin to turn
     * the run with the body.
     */
    public boolean adopt(BlockWireEntity entity) {
        if(disabled || origin != null)
            return origin != null;
        var level = entity.level();
        var position = entity.position();
        if(SableCompanion.INSTANCE.getContaining(level, position) == null)
            return false;
        origin = position;
        tracked = false;
        if(!level.isClientSide && entity.isAddedToLevel())
            entity.sendExtraData();
        return true;
    }

    /**
     * Forgets the body, after assembly or disassembly moved the run, and un-sticks the entity from
     * the body Sable had it on: the next tick looks afresh from where the run now stands.
     */
    public void reset(BlockWireEntity entity) {
        origin = null;
        lookTimer = LOOK_EVERY;
        if(tracked && !entity.level().isClientSide)
            SableUtils.PROXY.setSubLevelTracking(entity, null);
        tracked = false;
    }

    /** A new entity made out of a riding one, flipped or cut, takes the same body, starting at {@code local}, a point already in the body's coordinates. */
    public void inheritAt(BodyRide from, Vec3 local) {
        if(disabled || from.origin == null)
            return;
        origin = local;
        tracked = false;
    }

    /** The run was slid in its own frame (the bender): its place on the body goes with it, and the next tick puts the entity where the body holds that. */
    public void shift(Vec3 delta) {
        if(origin != null)
            origin = origin.add(delta);
    }

    public boolean riding() {
        return origin != null;
    }

    /** Where the run was laid, in the body's own coordinates; null when it is not on a body. */
    @Nullable
    public Vec3 origin() {
        return origin;
    }

    public void save(CompoundTag tag) {
        if(origin == null)
            return;
        tag.putDouble("PlotX", origin.x);
        tag.putDouble("PlotY", origin.y);
        tag.putDouble("PlotZ", origin.z);
    }

    public void load(CompoundTag tag) {
        origin = tag.contains("PlotX") ? new Vec3(tag.getDouble("PlotX"), tag.getDouble("PlotY"), tag.getDouble("PlotZ")) : null;
        tracked = false;
    }
}
