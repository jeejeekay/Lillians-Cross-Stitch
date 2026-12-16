package net.igobyjake.lillianscrossstitch.item;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A finished piece taken off the hoop: paper with a pattern on it, ready to be copied or framed. */
public class CrossStitchItem extends Item {
    /** Set by the client half of the mod: opens the "how should this be framed" screen. (hand, round frame?) */
    public static BiConsumer<InteractionHand, Boolean> openDisplayScreen = (hand, round) -> {};

    public CrossStitchItem(Item.Properties properties) {
        super(properties);
    }

    // Used in the air: choose the stitch size and where the frame sits.
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.getItemInHand(hand).has(ModComponents.PATTERN.get())) return InteractionResult.PASS;
        if (level.isClientSide()) openDisplayScreen.accept(hand, false);
        return InteractionResult.SUCCESS;
    }

    public static ItemStack create(StitchPattern pattern) {
        ItemStack stack = new ItemStack(ModItems.CROSS_STITCH.get());
        stack.set(ModComponents.PATTERN.get(), pattern);
        if (!pattern.title().isEmpty()) stack.set(DataComponents.ITEM_NAME, Component.literal(pattern.title()));
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        PatternTooltip.add(stack, lines);
    }
}
