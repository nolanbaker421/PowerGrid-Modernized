package com.nolanbaker.pgmodernized.device.controls;

import com.nolanbaker.pgmodernized.compat.sta.StaCompat;
import com.nolanbaker.pgmodernized.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/** What clips onto the cabinet's DIN rail. */
public enum ControlModule {
    /** Makes the control bus live from the cabinet's line and neutral; nothing works without one. */
    POWER_SUPPLY("power_supply_module", 0),
    /** Eight inputs the panel's buttons and switches are wired to. */
    DIGITAL_IN("digital_in_module", 8),
    /** Eight outputs the panel's lights are wired to, set by the computer. */
    DIGITAL_OUT("digital_out_module", 8),
    /** Two dry contacts on the cabinet's terminals, closed by the computer. */
    RELAY("relay_module", 2),
    /** Runs one drive found over the cabinet's Cat6 from Start, Stop, Reverse and a speed dial; no computer needed. */
    VFD("vfd_control_module", 4),
    /** Runs a ladder program over everything in the cabinet and on its internal network, and opens the external port. */
    PLC("plc_module", 0),
    /** Four analog inputs: a terminal's volts against neutral, or a dial's percent. */
    ANALOG_IN("analog_in_module", 4),
    /** Four analog values set by the PLC or a computer, shown on displays wired to them. */
    ANALOG_OUT("analog_out_module", 4),
    /** A coil closed by its rung, one to four power poles on the slot's terminals, an overload relay under it if fitted. */
    CONTACTOR("contactor", 0),
    /** A coil closed by its rung with two NO and two NC dry contacts on the slot's terminals. */
    CONTROL_RELAY("control_relay", 0),
    /** On delay, off delay, interval or flasher on its rung, with a NO and an NC contact. */
    TIMER_RELAY("timer_relay", 0),
    /** Watches Line against Neutral, or three phases on its sense terminals, and closes a contact while they are right. */
    VOLTAGE_MONITOR("voltage_monitor", 0),
    /** A drive on the rail, two slots wide: lines in on its first slot's top terminals, the motor out on the bottom ones, run from Start, Stop, Reverse and a speed dial like the VFD module. */
    DRIVE("drive_module", 4),
    /** Watches one switchgear breaker over the network for overcurrent, undervoltage or reverse power and fires its trip coil. */
    PROTECTIVE_RELAY("protective_relay", 0),
    /** Reads the physics body the cabinet rides, attitude, heading, place and speeds, as the SHIP tags. */
    SHIP_INSTRUMENT("ship_instrument_module", 0),
    /** Reads the Create: Split the Atom plant block it was linked to as the RX tags, and drops a reactor's rods on command. */
    REACTOR_INSTRUMENT("reactor_instrument_module", 0);

    /** The VFD module's channels. */
    public static final int VFD_START = 0, VFD_STOP = 1, VFD_REVERSE = 2, VFD_SPEED = 3;

    private final String id;
    private final int channels;

    ControlModule(String id, int channels) {
        this.id = id;
        this.channels = channels;
    }

    public String id() {
        return id;
    }

    public int channels() {
        return channels;
    }

    /** Lower-case key the computers see. */
    public String key() {
        return name().toLowerCase();
    }

    /** Rail slots the module takes, side by side on one rail. */
    public int width() {
        return this == DRIVE ? 2 : 1;
    }

    /** Runs a drive from Start, Stop, Reverse and Speed: the VFD module over the Cat6, or the drive module on the rail. */
    public boolean commandsDrive() {
        return this == VFD || this == DRIVE;
    }

    /** A device with a coil its rung closes: a contactor, a control relay or a timer relay. */
    public boolean hasRung() {
        return this == CONTACTOR || this == CONTROL_RELAY || this == TIMER_RELAY;
    }

    /** A relay-panel device: one that works with no computer and no PLC. */
    public boolean isRelayDevice() {
        return hasRung() || this == VOLTAGE_MONITOR;
    }

    /** The letters its tags start with: K3 is the contactor in slot 3. */
    public String prefix() {
        return switch(this) {
            case CONTACTOR -> "K";
            case CONTROL_RELAY -> "CR";
            case TIMER_RELAY -> "TR";
            case VOLTAGE_MONITOR -> "VM";
            case PROTECTIVE_RELAY -> "PR";
            case REACTOR_INSTRUMENT -> "RX";
            default -> "";
        };
    }

    /** Talks to a PLC over the bus wire: has IN and OUT terminals, and once any bus wire is spliced a PLC runs it only when chained to it. */
    public boolean onBus() {
        return switch(this) {
            case DIGITAL_IN, DIGITAL_OUT, RELAY, VFD, DRIVE, ANALOG_IN, ANALOG_OUT, PLC, SHIP_INSTRUMENT, REACTOR_INSTRUMENT -> true;
            default -> false;
        };
    }

    public static ControlModule fromOrdinal(int ordinal) {
        var values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
    }

    /**
     * The item for a module. A Reactor Instrument Module item is linked by a sneak-click on a
     * Split the Atom plant block, and carries that block's position into the cabinet and back
     * out when the module is removed.
     */
    public static class ModuleItem extends Item {
        private final ControlModule module;

        public ModuleItem(Properties properties, ControlModule module) {
            super(properties);
            this.module = module;
        }

        public ControlModule module() {
            return module;
        }

        public static ControlModule of(ItemStack stack) {
            return stack.getItem() instanceof ModuleItem item ? item.module : null;
        }

        /** The plant block a Reactor Instrument Module item was linked to, or null. */
        @Nullable
        public static BlockPos linkOf(ItemStack stack) {
            var tag = stack.get(ModDataComponents.MODULE_LINK.get());
            return tag == null || !tag.contains("X") ? null : new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
        }

        public static void setLink(ItemStack stack, @Nullable BlockPos pos) {
            if(pos == null) {
                stack.remove(ModDataComponents.MODULE_LINK.get());
                return;
            }
            var tag = new CompoundTag();
            tag.putInt("X", pos.getX());
            tag.putInt("Y", pos.getY());
            tag.putInt("Z", pos.getZ());
            stack.set(ModDataComponents.MODULE_LINK.get(), tag);
        }

        /** Sneaking with a Reactor Instrument Module on a plant block links the item to it. */
        @Override
        public InteractionResult useOn(UseOnContext context) {
            var player = context.getPlayer();
            if(module != REACTOR_INSTRUMENT || player == null || !player.isShiftKeyDown())
                return super.useOn(context);
            var level = context.getLevel();
            var pos = context.getClickedPos();
            if(!StaCompat.LOADED) {
                if(!level.isClientSide)
                    player.displayClientMessage(Lang.builder().translate("message.controls.needs_sta").style(ChatFormatting.RED).component(), true);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if(!StaCompat.measurable(level, pos))
                return super.useOn(context);
            if(!level.isClientSide) {
                setLink(context.getItemInHand(), pos);
                player.displayClientMessage(Lang.builder().translate("message.controls.module_linked", level.getBlockState(pos).getBlock().getName(), pos.toShortString())
                        .style(ChatFormatting.GRAY).component(), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            if(module != REACTOR_INSTRUMENT)
                return;
            var link = linkOf(stack);
            if(link == null)
                tooltip.add(Lang.builder().translate("controls.module.unlinked").style(ChatFormatting.DARK_GRAY).component());
            else
                tooltip.add(Lang.builder().translate("controls.module.linked", link.toShortString()).style(ChatFormatting.GRAY).component());
        }
    }
}
