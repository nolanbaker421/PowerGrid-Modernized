package com.nolanbaker.pgmodernized.conduit.gang;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.entity.Entity;
import com.nolanbaker.pgmodernized.client.ClientHooks;
import com.nolanbaker.pgmodernized.conduit.ConduitItem;
import com.nolanbaker.pgmodernized.conduit.ConduitPlacement;
import com.nolanbaker.pgmodernized.registry.ModBlockEntities;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.CordEntity;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.utility.Lang;

import java.util.HashMap;
import java.util.Map;

/**
 * A device box of one to four gangs on the end of conduit runs. Each gang takes a device item: a
 * switch, a 3-way, a 4-way, a push button, a receptacle or a blank. Nothing lands by itself; the
 * splice screen (sneak-click an empty gang or the plate) wires the run's conductors to the devices'
 * points. Mounted like the conduit switch: on any face, turned with a wrench. A power cord plugs
 * into any receptacle gang and lands on that gang's line and neutral: each gang is its own cord
 * endpoint, so a box of receptacles takes a cord in every one. A weatherproof cover item goes
 * over a fitted receptacle or switch; sneaking takes the cover off before the device. A padlock
 * on a cover puts that gang out of use for everyone: no switching, no cord in or out, nothing
 * taken off, its splices kept, and the box not wrenched, picked up or broken, until a key takes
 * the lock off.
 */
public class GangBoxBlock extends Rotation4ElectricBlock implements IBE<GangBoxBlockEntity>, IAcceptCord, com.nolanbaker.pgmodernized.conduit.InsetBlock {
    /** The gang of the first receptacle, 1 to 4, or 0 with none: where a power cord plugs in. Kept by the block entity. */
    public static final IntegerProperty SOCKET = IntegerProperty.create("socket", 0, GangLayout.MAX_GANGS);
    /** Set into a wall block: the block is the wall, the box inside it, the plate flush on the face. The wall is kept by the block entity. */
    public static final BooleanProperty INSET = BooleanProperty.create("inset");
    private final int gangs;

    public GangBoxBlock(Properties properties, int gangs) {
        super(properties);
        this.gangs = gangs;
        setTerminalCollection(com.nolanbaker.pgmodernized.util.Rotation4Frame.collection(this,
                state -> GangLayout.terminals(gangs, inset(state)), state -> GangLayout.shape(gangs, inset(state)), state -> inset(state) ? 1 : 0));
        registerDefaultState(defaultBlockState().setValue(SOCKET, 0).setValue(INSET, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SOCKET, INSET);
    }

    public static boolean inset(BlockState state) {
        return state.hasProperty(INSET) && state.getValue(INSET);
    }

    @Override
    public boolean isInset(BlockState state) {
        return inset(state);
    }

    // ---- wearing the wall it is set into ----

    /** The wall an inset box replaced, or null for one on a surface. */
    @Nullable
    public static BlockState material(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof GangBoxBlockEntity be ? be.material() : null;
    }

    @Override
    public BlockState getAppearance(BlockState state, BlockAndTintGetter level, BlockPos pos, Direction side, @Nullable BlockState queryState, @Nullable BlockPos queryPos) {
        var material = material(level, pos);
        return material != null ? material : state;
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        var material = material(level, pos);
        return material != null ? material.getSoundType(level, pos, entity) : super.getSoundType(state, level, pos, entity);
    }

    /** An inset box is a wall block to light: nothing shines through it. */
    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return inset(state) ? level.getMaxLightLevel() : super.getLightBlock(state, level, pos);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return !inset(state) && super.propagatesSkylightDown(state, level, pos);
    }

    /** Broken, an inset box gives the wall back as well as itself. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if(!level.isClientSide && !player.isCreative() && level.getBlockEntity(pos) instanceof GangBoxBlockEntity be && be.material() != null)
            popResource(level, pos, new ItemStack(be.material().getBlock()));
        return super.playerWillDestroy(level, pos, state, player);
    }

    public int gangs() {
        return gangs;
    }

    /** On a wall the default turn stands the box on end; a row of gangs runs across, so it is turned a quarter. Floors and ceilings keep the player's facing. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        if(state != null && state.getValue(FACING).getAxis().isHorizontal())
            state = state.setValue(ROTATION, (state.getValue(ROTATION) + 3) % 4);   // devices upright, the first gang on the viewer's left
        return state;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return false;
    }

    /** No terminal is ever reported as clickable: wires go through the conduit. The knockouts are checked in onWire. */
    @Override
    public int terminalIndexAt(BlockState state, Vec3 pos) {
        return -1;
    }

