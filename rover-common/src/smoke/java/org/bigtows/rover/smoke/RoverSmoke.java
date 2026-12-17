package org.bigtows.rover.smoke;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.bigtows.rover.common.RoverEntity;
import org.bigtows.rover.common.RoverItem;
import org.bigtows.rover.core.RoverMotion;

/**
 * Plays through the life of a rover in a real client and then closes the game.
 * Runs on every loader and game version; superflat ground is at y = -60.
 */
public final class RoverSmoke {
    private static final int LOAD_TIMEOUT_TICKS = 1200;

    private static Minecraft client;
    private static boolean creating;
    private static int loading;
    private static int tick;
    private static int wait;
    private static int step;
    private static RoverEntity beforeUnload;

    private RoverSmoke() {
    }

    /** Call at the end of every client tick. */
    public static void tick() {
        try {
            advance();
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.out.println("[rover-smoke] FAILED at step " + step + ": " + failure);
            System.out.flush();
            Runtime.getRuntime().halt(1);
        }
    }

    private static void advance() {
        client = Minecraft.getInstance();
        if (client.player == null && ++loading > LOAD_TIMEOUT_TICKS) {
            throw new AssertionError("the world did not load, see the log above");
        }
        if (!creating) {
            if (SmokePlatform.isReady(client)) {
                creating = true;
                client.options.pauseOnLostFocus = false;
                SmokePlatform.createFlatWorld(client);
            }
            return;
        }
        if (client.player == null || client.level == null || client.getSingleplayerServer() == null || --wait > 0) {
            return;
        }
        switch (step++) {
            case 0 -> wait = 40;
            case 1 -> {
                // Older versions never unload the chunks around the world spawn, so it has to be elsewhere.
                run("setworldspawn 8000 -60 8000", "gamemode creative @a", "time set noon", "kill @e[type=!player]", "tp @a 0.5 -60 0.5 0 25",
                        "summon rover:rover 0.5 -60 3.0 {Rotation:[150f,0f]}");
                wait = 10;
            }
            case 2 -> {
                onServer(player -> {
                    RoverEntity rover = rover(player);
                    check(!rover.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction(), "wild rover stays locked");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 64));
                    for (int i = 0; i < 64 && !rover.isTame(); i++) {
                        rover.mobInteract(player, InteractionHand.MAIN_HAND);
                    }
                    check(rover.isOwnedBy(player), "iron tames the rover");
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    rover.mobInteract(player, InteractionHand.MAIN_HAND);
                });
                wait = 25;
            }
            case 3 -> {
                check(SmokePlatform.screen(client) instanceof ContainerScreen, "trunk screen opens");
                check(clientRover().isTrunkOpen(), "lid state reaches the client");
                onServer(player -> player.containerMenu.getSlot(13).set(new ItemStack(Items.DIAMOND, 7)));
                wait = 5;
            }
            case 4 -> {
                client.player.closeContainer();
                wait = 4;
            }
            case 5 -> {
                SmokePlatform.screenshot(client, "1-trunk.png");
                wait = 5;
            }
            case 6 -> {
                onServer(player -> rover(player).setOrderedToSit(true));
                wait = 25;
            }
            case 7 -> {
                onServer(player -> rover(player).push(0.3, 0, 0));
                wait = 2;
            }
            case 8 -> {
                check(clientRover().getMotion() == RoverMotion.SIT, "sits, even when pushed");
                wait = 20;
            }
            case 9 -> {
                SmokePlatform.screenshot(client, "2-sit.png");
                onServer(player -> {
                    check(lightsAround(player) == 0, "no light by day");
                    beforeUnload = rover(player);
                    player.attack(beforeUnload);
                    check(beforeUnload.getHealth() == beforeUnload.getMaxHealth() && beforeUnload.isOrderedToSit(),
                            "players cannot hurt it");
                });
                run("time set midnight");
                wait = 5;
            }
            case 10 -> {
                onServer(player -> check(lightsAround(player) == 1, "shines at night"));
                run("tp @a 3000 -60 3000");
                wait = 160;
            }
            case 11 -> {
                run("tp @a 0.5 -60 0.5 0 25");
                wait = 60;
            }
            case 12 -> {
                onServer(player -> {
                    RoverEntity rover = rover(player);
                    check(rover != beforeUnload, "rover was saved and loaded again");
                    check(rover.getTrunk().getItem(13).getCount() == 7, "cargo survives saving");
                    check(rover.isOwnedBy(player) && rover.isOrderedToSit(), "owner and order survive saving");
                    check(lightsAround(player) == 1, "still one light after loading");
                    rover.mobInteract(player, InteractionHand.MAIN_HAND);
                    player.closeContainer();
                    rover.setOrderedToSit(false);
                });
                run("tp @a 0.5 -60 -7.5 0 15");
                wait = 18;
            }
            case 13 -> {
                check(clientRover().getMotion() == RoverMotion.WALK, "drives to the owner, got " + clientRover().getMotion());
                onServer(player -> check(lightsAround(player) == 1, "the light follows, got " + lightsAround(player)));
                run("time set noon");
                wait = 60;
            }
            case 14 -> {
                run("fill -8 -63 10 8 -61 24 water", "tp @a 0.5 -60 8.5 0 20");
                wait = 2;
            }
            case 15 -> {
                run("tp @e[type=rover:rover] 0.5 -61 20.0 180 0");
                wait = 30;
            }
            case 16 -> {
                check(clientRover().getMotion() == RoverMotion.SWIM, "folds the wheels in water, got " + clientRover().getMotion());
                wait = 25;
            }
            case 17 -> {
                SmokePlatform.screenshot(client, "3-swim.png");
                onServer(player -> check(rover(player).getAirSupply() == rover(player).getMaxAirSupply(), "does not drown"));
                wait = 90;
            }
            case 18 -> {
                onServer(player -> check(rover(player).distanceTo(player) < 7, "swims to the owner"));
                run("tp @a 30.5 -60 0.5 0 25");
                wait = 2;
            }
            case 19 -> {
                onServer(player -> rover(player).setOrderedToSit(true));
                run("tp @e[type=rover:rover] 30.5 -60 4.0 150 0", "setblock 32 -60 4 jukebox");
                wait = 10;
            }
            case 20 -> {
                // At night, to see the eyes and the lidar glow on the screenshot.
                run("time set midnight", "item replace block 32 -60 4 container.0 with music_disc_cat");
                wait = 25;
            }
            case 21 -> {
                check(clientRover().getMotion() == RoverMotion.DANCE, "dances to music, got " + clientRover().getMotion());
                onServer(player -> check(lightsAround(player) == 1, "shines while dancing"));
                SmokePlatform.screenshot(client, "4-dance.png");
                wait = 5;
            }
            case 22 -> {
                run("kill @e[type=rover:rover]");
                wait = 3;
            }
            case 23 -> {
                onServer(player -> check(diamondsAround(player) == 7, "drops the cargo exactly once"));
                onServer(player -> check(lightsAround(player) == 0, "the light is gone with the rover"));
                run("tp @a 60.5 -60 0.5 0 40", "setblock 62 -60 0 crafting_table");
                wait = 30;
            }
            case 24 -> {
                onServer(RoverSmoke::craftAndPlace);
                wait = 10;
            }
            case 25 -> {
                SmokePlatform.screenshot(client, "5-placed.png");
                onServer(player -> check(lightsAround(player) == 1, "a placed rover shines"));
                run("execute in minecraft:the_nether run tp @e[type=rover:rover] 0.5 100 0.5");
                wait = 10;
            }
            case 26 -> {
                onServer(player -> check(lightsAround(player) == 0, "takes the light to another dimension"));
                wait = 5;
            }
            default -> {
                System.out.println("[rover-smoke] PASSED");
                System.out.flush();
                client.stop();
            }
        }
    }

    private static void craftAndPlace(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new CraftingMenu(id, inventory,
                ContainerLevelAccess.create(player.level(), new BlockPos(62, -60, 0))), Component.literal("smoke")));
        List<Item> grid = List.of(Items.IRON_INGOT, Items.REDSTONE, Items.IRON_INGOT, Items.IRON_INGOT, Items.CHEST,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.MINECART, Items.IRON_INGOT);
        for (int i = 0; i < grid.size(); i++) {
            player.containerMenu.getSlot(i + 1).set(new ItemStack(grid.get(i)));
        }
        ItemStack crafted = player.containerMenu.getSlot(0).getItem().copy();
        check(crafted.getItem() instanceof RoverItem, "recipe makes a rover, got " + crafted);
        player.closeContainer();

        player.setItemInHand(InteractionHand.MAIN_HAND, crafted);
        BlockPos ground = new BlockPos(60, -61, 3);
        crafted.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false)));
        check(rover(player).isOwnedBy(player), "a placed rover belongs to its owner");
    }

    private static void run(String... commands) {
        MinecraftServer server = client.getSingleplayerServer();
        server.submit(() -> {
            for (String command : commands) {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
            }
        }).join();
    }

    /** Runs on the server thread and rethrows here, so failures stop the run. */
    private static void onServer(Consumer<ServerPlayer> action) {
        MinecraftServer server = client.getSingleplayerServer();
        server.submit(() -> action.accept(server.getPlayerList().getPlayers().get(0))).join();
    }

    private static RoverEntity rover(ServerPlayer player) {
        return player.level().getEntitiesOfClass(RoverEntity.class, AABB.ofSize(player.position(), 80, 40, 80),
                RoverEntity::isAlive).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElseThrow();
    }

    private static RoverEntity clientRover() {
        return client.level.getEntitiesOfClass(RoverEntity.class, AABB.ofSize(client.player.position(), 80, 40, 80)).get(0);
    }

    private static int diamondsAround(ServerPlayer player) {
        return player.level().getEntitiesOfClass(ItemEntity.class, AABB.ofSize(player.position(), 40, 40, 40)).stream()
                .filter(item -> item.getItem().is(Items.DIAMOND)).mapToInt(item -> item.getItem().getCount()).sum();
    }

    private static long lightsAround(ServerPlayer player) {
        BlockPos center = player.blockPosition();
        return BlockPos.betweenClosedStream(center.offset(-24, -4, -24), center.offset(24, 8, 24))
                .filter(pos -> player.level().getBlockState(pos).is(Blocks.LIGHT)).count();
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new AssertionError(what);
        }
        System.out.println("[rover-smoke] ok: " + what);
    }
}
