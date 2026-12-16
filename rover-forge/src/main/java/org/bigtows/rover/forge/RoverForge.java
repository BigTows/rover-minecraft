package org.bigtows.rover.forge;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.bigtows.rover.common.RoverContent;
import org.bigtows.rover.common.RoverEntity;

@Mod(RoverContent.MOD_ID)
public final class RoverForge {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, RoverContent.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, RoverContent.MOD_ID);

    public static final RegistryObject<EntityType<RoverEntity>> ROVER = ENTITIES.register(RoverContent.ROVER, RoverContent::createEntityType);
    public static final RegistryObject<Item> ROVER_ITEM = ITEMS.register(RoverContent.ROVER, () -> RoverContent.createItem(ROVER));
    // Forge registers items before entity types, so the vanilla spawn egg cannot be used here.
    public static final RegistryObject<Item> ROVER_SPAWN_EGG = ITEMS.register(RoverContent.SPAWN_EGG,
            () -> new ForgeSpawnEggItem(ROVER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    public RoverForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> event.put(ROVER.get(), RoverEntity.createAttributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(ROVER_SPAWN_EGG);
            } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(ROVER_ITEM);
            }
        });
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RoverForgeClient.register(modBus));
    }
}
