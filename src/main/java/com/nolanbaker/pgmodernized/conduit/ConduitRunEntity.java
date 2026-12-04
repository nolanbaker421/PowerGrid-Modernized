package com.nolanbaker.pgmodernized.conduit;

import com.nolanbaker.pgmodernized.util.BodyRider;
import com.nolanbaker.pgmodernized.util.BodyRide;
import com.nolanbaker.pgmodernized.util.SubLevelStick;
import com.nolanbaker.pgmodernized.inspector.CopperScrap;
import net.minecraft.nbt.CompoundTag;
import com.nolanbaker.pgmodernized.registry.ModItems;
import com.nolanbaker.pgmodernized.conduit.splice.ISpliceHost;
import com.nolanbaker.pgmodernized.registry.ModEntities;
import com.nolanbaker.pgmodernized.util.ShockDamage;
import com.nolanbaker.pgmodernized.util.WireAcceptance;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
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
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.compat.sable.SableUtils;
import dev.ryanhcode.sable.companion.SableCompanion;
import com.nolanbaker.pgmodernized.util.BodySpace;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.IWire;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.JunctionWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.registry.WireRegistry;
import org.patryk3211.powergrid.equipment.multimeter.MultimeterItem;
import net.minecraft.network.chat.Component;
import org.patryk3211.powergrid.utility.BlockTrace;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.PlayerUtilities;

import java.util.ArrayList;
import java.util.List;

/**
 * An empty conduit run laid along block surfaces from one fitting hub to another, the raceway
 * counterpart of Power Grid's block wire. Path finding, segment geometry, rendering and pick-up are
 * inherited; it carries no current itself. Once both ends sit on hubs, right-clicking it with a
 * wire item pulls one {@link ConductorEntity} of that wire through it, up to the size's capacity.
 */
public class ConduitRunEntity extends BlockWireEntity implements BodyRider {
    private final BodyRide ride = new BodyRide();

    private static final int NIPPLE_CHECK = 20;
    /** Galvanized steel; Power Grid's colourable wires would otherwise start out black. */
    public static final int DEFAULT_COLOR = 0xA9ADB2;   // galvanized grey, with the boxes and panels
    /** Laid by a pull box to the panel above or below it; never picked up, never dropped. */
    private boolean nipple;
    private int nippleTimer;
    /** Two knockouts within a metre: drawn as one straight piece between them, an offset nipple, whatever its legs say. */
    private boolean direct;
    /** Laid through the blocks between its knockouts, inside a wall: drawn only for goggles, never bent, worked from its boxes. */
    private boolean concealed;
    /**
     * Straight tubes drawn from a point on one leg to a point on a later leg in place of the
     * corners between, set with the bender. The legs underneath stay as laid; this is drawing.
     */
    private static final net.minecraft.network.syncher.EntityDataAccessor<CompoundTag> DIAGONALS =
            net.minecraft.network.syncher.SynchedEntityData.defineId(ConduitRunEntity.class, net.minecraft.network.syncher.EntityDataSerializers.COMPOUND_TAG);

