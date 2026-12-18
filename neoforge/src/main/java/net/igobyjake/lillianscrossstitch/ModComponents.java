package net.igobyjake.lillianscrossstitch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.igobyjake.lillianscrossstitch.pattern.DisplaySettings;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, LilliansCrossStitch.MOD_ID);

    public static final Codec<DisplaySettings> DISPLAY_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("scale", 0).forGetter(DisplaySettings::scale),
            Codec.INT.optionalFieldOf("margin", 1).forGetter(DisplaySettings::margin),
            Codec.INT.optionalFieldOf("dx", 0).forGetter(DisplaySettings::dx),
            Codec.INT.optionalFieldOf("dy", 0).forGetter(DisplaySettings::dy)).apply(i, DisplaySettings::new));

    public static final StreamCodec<ByteBuf, DisplaySettings> DISPLAY_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DisplaySettings::scale,
            ByteBufCodecs.VAR_INT, DisplaySettings::margin,
            ByteBufCodecs.VAR_INT, DisplaySettings::dx,
            ByteBufCodecs.VAR_INT, DisplaySettings::dy,
            DisplaySettings::new);

    /** The stitches on a hoop's cloth, a finished cross stitch or a framed one. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StitchPattern>> PATTERN = COMPONENTS.registerComponentType("pattern",
            builder -> builder.persistent(StitchPattern.CODEC).networkSynchronized(StitchPattern.STREAM_CODEC).cacheEncoding());

    /** How a finished piece is framed: stitch size, bare cloth around it, where the frame sits. Missing means the defaults. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DisplaySettings>> DISPLAY = COMPONENTS.registerComponentType("display",
            builder -> builder.persistent(DISPLAY_CODEC).networkSynchronized(DISPLAY_STREAM_CODEC));

    /**
     * Round rather than square: on a hoop, the hoop's shape; on a finished or framed piece, the
     * frame's. Missing means square (the default).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ROUND = COMPONENTS.registerComponentType("round",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** True when a hoop or piece is round. */
    public static boolean isRound(net.minecraft.world.item.ItemStack stack) {
        return stack.getOrDefault(ROUND.get(), false);
    }

    /** Sets a hoop's or piece's shape; square is stored as nothing, so square ones still stack together. */
    public static void setRound(net.minecraft.world.item.ItemStack stack, boolean round) {
        if (round) stack.set(ROUND.get(), true);
        else stack.remove(ROUND.get());
    }

    private ModComponents() {}
}
