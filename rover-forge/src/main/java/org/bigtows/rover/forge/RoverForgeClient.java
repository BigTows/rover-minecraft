package org.bigtows.rover.forge;

import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.bigtows.rover.common.client.RoverRenderer;

/** Loaded on the physical client only. */
final class RoverForgeClient {
    private RoverForgeClient() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(RoverForge.ROVER.get(), RoverRenderer::new));
    }
}
