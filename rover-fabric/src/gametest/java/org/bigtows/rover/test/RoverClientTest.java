package org.bigtows.rover.test;

import org.bigtows.rover.core.RoverMotion;
import org.bigtows.rover.common.RoverContent;
import org.bigtows.rover.common.RoverEntity;
import org.bigtows.rover.fabric.RoverMod;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plays through the whole life of a rover in a real client. Superflat ground is at y = -60. */
@SuppressWarnings("UnstableApiUsage")
public final class RoverClientTest implements FabricClientGameTest {
    private static final int GROUND = -60;

    @Override
    public void runTest(ClientGameTestContext context) {
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            save = world.getWorldSave();
            TestServerContext server = world.getServer();
            world.getClientWorld().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("kill @e[type=!player]");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 0 25");

            server.runOnServer(s -> {
                RoverEntity rover = RoverMod.ROVER.create(s.overworld(), EntitySpawnReason.COMMAND);
                rover.snapTo(0.5, GROUND, 3.0, 150, 0);
                s.overworld().addFreshEntity(rover);
            });
            context.waitTicks(10);
            tame(server);
            context.waitTicks(5);
            server.runCommand("tp @e[type=rover:rover] 0.5 " + GROUND + " 3.0 150 0");
            context.waitTicks(10);
            context.takeScreenshot("1-idle");

            // Right click opens the trunk, the lid goes up and items can be stored.
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(ContainerScreen.class);
            context.waitTicks(20);
            check(onServer(server, RoverEntity::isTrunkOpen), "trunk reports open");
            context.takeScreenshot("2-trunk-open");
            server.runOnServer(s -> player(s).containerMenu.getSlot(13).set(new ItemStack(Items.DIAMOND, 7)));
            context.setScreen(() -> null);
            context.runOnClient(client -> client.player.closeContainer());
            context.waitTicks(4);
            context.takeScreenshot("3-trunk-closing");
            context.waitTicks(20);
            check(!onServer(server, RoverEntity::isTrunkOpen), "trunk reports closed");

            // Sneak + right click toggles sitting, so now it stands up.
            check(onServer(server, RoverEntity::isOrderedToSit), "still sits");
            check(clientMotion(context) == RoverMotion.SIT, "sit motion, got " + describe(context));
            context.takeScreenshot("3b-sit");
            context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(5);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(5);
            context.getInput().releaseKey(options -> options.keyShift);
            check(!onServer(server, RoverEntity::isOrderedToSit), "stands up on sneak + use");

            // Follows the owner on land.
            server.runCommand("tp @a 0.5 " + GROUND + " -8.5 0 15");
            context.waitTicks(15);
            check(clientMotion(context) == RoverMotion.WALK, "walk motion, got " + describe(context));
            context.takeScreenshot("4-walk");
            waitUntilNearOwner(context, server, 4, "follows the owner");

            // Never fights: drives away from whoever hits it and ignores the owner's fights.
            server.runCommand("summon cow 3.5 " + GROUND + " -8.5 {NoAI:1b}");
            context.waitTicks(5);
            Vec3 attackedAt = server.computeOnServer(s -> {
                Cow cow = s.overworld().getEntities(EntityType.COW, found -> true).getFirst();
                player(s).setLastHurtMob(cow);
                RoverEntity rover = rover(s);
                rover.setOrderedToSit(true);
                rover.hurtServer(s.overworld(), s.overworld().damageSources().mobAttack(cow), 2);
                return rover.position();
            });
            double fled = 0;
            for (int tick = 0; tick < 60; tick++) {
                check(onServer(server, rover -> rover.getTarget() == null), "has no attack target");
                fled = Math.max(fled, onServer(server, rover -> rover.position().distanceTo(attackedAt)));
                context.waitTick();
            }
            check(fled > 2, "drives away when hit, got " + fled + " blocks");
            check(server.computeOnServer(s -> {
                Cow cow = s.overworld().getEntities(EntityType.COW, found -> true).getFirst();
                return cow.getHealth() == cow.getMaxHealth();
            }), "leaves the attacker unharmed");
            server.runCommand("kill @e[type=cow]");

            // Crosses a three block deep pool to reach the owner.
            server.runCommand("fill -8 -63 10 8 -61 24 water");
            // The owner goes first, otherwise the rover teleports back to the old spot.
            server.runCommand("tp @a 0.5 " + GROUND + " 8.5 0 20");
            server.runCommand("tp @e[type=rover:rover] 0.5 -61 20.0 180 0"); // over 10 blocks to follow, under 12 not to teleport
            context.waitTicks(20);
            check(clientMotion(context) == RoverMotion.SWIM, "swim motion, got " + describe(context));
            while (context.computeOnClient(client -> clientRover(client).getZ()) > 13.0) {
                check(clientMotion(context) == RoverMotion.SWIM, "wheels stay folded, got " + describe(context));
                context.waitTick();
            }
            context.takeScreenshot("5-swim");
            check(onServer(server, rover -> rover.getAirSupply() == rover.getMaxAirSupply()), "does not drown");
            waitUntilNearOwner(context, server, 4, "swims to the owner");

            // Dances next to a playing jukebox.
            server.runCommand("tp @a 30.5 " + GROUND + " 0.5 0 25");
            server.runOnServer(s -> rover(s).setOrderedToSit(true));
            server.runCommand("tp @e[type=rover:rover] 30.5 " + GROUND + " 4.0 150 0");
            server.runCommand("setblock 32 " + GROUND + " 4 jukebox");
            context.waitTicks(10);
            server.runCommand("item replace block 32 " + GROUND + " 4 container.0 with music_disc_cat");
            context.waitTicks(20);
            check(clientMotion(context) == RoverMotion.DANCE, "dance motion, got " + describe(context));
            for (int i = 0; i < 3; i++) {
                context.takeScreenshot("6-dance-" + i);
                context.waitTicks(3);
            }
        }

