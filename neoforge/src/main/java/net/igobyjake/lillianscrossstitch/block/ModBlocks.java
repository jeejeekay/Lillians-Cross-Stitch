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

    public static final DeferredBlock<FramedCrossStitchBlock> SQUARE_FRAMED_CROSS_STITCH = BLOCKS.registerBlock("square_framed_cross_stitch",
            properties -> new FramedCrossStitchBlock(properties, false), ModBlocks::framedProperties);
    public static final DeferredBlock<FramedCrossStitchBlock> ROUND_FRAMED_CROSS_STITCH = BLOCKS.registerBlock("round_framed_cross_stitch",
            properties -> new FramedCrossStitchBlock(properties, true), ModBlocks::framedProperties);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrossStitchBlockEntity>> CROSS_STITCH_ENTITY = BLOCK_ENTITIES.register("cross_stitch",
            () -> new BlockEntityType<>(CrossStitchBlockEntity::new, SQUARE_FRAMED_CROSS_STITCH.get(), ROUND_FRAMED_CROSS_STITCH.get()));

    private static BlockBehaviour.Properties framedProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).noCollision().noOcclusion().strength(0.3F).sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY);
    }

    private ModBlocks() {}
}
