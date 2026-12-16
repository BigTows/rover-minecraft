package org.bigtows.rover.neoforge;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.bigtows.rover.common.RoverContent;
import org.bigtows.rover.common.RoverEntity;

@Mod(RoverContent.MOD_ID)
public final class RoverNeoForge {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, RoverContent.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, RoverContent.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<RoverEntity>> ROVER =
            ENTITIES.register(RoverContent.ROVER_KEY.identifier().getPath(), RoverContent::createEntityType);
    public static final DeferredHolder<Item, Item> ROVER_ITEM =
            ITEMS.register(RoverContent.ITEM_KEY.identifier().getPath(), () -> RoverContent.createItem(ROVER));
    public static final DeferredHolder<Item, Item> ROVER_SPAWN_EGG =
            ITEMS.register(RoverContent.SPAWN_EGG_KEY.identifier().getPath(), () -> RoverContent.createSpawnEgg(ROVER.get()));

    public RoverNeoForge(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> event.put(ROVER.get(), RoverEntity.createAttributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(ROVER_SPAWN_EGG.get());
            } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(ROVER_ITEM.get());
            }
        });
    }
}
