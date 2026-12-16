package org.bigtows.rover.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import org.bigtows.rover.common.RoverContent;
import org.bigtows.rover.common.RoverEntity;

public final class RoverMod implements ModInitializer {
    public static final EntityType<RoverEntity> ROVER =
            Registry.register(BuiltInRegistries.ENTITY_TYPE, RoverContent.ROVER_KEY, RoverContent.createEntityType());
    public static final Item ROVER_ITEM =
            Registry.register(BuiltInRegistries.ITEM, RoverContent.ITEM_KEY, RoverContent.createItem(() -> ROVER));
    public static final Item ROVER_SPAWN_EGG =
            Registry.register(BuiltInRegistries.ITEM, RoverContent.SPAWN_EGG_KEY, RoverContent.createSpawnEgg(ROVER));

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(ROVER, RoverEntity.createAttributes());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> entries.accept(ROVER_SPAWN_EGG));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(ROVER_ITEM));
    }
}
