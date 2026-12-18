package net.igobyjake.lillianscrossstitch.network;

import io.netty.buffer.ByteBuf;
import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.item.CrossStitchItem;
import net.igobyjake.lillianscrossstitch.item.HoopItem;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent by the stitching screen: "this is what the cloth on the hoop in my hand looks like now".
 * With {@code takeOff} the cloth also comes off the hoop as a finished cross stitch.
 */
public record SaveHoopPayload(boolean mainHand, StitchPattern pattern, boolean round, boolean takeOff) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SaveHoopPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "save_hoop"));

    public static final StreamCodec<ByteBuf, SaveHoopPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SaveHoopPayload::mainHand,
            StitchPattern.STREAM_CODEC, SaveHoopPayload::pattern,
            ByteBufCodecs.BOOL, SaveHoopPayload::round,
            ByteBufCodecs.BOOL, SaveHoopPayload::takeOff,
            SaveHoopPayload::new);

    @Override
    public CustomPacketPayload.Type<SaveHoopPayload> type() {
        return TYPE;
    }

    /** Runs on the server. */
    public static void handle(SaveHoopPayload payload, IPayloadContext context) {
        Player player = context.player();
        ItemStack hoop = player.getItemInHand(payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        // Only a hoop that already has its cloth can be stitched on (the paper was paid when it was first used).
        if (!(hoop.getItem() instanceof HoopItem) || !hoop.has(ModComponents.PATTERN.get())) return;

        ModComponents.setRound(hoop, payload.round());
        if (!payload.takeOff()) {
            hoop.set(ModComponents.PATTERN.get(), payload.pattern());
            return;
        }
        hoop.remove(ModComponents.PATTERN.get());
        // A cloth nobody stitched on is still just paper. A finished piece starts out the shape of its hoop.
        ItemStack result = payload.pattern().isBlank() ? new ItemStack(Items.PAPER) : CrossStitchItem.create(payload.pattern());
        if (!payload.pattern().isBlank()) ModComponents.setRound(result, payload.round());
        if (!player.addItem(result)) player.drop(result, false, Prediction.SERVER_ONLY);
    }
}
