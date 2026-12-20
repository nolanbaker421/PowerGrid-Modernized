package com.nolanbaker.pgmodernized.client;

import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlock;
import com.nolanbaker.pgmodernized.device.controls.ControlsCabinetBlockEntity;
import com.nolanbaker.pgmodernized.device.controls.PanelDevice;
import com.nolanbaker.pgmodernized.device.controls.StationBlock;
import com.nolanbaker.pgmodernized.device.controls.StationBlockEntity;
import com.nolanbaker.pgmodernized.network.packets.DeviceValuePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Hold-and-drag on the door devices that are continuous or have positions: a dial, slider or knob
 * follows the crosshair across the door while the use key is held, a selector or rotary switch
 * steps through its positions, and a quick click still nudges by one step as it always did. The
 * scroll wheel over such a device, with an empty hand, steps it too. Game bus, client only.
 * <p>
 * The block's use handler starts a drag on the client and does nothing on the server; everything
 * the server learns comes as a {@link DeviceValuePayload}.
 */
public final class DeviceDrag {
    /** Door pixels of travel for the whole 0 to 100 range, and per position of a switch. */
    private static final double SPAN = 8, POSITION_STEP = 1.5;
    /** A press let go within this many ticks, without moving, is a click. */
    private static final int CLICK_TICKS = 5;

    private static boolean active;
    private static BlockPos pos;
    private static int cell, positions, startValue, lastSent;
    private static PanelDevice device;
    private static Direction facing;
    private static double startX, startY;
    private static int held;
    private static boolean moved;

    private DeviceDrag() {}

    /** Whether a drag is under way: the door's other clicks keep out of its way. */
    public static boolean active() {
        return active;
    }

    /**
     * The client's use on a draggable device. {@code pos} is the block entity's (a cabinet's head),
     * {@code hit} where the crosshair landed, {@code positions} the count for a switch.
     */
    public static void begin(BlockPos pos, BlockHitResult hit, Direction facing, int cell, PanelDevice device, int value, int positions) {
        if(active)
            return;   // the use key repeats every few ticks while held, wherever the crosshair has got to
        var p = northFrame(facing, hit);
        DeviceDrag.pos = pos;
        DeviceDrag.cell = cell;
        DeviceDrag.device = device;
        DeviceDrag.facing = facing;
        DeviceDrag.positions = Math.max(2, positions);
        startValue = value;
        lastSent = value;
        startX = p.x;
        startY = p.y;
        held = 0;
        moved = false;
        active = true;
    }

    /** The hit in 16ths of the block's north frame: +x is the viewer's left, y up. */
    private static Vec3 northFrame(Direction facing, BlockHitResult hit) {
        var at = hit.getBlockPos();
        var local = hit.getLocation().subtract(at.getX(), at.getY(), at.getZ());
        var level = Minecraft.getInstance().level;
        if(level != null && level.getBlockState(at).getBlock() instanceof ControlsCabinetBlock block)
            return block.doorFrame(level.getBlockState(at), local);   // a desk's slope: along the slope counts as up
        double lx = local.x, lz = local.z, nx;
        switch(facing) {
            case SOUTH -> nx = 1 - lx;
            case EAST -> nx = lz;
            case WEST -> nx = 1 - lz;
            default -> nx = lx;
        }
        return new Vec3(nx * 16, local.y * 16, 0);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if(!active)
            return;
        var mc = Minecraft.getInstance();
        if(mc.player == null || mc.level == null || mc.screen != null) {
            active = false;
            return;
        }
        if(!mc.options.keyUse.isDown()) {
            if(!moved && held < CLICK_TICKS)
                PacketDistributor.sendToServer(new DeviceValuePayload(pos, cell, DeviceValuePayload.STEP, 1));
            active = false;
            return;
        }
        ++held;
        if(!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS)
            return;
        if(hit.getBlockPos().distSqr(pos) > 9)
            return;
        var p = northFrame(facing, hit);
        double dx = startX - p.x;   // the viewer's right is -x
        double dy = p.y - startY;
        if(Math.abs(dx) + Math.abs(dy) > 0.2)
            moved = true;
        int value;
        if(device == PanelDevice.SLIDER)
            value = (int) Math.round(startValue + dy / SPAN * 100);
        else if(device.isContinuous())
            value = (int) Math.round(startValue + dx / SPAN * 100);
        else
            value = startValue + (int) Math.round(dx / POSITION_STEP);
        value = device.isContinuous() ? Math.max(0, Math.min(100, value)) : Math.max(0, Math.min(positions - 1, value));
        if(value != lastSent) {
            lastSent = value;
            PacketDistributor.sendToServer(new DeviceValuePayload(pos, cell, DeviceValuePayload.SET, value));
        }
    }

    /** The scroll wheel over a draggable device with an empty hand steps it; the hotbar keeps the wheel otherwise. */
    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        var mc = Minecraft.getInstance();
        if(mc.player == null || mc.level == null || mc.screen != null || !mc.player.getMainHandItem().isEmpty() || mc.player.isShiftKeyDown())
            return;
        if(!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS)
            return;
        double delta = event.getScrollDeltaY();
        if(delta == 0)
            return;
        var level = mc.level;
        var state = level.getBlockState(hit.getBlockPos());
        BlockPos target = null;
        int cell = -1;
        if(state.getBlock() instanceof StationBlock && hit.getDirection() == StationBlock.facing(state)) {
            var at = hit.getBlockPos();
            cell = StationBlock.cellAt(state, hit.getLocation().subtract(at.getX(), at.getY(), at.getZ()));
            if(cell >= 0 && level.getBlockEntity(at) instanceof StationBlockEntity station && station.device(cell) != null && station.device(cell).isDraggable())
                target = at;
        } else {
            var head = state.getBlock() instanceof ControlsCabinetBlock ? hit.getBlockPos()
                    : com.nolanbaker.pgmodernized.device.controls.ControlsExtensionBlock.headPos(level, hit.getBlockPos());
            if(head != null && level.getBlockEntity(head) instanceof ControlsCabinetBlockEntity cabinet && cabinet.coverClosed()) {
                cell = ControlsCabinetBlock.cellOf(cabinet, level.getBlockState(head), head, hit);
                if(cell >= 0 && cabinet.device(cell) != null && cabinet.device(cell).isDraggable())
                    target = head;
            }
        }
        if(target == null)
            return;
        PacketDistributor.sendToServer(new DeviceValuePayload(target, cell, DeviceValuePayload.STEP, delta > 0 ? 1 : -1));
        event.setCanceled(true);
    }
}
