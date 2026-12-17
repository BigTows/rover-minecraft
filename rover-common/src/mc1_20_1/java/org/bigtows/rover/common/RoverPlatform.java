package org.bigtows.rover.common;

import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.Animation.LoopType;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.AnimationState;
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
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, RoverTuning.MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, RoverTuning.MOVEMENT_SPEED);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TRUNK_OPEN, false);
    }

    protected boolean isNight() {
        return level().isNight();
    }

    public boolean isTrunkOpen() {
        return entityData.get(TRUNK_OPEN);
    }

    protected void syncTrunkOpen(boolean open) {
        entityData.set(TRUNK_OPEN, open);
    }

    protected Goal createFleeGoal(double speed) {
        return new PanicGoal(this, speed);
    }

    protected Goal createFollowGoal(double speed, float start, float stop) {
        return new FollowOwnerGoal(this, speed, start, stop, false);
    }

    protected void takeOne(Player player, ItemStack stack) {
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
    }

    protected void showHint(Player player, Component text) {
        player.displayClientMessage(text, true);
    }

    /** Replaces the vanilla version, which would grant the pet advancement "Best Friends Forever". */
    @Override
    public void tame(Player player) {
        setTame(true);
        setOwnerUUID(player.getUUID());
        if (player instanceof ServerPlayer owner) {
            Advancement advancement = owner.level().getServer().getAdvancements().getAdvancement(RoverContent.id("get_rover"));
            if (advancement != null) {
                owner.getAdvancements().award(advancement, "got_rover");
            }
        }
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        getTrunk().removeAllItems().forEach(this::spawnAtLocation);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (light.getPlaced() != null) {
            tag.putLong("Light", light.getPlaced().asLong());
        }
        NonNullList<ItemStack> items = NonNullList.withSize(getTrunk().getContainerSize(), ItemStack.EMPTY);
        for (int slot = 0; slot < items.size(); slot++) {
            items.set(slot, getTrunk().getItem(slot));
        }
        tag.put("Trunk", ContainerHelper.saveAllItems(new CompoundTag(), items));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        light.setPlaced(tag.contains("Light") ? BlockPos.of(tag.getLong("Light")) : null);
        NonNullList<ItemStack> items = NonNullList.withSize(getTrunk().getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag.getCompound("Trunk"), items);
        for (int slot = 0; slot < items.size(); slot++) {
            getTrunk().setItem(slot, items.get(slot));
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player) {
            return false; // also covers arrows and the like
        }
        if (!level().isClientSide() && !isInvulnerableTo(source)) {
            setOrderedToSit(false);
        }
        return super.hurt(source, amount);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 0.7F;
    }

    /** Later versions use an entity type tag for this. */
    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Stands in for the water movement attribute of later versions. */
    @Override
    protected float getWaterSlowDown() {
        return 0.9F;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<RoverPlatform>(this, "motion", BLEND_TICKS, RoverPlatform::animateMotion));
        controllers.add(new AnimationController<RoverPlatform>(this, "lid", 0, RoverPlatform::animateLid));
        controllers.add(new AnimationController<RoverPlatform>(this, "garland", 0, RoverPlatform::animateGarland));
    }

    private static PlayState animateMotion(AnimationState<RoverPlatform> test) {
        RoverPlatform rover = test.getAnimatable();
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

    private static PlayState animateLid(AnimationState<RoverPlatform> test) {
        if (test.getAnimatable().isTrunkOpen()) {
            return test.setAndContinue(OPEN_LID);
        }
        // Nothing to close until it has been opened once.
        return test.getController().getCurrentRawAnimation() == null ? PlayState.STOP : test.setAndContinue(CLOSE_LID);
    }

    private static PlayState animateGarland(AnimationState<RoverPlatform> test) {
        return RoverSeason.isGarlandTime() ? test.setAndContinue(GARLAND) : PlayState.STOP;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animatableCache;
    }
}
