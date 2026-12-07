package com.nolanbaker.pgmodernized.conduit;

import com.nolanbaker.pgmodernized.bus.BusLinks;
import com.nolanbaker.pgmodernized.bus.IBusLinkHost;
import com.nolanbaker.pgmodernized.conduit.splice.DeviceSpliceHost;
import com.nolanbaker.pgmodernized.conduit.splice.IDeviceSpliceHost;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity;
import org.patryk3211.powergrid.electricity.deviceconnector.BridgeElectricBehaviour;
import org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector;
import org.patryk3211.powergrid.electricity.febridge.IFEBridgeHandler;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

import static com.nolanbaker.pgmodernized.conduit.ConduitTerminalBlock.LINE;
import static com.nolanbaker.pgmodernized.conduit.ConduitTerminalBlock.NEUTRAL;

/**
 * One knockout, line and neutral inside, and the block behind to feed. Whenever the set of wires
 * pulled through the run changes, the first two are spliced to line and neutral in that order,
 * leaving every splice the player made alone. Every second the box looks at what it is mounted
 * on: a Power Grid device that takes a connector gets hidden bus bars from line and neutral to its
 * first two terminals, the way Power Grid's Device Connector joins them; a Forge Energy machine
 * gets the Device Connector's converter, a load between line and neutral whose watts become FE
 * pushed into the machine every tick; anything else gets nothing and the converter stays open.
 */
public class ConduitTerminalBlockEntity extends ElectricBlockEntity implements IDeviceSpliceHost, IHaveGoggleInformation, IBusLinkHost {
    /** The converter when nothing takes FE: as good as open. */
    private static final float OPEN = 1_000_000f;
    public static final int NOTHING = 0, DEVICE = 1, FE = 2;

    private DeviceSpliceHost deviceHubs;
    private int landedKey = -1;
    /** Set on loading a save without the key: adopt the run as landed instead of landing it again. */
    private boolean adoptLanded;

    // No initialisers: buildCircuit runs from the superclass constructor.
    private ElectricWire converter;

    /** Power Grid's FE bridge for the block behind, while one takes energy. */
    @Nullable
    private IFEBridgeHandler fe;
    /** The bridge's buffer as saved, handed to the next bridge made. */
    private long feBuffer;
    private int mode, syncedMode = -1;
    private long feRate, syncedRate;

