package com.nolanbaker.pgmodernized.conduit.cord;

import com.nolanbaker.pgmodernized.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import org.patryk3211.powergrid.collections.ModdedDataComponents;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.WireConnection;
import org.patryk3211.powergrid.electricity.wire.powercord.CordItem;
import org.patryk3211.powergrid.electricity.wire.powercord.ICordEndpoint;
import org.patryk3211.powergrid.electricity.wire.registry.WireRegistry;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/**
 * A NEMA cord. Into a receptacle or a machine it works as Power Grid's cord does: click one end,
 * then the other. Clicked on the ground it lays a <b>Cord End</b> there, the cord's own receptacle
 * on the floor, and runs to it when a plug is already pending: an extension cord, lying where it
 * was thrown, that the next cord plugs into.
 */
public class NemaCordItem extends CordItem {
    private final Nema nema;

    public NemaCordItem(Properties properties, Nema nema) {
        super(properties, (level, a, b, stack, resistance) -> NemaCordEntity.create(level, a, b, stack));
        this.nema = nema;
    }

    public Nema nema() {
        return nema;
    }

    /** The plug on a held cord, or null for Power Grid's copper cord. */
    public static Nema plugOf(ItemStack stack) {
        return stack.getItem() instanceof NemaCordItem cord ? cord.nema : null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var player = context.getPlayer();
        if(player == null || IElectric.getAt(level, pos) != null)
            return super.useOn(context);
        // Plain ground: a cord end goes down on the face clicked, and a pending plug runs to it.
        var at = pos.relative(context.getClickedFace());
        var below = at.below();
        if(!level.getBlockState(at).canBeReplaced() || !level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP))
            return super.useOn(context);
        if(level.isClientSide)
            return InteractionResult.SUCCESS;
        var state = ModBlocks.CORD_END.getDefaultState()
                .setValue(CordEndBlock.NEMA, nema)
                .setValue(CordEndBlock.HORIZONTAL_FACING, player.getDirection());
        level.setBlock(at, state, Block.UPDATE_ALL);
        level.playSound(null, at, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.5f, 1.3f);
        var stack = context.getItemInHand();
        var pending = stack.getOrDefault(ModdedDataComponents.CONNECTION_DATA.get(), WireConnection.EMPTY);
        if(pending.endpoint() instanceof ICordEndpoint first)
            connect(level, player, stack, first, CordEndBlock.endpointAt(at, state));
        else
            player.displayClientMessage(Lang.translate("message.nema.end_laid").style(ChatFormatting.GRAY).component(), true);
        return InteractionResult.CONSUME;
    }

    /**
     * The pending plug to the end just laid, as Power Grid's second click would do it: the cord's
     * length in items, taken from the stack outside creative, the entity spawned, the pending
     * plug cleared. Server side.
     */
    private void connect(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player, ItemStack stack, ICordEndpoint first, ICordEndpoint second) {
        var entry = WireRegistry.forItem(level, stack.getItem());
        if(entry == null || !first.isValid(level)) {
            stack.remove(ModdedDataComponents.CONNECTION_DATA.get());
            player.displayClientMessage(Lang.translate("message.connection_failed").style(ChatFormatting.RED).component(), true);
            return;
        }
        double distance = first.getExactPosition(level).distanceTo(second.getExactPosition(level));
        if(distance > entry.maximumLength()) {
            player.displayClientMessage(Lang.translate("message.connection_too_long").style(ChatFormatting.RED).component(), true);
            return;
        }
        int items = Math.max(1, (int) Math.ceil(distance * entry.itemsPerMeter()));
        if(!player.isCreative() && stack.getCount() < items) {
            player.displayClientMessage(Lang.translate("message.connection_missing_items").style(ChatFormatting.RED).component(), true);
            return;
        }
        var cord = NemaCordEntity.create(level, first, second, stack.copyWithCount(items));
        if(!((net.minecraft.server.level.ServerLevel) level).tryAddFreshEntityWithPassengers(cord)) {
            player.displayClientMessage(Lang.translate("message.connection_failed").style(ChatFormatting.RED).component(), true);
            return;
        }
        if(!player.isCreative())
            stack.shrink(items);
        if(!stack.isEmpty())
            stack.remove(ModdedDataComponents.CONNECTION_DATA.get());
        player.displayClientMessage(Lang.translate("message.nema.end_connected").style(ChatFormatting.GRAY).component(), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Lang.builder().translate("nema.tooltip", nema.label, nema.amps, nema.poles).style(ChatFormatting.GRAY).component());
    }
}
