package org.bigtows.rover.smoke;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.jspecify.annotations.Nullable;

final class SmokePlatform {
    private SmokePlatform() {
    }

    /** The resources are loaded and some menu is on the screen. */
    static boolean isReady(Minecraft client) {
        return client.getOverlay() == null && client.screen != null;
    }

    static @Nullable Screen screen(Minecraft client) {
        return client.screen;
    }

    static void createFlatWorld(Minecraft client) {
        client.createWorldOpenFlows().createFreshLevel("smoke-" + System.currentTimeMillis(),
                new LevelSettings("smoke", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT),
                WorldOptions.defaultWithRandomSeed(), registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), client.screen);
    }

    static void screenshot(Minecraft client, String name) {
        Screenshot.grab(client.gameDirectory, name, client.getMainRenderTarget(), message -> { });
    }
}