        // The trunk and the owner survive a world reload, and the cargo drops on death.
        try (TestSingleplayerContext world = save.open()) {
            TestServerContext server = world.getServer();
            world.getClientWorld().waitForChunksRender();
            context.waitTicks(20);
            check(onServer(server, rover -> rover.getTrunk().getItem(13).getCount()) == 7, "cargo survives reload");
            check(onServer(server, rover -> rover.isTame() && rover.getOwner() != null), "owner survives reload");
            server.runCommand("kill @e[type=rover:rover]");
            context.waitTicks(5);
            int diamonds = server.computeOnServer(s -> s.overworld()
                    .getEntitiesOfClass(ItemEntity.class, AABB.ofSize(player(s).position(), 30, 30, 30)).stream()
                    .filter(item -> item.getItem().is(Items.DIAMOND)).mapToInt(item -> item.getItem().getCount()).sum());
            check(diamonds == 7, "drops cargo exactly once, got " + diamonds);

            // A crafted rover belongs to whoever puts it down.
            server.runOnServer(s -> {
                ItemStack iron = new ItemStack(Items.IRON_INGOT);
                CraftingInput grid = CraftingInput.of(3, 3, List.of(
                        iron, new ItemStack(Items.REDSTONE), iron,
                        iron, new ItemStack(Items.CHEST), iron,
                        iron, new ItemStack(Items.MINECART), iron));
                ItemStack crafted = s.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, s.overworld())
                        .map(recipe -> recipe.value().assemble(grid, s.registryAccess())).orElse(ItemStack.EMPTY);
                check(crafted.is(RoverMod.ROVER_ITEM), "recipe makes a rover, got " + crafted);
                player(s).setItemInHand(InteractionHand.MAIN_HAND, crafted);
            });
            server.runCommand("tp @a 0.5 " + GROUND + " -20.5 0 40");
            context.waitTicks(25);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(5);
            check(onServer(server, rover -> rover.isTame() && rover.getOwner() instanceof ServerPlayer), "placed rover has an owner");
            check(server.computeOnServer(s -> player(s).getMainHandItem().isEmpty()), "placing uses the item up");
            context.takeScreenshot("7-placed");

