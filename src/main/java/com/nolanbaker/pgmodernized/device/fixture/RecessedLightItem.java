package com.nolanbaker.pgmodernized.device.fixture;

import com.nolanbaker.pgmodernized.conduit.ChasewayItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/**
 * A recessed light as an item. It is only ever set into a block: click the face of a plain solid
 * block, a ceiling, a soffit, a wall, and that block becomes the light, trim flush on the face
 * you clicked, still looking, sounding and dropping like the block it was. No sneaking needed.
 */
public class RecessedLightItem extends BlockItem {
    public RecessedLightItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var wall = level.getBlockState(pos);
        if(player == null)
            return InteractionResult.PASS;
        if(!ChasewayItem.chaseable(level, pos, wall)) {
            player.displayClientMessage(Lang.translate("message.recessed.needs_block").style(ChatFormatting.RED).component(), true);
            return InteractionResult.FAIL;
        }
        var placed = getBlock().getStateForPlacement(new BlockPlaceContext(context));
        if(placed == null)
            return InteractionResult.FAIL;
        if(player.isShiftKeyDown())   // not the half turn Power Grid's placement gives a sneaking player
            placed = placed.setValue(Rotation4ElectricBlock.ROTATION, (placed.getValue(Rotation4ElectricBlock.ROTATION) + 2) % 4);
        if(level.isClientSide)
            return InteractionResult.SUCCESS;
        level.setBlock(pos, placed, Block.UPDATE_ALL);
        if(level.getBlockEntity(pos) instanceof RecessedLightBlockEntity be)
            be.setMaterial(wall);
        var sound = wall.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8f);
        if(!player.isCreative())
            context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Lang.builder().translate("recessed.tooltip").style(ChatFormatting.GRAY).component());
    }
}
