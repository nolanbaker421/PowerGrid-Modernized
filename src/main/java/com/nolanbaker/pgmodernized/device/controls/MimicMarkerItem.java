package com.nolanbaker.pgmodernized.device.controls;

import com.nolanbaker.pgmodernized.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/**
 * Lays out a cabinet door (or a control desk): click a device to pick it up and click where it
 * goes; click two empty spots to draw a mimic line between them in the marker's colour; sneak-click
 * a line to rub it out, or to drop whatever was picked up. Right-click in the air to change colour.
 */
public class MimicMarkerItem extends Item {
    public static final int[] COLORS = {0xF0F0F0, 0x202224, 0xE03030, 0x30E040, 0x3070F0, 0xF0B020, 0xF08030, 0x9A9EA4};
    public static final String[] COLOR_KEYS = {"white", "black", "red", "green", "blue", "yellow", "orange", "grey"};

    public MimicMarkerItem(Properties properties) {
        super(properties);
    }

    public static int colorIndex(ItemStack stack) {
        var tag = stack.get(ModDataComponents.MIMIC_MARKER.get());
        return tag == null ? 0 : Math.floorMod(tag.getInt("Color"), COLORS.length);
    }

    public static int color(ItemStack stack) {
        return COLORS[colorIndex(stack)];
    }

    private static void setColor(ItemStack stack, int index) {
        var tag = new CompoundTag();
        tag.putInt("Color", Math.floorMod(index, COLORS.length));
        stack.set(ModDataComponents.MIMIC_MARKER.get(), tag);
    }

    public static Component colorName(int index) {
        return Lang.builder().translate("mimic.color." + COLOR_KEYS[Math.floorMod(index, COLORS.length)]).component();
    }

    /** In the air: the next colour. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if(!level.isClientSide) {
            int next = colorIndex(stack) + 1;
            setColor(stack, next);
            player.displayClientMessage(Lang.builder().translate("message.mimic.color", colorName(next)).style(ChatFormatting.GRAY).component(), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** On a cabinet door: the layout work, described on the class. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var player = context.getPlayer();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        var headPos = state.getBlock() instanceof ControlsCabinetBlock ? pos : ControlsExtensionBlock.headPos(level, pos);
        if(headPos == null || player == null || !(level.getBlockEntity(headPos) instanceof ControlsCabinetBlockEntity cabinet))
            return InteractionResult.PASS;
        var headState = level.getBlockState(headPos);
        if(context.getClickedFace() != ControlsCabinetBlock.facing(headState) || !cabinet.coverClosed())
            return InteractionResult.PASS;
        var local = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        var p = ControlsCabinetBlock.toNorthFrame(headState, local);
        double x = p.x, y = p.y - 16 * (headPos.getY() - pos.getY());
        if(!level.isClientSide)
            cabinet.mimicClick(x, y, player.isShiftKeyDown(), colorIndex(context.getItemInHand()), player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Lang.builder().translate("mimic.tooltip.color", colorName(colorIndex(stack))).style(ChatFormatting.GRAY).component());
        tooltip.add(Lang.builder().translate("mimic.tooltip.use").style(ChatFormatting.DARK_GRAY).component());
    }
}