    @Override
    public ITerminalPlacement terminalAt(BlockState state, Vec3 pos) {
        for(int h = 0; h < GangLayout.hubCount(gangs); ++h) {
            var hub = terminal(state, GangLayout.hubTerminal(h));
            if(hub != null && hub.check(pos))
                return hub;
        }
        return null;
    }

    /** The first receptacle's face is the cord's socket; the cord lands on terminals 0 and 1, which the entity wires to that receptacle. */
    @Override
    public boolean renderPlug() {
        return true;
    }

    /** A cord clicked on a receptacle gang: its own endpoint on that gang's line and neutral, three pixels off the plate. */
    @Override
    public @Nullable AutoCordEndpoint getEndpoint(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if(!(level.getBlockEntity(pos) instanceof GangBoxBlockEntity be))
            return null;
        int slot = slotAt(state, context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        var device = slot < 0 ? null : be.device(slot);
        if(device == null || !device.receptacle())
            return null;
        var plug = com.nolanbaker.pgmodernized.conduit.cord.NemaCordItem.plugOf(context.getItemInHand());
        if(!device.takesPlug(plug)) {
            var mine = device.nema();
            IElectric.sendMessage(context, Lang.builder().translate("message.nema.wrong_plug", mine != null ? mine.label : "5-15").style(ChatFormatting.RED).component());
            return null;
        }
        var lock = be.lock(slot);
        if(lock != null) {
            IElectric.sendMessage(context, lock.held());
            return null;
        }
        return cordEndpoint(pos, state, slot, device);
    }

    public AutoCordEndpoint cordEndpoint(BlockPos pos, BlockState state, int slot) {
        return cordEndpoint(pos, state, slot, GangDevice.RECEPTACLE);
    }

    /** The cord endpoint of a receptacle gang: on its first two points, and a NEMA 14's third, three pixels off the plate, plug pointing out. */
    public AutoCordEndpoint cordEndpoint(BlockPos pos, BlockState state, int slot, GangDevice device) {
        var face = GangLayout.slot(gangs, slot);
        var centre = GangFrame.toWorld(state, new Vec3((face.minX + face.maxX) / 32, GangLayout.PLATE_Y1 / 16, 0.5));
        var out = GangFrame.toWorld(state, new Vec3(0.5, 1, 0.5)).subtract(GangFrame.toWorld(state, new Vec3(0.5, 0, 0.5))).normalize();
        var placement = Vec3.atLowerCornerOf(pos).add(centre).add(out.scale(3 / 16.0));
        var facing = Direction.getNearest(out.x, out.y, out.z);
        // An auto endpoint's plug facing is the way the plug points out of its socket; Power Grid turns it round to draw.
        var nema = device.nema();
        if(nema == null)
            return new AutoCordEndpoint(pos, GangLayout.point(slot, 0), GangLayout.point(slot, 1), placement, facing);
        return new com.nolanbaker.pgmodernized.conduit.cord.NemaCordEndpoint(pos, GangLayout.point(slot, 0), GangLayout.point(slot, 1),
                nema.poles == 3 ? GangLayout.point(slot, 2) : -1, placement, facing);
    }

    /** The cord plugged into a receptacle gang, or null. The connections are the server's; the search of the cords nearby works on either side. */
    @Nullable
    public static CordEntity cordOn(GangBoxBlockEntity be, int slot, AutoCordEndpoint endpoint) {
        var behaviour = be.getBehaviour(ElectricBehaviour.TYPE);
        if(behaviour != null) {
            for(var entry : behaviour.getConnections().entrySet()) {
                if(entry.getKey().getTerminal() != GangLayout.point(slot, 0))
                    continue;
                for(var wire : entry.getValue()) {
                    if(wire instanceof CordEntity cord && !cord.isRemoved() && (endpoint.equals(cord.getEndpoint1()) || endpoint.equals(cord.getEndpoint2())))
                        return cord;
                }
            }
        }
        var level = be.getLevel();
        if(level == null)
            return null;
        for(var cord : level.getEntitiesOfClass(CordEntity.class, com.nolanbaker.pgmodernized.util.BodySpace.liveBox(level, be.getBlockPos(), 24))) {
            if(!cord.isRemoved() && (endpoint.equals(cord.getEndpoint1()) || endpoint.equals(cord.getEndpoint2())))
                return cord;
        }
        return null;
    }

    /** The plate of the receptacle gang under the cursor, for the cord's aim outline; nothing elsewhere. */
    @Override
    public @Nullable ITerminalPlacement cordTerminal(BlockState state, Level level, BlockHitResult hit) {
        var pos = hit.getBlockPos();
        if(!(level.getBlockEntity(pos) instanceof GangBoxBlockEntity be))
            return null;
        int slot = slotAt(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if(slot < 0 || be.device(slot) != GangDevice.RECEPTACLE)
            return null;
        var face = GangLayout.slot(gangs, slot);
        var raised = new net.minecraft.world.phys.AABB(face.minX, face.minY, face.minZ, face.maxX, face.maxY + 0.8, face.maxZ);
        return new TerminalBoundingBox(IDecoratedTerminal.SOCKET, GangFrame.worldBox(state, raised));
    }

    /** The gang under a block-local point on the plate, or -1 off the plate. */
    public int slotAt(BlockState state, Vec3 local) {
        var frame = GangFrame.toFrame(state, local).scale(16);
        if(frame.y < GangLayout.BODY_Y1 - 0.5 || frame.z < 5 || frame.z > 11)
            return -1;
        int slot = (int) Math.floor((frame.x - GangLayout.left(gangs)) / 4);
        return slot >= 0 && slot < gangs ? slot : -1;
    }

    private int hubClicked(BlockState state, UseOnContext context) {
        var pos = context.getClickedPos();
        var local = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        for(int h = 0; h < GangLayout.hubCount(gangs); ++h) {
            int t = GangLayout.hubTerminal(h);
            var hub = terminal(state, t);
            if(hub != null && hub.check(local))
                return t;
        }
        return conduitTerminalAt(state, level(context), pos, local);
    }

    private static Level level(UseOnContext context) {
        return context.getLevel();
    }

    /**
     * The knockout conduit clicked at a block-local point goes to when none was hit directly: on a
     * box set into a wall, whose knockouts are inside the block, the free knockout nearest the
     * click across the plate (the upper half of the plate for the one above, the lower for the one
     * below, left and right on a 3-gang), as a hub terminal, or -1. Hung boxes need the knockout itself.
     */
    public int conduitTerminalAt(BlockState state, Level level, BlockPos pos, Vec3 local) {
        if(!inset(state) || !(level.getBlockEntity(pos) instanceof GangBoxBlockEntity be))
            return -1;
        int best = hubNearest(state, local, h -> be.hubRun(h) == null);
        return best < 0 ? -1 : GangLayout.hubTerminal(best);
    }

    /**
     * The knockout nearest a block-local click across the plate, among those the test accepts, or
     * -1: how a box set into a wall tells which of its unseen knockouts a click on the plate means,
     * the upper half of the plate for the one above, the lower for the one below.
     */
    public int hubNearest(BlockState state, Vec3 local, java.util.function.IntPredicate accept) {
        var frame = GangFrame.toFrame(state, local).scale(16);
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for(int h = 0; h < GangLayout.hubCount(gangs); ++h) {
            if(!accept.test(h))
                continue;
            var centre = GangLayout.hub(gangs, h).getCenter();
            double distance = Math.hypot(frame.x - centre.x, frame.z - centre.z);
            if(distance < bestDistance) {
                bestDistance = distance;
                best = h;
            }
        }
        return best;
    }

    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        var pos = context.getClickedPos();
        boolean conduit = ConduitItem.isConduit(context.getItemInHand());
        if(inset(state) && !conduit && org.patryk3211.powergrid.electricity.wire.IWire.isWire(context.getLevel(), context.getItemInHand().getItem())) {
            // Wire on a box set into a wall pulls into the run on its knockout: the run itself is inside the wall. Before
            // the knockout check, since on an inset box every plate click resolves to a knockout, and a knockout takes
            // only conduit.
            if(context.getLevel().isClientSide)
                return InteractionResult.SUCCESS;
            if(context.getPlayer() == null || !(context.getLevel().getBlockEntity(pos) instanceof GangBoxBlockEntity be))
                return InteractionResult.FAIL;
            // The run whose knockout is nearest the click: the upper half of the plate for the one above, and so on.
            var local = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            int hub = hubNearest(state, local, h -> be.hubRun(h) != null && !be.hubRun(h).isNipple());
            if(hub >= 0)
                return be.hubRun(hub).pull(context.getPlayer(), context.getItemInHand());
            IElectric.sendMessage(context, Lang.builder().translate("message.gang.no_run").style(ChatFormatting.RED).component());
            return InteractionResult.FAIL;
        }
        int terminal = hubClicked(state, context);
        if(terminal >= 0) {
            if(!conduit) {
                IElectric.sendMessage(context, Lang.builder().translate("message.conduit.hub_only").style(ChatFormatting.RED).component());
                return InteractionResult.FAIL;
            }
            return ConduitPlacement.click(context, new BlockWireEndpoint(pos, terminal));
        }
        if(conduit) {
            var routed = ConduitPlacement.groundClick(context);
            return routed != InteractionResult.PASS ? routed : InteractionResult.PASS;
        }
        IElectric.sendMessage(context, Lang.builder().translate("message.gang.conduit_only").style(ChatFormatting.RED).component());
        return InteractionResult.FAIL;
    }

    /** A device item goes into the gang under the click, or the first empty one. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(stack.getItem() instanceof GangDeviceItem item) {
            if(!level.isClientSide && level.getBlockEntity(pos) instanceof GangBoxBlockEntity be) {
                int slot = slotAt(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
                be.install(slot, item.device(), player, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // The key takes the padlock off the gang under the click.
        if(stack.getItem() instanceof com.nolanbaker.pgmodernized.device.lock.KeyItem) {
            if(!level.isClientSide && level.getBlockEntity(pos) instanceof GangBoxBlockEntity be) {
                int slot = slotAt(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
                var lock = slot < 0 ? null : be.lock(be.owner(slot));
                if(lock == null)
                    player.displayClientMessage(Lang.translate("message.lock.no_lock").style(ChatFormatting.RED).component(), true);
                else
                    be.removeLock(slot, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // A padlock hangs on the cover in the gang under the click.
        if(stack.getItem() instanceof com.nolanbaker.pgmodernized.device.lock.LockItem item) {
            if(!level.isClientSide && level.getBlockEntity(pos) instanceof GangBoxBlockEntity be) {
                int slot = slotAt(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
                if(item.kind() != com.nolanbaker.pgmodernized.device.lock.LockKind.PADLOCK || slot < 0)
                    player.displayClientMessage(Lang.translate("message.lock." + item.kind().id() + "_fits").style(ChatFormatting.RED).component(), true);
                else
                    be.fitLock(slot, player, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // A weatherproof cover goes over the device in the gang under the click.
        if(stack.getItem() instanceof GangCoverItem item) {
            if(!level.isClientSide && level.getBlockEntity(pos) instanceof GangBoxBlockEntity be) {
                int slot = slotAt(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
                if(slot < 0)
                    player.displayClientMessage(Lang.translate("message.gang.cover_fits_" + item.cover().id()).style(ChatFormatting.RED).component(), true);
                else
                    be.fitCover(slot, item.cover(), player, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // A name tag names the fire alarm device in the gang under the click.
        if(com.nolanbaker.pgmodernized.util.Labels.isTag(stack) && level.getBlockEntity(pos) instanceof GangBoxBlockEntity be) {
            int slot = slotAt(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
            if(slot < 0 || be.fireKind(slot) == null)
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            if(!level.isClientSide)
                be.label(slot, player, stack);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    /**
     * Empty hand: a click flips the switch or presses the button in that gang, pulls a station by
     * its handle, and anywhere else, the box, an empty gang, a device with nothing to press, the
     * rest of a pull station, opens the splice editor as on a conduit box. Sneaking takes the
     * cover off a covered gang, else the device out, or opens the editor on an empty gang.
     */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        int slot = slotAt(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if(!(level.getBlockEntity(pos) instanceof GangBoxBlockEntity be))
            return InteractionResult.PASS;
        var lock = slot >= 0 ? be.lock(be.owner(slot)) : null;
        if(lock != null) {
            // A padlocked gang does nothing for anyone until its key takes the lock off.
            if(!level.isClientSide)
                player.displayClientMessage(lock.held(), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if(player.isShiftKeyDown()) {
            if(slot >= 0 && be.cover(slot) != null) {
                if(!level.isClientSide)
                    be.removeCover(slot, player);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if(slot >= 0 && be.device(slot) != null) {
                if(!level.isClientSide)
                    be.remove(slot, player);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if(level.isClientSide)
                ClientHooks.openSplices(pos);
            return InteractionResult.SUCCESS;
        }
        var device = slot >= 0 ? be.device(slot) : null;
        if(device == GangDevice.SPAN || device == GangDevice.ANNUNCIATOR) {
            // The display opens the panel's screen; Silence sits on the viewer's left under it, Reset on the right.
            int owner = be.owner(slot);
            var frame = GangFrame.toFrame(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ())).scale(16);
            double cx = GangLayout.slotCentreX(gangs, owner + 1);
            if(frame.z < 9.3) {
                if(level.isClientSide) {
                    var panel = be.annunciatorPanel(owner);
                    if(panel != null && be.annunciatorLinked(owner))
                        ClientHooks.openFireAlarm(panel, pos);
                    else
                        player.displayClientMessage(Lang.translate("message.gang.no_panel").style(ChatFormatting.RED).component(), true);
                }
                return InteractionResult.SUCCESS;
            }
            if(!level.isClientSide)
                be.annunciatorPress(owner, frame.x < cx, player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if(device != null && device.receptacle()) {
            // A cord in the receptacle comes out in the hand, as on a socket.
            if(level.isClientSide)
                return InteractionResult.SUCCESS;
            var endpoint = cordEndpoint(pos, state, slot, device);
            var cord = cordOn(be, slot, endpoint);
            if(cord == null)
                return InteractionResult.PASS;
            boolean second = endpoint.equals(cord.getEndpoint2()) && !endpoint.equals(cord.getEndpoint1());
            return cord.cordDetach(player, second) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if(device == GangDevice.PULL_STATION) {
            // The handle pulls; the rest of the station opens the editor, so the station can be wired.
            var frame = GangFrame.toFrame(state, hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ())).scale(16);
            double cx = GangLayout.slotCentreX(gangs, slot), hz = be.isOn(slot) ? 8.6 : 6.6;
            if(Math.abs(frame.x - cx) <= 1.4 && frame.z >= hz - 0.7 && frame.z <= hz + 1.5) {
                if(!level.isClientSide)
                    be.pull(slot, player);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            device = null;
        }
        if(device == null || !device.toggles()) {
            if(level.isClientSide)
                ClientHooks.openSplices(pos);
            return InteractionResult.SUCCESS;
        }
        if(!level.isClientSide)
            be.toggle(slot, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A padlocked box is not wrenched, picked up or broken by anyone. */
    private static boolean locked(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof GangBoxBlockEntity be && be.locked();
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        if(locked(context.getLevel(), context.getClickedPos())) {
            IElectric.sendMessage(context, Lang.translate("message.lock.box_locked").style(ChatFormatting.RED).component());
            return InteractionResult.FAIL;
        }
        var level = context.getLevel();
        var pos = context.getClickedPos();
        int slot = slotAt(state, context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if(level.getBlockEntity(pos) instanceof GangBoxBlockEntity be && slot >= 0 && be.device(slot) == GangDevice.THERMOSTAT) {
            if(!level.isClientSide && context.getPlayer() != null)
                be.adjustSetpoint(slot, -2, context.getPlayer());
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.onSneakWrenched(state, context);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        if(level.getBlockEntity(pos) instanceof GangBoxBlockEntity be && be.locked())
            return 0f;
        return super.getDestroyProgress(state, player, level, pos);
    }

    /** A wrench on a pulled station resets it, on a monitor module flips it between normally open and closed; anywhere else it turns the box. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if(locked(level, pos)) {
            IElectric.sendMessage(context, Lang.translate("message.lock.box_locked").style(ChatFormatting.RED).component());
            return InteractionResult.FAIL;
        }
        int slot = slotAt(state, context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if(level.getBlockEntity(pos) instanceof GangBoxBlockEntity be && slot >= 0 && be.device(slot) == GangDevice.THERMOSTAT) {
            // The wrench turns the setpoint up; sneaking with it turns it down.
            if(!level.isClientSide && context.getPlayer() != null)
                be.adjustSetpoint(slot, 2, context.getPlayer());
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if(level.getBlockEntity(pos) instanceof GangBoxBlockEntity be && slot >= 0 && be.device(slot) == GangDevice.MONITOR_MODULE) {
            if(!level.isClientSide && context.getPlayer() != null)
                be.toggleMonitorMode(slot, context.getPlayer());
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if(level.getBlockEntity(pos) instanceof GangBoxBlockEntity be && slot >= 0 && be.device(slot) == GangDevice.PULL_STATION && be.isOn(slot)) {
            if(!level.isClientSide && context.getPlayer() != null)
                be.resetPull(slot, context.getPlayer());
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.onWrenched(state, context);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if(!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof GangBoxBlockEntity be)
            be.dropDevices();
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public Class<GangBoxBlockEntity> getBlockEntityClass() {
        return GangBoxBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends GangBoxBlockEntity> getBlockEntityType() {
        return ModBlockEntities.GANG_BOX.get();
    }
}
