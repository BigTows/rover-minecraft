package org.bigtows.rover.neoforge;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.bigtows.rover.common.RoverContent;
import org.bigtows.rover.common.client.RoverRenderer;

/** Loaded on the physical client only. */
@Mod(value = RoverContent.MOD_ID, dist = Dist.CLIENT)
public final class RoverNeoForgeClient {
    public RoverNeoForgeClient(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(RoverNeoForge.ROVER.get(), RoverRenderer::new));
    }
}
