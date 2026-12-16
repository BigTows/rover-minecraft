package org.bigtows.rover.smoke;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.bigtows.rover.common.RoverEntity;
import org.bigtows.rover.core.RoverMotion;
import org.bigtows.rover.neoforge.RoverNeoForge;

/** Checks the loader-specific wiring in a real NeoForge client; the full playthrough lives in rover-fabric. */
@Mod(value = "rover_smoke", dist = Dist.CLIENT)
public final class RoverSmoke {
    private static final int GROUND = -60;

    private Minecraft client;
    private boolean creating;
    private int tick;

    public RoverSmoke() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            try {
                step();
            } catch (Throwable failure) {
                failure.printStackTrace();
                System.out.println("[rover-smoke] FAILED: " + failure.getMessage());
                Runtime.getRuntime().halt(1);
            }
        });
    }

    private void step() {
        client = Minecraft.getInstance(); // does not exist yet while mods are constructed
        if (!creating) {
            if (client.getOverlay() == null && client.screen != null) {
                creating = true;
                client.options.pauseOnLostFocus = false;
                client.createWorldOpenFlows().createFreshLevel("smoke-" + System.currentTimeMillis(),
                        new LevelSettings("smoke", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                                new GameRules(FeatureFlags.DEFAULT_FLAGS), WorldDataConfiguration.DEFAULT),
                        WorldOptions.defaultWithRandomSeed(), WorldPresets::createFlatWorldDimensions, client.screen);
            }
            return;
        }
        if (client.player == null || client.level == null || client.getSingleplayerServer() == null) {
            return;
        }
        switch (++tick) {
            case 40 -> onServer(player -> {
                ServerLevel level = player.level();
                player.teleportTo(level, 0.5, GROUND, 0.5, java.util.Set.of(), 0, 25, true);
                RoverEntity rover = RoverNeoForge.ROVER.get().create(level, EntitySpawnReason.COMMAND);
                rover.snapTo(0.5, GROUND, 3.0, 150, 0);
                level.addFreshEntity(rover);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 64));
                for (int i = 0; i < 200 && !rover.isTame(); i++) {
                    rover.mobInteract(player, InteractionHand.MAIN_HAND);
                }
                check(rover.isOwnedBy(player), "iron tames the rover");
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                rover.mobInteract(player, InteractionHand.MAIN_HAND);
            });
            case 65 -> {
                check(client.screen instanceof ContainerScreen, "trunk screen opens");
                check(clientRover().isTrunkOpen(), "lid state reaches the client");
                onServer(player -> player.containerMenu.getSlot(13).set(new ItemStack(Items.DIAMOND, 7)));
            }
            case 70 -> client.player.closeContainer();
            case 74 -> screenshot("neoforge-1-trunk.png");
            case 80 -> onServer(player -> serverRover(player).setOrderedToSit(true));
            case 100 -> onServer(player -> serverRover(player).push(0.3, 0, 0));
            case 101, 102, 103 -> check(clientRover().getMotion() == RoverMotion.SIT, "keeps sitting when pushed");
            case 110 -> {
                onServer(player -> System.out.println("[rover-smoke] server: " + describe(serverRover(player))));
                check(clientRover().getMotion() == RoverMotion.SIT, "sits, client: " + describe(clientRover()));
                screenshot("neoforge-2-sit.png");
            }
            case 112 -> onServer(player -> {
                serverRover(player).setOrderedToSit(false);
                player.teleportTo(player.level(), 0.5, GROUND, -7.5, java.util.Set.of(), 0, 15, true);
            });
            case 130 -> check(clientRover().getMotion() == RoverMotion.WALK, "drives to the owner");
            case 170 -> onServer(player -> serverRover(player).kill(player.level()));
            // Before the 10 tick pickup delay ends and the owner collects it.
            case 173 -> onServer(player -> check(player.level()
                    .getEntitiesOfClass(ItemEntity.class, AABB.ofSize(player.position(), 40, 40, 40)).stream()
                    .filter(item -> item.getItem().is(Items.DIAMOND)).mapToInt(item -> item.getItem().getCount()).sum() == 7,
                    "drops the cargo"));
            case 190 -> {
                System.out.println("[rover-smoke] PASSED");
                client.stop();
            }
            default -> { }
        }
    }

    /** Runs on the server thread and rethrows here, so failures stop the run. */
    private void onServer(Consumer<ServerPlayer> action) {
        client.getSingleplayerServer()
                .submit(() -> action.accept(client.getSingleplayerServer().getPlayerList().getPlayers().getFirst())).join();
    }

    private static RoverEntity serverRover(ServerPlayer player) {
        return player.level().getEntities(RoverNeoForge.ROVER.get(), rover -> true).getFirst();
    }

    private RoverEntity clientRover() {
        return client.level.getEntitiesOfClass(RoverEntity.class, AABB.ofSize(client.player.position(), 60, 40, 60)).getFirst();
    }

    private static String describe(RoverEntity rover) {
        return rover.getMotion() + " ordered=" + rover.isOrderedToSit() + " pose=" + rover.isInSittingPose()
                + " trunkOpen=" + rover.isTrunkOpen() + " onGround=" + rover.onGround() + " at " + rover.position()
                + " owner=" + rover.getOwner() + " age=" + rover.tickCount;
    }

    private void screenshot(String name) {
        Screenshot.grab(client.gameDirectory, name, client.getMainRenderTarget(), 1, message -> { });
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new AssertionError(what);
        }
        System.out.println("[rover-smoke] ok: " + what);
    }
}
