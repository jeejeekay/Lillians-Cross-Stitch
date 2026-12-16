package net.igobyjake.lillianscrossstitch;

import net.igobyjake.lillianscrossstitch.block.ModBlocks;
import net.igobyjake.lillianscrossstitch.client.CrossStitchRenderer;
import net.igobyjake.lillianscrossstitch.client.HoopScreen;
import net.igobyjake.lillianscrossstitch.client.PieceScreen;
import net.igobyjake.lillianscrossstitch.item.CrossStitchItem;
import net.igobyjake.lillianscrossstitch.item.HoopItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The client-only half: the stitching screen and drawing hung pieces. Never loaded on a dedicated server. */
@Mod(value = LilliansCrossStitch.MOD_ID, dist = Dist.CLIENT)
public class LilliansCrossStitchClient {
    public LilliansCrossStitchClient(IEventBus modBus) {
        HoopItem.openScreen = HoopScreen::open;
        CrossStitchItem.openDisplayScreen = PieceScreen::open;
        modBus.addListener(LilliansCrossStitchClient::registerRenderers);
        if (System.getProperty("lcs.selftest") != null) net.igobyjake.lillianscrossstitch.client.SelfTest.register();
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.CROSS_STITCH_ENTITY.get(), CrossStitchRenderer::new);
    }
}
