package org.bigtows.rover.common;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

/** Definitions shared by the loaders; each loader registers them at the moment it allows. */
public final class RoverContent {
    public static final String MOD_ID = "rover";
    public static final String ROVER = "rover";
    public static final String SPAWN_EGG = "rover_spawn_egg";

    public static final ResourceKey<EntityType<?>> ROVER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id(ROVER));
    public static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, id(ROVER));
    public static final ResourceKey<Item> SPAWN_EGG_KEY = ResourceKey.create(Registries.ITEM, id(SPAWN_EGG));

    private RoverContent() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static EntityType<RoverEntity> createEntityType() {
        return EntityType.Builder.of(RoverEntity::new, MobCategory.CREATURE)
                .sized(0.95F, 0.95F)
                .eyeHeight(0.7F)
                .clientTrackingRange(10)
                .build(MOD_ID + ":" + ROVER);
    }

    public static RoverItem createItem(Supplier<EntityType<RoverEntity>> rover) {
        return new RoverItem(new Item.Properties().stacksTo(1), rover);
    }

    public static SpawnEggItem createSpawnEgg(EntityType<RoverEntity> rover) {
        return new SpawnEggItem(rover, 0xFFFFFF, 0xFFFFFF, new Item.Properties());
    }
}
