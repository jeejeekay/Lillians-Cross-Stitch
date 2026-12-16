package net.igobyjake.lillianscrossstitch;

import net.igobyjake.lillianscrossstitch.block.ModBlocks;
import net.igobyjake.lillianscrossstitch.item.ModItems;
import net.igobyjake.lillianscrossstitch.network.SaveHoopPayload;
import net.igobyjake.lillianscrossstitch.network.SetDisplayPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(LilliansCrossStitch.MOD_ID)
public class LilliansCrossStitch {
    public static final String MOD_ID = "lillianscrossstitch";

    public LilliansCrossStitch(IEventBus modBus) {
        ModComponents.COMPONENTS.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.BLOCK_ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModItems.TABS.register(modBus);
        modBus.addListener(LilliansCrossStitch::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("2")
                .playToServer(SaveHoopPayload.TYPE, SaveHoopPayload.STREAM_CODEC, SaveHoopPayload::handle)
                .playToServer(SetDisplayPayload.TYPE, SetDisplayPayload.STREAM_CODEC, SetDisplayPayload::handle);
    }
}
