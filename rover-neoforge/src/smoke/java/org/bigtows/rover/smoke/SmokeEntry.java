package org.bigtows.rover.smoke;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "rover_smoke", dist = Dist.CLIENT)
public final class SmokeEntry {
    public SmokeEntry() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> RoverSmoke.tick());
    }
}
