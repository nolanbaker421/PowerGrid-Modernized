package com.nolanbaker.pgmodernized.network;

import net.minecraft.nbt.CompoundTag;
import com.nolanbaker.pgmodernized.util.BodyRider;
import com.nolanbaker.pgmodernized.util.BodySpace;
import com.nolanbaker.pgmodernized.util.BodyRide;
import com.nolanbaker.pgmodernized.util.SubLevelStick;
import com.nolanbaker.pgmodernized.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.collections.ModdedTags;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.IWire;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.JunctionWireEndpoint;
import org.patryk3211.powergrid.utility.BlockTrace;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/**
 * A Cat6 cable laid along block surfaces, the network counterpart of Power Grid's block wire.
 * Path finding, segment geometry, rendering and pick-up are inherited; the network link comes from
 * {@link Cat6LinkState}. Power Grid's own attach and cut packets would turn this into an electrical
 * wire, so those interactions are handled here instead: a Cat6 run has no junctions and is picked up
 * whole when cut.
 */
public class Cat6BlockWireEntity extends BlockWireEntity implements ICat6Cable, BodyRider {
    private final BodyRide ride = new BodyRide();

    private final Cat6LinkState link = new Cat6LinkState(this);

    public Cat6BlockWireEntity(EntityType<?> type, Level world) {
        super(type, world);
    }

    public static Cat6BlockWireEntity create(Level world, IWireEndpoint endpoint1, ItemStack item, List<Point> segments) {
        var entity = new Cat6BlockWireEntity(ModEntities.CAT6_BLOCK_CABLE.get(), world);
        entity.setItem(item.getItem(), item.getCount());
        var pos = BlockTrace.alignPosition(endpoint1.getExactPosition(world));
        entity.setPosRaw(pos.x, pos.y, pos.z);
        entity.segments.addAll(segments);
        entity.bakeBoundingBoxes();
        entity.setEndpoint1(endpoint1);
        entity.setYRot(0);
        entity.setXRot(0);
        entity.setOldPosAndRot();
        entity.reapplyPosition();
        entity.setColor(Cat6WireEntity.DEFAULT_COLOR);
        return entity;
    }

    @Override
    public void setEndpoint1(IWireEndpoint endpoint) {
        super.setEndpoint1(JackEndpoint.from(endpoint));
    }

    @Override
    public void setEndpoint2(IWireEndpoint endpoint) {
        super.setEndpoint2(JackEndpoint.from(endpoint));
    }

    @Override
    public float current() {
        return 0;
    }

    @Override
    public float measuredCurrent() {
        return 0;
    }

    @Override
    public void makeWire() {
        link.makeWire();
    }

    @Override
    public void dropWire() {
        link.dropWire();
    }

    @Override
    public void unloaded() {
        dropWire();
    }

    @Override
    public void tick() {
        super.tick();
        ride.tick(this);
        link.tick();
    }

    /** On a body the legs are turned with it: the box is their hull as the body holds them. Asked by the entity's constructor before the ride exists. */
    @Override
    protected AABB makeBoundingBox() {
        if(ride == null || !ride.riding() || mainBoundingBox == null)
            return super.makeBoundingBox();
        return BodySpace.worldBox(this, mainBoundingBox);
    }

    /**
     * Power Grid's pick, the only thing that picks a block wire, casts in the level's coordinates
     * for an entity standing in the world and wants the point back in them: the legs are met in
     * the body's frame and the point brought back out.
     */
    @Override
    public @Nullable Vec3 raycast(Vec3 from, Vec3 to) {
        if(!ride.riding())
            return super.raycast(from, to);
        var origin = ride.origin();
        var start = BodySpace.local(this, from).subtract(origin);
        var end = BodySpace.local(this, to).subtract(origin);
        Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        for(var box : boundingBoxes) {
            var clip = box.clip(start, end);
            if(clip.isEmpty())
                continue;
            double d = clip.get().distanceToSqr(start);
            if(d < bestDistance) {
                bestDistance = d;
                best = clip.get().add(origin);
            }
        }
        return best == null ? null : BodySpace.world(this, best);
    }

