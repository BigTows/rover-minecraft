package org.bigtows.rover.fabric;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

final class CreativeTabs {
    private CreativeTabs() {
    }

    static void add(ResourceKey<CreativeModeTab> tab, Item item) {
        CreativeModeTabEvents.modifyOutputEvent(tab).register(output -> output.accept(item));
    }
}