    /** A straight tube from {@code pxA} pixels along leg {@code legA} to {@code pxB} pixels along leg {@code legB}. */
    public record Diagonal(int legA, int pxA, int legB, int pxB) {}

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DIAGONALS, new CompoundTag());
    }

    /** The run's diagonals, first leg first. Works on both sides. */
    public List<Diagonal> diagonals() {
        var array = getEntityData().get(DIAGONALS).getIntArray("D");
        var out = new ArrayList<Diagonal>();
        for(int i = 0; i + 3 < array.length; i += 4)
            out.add(new Diagonal(array[i], array[i + 1], array[i + 2], array[i + 3]));
        return out;
    }

    public void setDiagonals(List<Diagonal> list) {
        var array = new int[list.size() * 4];
        for(int i = 0; i < list.size(); ++i) {
            var d = list.get(i);
            array[i * 4] = d.legA();
            array[i * 4 + 1] = d.pxA();
            array[i * 4 + 2] = d.legB();
            array[i * 4 + 3] = d.pxB();
        }
        var tag = new CompoundTag();
        tag.putIntArray("D", array);
        getEntityData().set(DIAGONALS, tag);
        bakeBoundingBoxes();
    }

    /** The diagonal that stands in for leg {@code leg}, drawn away from it; null for a leg drawn where it is. */
    @Nullable
    public Diagonal diagonalOver(int leg) {
        for(var d : diagonals())
            if(d.legA() < leg && leg < d.legB())
                return d;
        return null;
    }

    /** Pixels along the run from its start to {@code px} pixels along leg {@code leg}. */
    public int runPixels(int leg, int px) {
        int total = px;
        for(int k = 0; k < leg && k < segments.size(); ++k)
            total += segments.get(k).gridLength;
        return total;
    }

    @Override
    public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if(DIAGONALS.equals(key) && !segments.isEmpty())
            bakeBoundingBoxes();
    }

    /**
     * Along a diagonal the tube is drawn away from the legs it stands in for: those legs' boxes
     * become the diagonal's envelope, so the tube can be hit where it is seen. The boxes are kept
     * relative to the run, as Power Grid keeps them.
     */
    @Override
    public void bakeBoundingBoxes() {
        super.bakeBoundingBoxes();
        var diagonals = diagonals();
        if(diagonals.isEmpty() || boundingBoxes.size() < segments.size())
            return;
        var starts = new Vec3[segments.size() + 1];
        starts[0] = Vec3.ZERO;
        for(int i = 0; i < segments.size(); ++i)
            starts[i + 1] = starts[i].add(segments.get(i).vector());
        double h = size().tubeThickness() / 2 + 1 / 32.0;
        for(var d : diagonals) {
            if(d.legA() < 0 || d.legB() >= segments.size() || d.legA() >= d.legB())
                continue;
            var p = starts[d.legA()].add(Vec3.atLowerCornerOf(segments.get(d.legA()).direction.getNormal()).scale(d.pxA() / 16.0));
            var q = starts[d.legB()].add(Vec3.atLowerCornerOf(segments.get(d.legB()).direction.getNormal()).scale(d.pxB() / 16.0));
            var envelope = new AABB(p, q).inflate(h);
            for(int k = d.legA() + 1; k < d.legB(); ++k)
                boundingBoxes.set(k, envelope);
            if(d.legB() == d.legA() + 1)
                boundingBoxes.set(d.legA(), boundingBoxes.get(d.legA()).minmax(envelope));
        }
    }
    /**
     * On a body the legs are turned with it: the entity's box is the hull of them as the body
     * holds them, so the vanilla pick and the lookups around a knockout find the run where it is
     * seen. Asked by the entity's constructor before the ride exists.
     */
    @Override
    protected AABB makeBoundingBox() {
        if(ride == null || !ride.riding() || mainBoundingBox == null)
            return super.makeBoundingBox();
        return BodySpace.worldBox(this, mainBoundingBox);
    }

    /** Power Grid's pick casts its ray in the body's coordinates for an entity on a body: the boxes answer in that frame, from the run's origin there. */
    @Override
    public AABB getDeSabledBB() {
        return ride.riding() && mainBoundingBox != null ? mainBoundingBox.move(ride.origin()) : super.getDeSabledBB();
    }

    @Override
    public @Nullable Vec3 raycast(Vec3 from, Vec3 to) {
        if(!ride.riding())
            return super.raycast(from, to);
        var origin = ride.origin();
        var start = from.subtract(origin);
        var end = to.subtract(origin);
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
        return best;
    }

    public ConduitRunEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    public static ConduitRunEntity create(Level level, IWireEndpoint endpoint1, ItemStack item, List<Point> segments) {
        var entity = create(level, endpoint1.getExactPosition(level), item, segments);
        // A free start, a run begun on a strut, is only a position: Power Grid's free endpoint
        // will not own a wire entity, and the run is as open there as a flipped run is.
        if(!(endpoint1 instanceof org.patryk3211.powergrid.electricity.wire.ImaginaryWireEndpoint))
            entity.setEndpoint1(endpoint1);
        return entity;
    }

    /** A run from a point with no endpoint at its start. */
    public static ConduitRunEntity create(Level level, Vec3 start, ItemStack item, List<Point> segments) {
        var entity = new ConduitRunEntity(ModEntities.CONDUIT_RUN.get(), level);
        entity.setItem(item.getItem(), item.getCount());
        var line = com.nolanbaker.pgmodernized.device.hvac.LineSetItem.kindOf(item);
        entity.setColor(line != null ? line.color() : DEFAULT_COLOR);
        var pos = BlockTrace.alignPosition(start);
        entity.setPosRaw(pos.x, pos.y, pos.z);
        entity.segments.addAll(segments);
        entity.bakeBoundingBoxes();
        entity.setYRot(0);
        entity.setXRot(0);
        entity.setOldPosAndRot();
        entity.reapplyPosition();
        return entity;
    }

    /** A short 4" run between a pull box knockout and a panel knockout, laid by the box itself. */
    @Nullable
    public static ConduitRunEntity createNipple(Level level, BlockWireEndpoint a, BlockWireEndpoint b) {
        return createNipple(level, a, b, ConduitSize.HALF);
    }

    /** @param drawn the trade size the nipple is drawn as; it takes anything whatever it looks like */
    @Nullable
    public static ConduitRunEntity createNipple(Level level, BlockWireEndpoint a, BlockWireEndpoint b, ConduitSize drawn) {
        var start = IElectric.getTerminalPos(level, a.getPos(), a.getTerminal());
        var end = IElectric.getTerminalPos(level, b.getPos(), b.getTerminal());
        var path = manhattan(start, end);
        if(path.isEmpty())
            return null;
        var entity = new ConduitRunEntity(ModEntities.CONDUIT_RUN.get(), level);
        entity.nipple = true;
        entity.setItem(ModItems.CONDUIT.get(drawn).get(), 1);
        entity.setColor(DEFAULT_COLOR);
        entity.setPosRaw(start.x, start.y, start.z);
        entity.segments.addAll(path);
        entity.bakeBoundingBoxes();
        entity.setEndpoint1(a);
        entity.setEndpoint2(b);
        entity.setYRot(0);
        entity.setXRot(0);
        entity.setOldPosAndRot();
        entity.reapplyPosition();
        return entity;
    }

    public boolean isNipple() {
        return nipple;
    }

    /** Drawn as one straight piece from knockout to knockout. Works on both sides. */
    public boolean isDirect() {
        return direct;
    }

    public boolean isConcealed() {
        return concealed;
    }

    public void setConcealed(boolean concealed) {
        this.concealed = concealed;
    }

    public void setDirect(boolean direct) {
        this.direct = direct;
    }

    /** A nipple takes anything (it is a 4" fitting) but is drawn as the thinnest tube so it hides nothing. */
    public ConduitSize size() {
        if(nipple)
            return ConduitSize.FOUR;
        return getItem() instanceof ConduitItem conduit ? conduit.size() : ConduitSize.HALF;
    }

    /** A gang box set into a block and a fixture hung from that block; the box lays this one, leads and all. */
    private static boolean isBoxFixture(@Nullable net.minecraft.world.level.block.entity.BlockEntity box, @Nullable net.minecraft.world.level.block.entity.BlockEntity fixture) {
        if(!(box instanceof com.nolanbaker.pgmodernized.conduit.gang.GangBoxBlockEntity b) || !(fixture instanceof com.nolanbaker.pgmodernized.device.fixture.CustomFixtureBlockEntity f))
            return false;
        var state = f.getBlockState();
        return com.nolanbaker.pgmodernized.conduit.gang.GangBoxBlock.inset(b.getBlockState())
                && state.getBlock() instanceof com.nolanbaker.pgmodernized.device.fixture.CustomFixtureBlock
                && com.nolanbaker.pgmodernized.device.fixture.CustomFixtureBlock.support(state, f.getBlockPos()).equals(b.getBlockPos());
    }

    /** A chaseway sleeve end against another fitting (a chased block, a box, a fixture, a panel); the chaseway lays these. */
    private static boolean isChaseLink(@Nullable net.minecraft.world.level.block.entity.BlockEntity chaseway, @Nullable net.minecraft.world.level.block.entity.BlockEntity other, BlockWireEndpoint chasewayEnd) {
        if(!(chaseway instanceof ChasewayBlockEntity c) || !(other instanceof ISpliceHost))
            return false;
        int hub = ChasewayBlock.LAYOUT.hubAt(chasewayEnd.getTerminal());
        return hub >= 0 && c.hasSleeve(ChasewayBlock.slotOfHub(hub)) && c.getBlockPos().relative(ChasewayBlock.faceOfHub(hub)).equals(other.getBlockPos());
    }

    private static boolean isGutter(@Nullable net.minecraft.world.level.block.entity.BlockEntity be) {
        return be instanceof PullBoxBlockEntity || be instanceof com.nolanbaker.pgmodernized.conduit.trough.ITroughSection;
    }

    private static boolean isPanel(@Nullable net.minecraft.world.level.block.entity.BlockEntity be) {
        return be instanceof com.nolanbaker.pgmodernized.device.breaker.BreakerPanelBlockEntity
                || be instanceof com.nolanbaker.pgmodernized.device.breaker.PanelExtensionBlockEntity;
    }

    /** A nipple lives exactly as long as its gutter and panel stand next to each other. */
    @Override
    public void tick() {
        super.tick();
        ride.tick(this);
        if(!nipple || level().isClientSide || isRemoved() || ++nippleTimer < NIPPLE_CHECK)
            return;
        nippleTimer = 0;
        if(!(getEndpoint1() instanceof BlockWireEndpoint a) || !(getEndpoint2() instanceof BlockWireEndpoint b)) {
            kill();
            return;
        }
        if(!level().isLoaded(a.getPos()) || !level().isLoaded(b.getPos()))
            return;
        var beA = level().getBlockEntity(a.getPos());
        var beB = level().getBlockEntity(b.getPos());
        // A gutter (pull box or trough section) against a panel (head or extension), either way round,
        // or a fixture against the chaseway sleeve in the block it hangs from.
        boolean pair = (isGutter(beA) && isPanel(beB)) || (isGutter(beB) && isPanel(beA)) || isChaseLink(beA, beB, a) || isChaseLink(beB, beA, b)
                || isBoxFixture(beA, beB) || isBoxFixture(beB, beA);
        if(!pair || !a.getPos().closerThan(b.getPos(), 1.5))
            kill();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        ride.save(nbt);
        nbt.putBoolean("Nipple", nipple);
        nbt.putBoolean("Direct", direct);
        nbt.putBoolean("Concealed", concealed);
        nbt.putBoolean("Whipped", whipped);
        nbt.put("Diagonals", getEntityData().get(DIAGONALS).copy());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        ride.load(nbt);
        nipple = nbt.getBoolean("Nipple");
        direct = nbt.getBoolean("Direct");
        concealed = nbt.getBoolean("Concealed");
        whipped = nbt.getBoolean("Whipped");
        if(nbt.contains("Diagonals"))
            getEntityData().set(DIAGONALS, nbt.getCompound("Diagonals"));
        if(getColor() == 0)
            setColor(DEFAULT_COLOR); // laid before runs had a colour
    }

    // ------------------------------------------------------------------ no current of its own

    @Override
    public float current() {
        return 0;
    }

    @Override
    public float measuredCurrent() {
        return 0;
    }

    @Override
    public void makeWire() {}

    @Override
    public void dropWire() {}

    @Override
    public void unloaded() {}

    // ------------------------------------------------------------------ ends

    @Nullable
    private BlockWireEndpoint hub(@Nullable IWireEndpoint endpoint) {
        return endpoint instanceof BlockWireEndpoint block ? block : null;
    }

    /** Whether the run is closed with a hub on each end (the ends may still be unloaded). */
    public boolean isComplete() {
        return hub(getEndpoint1()) != null && hub(getEndpoint2()) != null;
    }

    /** Whether the run's two ends are on these two blocks, in either order. */
    public boolean endsAt(BlockPos a, BlockPos b) {
        var e1 = hub(getEndpoint1());
        var e2 = hub(getEndpoint2());
        if(e1 == null || e2 == null)
            return false;
        return (e1.getPos().equals(a) && e2.getPos().equals(b)) || (e1.getPos().equals(b) && e2.getPos().equals(a));
    }

    /** Where the legs end, in the run's own frame: the body's coordinates when it rides one. */
    private Vec3 endPosition() {
        return BodySpace.end(this);
    }

    // ------------------------------------------------------------------ pulled wires

    /** Every wire currently pulled through this run. Works on both sides. */
    public List<ConductorEntity> conductors() {
        var list = new ArrayList<ConductorEntity>();
        for(var conductor : level().getEntitiesOfClass(ConductorEntity.class, getBoundingBox().inflate(2))) {
            if(!conductor.isRemoved() && conductor.runId().equals(getUUID()))
                list.add(conductor);
        }
        return list;
    }

    @Nullable
    public ConductorEntity conductor(int slot) {
        for(var conductor : conductors()) {
            if(conductor.slot() == slot)
                return conductor;
        }
        return null;
    }

    /** Wires this run takes: its trade size's slots, and no more than either fitting has landings for. */
    public int capacity() {
        if(getItem() instanceof com.nolanbaker.pgmodernized.device.hvac.LineSetItem)
            return 0;   // refrigerant, not wire
        int cap = size().conductors();
        cap = Math.min(cap, landingsAt(getEndpoint1()));
        cap = Math.min(cap, landingsAt(getEndpoint2()));
        return Math.max(1, cap);
    }

    private int landingsAt(@Nullable IWireEndpoint endpoint) {
        if(!(endpoint instanceof BlockWireEndpoint end) || !(level().getBlockEntity(end.getPos()) instanceof ISpliceHost host))
            return Integer.MAX_VALUE;
        int hub = host.hubAt(end.getTerminal());
        return hub < 0 ? Integer.MAX_VALUE : host.landings(hub);
    }

    private int freeSlot() {
        var taken = new boolean[capacity()];
        for(var conductor : conductors()) {
            if(conductor.slot() >= 0 && conductor.slot() < taken.length)
                taken[conductor.slot()] = true;
        }
        for(int k = 0; k < taken.length; ++k) {
            if(!taken[k])
                return k;
        }
        return -1;
    }

    /** The two fittings a closed run joins, or null while either end is missing, unloaded or not a splice host. */
    @Nullable
    private Ends ends() {
        var level = level();
        var e1 = hub(getEndpoint1());
        var e2 = hub(getEndpoint2());
        if(e1 == null || e2 == null || !e1.isValid(level) || !e2.isValid(level))
            return null;
        if(!(level.getBlockEntity(e1.getPos()) instanceof ISpliceHost hostA) || !(level.getBlockEntity(e2.getPos()) instanceof ISpliceHost hostB))
            return null;
        int hubA = hostA.hubAt(e1.getTerminal());
        int hubB = hostB.hubAt(e2.getTerminal());
        if(hubA < 0 || hubB < 0)
            return null;
        return new Ends(e1, e2, hostA, hostB, hubA, hubB);
    }

    private record Ends(BlockWireEndpoint e1, BlockWireEndpoint e2, ISpliceHost hostA, ISpliceHost hostB, int hubA, int hubB) {}

    /** A conductor of that wire in that slot, routed through the run between the two fittings' landings. Server side. */
    @Nullable
    private ConductorEntity spawnConductor(Ends ends, int slot, ItemStack wire) {
        var level = level();
        int terminalA = ends.hostA().conductorTerminal(ends.hubA(), slot);
        int terminalB = ends.hostB().conductorTerminal(ends.hubB(), slot);
        var start = inMySpace(IElectric.getTerminalPos(level, ends.e1().getPos(), terminalA));
        var end = inMySpace(IElectric.getTerminalPos(level, ends.e2().getPos(), terminalB));
        var entity = ConductorEntity.create(level, this, slot, wire,
                new BlockWireEndpoint(ends.e1().getPos(), terminalA), new BlockWireEndpoint(ends.e2().getPos(), terminalB), start, conductorPath(start, end));
        SubLevelStick.stick(entity);
        return ((ServerLevel) level).tryAddFreshEntityWithPassengers(entity) ? entity : null;
    }

    /** Pull one conductor of the held wire through the run. Server side. */
    public InteractionResult pull(Player player, ItemStack stack) {
        var level = level();
        if(getItem() instanceof com.nolanbaker.pgmodernized.device.hvac.LineSetItem)
            return fail(player, "message.hvac.no_wire");
        var ends = ends();
        if(ends == null) {
            var e1 = hub(getEndpoint1());
            var e2 = hub(getEndpoint2());
            boolean open = e1 == null || e2 == null || !e1.isValid(level) || !e2.isValid(level);
            return fail(player, open ? "message.conduit.close_first" : "message.connection_failed");
        }

        var entry = WireRegistry.forItem(level, stack.getItem());
        if(entry == null || entry.cord() || !WireAcceptance.electrical(stack))
            return fail(player, "message.connection_incorrect_wire_type");
        int slot = freeSlot();
        if(slot < 0)
            return fail(player, "message.conduit.full");
        // Fill by the book: the conductors' area against the raceway's, 53/31/40% for 1/2/more.
        var pulled = conductors();
        double used = ConduitFill.used(level, pulled);
        double added = WireGauge.areaOf(level, stack.getItem());
        if(!ConduitFill.fits(size(), used, pulled.size(), added)) {
            player.displayClientMessage(Lang.builder().translate("message.conduit.fill", stack.getHoverName(), size().label(),
                    ConduitFill.percent(size(), used + added), ConduitFill.percentLimit(pulled.size() + 1)).style(ChatFormatting.RED).component(), true);
            return InteractionResult.FAIL;
        }
        int required = Math.max(1, (int) Math.ceil(getTotalLength() * entry.itemsPerMeter()));
        if(!PlayerUtilities.hasEnoughItems(player, stack, required))
            return fail(player, "message.connection_missing_items");

        if(spawnConductor(ends, slot, stack.copyWithCount(required)) == null)
            return fail(player, "message.connection_failed");
        if(!player.isCreative())
            PlayerUtilities.removeItems(player, stack, required);
        CopperScrap.roll(player, ends.e1().getPos());
        var visited = new java.util.HashSet<java.util.UUID>();
        int onward = followPull(player, stack, slot, visited);
        var message = Lang.builder().translate("message.conduit.pulled", slot + 1).add(Lang.builder().text(" ").add(ConductorColors.name(slot)));
        if(onward > 0)
            message.add(Lang.builder().text(" ").translate("message.conduit.pulled_through", onward));
        player.displayClientMessage(message.style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    /**
     * Pulls the same wire on, at the same slot, through every run a chaseway at either end hands it
     * to: the run on the far end of the sleeve, or of the sleeves crossing it. One pull does a whole
     * chase, nipples and all, and lands where the chase comes out. Returns how many runs it went on
     * through.
     */
    private int followPull(Player player, ItemStack stack, int slot, java.util.Set<java.util.UUID> visited) {
        visited.add(getUUID());
        int count = 0;
        for(var endpoint : new IWireEndpoint[] {getEndpoint1(), getEndpoint2()}) {
            var end = hub(endpoint);
            if(end == null || !(level().getBlockEntity(end.getPos()) instanceof ChasewayBlockEntity chaseway))
                continue;
            int hub = chaseway.hubAt(end.getTerminal());
            if(hub < 0)
                continue;
            for(int other : chaseway.joinedHubs(hub)) {
                var run = chaseway.hubRun(other);
                if(run == null || visited.contains(run.getUUID()))
                    continue;
                if(slot >= run.capacity() || run.conductor(slot) != null || !run.pullInto(player, stack, slot)) {
                    visited.add(run.getUUID());
                    continue;
                }
                count += 1 + run.followPull(player, stack, slot, visited);
            }
        }
        return count;
    }

    /** A conductor put in with no one paying for it: the leads a box pulls to a fixture hung from it. Server side; false when the slot is taken or the run is open. */
    public boolean pullFree(int slot, ItemStack wire, int colorIndex, String label) {
        var ends = ends();
        if(ends == null || slot < 0 || slot >= capacity() || conductor(slot) != null)
            return false;
        var entity = spawnConductor(ends, slot, wire);
        if(entity == null)
            return false;
        entity.setColorIndex(colorIndex);
        entity.setLabel(label);
        return true;
    }

    /** A pull into a given slot, quiet, for a run further along a chase; false when it cannot take the wire. */
    private boolean pullInto(Player player, ItemStack stack, int slot) {
        var ends = ends();
        if(ends == null)
            return false;
        var entry = WireRegistry.forItem(level(), stack.getItem());
        if(entry == null)
            return false;
        var pulled = conductors();
        if(!ConduitFill.fits(size(), ConduitFill.used(level(), pulled), pulled.size(), WireGauge.areaOf(level(), stack.getItem())))
            return false;
        int required = Math.max(1, (int) Math.ceil(getTotalLength() * entry.itemsPerMeter()));
        if(!PlayerUtilities.hasEnoughItems(player, stack, required))
            return false;
        if(spawnConductor(ends, slot, stack.copyWithCount(required)) == null)
            return false;
        if(!player.isCreative())
            PlayerUtilities.removeItems(player, stack, required);
        return true;
    }

    /** Takes the same slot's wire out of every run a chaseway joined this one to, as followPull put it in. */
    private void followPullOut(int slot, java.util.Set<java.util.UUID> visited) {
        visited.add(getUUID());
        for(var endpoint : new IWireEndpoint[] {getEndpoint1(), getEndpoint2()}) {
            var end = hub(endpoint);
            if(end == null || !(level().getBlockEntity(end.getPos()) instanceof ChasewayBlockEntity chaseway))
                continue;
            int hub = chaseway.hubAt(end.getTerminal());
            if(hub < 0)
                continue;
            for(int other : chaseway.joinedHubs(hub)) {
                var run = chaseway.hubRun(other);
                if(run == null || visited.contains(run.getUUID()))
                    continue;
                var conductor = run.conductor(slot);
                if(conductor == null) {
                    visited.add(run.getUUID());
                    continue;
                }
                conductor.kill();
                run.followPullOut(slot, visited);
            }
        }
    }

    /**
     * Puts a wire a bender kept back into a re-laid run: its old slot where that is free, the same
     * colour and label, topped up from the player's pockets when the new run is longer and the
     * surplus handed back when it is shorter. Server side; false when it cannot go in.
     */
    public boolean pullStored(Player player, int slot, ItemStack wire, int colorIndex, String label) {
        var ends = ends();
        if(ends == null)
            return false;
        var entry = WireRegistry.forItem(level(), wire.getItem());
        if(entry == null)
            return false;
        if(slot < 0 || slot >= capacity() || conductor(slot) != null)
            slot = freeSlot();
        if(slot < 0)
            return false;
        int required = Math.max(1, (int) Math.ceil(getTotalLength() * entry.itemsPerMeter()));
        int have = wire.getCount();
        if(have < required && !player.isCreative()) {
            if(!PlayerUtilities.hasEnoughItems(player, wire.getItem(), required - have))
                return false;
            PlayerUtilities.removeItems(player, wire.getItem(), required - have);
        } else if(have > required) {
            player.getInventory().placeItemBackInInventory(wire.copyWithCount(have - required));
        }
        var entity = spawnConductor(ends, slot, wire.copyWithCount(required));
        if(entity == null)
            return false;
        entity.setColorIndex(colorIndex);
        entity.setLabel(label);
        return true;
    }

    /** A leg hit by a look ray, and where, in the run's own frame: the body's coordinates on a body, as the bender works. */
    public record Hit(int index, Vec3 point) {}

    /** The leg under a look ray from {@code from} to {@code to} in the level's coordinates, nearest first, or null. Works on both sides. */
    @Nullable
    public Hit segmentAt(Vec3 from, Vec3 to) {
        // Power Grid keeps the legs' boxes relative to the run, in the run's own frame; the ray
        // comes in the level's coordinates, which on a body are not that frame.
        var origin = BodySpace.start(this);
        var start = BodySpace.local(this, from).subtract(origin);
        var end = BodySpace.local(this, to).subtract(origin);
        Hit best = null;
        double bestDistance = Double.MAX_VALUE;
        for(int i = 0; i < boundingBoxes.size() && i < segments.size(); ++i) {
            var clip = boundingBoxes.get(i).clip(start, end);
            if(clip.isEmpty())
                continue;
            double d = clip.get().distanceToSqr(start);
            if(d < bestDistance) {
                bestDistance = d;
                best = new Hit(i, clip.get().add(origin));
            }
        }
        return best;
    }

    /** The hitbox of leg {@code index} in the level's coordinates. */
    public AABB legBox(int index) {
        return boundingBoxes.get(index).move(position());
    }

    /**
     * New legs from the bender between the same two ends. Server side. The wires inside are not
     * touched here; the bender has them {@link ConductorEntity#follow} the run afterwards.
     */
    public void reshape(RunReshape.Result result) {
        direct = false;   // bent by hand: it follows its legs from now on
        setDiagonals(List.of());   // they named legs that are no more
        segments.clear();
        segments.addAll(result.points());
        var shift = result.startShift();
        if(!shift.equals(Vec3i.ZERO)) {
            var delta = new Vec3(shift.getX() / 16.0, shift.getY() / 16.0, shift.getZ() / 16.0);
            Vec3 p;
            if(ride.riding()) {
                // The shift is in the body's frame: the run's place on the body moves, and the entity goes where the body holds that.
                ride.shift(delta);
                p = BodySpace.world(this, ride.origin());
            } else {
                p = position().add(delta);
            }
            setPosRaw(p.x, p.y, p.z);
            setOldPosAndRot();
            reapplyPosition();
        }
        bakeBoundingBoxes();
        sendExtraData();
    }

    /** One chat line per slot: colour, wire and current. */
    public List<Component> contents() {
        var lines = new ArrayList<Component>();
        var size = size();
        var pulled = conductors();
        double used = ConduitFill.used(level(), pulled);
        int capacity = capacity();
        lines.add(Lang.builder().translate("gui.conduit.contents", size.label(), pulled.size(), capacity,
                ConduitFill.percent(size, used), ConduitFill.percentLimit(Math.max(1, pulled.size()))).style(ChatFormatting.GRAY).component());
        for(int k = 0; k < capacity; ++k) {
            ConductorEntity conductor = null;
            for(var c : pulled) {
                if(c.slot() == k)
                    conductor = c;
            }
            if(conductor == null) {
                lines.add(Lang.builder().translate("gui.conduit.slot_empty", k + 1).style(ChatFormatting.DARK_GRAY).component());
            } else {
                var line = Lang.builder().text("  " + (k + 1) + " ").add(ConductorColors.name(conductor.colorIndex())).text(": ")
                        .add(Lang.builder().add(conductor.getItem().getDescription()).style(ChatFormatting.WHITE))
                        .text(String.format(" (%s), %.1f A", WireGauge.of(level(), conductor.getItem()).label(), conductor.measuredCurrent()));
                // An empty builder cannot be added: the label piece only goes in when there is one.
                if(!conductor.label().isEmpty())
                    line.add(Lang.builder().text(" \"" + conductor.label() + "\"").style(ChatFormatting.YELLOW));
                lines.add(line.style(ChatFormatting.GRAY).component());
            }
        }
        return lines;
    }

    private InteractionResult inspect(Player player) {
        if(getItem() instanceof com.nolanbaker.pgmodernized.device.hvac.LineSetItem line) {
            player.displayClientMessage(Lang.builder().add(line.kind().title().copy()).style(ChatFormatting.GRAY).component(), false);
            return InteractionResult.SUCCESS;
        }
        for(var line : contents())
            player.displayClientMessage(line, false);
        return InteractionResult.SUCCESS;
    }

    /** Highest current in any pulled wire, for shocking the careless. */
    public float maxAmps() {
        float max = 0;
        for(var conductor : conductors())
            max = Math.max(max, Math.abs(conductor.measuredCurrent()));
        return max;
    }

    /** Pull the most recently pulled conductor back out, returning its wire. Server side. */
    public InteractionResult pullOut(Player player) {
        ConductorEntity last = null;
        for(var conductor : conductors()) {
            if(last == null || conductor.slot() > last.slot())
                last = conductor;
        }
        if(last == null)
            return fail(player, "message.conduit.empty");
        ShockDamage.shockAmps(player, Math.abs(last.measuredCurrent()));
        last.kill();
        followPullOut(last.slot(), new java.util.HashSet<>());
        player.displayClientMessage(Lang.builder().translate("message.conduit.pulled_out", last.slot() + 1).style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult fail(Player player, String key) {
        player.displayClientMessage(Lang.translate(key).style(ChatFormatting.RED).component(), true);
        return InteractionResult.FAIL;
    }

    /** The route a pulled wire takes from its first terminal to its second: into the run, along it, and out. */
    /**
     * A point in this run's own coordinates. A whipped run may close on a knockout on another body,
     * whose terminal position is in that body's coordinates and would send the conductor's path
     * across the world: it is taken to where the body holds it now, then into this run's space.
     */
    public Vec3 inMySpace(Vec3 p) {
        if(SableUtils.sameSubLevel(level(), position(), p))
            return p;
        var world = SableCompanion.INSTANCE.projectOutOfSubLevel(level(), p);
        return BodySpace.local(this, world != null ? world : p);
    }

    protected List<Point> conductorPath(Vec3 start, Vec3 end) {
        var path = new ArrayList<Point>();
        // In the run's own frame: on a body the landings and the legs are in the body's coordinates, the entity's position is not.
        path.addAll(manhattan(start, BodySpace.start(this)));
        for(var segment : segments)
            path.add(new Point(segment.direction, segment.gridLength));
        path.addAll(manhattan(endPosition(), end));
        return path;
    }

    /** Axis-aligned segments from one point to the next; the conductor is invisible so the route only needs to be legal. */
    public static List<Point> manhattan(Vec3 from, Vec3 to) {
        var points = new ArrayList<Point>(3);
        float dx = (float) (to.x - from.x), dy = (float) (to.y - from.y), dz = (float) (to.z - from.z);
        if(Math.abs(dx) >= 1 / 32f)
            points.add(Point.x(dx));
        if(Math.abs(dy) >= 1 / 32f)
            points.add(Point.y(dy));
        if(Math.abs(dz) >= 1 / 32f)
            points.add(Point.z(dz));
        return points;
    }

    /**
     * An endpoint block is gone. Power Grid's block wire would shorten itself and stay as a stub to
     * build on, which for a conduit run is a ghost hitbox at the surviving device; the run comes down.
     */
    @Override
    public void endpointRemoved(IWireEndpoint endpoint) {
        // Assembly or disassembly: the old block goes but the run's ends already point at the new one.
        if(sublevelMove)
            return;
        kill();
    }

    /** Taking the conduit up drops the pulled wires too. */
    @Override
    public void kill() {
        if(!level().isClientSide) {
            for(var conductor : conductors())
                conductor.kill();
            if(whipped) {
                // The whip hanging from this run's end goes with it.
                for(var whip : level().getEntitiesOfClass(FlexConduitEntity.class, getBoundingBox().inflate(20), w -> w.whipRun() == this))
                    whip.kill();
            }
        }
        if(nipple) {
            discard(); // nothing to hand back: the box laid it
            return;
        }
        super.kill();
    }

    // ------------------------------------------------------------------ closed by a whip

    /**
     * Closed by a flexible whip hanging from its end to its last knockout: the legs stop short of
     * the knockout and stay as laid, the whip entity spans the rest, and the run's second endpoint
     * is the knockout, so wire pulls through run and whip as one.
     */
    private boolean whipped;

    public boolean isWhipped() {
        return whipped;
    }

    public void setWhipped(boolean whipped) {
        this.whipped = whipped;
    }

    // ------------------------------------------------------------------ interaction

    /** Same as Power Grid's flip, but the replacement stays a conduit run. */
    @Override
    public BlockWireEntity flip() {
        var entity = new ConduitRunEntity(ModEntities.CONDUIT_RUN.get(), level());
        entity.setItem(getItem(), getWireCount());
        entity.setEndpoint1(getEndpoint2());
        entity.setEndpoint2(getEndpoint1());
        entity.getEntityData().set(TEMPERATURE, getTemperature());
        entity.setColor(getColor());
        // The new run starts where this one ends, in this one's own frame: the body's coordinates on a body.
        var pos = BodySpace.end(this);
        for(var segment : segments) {
            if(segment.gridLength > 0)
                entity.segments.add(0, new Point(segment.direction.getOpposite(), segment.gridLength));
        }
        entity.setPosRaw(pos.x, pos.y, pos.z);
        entity.bakeBoundingBoxes();
        // The diagonals, read from the other end.
        var flipped = new ArrayList<Diagonal>();
        int n = segments.size();
        for(var d : diagonals()) {
            if(d.legA() >= n || d.legB() >= n)
                continue;
            flipped.add(0, new Diagonal(n - 1 - d.legB(), segments.get(d.legB()).gridLength - d.pxB(), n - 1 - d.legA(), segments.get(d.legA()).gridLength - d.pxA()));
        }
        entity.setDiagonals(flipped);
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

    /** Runs cannot be split into junctions; use a fitting. */
    @Override
    public JunctionWireEndpoint split(int segmentIndex, int segmentPoint) {
        return null;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if(hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        var stack = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        if(stack.getItem() instanceof ConduitBenderItem) {
            if(client)
                return InteractionResult.SUCCESS;
            return player.isShiftKeyDown() ? ConduitBenderItem.sneakTap(this, player, stack) : ConduitBenderItem.tap(this, player, stack);
        }
        if(stack.getItem() instanceof ConduitItem)
            return client ? InteractionResult.SUCCESS : nipple ? fail(player, "message.conduit.no_tee") : concealed ? fail(player, "message.conduit.concealed") : ConduitPlacement.attach(this, player, stack);
        if(stack.is(ModdedTags.Item.WIRE_CUTTERS.tag) || stack.is(ModdedTags.Item.BAD_WIRE_CUTTERS.tag)) {
            if(client)
                return InteractionResult.SUCCESS;
            if(!player.isShiftKeyDown())
                return pullOut(player);
            if(nipple)
                return fail(player, "message.conduit.nipple");
            // Sneaking takes the whole run. Power Grid would cut out a segment and respawn
            // electrical wire; the run goes as one piece instead.
            ShockDamage.shockAmps(player, maxAmps());
            kill();
            return InteractionResult.SUCCESS;
        }
        if(IWire.isWire(level(), stack.getItem()))
            return client ? InteractionResult.SUCCESS : pull(player, stack);
        if(stack.isEmpty() || stack.getItem() instanceof MultimeterItem)
            return client ? InteractionResult.SUCCESS : inspect(player);
        if(stack.is(ItemTags.SAND))
            return client ? InteractionResult.SUCCESS : sandblast(player, stack);
        return super.interact(player, hand);
    }

    /**
     * Sand on a painted run blasts the paint off, back to galvanized grey. Dye goes on through
     * Power Grid's own interaction, and no dye is the mod's grey, so this is the only way back.
     * One sand per run outside creative. Server side.
     */
    private InteractionResult sandblast(Player player, ItemStack sand) {
        if((getColor() & 0xFFFFFF) == DEFAULT_COLOR)
            return fail(player, "message.conduit.bare");
        setColor(DEFAULT_COLOR);
        sendExtraData();
        if(!player.getAbilities().instabuild)
            sand.shrink(1);
        level().playSound(null, blockPosition(), SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 1.0f, 0.8f);
        player.displayClientMessage(Lang.translate("message.conduit.sandblasted").style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.SUCCESS;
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
    public void onEntityDataPacket(CompoundTag tag) {
        super.onEntityDataPacket(tag);
        ride.load(tag);
    }
}
