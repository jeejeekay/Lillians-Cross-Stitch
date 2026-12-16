package net.igobyjake.lillianscrossstitch.item;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * An embroidery hoop. Using it opens the stitching screen. An empty hoop first takes one paper from
 * the player as its cloth; the work in progress is then kept on the hoop (the "pattern" component)
 * until it is taken off as a finished cross stitch.
 */
public class HoopItem extends Item {
    /** Set by the client half of the mod: opens the stitching screen. (hand, round hoop?) */
    public static BiConsumer<InteractionHand, Boolean> openScreen = (hand, round) -> {};

    private final boolean round;

    public HoopItem(Item.Properties properties, boolean round) {
        super(properties);
        this.round = round;
    }

    /** True for the classic round hoop, false for the square one. */
    public boolean isRound() {
        return round;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.has(ModComponents.PATTERN.get())) {
            boolean free = player.hasInfiniteMaterials();
            int paperSlot = free ? -1 : findPaper(player.getInventory());
            if (!free && paperSlot < 0) {
                if (level.isClientSide()) player.sendOverlayMessage(Component.translatable("message.lillianscrossstitch.need_paper"));
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide()) {
                if (!free) player.getInventory().removeItem(paperSlot, 1);
                stack.set(ModComponents.PATTERN.get(), StitchPattern.EMPTY);
            }
        }
        if (level.isClientSide()) openScreen.accept(hand, round);
        return InteractionResult.SUCCESS;
    }

    private static int findPaper(Inventory inventory) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(Items.PAPER)) return slot;
        }
        return -1;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        PatternTooltip.add(stack, lines);
    }
}
