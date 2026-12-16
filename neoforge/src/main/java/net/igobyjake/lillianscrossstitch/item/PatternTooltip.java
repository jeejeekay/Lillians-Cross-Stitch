package net.igobyjake.lillianscrossstitch.item;

import java.util.function.Consumer;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.pattern.DisplaySettings;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The grey lines under a hoop, cross stitch or framed piece: its title and how much is stitched. */
public final class PatternTooltip {
    private PatternTooltip() {}

    public static void add(ItemStack stack, Consumer<Component> lines) {
        StitchPattern pattern = stack.get(ModComponents.PATTERN.get());
        if (pattern == null) return;
        if (!pattern.title().isEmpty()) {
            lines.accept(Component.literal(pattern.title()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        if (pattern.isBlank()) {
            lines.accept(Component.translatable("tooltip.lillianscrossstitch.blank").withStyle(ChatFormatting.GRAY));
        } else {
            lines.accept(Component.translatable("tooltip.lillianscrossstitch.stitches", pattern.stitchCount(), pattern.colorCount()).withStyle(ChatFormatting.GRAY));
            if (pattern.lineCount() > 0) {
                lines.accept(Component.translatable("tooltip.lillianscrossstitch.lines", pattern.lineCount()).withStyle(ChatFormatting.GRAY));
            }
        }
        DisplaySettings display = stack.get(ModComponents.DISPLAY.get());
        if (display != null && display.scale() != 0) {
            lines.accept(Component.translatable("tooltip.lillianscrossstitch.size", Math.round(display.stitchesPerBlock())).withStyle(ChatFormatting.GRAY));
        }
    }
}
