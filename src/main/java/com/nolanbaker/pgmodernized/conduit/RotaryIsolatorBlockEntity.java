package com.nolanbaker.pgmodernized.conduit;

import com.nolanbaker.pgmodernized.conduit.splice.ISpliceHost;
import com.nolanbaker.pgmodernized.conduit.splice.SplicePoint;
import com.nolanbaker.pgmodernized.conduit.splice.SpliceSupport;
import com.nolanbaker.pgmodernized.registry.ModItems;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Lang;

import java.util.ArrayList;
import java.util.List;

import static com.nolanbaker.pgmodernized.conduit.RotaryIsolatorBlock.*;

/**
 * Four poles thrown together by one knob. The isolator closes line to load at ON; the changeover
 * closes source 1 or source 2 to the load at positions 1 and 2 and neither at OFF between them.
 */
public class RotaryIsolatorBlockEntity extends ElectricBlockEntity implements ISpliceHost, IHaveGoggleInformation {
    // No initialisers: buildCircuit runs from the superclass constructor first.
    private SpliceSupport splices;
    private List<SplicePoint> points;
    /** Per source group, a contact per pole to the load. */
    private SwitchedWire[][] contacts;
    private int position;
    private boolean locked, positionRead;

    public RotaryIsolatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(20);
    }

    public Kind kind() {
        return getBlockState().getBlock() instanceof RotaryIsolatorBlock block ? block.kind() : Kind.ISOLATOR;
    }

    @Override
    public SpliceSupport splices() {
        if(splices == null)
            splices = new SpliceSupport(this);
        return splices;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        var kind = kind();
        if(!positionRead) {
            position = kind.off();
            positionRead = true;
        }
        builder.setTerminalCount(kind.terminalCount());
        splices().buildCircuit(builder);
        int sources = kind.lugGroups - 1;
        contacts = new SwitchedWire[sources][POLES];
        for(int g = 0; g < sources; ++g)
            for(int k = 0; k < POLES; ++k)
                contacts[g][k] = builder.connectSwitch(resistance("contact"), builder.terminalNode(g * POLES + k), builder.terminalNode(kind.loadBase() + k), closed(g));
    }

    /** Whether source group g feeds the load at the knob's position: the isolator's one source at ON, the changeover's first at 1 and second at 2. */
    private boolean closed(int g) {
        return kind() == Kind.ISOLATOR ? position == 1 : position == (g == 0 ? 0 : 2);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    private void setContacts() {
        if(contacts == null)
            return;
        for(int g = 0; g < contacts.length; ++g)
            for(var contact : contacts[g])
                if(contact != null)
                    contact.setState(closed(g));
    }

    public int position() {
        return position;
    }

    public boolean isOff() {
        return position == kind().off();
    }

    public boolean isLocked() {
        return locked;
    }

    private void message(Player player, Component text) {
        player.displayClientMessage(text, true);
    }

    private void syncState() {
        if(level == null)
            return;
        var state = getBlockState();
        if(state.getBlock() instanceof RotaryIsolatorBlock)
            level.setBlock(worldPosition, state.setValue(POSITION, position).setValue(LOCKED, locked), Block.UPDATE_ALL);
        setChanged();
        sendData();
    }

    /** Server side: turns the knob one position clockwise, round again past the end, unless it is locked out. */
    public void turn(Player player) {
        if(locked) {
            message(player, Lang.builder().translate("message.disconnect.locked").style(ChatFormatting.RED).component());
            return;
        }
        position = (position + 1) % kind().positions;
        setContacts();
        if(level != null)
            level.playSound(null, worldPosition, isOff() ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, isOff() ? 0.6f : 0.7f);
        syncState();
    }

    /** A lockout hasp goes on at OFF only; the item is used up until the lock comes off. */
    public boolean lock(Player player, ItemStack stack) {
        if(locked) {
            message(player, Lang.builder().translate("message.disconnect.already_locked").style(ChatFormatting.RED).component());
            return false;
        }
        if(!isOff()) {
            message(player, Lang.builder().translate("message.disconnect.lock_open").style(ChatFormatting.RED).component());
            return false;
        }
        if(level == null || level.isClientSide)
            return true;
        locked = true;
        if(!player.isCreative())
            stack.shrink(1);
        level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6f, 1.0f);
        message(player, Lang.builder().translate("message.disconnect.locked_on").style(ChatFormatting.GRAY).component());
        syncState();
        return true;
    }

    /** Server side: takes the lock off and hands it back. */
    public void unlock(Player player) {
        if(!locked || level == null)
            return;
        locked = false;
        var hasp = ModItems.BREAKER_LOCK.asStack();
        if(!player.isCreative() && !player.getInventory().add(hasp))
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, hasp);
        level.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.6f, 1.0f);
        message(player, Lang.builder().translate("message.disconnect.unlocked").style(ChatFormatting.GRAY).component());
        syncState();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(level != null && !level.isClientSide)
            splices().prune();
    }

    // ---- splice host ----

    @Override
    public List<SplicePoint> points() {
        if(points == null) {
            var kind = kind();
            var list = new ArrayList<SplicePoint>();
            for(int g = 0; g < kind.lugGroups; ++g)
                for(int k = 0; k < POLES; ++k)
                    list.add(new SplicePoint(g * POLES + k, lugName(kind, g, k), lugColor(k)));
            points = List.copyOf(list);
        }
        return points;
    }

    @Override
    public boolean isPoint(int terminal) {
        return terminal >= 0 && terminal < kind().hubBase();
    }

    @Override
    public ConduitSize maxConduit() {
        return ConduitSize.TWO;
    }

    @Override
    public int hubCount() {
        return kind().hubs;
    }

    @Override
    public Component hubName(int hub) {
        return RotaryIsolatorBlock.hubName(hub);
    }

    @Override
    public int hubTerminal(int hub) {
        return kind().hubBase() + hub;
    }

    @Override
    public int hubAt(int terminal) {
        var kind = kind();
        return terminal >= kind.hubBase() && terminal < kind.conductorBase() ? terminal - kind.hubBase() : -1;
    }

    @Override
    public int conductorTerminal(int hub, int conductor) {
        return kind().conductorBase() + hub * ConductorColors.COUNT + conductor;
    }

    @Override
    public int hubOf(int terminal) {
        var kind = kind();
        return terminal >= kind.conductorBase() && terminal < kind.terminalCount() ? (terminal - kind.conductorBase()) / ConductorColors.COUNT : -1;
    }

    @Override
    public int conductorOf(int terminal) {
        return (terminal - kind().conductorBase()) % ConductorColors.COUNT;
    }

    @Override
    public @Nullable ConduitRunEntity hubRun(int hub) {
        return hub < 0 || hub >= kind().hubs ? null : SpliceSupport.runAt(this, hubTerminal(hub));
    }

    // ---- persistence ----

    private void writeState(CompoundTag tag) {
        splices().write(tag);
        tag.putInt("Position", position);
        tag.putBoolean("Locked", locked);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        writeState(tag);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        writeState(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        splices().read(tag);
        if(tag.contains("Position"))
            position = Math.max(0, Math.min(kind().positions - 1, tag.getInt("Position")));
        positionRead = true;
        locked = tag.getBoolean("Locked");
        setContacts();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        var kind = kind();
        Lang.builder().translate(kind == Kind.ISOLATOR ? "gui.rotary.isolator" : "gui.rotary.changeover").style(ChatFormatting.GRAY).forGoggles(tooltip);
        String key = kind == Kind.ISOLATOR ? (position == 1 ? "gui.rotary.on" : "gui.rotary.off")
                : position == 0 ? "gui.rotary.source1" : position == 2 ? "gui.rotary.source2" : "gui.rotary.off";
        Lang.builder().translate(key).style(isOff() ? ChatFormatting.RED : ChatFormatting.GREEN).forGoggles(tooltip, 1);
        if(locked)
            Lang.builder().translate("gui.disconnect.locked").style(ChatFormatting.RED).forGoggles(tooltip, 1);
        splices().addGoggleLines(tooltip, isPlayerSneaking);
        return true;
    }
}
