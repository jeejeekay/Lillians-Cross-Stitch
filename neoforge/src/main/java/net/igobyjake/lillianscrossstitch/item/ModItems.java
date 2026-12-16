package net.igobyjake.lillianscrossstitch.item;

import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.igobyjake.lillianscrossstitch.block.ModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LilliansCrossStitch.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, LilliansCrossStitch.MOD_ID);

    /** The square "Minecraft" hoop. */
    public static final DeferredItem<HoopItem> HOOP = ITEMS.registerItem("hoop", properties -> new HoopItem(properties, false), properties -> properties.stacksTo(1));
    /** The classic round hoop. */
    public static final DeferredItem<HoopItem> CLASSIC_HOOP = ITEMS.registerItem("classic_hoop", properties -> new HoopItem(properties, true), properties -> properties.stacksTo(1));

    public static final DeferredItem<CrossStitchItem> CROSS_STITCH = ITEMS.registerItem("cross_stitch", CrossStitchItem::new);
    public static final DeferredItem<Item> SQUARE_FRAME = ITEMS.registerSimpleItem("square_frame");
    public static final DeferredItem<Item> ROUND_FRAME = ITEMS.registerSimpleItem("round_frame");

    public static final DeferredItem<FramedCrossStitchItem> SQUARE_FRAMED_CROSS_STITCH = ITEMS.registerItem("square_framed_cross_stitch",
            properties -> new FramedCrossStitchItem(ModBlocks.SQUARE_FRAMED_CROSS_STITCH.get(), properties), Item.Properties::useBlockDescriptionPrefix);
    public static final DeferredItem<FramedCrossStitchItem> ROUND_FRAMED_CROSS_STITCH = ITEMS.registerItem("round_framed_cross_stitch",
            properties -> new FramedCrossStitchItem(ModBlocks.ROUND_FRAMED_CROSS_STITCH.get(), properties), Item.Properties::useBlockDescriptionPrefix);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.lillianscrossstitch"))
            .icon(() -> new ItemStack(CLASSIC_HOOP.get()))
            .displayItems((parameters, output) -> {
                output.accept(HOOP.get());
                output.accept(CLASSIC_HOOP.get());
                output.accept(SQUARE_FRAME.get());
                output.accept(ROUND_FRAME.get());
            })
            .build());

    private ModItems() {}
}
