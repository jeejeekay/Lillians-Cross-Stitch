package net.igobyjake.lillianscrossstitch.block;

import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LilliansCrossStitch.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, LilliansCrossStitch.MOD_ID);

    /** A framed cross stitch, square or round (the shape is kept by its block entity, from the item). */
    public static final DeferredBlock<FramedCrossStitchBlock> FRAMED_CROSS_STITCH = BLOCKS.registerBlock("framed_cross_stitch",
            FramedCrossStitchBlock::new, ModBlocks::framedProperties);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrossStitchBlockEntity>> CROSS_STITCH_ENTITY = BLOCK_ENTITIES.register("cross_stitch",
            () -> new BlockEntityType<>(CrossStitchBlockEntity::new, FRAMED_CROSS_STITCH.get()));

    private static BlockBehaviour.Properties framedProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).noCollision().noOcclusion().strength(0.3F).sound(SoundType.WOOD).pushReaction(PushReaction.POPPED);
    }

    private ModBlocks() {}
}
