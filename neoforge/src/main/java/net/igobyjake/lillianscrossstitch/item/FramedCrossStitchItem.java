package net.igobyjake.lillianscrossstitch.item;

import java.util.function.Consumer;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.block.FramedCrossStitchBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** A framed cross stitch: place it on the side or the top of a block, or use it in the air to change how it is framed. */
public class FramedCrossStitchItem extends BlockItem {
    public FramedCrossStitchItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    // Only reached when no block was clicked (clicking a block places the piece).
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.getItemInHand(hand).has(ModComponents.PATTERN.get())) return InteractionResult.PASS;
        if (level.isClientSide()) {
            CrossStitchItem.openDisplayScreen.accept(hand, this.getBlock() instanceof FramedCrossStitchBlock block && block.isRound());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        PatternTooltip.add(stack, lines);
    }
}
