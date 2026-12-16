package org.bigtows.rover.fabric.client;

import org.bigtows.rover.common.client.RoverRenderer;
import org.bigtows.rover.fabric.RoverMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public final class RoverClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(RoverMod.ROVER, RoverRenderer::new);
    }
}
