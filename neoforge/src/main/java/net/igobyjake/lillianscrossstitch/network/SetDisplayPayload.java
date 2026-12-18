package net.igobyjake.lillianscrossstitch.network;

import io.netty.buffer.ByteBuf;
import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.item.CrossStitchItem;
import net.igobyjake.lillianscrossstitch.item.FramedCrossStitchItem;
import net.igobyjake.lillianscrossstitch.pattern.DisplaySettings;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent by the display screen: "frame the finished piece in my hand like this". */
public record SetDisplayPayload(boolean mainHand, DisplaySettings display, boolean round) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SetDisplayPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "set_display"));

    public static final StreamCodec<ByteBuf, SetDisplayPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SetDisplayPayload::mainHand,
            ModComponents.DISPLAY_STREAM_CODEC, SetDisplayPayload::display,
            ByteBufCodecs.BOOL, SetDisplayPayload::round,
            SetDisplayPayload::new);

    @Override
    public CustomPacketPayload.Type<SetDisplayPayload> type() {
        return TYPE;
    }

    /** Runs on the server. */
    public static void handle(SetDisplayPayload payload, IPayloadContext context) {
        ItemStack stack = context.player().getItemInHand(payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        boolean finishedPiece = stack.getItem() instanceof CrossStitchItem || stack.getItem() instanceof FramedCrossStitchItem;
        if (!finishedPiece || !stack.has(ModComponents.PATTERN.get())) return;
        ModComponents.setRound(stack, payload.round());
        if (payload.display().equals(DisplaySettings.DEFAULT)) {
            stack.remove(ModComponents.DISPLAY.get());   // so untouched and reset pieces still stack together
        } else {
            stack.set(ModComponents.DISPLAY.get(), payload.display());
        }
    }
}