            // The same recipe in a real crafting table; docs/recipe.png is cropped from this screenshot.
            server.runCommand("setblock 2 " + GROUND + " -20 crafting_table");
            server.runOnServer(s -> {
                ServerPlayer player = player(s);
                player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new CraftingMenu(id, inventory,
                        ContainerLevelAccess.create(s.overworld(), new BlockPos(2, GROUND, -20))),
                        Component.translatable("container.crafting")));
                Item[] grid = {Items.IRON_INGOT, Items.REDSTONE, Items.IRON_INGOT, Items.IRON_INGOT, Items.CHEST,
                        Items.IRON_INGOT, Items.IRON_INGOT, Items.MINECART, Items.IRON_INGOT};
                for (int i = 0; i < grid.length; i++) {
                    player.containerMenu.getSlot(i + 1).set(new ItemStack(grid[i]));
                }
            });
            context.waitForScreen(CraftingScreen.class);
            context.waitTicks(10);
            check(server.computeOnServer(s -> player(s).containerMenu.getSlot(0).getItem().is(RoverMod.ROVER_ITEM)), "crafting table offers the rover");
            context.takeScreenshot("8-recipe");
        }
    }

    private static void tame(TestServerContext server) {
        server.runOnServer(s -> {
            ServerPlayer player = player(s);
            RoverEntity rover = rover(s);
            check(rover.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction() == false, "wild rover stays locked");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE));
            check(!rover.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction(), "bones do nothing");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 64));
            for (int i = 0; i < 64 && !rover.isTame(); i++) {
                rover.mobInteract(player, InteractionHand.MAIN_HAND);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            check(rover.isTame() && rover.isOwnedBy(player), "iron ingots tame the rover");
            check(hasAdvancement(player, RoverContent.id("get_rover")), "grants its own advancement");
            check(!hasAdvancement(player, Identifier.withDefaultNamespace("husbandry/tame_an_animal")), "does not count as a pet");
            check(!rover.isOrderedToSit(), "is ready to follow right after taming");
            rover.setOrderedToSit(true); // keeps it in front of the camera for the next steps
        });
    }

    private static boolean hasAdvancement(ServerPlayer player, Identifier id) {
        return player.getAdvancements().getOrStartProgress(player.level().getServer().getAdvancements().get(id)).isDone();
    }

    private static RoverMotion clientMotion(ClientGameTestContext context) {
        return context.computeOnClient(client -> clientRover(client).getMotion());
    }

    private static String describe(ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            RoverEntity rover = clientRover(client);
            return rover.getMotion() + " at " + rover.position() + ", water depth " + rover.getFluidHeight(FluidTags.WATER);
        });
    }

    private static RoverEntity clientRover(Minecraft client) {
        return client.level.getEntitiesOfClass(RoverEntity.class, AABB.ofSize(client.player.position(), 80, 40, 80)).getFirst();
    }

    /** Polls, because like a wolf it wanders around once it has arrived. */
    private static void waitUntilNearOwner(ClientGameTestContext context, TestServerContext server, double range, String what) {
        double closest = Double.MAX_VALUE;
        for (int tick = 0; tick < 300 && closest > range; tick += 2) {
            closest = Math.min(closest, distanceToOwner(server));
            context.waitTicks(2);
        }
        check(closest <= range, what + ", closest " + closest);
    }

    private static double distanceToOwner(TestServerContext server) {
        return server.computeOnServer(s -> (double) rover(s).distanceTo(player(s)));
    }

    private static <T> T onServer(TestServerContext server, Function<RoverEntity, T> query) {
        return server.computeOnServer(s -> query.apply(rover(s)));
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static RoverEntity rover(MinecraftServer server) {
        return server.overworld().getEntities(RoverMod.ROVER, rover -> true).getFirst();
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new AssertionError("FAILED: " + what);
        }
        System.out.println("[rover-test] ok: " + what);
    }
}
