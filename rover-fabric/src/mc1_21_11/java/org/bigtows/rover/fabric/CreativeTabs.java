package org.bigtows.rover.fabric;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

final class CreativeTabs {
    private CreativeTabs() {
    }

    static void add(ResourceKey<CreativeModeTab> tab, Item item) {
        ItemGroupEvents.modifyEntriesEvent(tab).register(entries -> entries.accept(item));
    }
}