    /** Same as Power Grid's flip, but the replacement stays a Cat6 cable. */
    @Override
    public BlockWireEntity flip() {
        var entity = new Cat6BlockWireEntity(ModEntities.CAT6_BLOCK_CABLE.get(), level());
        entity.setItem(getItem(), getWireCount());
        entity.setEndpoint1(getEndpoint2());
        entity.setEndpoint2(getEndpoint1());
        entity.getEntityData().set(TEMPERATURE, getTemperature());
        entity.setColor(getColor());
        // The new cable starts where this one ends, in this one's own frame: the body's coordinates on a body.
        var pos = BodySpace.end(this);
        for(var segment : segments) {
            if(segment.gridLength > 0)
                entity.segments.add(0, new Point(segment.direction.getOpposite(), segment.gridLength));
        }
        entity.setPosRaw(pos.x, pos.y, pos.z);
        entity.bakeBoundingBoxes();
        entity.setYRot(0);
        entity.setXRot(0);
        entity.setOldPosAndRot();
        entity.reapplyPosition();
        entity.ride.inheritAt(ride, pos);
        discard();
        SubLevelStick.stick(entity);
        ((ServerLevel) level()).tryAddFreshEntityWithPassengers(entity);
        return entity;
    }

    /** Cat6 runs cannot be split into junctions. */
    @Override
    public JunctionWireEndpoint split(int segmentIndex, int segmentPoint) {
        return null;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if(hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        var stack = player.getItemInHand(hand);
        if(Cat6CableItem.isCat6(stack)) {
            // Continue the run from one of its free ends.
            if(level().isClientSide)
                return InteractionResult.SUCCESS;
            return Cat6Placement.attach(this, player, stack);
        }
        if(stack.is(ModdedTags.Item.WIRE_CUTTERS.tag) || stack.is(ModdedTags.Item.BAD_WIRE_CUTTERS.tag)) {
            // Power Grid would cut out a segment and respawn electrical wire; take the whole run instead.
            if(!level().isClientSide)
                kill();
            return InteractionResult.SUCCESS;
        }
        if(IWire.isWire(level(), stack.getItem())) {
            if(level().isClientSide)
                player.displayClientMessage(Lang.translate("message.connection_incorrect_wire_type").style(ChatFormatting.RED).component(), true);
            return InteractionResult.FAIL;
        }
        return super.interact(player, hand);
    }

    // --- ICat6Cable ---

    @Override
    public BaseWireEntity asWireEntity() {
        return this;
    }

    @Override
    public void jackLost(BlockPos jackPos) {
        // Assembly or disassembly: the old jack goes but the cable's ends already point at the new one.
        if(isRemoved() || level().isClientSide || sublevelMove)
            return;
        // Drops the segment touching that jack and keeps the rest of the run.
        if(ICat6Cable.endOn(endpoint2, jackPos, -1))
            endpointRemoved(endpoint2);
        else if(ICat6Cable.endOn(endpoint1, jackPos, -1))
            endpointRemoved(endpoint1);
    }

    @Override
    public BodyRide ride() {
        return ride;
    }

    /** Assembly or disassembly moved this run's endpoints (Power Grid) and the entity (Sable): the ride lets go and finds the body again. */
    @Override
    public void sublevelMove(org.patryk3211.powergrid.electricity.wire.IWireEndpoint a, org.patryk3211.powergrid.electricity.wire.IWireEndpoint b) {
        super.sublevelMove(a, b);
        ride.reset(this);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        ride.save(nbt);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        ride.load(nbt);
    }

    @Override
    public void onEntityDataPacket(CompoundTag tag) {
        super.onEntityDataPacket(tag);
        ride.load(tag);
    }
}
