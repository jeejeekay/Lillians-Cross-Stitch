package net.igobyjake.lillianscrossstitch;

import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, LilliansCrossStitch.MOD_ID);

    /** The stitches on a hoop's cloth, a finished cross stitch or a framed one. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StitchPattern>> PATTERN = COMPONENTS.registerComponentType("pattern",
            builder -> builder.persistent(StitchPattern.CODEC).networkSynchronized(StitchPattern.STREAM_CODEC).cacheEncoding());

    private ModComponents() {}
}
