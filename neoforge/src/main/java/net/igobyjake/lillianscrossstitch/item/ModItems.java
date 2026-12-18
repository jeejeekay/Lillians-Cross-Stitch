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

    /** The hoop: square to start with, round or square as chosen on its screen. */
    public static final DeferredItem<HoopItem> HOOP = ITEMS.registerItem("hoop", HoopItem::new, properties -> properties.stacksTo(1));

    public static final DeferredItem<CrossStitchItem> CROSS_STITCH = ITEMS.registerItem("cross_stitch", CrossStitchItem::new);
    /** A frame: square or round is chosen on the framing screen, not by the frame. */
    public static final DeferredItem<Item> FRAME = ITEMS.registerSimpleItem("frame");

    public static final DeferredItem<FramedCrossStitchItem> FRAMED_CROSS_STITCH = ITEMS.registerItem("framed_cross_stitch",
            properties -> new FramedCrossStitchItem(ModBlocks.FRAMED_CROSS_STITCH.get(), properties), Item.Properties::useBlockDescriptionPrefix);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.lillianscrossstitch"))
            .icon(() -> new ItemStack(HOOP.get()))
            .displayItems((parameters, output) -> {
                output.accept(HOOP.get());
                output.accept(FRAME.get());
            })
            .build());

    private ModItems() {}
}
