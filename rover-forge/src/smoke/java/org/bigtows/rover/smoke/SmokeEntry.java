package org.bigtows.rover.smoke;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("rover_smoke")
public final class SmokeEntry {
    public SmokeEntry() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                RoverSmoke.tick();
            }
        });
    }
}