    public ConduitTerminalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(20);
    }

    @Override
    public DeviceSpliceHost deviceHubs() {
        if(deviceHubs == null)
            deviceHubs = new DeviceSpliceHost(this, ConduitTerminalBlock.LAYOUT);
        return deviceHubs;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        deviceHubs().buildCircuit(builder);
        converter = builder.connect(OPEN, builder.terminalNode(LINE), builder.terminalNode(NEUTRAL));
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Override
    public ConduitSize maxConduit() {
        return ConduitSize.ONE;
    }

    /** What the box feeds right now: {@link #NOTHING}, {@link #DEVICE} or {@link #FE}. Synced. */
    public int mode() {
        return mode;
    }

    public long feRate() {
        return feRate;
    }

    private Direction facing() {
        return getBlockState().getValue(DirectionalElectricBlock.FACING);
    }

    /** The block the box is mounted on. */
    public BlockPos behind() {
        return worldPosition.relative(facing());
    }

    /** Whether a connector-taking Power Grid device sits behind the box and offers it that face. */
    private boolean takesConnector(BlockPos behind, Direction facing) {
        if(level == null)
            return false;
        var state = level.getBlockState(behind);
        return state.getBlock() instanceof IAcceptConnector acceptor && acceptor.canConnect(level, behind, state, facing.getOpposite())
                && level.getBlockEntity(behind) instanceof IElectricEntity;
    }

    /**
     * Looks at the block behind and feeds it the way it takes power: bus bars to a Power Grid
     * device, the FE bridge to a Forge Energy block, nothing otherwise. Server side; called every
     * lazy tick and whenever a neighbour changes.
     */
    public void refreshTarget() {
        if(level == null || level.isClientSide)
            return;
        var facing = facing();
        var behind = worldPosition.relative(facing);
        if(takesConnector(behind, facing)) {
            BusLinks.ensure(level, worldPosition, LINE, behind, 0);
            BusLinks.ensure(level, worldPosition, NEUTRAL, behind, 1);
            dropBridge();
            mode = DEVICE;
        } else {
            var handler = BridgeElectricBehaviour.makeFEHandler(this);
            if(handler == null)
                dropBridge();
            else if(fe == null) {
                fe = handler;
                fe.setAmount(feBuffer);
            }
            mode = fe != null ? FE : NOTHING;
        }
        if(mode != syncedMode || feRate != syncedRate) {
            syncedMode = mode;
            syncedRate = feRate;
            sendData();
        }
    }

    private void dropBridge() {
        if(fe != null) {
            feBuffer = fe.getAmount();
            fe = null;
        }
        feRate = 0;
    }

    /** A bus bar from line or neutral stays while the same device is behind and still takes a connector. */
    @Override
    public boolean busLinkValid(int terminal, BlockPos other, int otherTerminal) {
        if(level == null)
            return true;
        var facing = facing();
        return other.equals(worldPosition.relative(facing)) && takesConnector(other, facing)
                && ((terminal == LINE && otherTerminal == 0) || (terminal == NEUTRAL && otherTerminal == 1));
    }

    @Override
    public void tick() {
        super.tick();
        if(level == null || level.isClientSide || converter == null)
            return;
        if(fe != null) {
            // The Device Connector's cycle: bank the converter's watts, push FE into the machine, then set the converter by how full the buffer is.
            fe.charge(converter);
            feRate = fe.moveEnergy();
            fe.manageWire(converter);
        } else if(converter.getResistance() != OPEN) {
            converter.setResistance(OPEN);
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(level == null || level.isClientSide)
            return;
        deviceHubs().lazyTick();
        var run = hubRun(0);
        int key = 0;
        if(run != null) {
            for(var conductor : run.conductors())
                key |= 1 << conductor.slot();
        }
        if(key != landedKey) {
            // A world saved before the key was kept lands nothing on its first look: the splices it has are the player's.
            boolean adopt = adoptLanded;
            adoptLanded = false;
            landedKey = key;
            if(key != 0 && !adopt)
                splices().landNew(0);
        }
        refreshTarget();
    }

    // ---- persistence ----

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        deviceHubs().write(tag, registries, clientPacket);
        tag.putInt("LandedKey", landedKey);
        tag.putInt("FeedMode", mode);
        tag.putLong("FeRate", feRate);
        if(!clientPacket)
            tag.putLong("FeBuffer", fe != null ? fe.getAmount() : feBuffer);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        deviceHubs().write(tag, registries, false);
        tag.putInt("LandedKey", landedKey);
        tag.putLong("FeBuffer", fe != null ? fe.getAmount() : feBuffer);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        deviceHubs().read(tag, registries, clientPacket);
        if(tag.contains("LandedKey"))
            landedKey = tag.getInt("LandedKey");
        else
            adoptLanded = !splices().list().isEmpty();
        mode = tag.getInt("FeedMode");
        feRate = tag.getLong("FeRate");
        if(tag.contains("FeBuffer")) {
            feBuffer = tag.getLong("FeBuffer");
            if(fe != null)
                fe.setAmount(feBuffer);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        Lang.builder().translate("gui.conduit_terminal.title").style(ChatFormatting.GRAY).forGoggles(tooltip);
        if(level != null) {
            var name = level.getBlockState(behind()).getBlock().getName();
            var line = switch(mode) {
                case DEVICE -> Lang.builder().translate("gui.conduit_terminal.feeds_device", name).style(ChatFormatting.GREEN);
                case FE -> Lang.builder().translate("gui.conduit_terminal.feeds_fe", feRate, name).style(ChatFormatting.AQUA);
                default -> Lang.builder().translate("gui.conduit_terminal.feeds_nothing").style(ChatFormatting.DARK_GRAY);
            };
            line.forGoggles(tooltip, 1);
        }
        deviceHubs().addGoggleLines(tooltip, isPlayerSneaking);
        return true;
    }
}
