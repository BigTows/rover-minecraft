package org.bigtows.rover.common;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.object.LoopType;
import software.bernie.geckolib.animation.object.PlayState;
import software.bernie.geckolib.animation.state.AnimationTest;
import software.bernie.geckolib.util.GeckoLibUtil;
import org.bigtows.rover.core.RoverMotion;
import org.bigtows.rover.core.RoverSeason;
import org.bigtows.rover.core.RoverTuning;

/** Everything about the rover that differs between Minecraft versions. Each version folder has its own copy. */
abstract class RoverPlatform extends TamableAnimal implements GeoEntity {
    private static final EntityDataAccessor<Boolean> TRUNK_OPEN =
            SynchedEntityData.defineId(RoverPlatform.class, EntityDataSerializers.BOOLEAN);

    private static final int BLEND_TICKS = 5;
    private static final String PREFIX = "animation.yandex_rover.";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop(PREFIX + "idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop(PREFIX + "walk");
    private static final RawAnimation DANCE = RawAnimation.begin().thenLoop(PREFIX + "dance");
    // sit_down and swim_start hold their last frame by default, so they have to be told to hand over to the loop.
    private static final RawAnimation SIT =
            RawAnimation.begin().then(PREFIX + "sit_down", LoopType.PLAY_ONCE).thenLoop(PREFIX + "sit");
    private static final RawAnimation SWIM =
            RawAnimation.begin().then(PREFIX + "swim_start", LoopType.PLAY_ONCE).thenLoop(PREFIX + "swim");
    private static final RawAnimation OPEN_LID = RawAnimation.begin().thenPlayAndHold(PREFIX + "open_lid");
    private static final RawAnimation CLOSE_LID = RawAnimation.begin().thenPlay(PREFIX + "close_lid");
    private static final RawAnimation GARLAND = RawAnimation.begin().thenLoop(PREFIX + "garland");

    final RoverLight light = new RoverLight();
    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);

    protected RoverPlatform(EntityType<? extends RoverPlatform> type, Level level) {
        super(type, level);
    }

    public abstract RoverMotion getMotion();

    protected abstract double horizontalStep();

    public abstract SimpleContainer getTrunk();

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, RoverTuning.MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, RoverTuning.MOVEMENT_SPEED)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, RoverTuning.WATER_MOVEMENT_EFFICIENCY);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TRUNK_OPEN, false);
    }

    protected boolean isNight() {
        return level().isDarkOutside();
    }

    public boolean isTrunkOpen() {
        return entityData.get(TRUNK_OPEN);
    }

    protected void syncTrunkOpen(boolean open) {
        entityData.set(TRUNK_OPEN, open);
    }

    protected Goal createFleeGoal(double speed) {
        return new TamableAnimalPanicGoal(speed);
    }

    protected Goal createFollowGoal(double speed, float start, float stop) {
        return new FollowOwnerGoal(this, speed, start, stop);
    }

    protected void takeOne(Player player, ItemStack stack) {
        stack.consume(1, player);
    }

    protected void showHint(Player player, Component text) {
        player.displayClientMessage(text, true);
    }

    /** Replaces the vanilla version, which would grant the pet advancement "Best Friends Forever". */
    @Override
    public void tame(Player player) {
        setTame(true, true);
        setOwner(player);
        if (player instanceof ServerPlayer owner) {
            AdvancementHolder advancement = owner.level().getServer().getAdvancements().get(RoverContent.id("get_rover"));
            if (advancement != null) {
                owner.getAdvancements().award(advancement, "got_rover");
            }
        }
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        getTrunk().removeAllItems().forEach(stack -> spawnAtLocation(level, stack));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (light.getPlaced() != null) {
            output.putLong("Light", light.getPlaced().asLong());
        }
        ContainerHelper.saveAllItems(output.child("Trunk"), getTrunk().getItems());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        light.setPlaced(input.getLong("Light").map(BlockPos::of).orElse(null));
        getTrunk().clearContent();
        ContainerHelper.loadAllItems(input.childOrEmpty("Trunk"), getTrunk().getItems());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player) {
            return false; // also covers arrows and the like
        }
        if (!isInvulnerableTo(level, source)) {
            setOrderedToSit(false);
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<RoverPlatform>("motion", BLEND_TICKS, RoverPlatform::animateMotion));
        controllers.add(new AnimationController<RoverPlatform>("lid", 0, RoverPlatform::animateLid));
        controllers.add(new AnimationController<RoverPlatform>("garland", 0, RoverPlatform::animateGarland));
    }

    private static PlayState animateMotion(AnimationTest<RoverPlatform> test) {
        RoverPlatform rover = test.animatable();
        RoverMotion motion = rover.getMotion();
        test.setControllerSpeed(motion == RoverMotion.WALK ? (float) RoverMotion.walkPlaybackSpeed(rover.horizontalStep()) : 1.0F);
        return test.setAndContinue(switch (motion) {
            case IDLE -> IDLE;
            case WALK -> WALK;
            case SWIM -> SWIM;
            case DANCE -> DANCE;
            case SIT -> SIT;
        });
    }

    private static PlayState animateLid(AnimationTest<RoverPlatform> test) {
        if (test.animatable().isTrunkOpen()) {
            return test.setAndContinue(OPEN_LID);
        }
        // Nothing to close until it has been opened once.
        return test.controller().getCurrentRawAnimation() == null ? PlayState.STOP : test.setAndContinue(CLOSE_LID);
    }

    private static PlayState animateGarland(AnimationTest<RoverPlatform> test) {
        return RoverSeason.isGarlandTime() ? test.setAndContinue(GARLAND) : PlayState.STOP;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animatableCache;
    }
}
