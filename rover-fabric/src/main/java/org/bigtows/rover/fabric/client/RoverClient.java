package org.bigtows.rover.fabric.client;

import org.bigtows.rover.common.client.RoverRenderer;
import org.bigtows.rover.fabric.RoverMod;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.entity.EntityRenderers;

public final class RoverClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(RoverMod.ROVER, RoverRenderer::new);
    }
}
