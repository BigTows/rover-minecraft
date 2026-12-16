package org.bigtows.rover.common;

import org.bigtows.rover.core.RoverInteraction;
import org.bigtows.rover.core.RoverMotion;
import org.bigtows.rover.core.RoverTuning;
import org.bigtows.rover.core.SwimTracker;
import java.util.EnumSet;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.object.LoopType;
import software.bernie.geckolib.animation.object.PlayState;
import software.bernie.geckolib.animation.state.AnimationTest;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Delivery rover: follows its owner like a wolf but never fights, floats with folded wheels and carries a chest. */
public class RoverEntity extends TamableAnimal implements GeoEntity {
    private static final EntityDataAccessor<Boolean> TRUNK_OPEN =
            SynchedEntityData.defineId(RoverEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int BLEND_TICKS = 5;
    private static final double MOVING_THRESHOLD = 0.01;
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

    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);
    private final SwimTracker swimTracker = new SwimTracker();
    private final RoverTrunk trunk = new RoverTrunk(this);
    private @Nullable BlockPos jukebox;

    public RoverEntity(EntityType<? extends RoverEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, RoverTuning.MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, RoverTuning.MOVEMENT_SPEED)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, RoverTuning.WATER_MOVEMENT_EFFICIENCY);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TamableAnimalPanicGoal(RoverTuning.FLEE_SPEED));
        goalSelector.addGoal(2, new WaitWhileTrunkOpenGoal());
        goalSelector.addGoal(3, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.0, RoverTuning.FOLLOW_START, RoverTuning.FOLLOW_STOP));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TRUNK_OPEN, false);
    }

    // --- interaction -------------------------------------------------------------------------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        RoverInteraction action = RoverInteraction.resolve(isTame(), isOwnedBy(player), player.isSecondaryUseActive(),
                getHealth() < getMaxHealth(), held.is(Items.IRON_INGOT));
        if (action == RoverInteraction.NONE) {
            return super.mobInteract(player, hand);
        }
        if (!level().isClientSide()) {
            switch (action) {
                case TRY_TAME -> tryToTame(player, held);
                case REPAIR -> repair(player, held);
                case TOGGLE_SIT -> toggleSit(player);
                case OPEN_TRUNK -> openTrunk(player);
                default -> { }
            }
        }
        return InteractionResult.SUCCESS;
    }

    private void tryToTame(Player player, ItemStack ingot) {
        ingot.consume(1, player);
        if (random.nextInt(RoverTuning.TAME_CHANCE) == 0) {
            tame(player);
            navigation.stop();
            level().broadcastEntityEvent(this, (byte) 7);
        } else {
            level().broadcastEntityEvent(this, (byte) 6);
        }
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

    private void repair(Player player, ItemStack ingot) {
        ingot.consume(1, player);
        heal(RoverTuning.REPAIR_AMOUNT);
        playSound(SoundEvents.IRON_GOLEM_REPAIR, 0.7F, 1.3F);
    }

    private void toggleSit(Player player) {
        setOrderedToSit(!isOrderedToSit());
        jumping = false;
        navigation.stop();
        player.displayClientMessage(Component.translatable(isOrderedToSit() ? "message.rover.stay" : "message.rover.follow"), true);
    }

    private void openTrunk(Player player) {
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, viewer) -> ChestMenu.threeRows(id, inventory, trunk), getDisplayName()));
    }

    // --- trunk -------------------------------------------------------------------------------

    public SimpleContainer getTrunk() {
        return trunk;
    }

    public boolean isTrunkOpen() {
        return entityData.get(TRUNK_OPEN);
    }

    void setTrunkOpen(boolean open) {
        if (open != isTrunkOpen()) {
            entityData.set(TRUNK_OPEN, open);
            playSound(open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, 0.5F, 1.2F);
        }
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        trunk.removeAllItems().forEach(stack -> spawnAtLocation(level, stack));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        ContainerHelper.saveAllItems(output.child("Trunk"), trunk.getItems());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        trunk.clearContent();
        ContainerHelper.loadAllItems(input.childOrEmpty("Trunk"), trunk.getItems());
    }

    // --- behaviour ---------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        swimTracker.tick(getFluidHeight(FluidTags.WATER), onGround());
    }

    @Override
    public void aiStep() {
        if (jukebox != null && (!jukebox.closerToCenterThan(position(), RoverTuning.JUKEBOX_RANGE)
                || !level().getBlockState(jukebox).is(Blocks.JUKEBOX))) {
            jukebox = null;
        }
        super.aiStep();
    }

    /** Called on the client only, the same way parrots learn about music. */
    @Override
    public void setRecordPlayingNearby(BlockPos pos, boolean playing) {
        jukebox = playing ? pos : null;
    }

    public RoverMotion getMotion() {
        return RoverMotion.resolve(swimTracker.isSwimming(), horizontalStep() > MOVING_THRESHOLD, jukebox != null,
                isInSittingPose());
    }

    private double horizontalStep() {
        return Math.hypot(getX() - xo, getZ() - zo);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (!isInvulnerableTo(level, source)) {
            setOrderedToSit(false);
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.COPPER_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.COPPER_BREAK;
    }

    private final class WaitWhileTrunkOpenGoal extends Goal {
        WaitWhileTrunkOpenGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return isTrunkOpen();
        }

        @Override
        public void start() {
            navigation.stop();
        }
    }

    // --- animation ---------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<RoverEntity>("motion", BLEND_TICKS, RoverEntity::animateMotion));
        controllers.add(new AnimationController<RoverEntity>("lid", 0, RoverEntity::animateLid));
    }

    private static PlayState animateMotion(AnimationTest<RoverEntity> test) {
        RoverEntity rover = test.animatable();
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

    private static PlayState animateLid(AnimationTest<RoverEntity> test) {
        if (test.animatable().isTrunkOpen()) {
            return test.setAndContinue(OPEN_LID);
        }
        // Nothing to close until it has been opened once.
        return test.controller().getCurrentRawAnimation() == null ? PlayState.STOP : test.setAndContinue(CLOSE_LID);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animatableCache;
    }
}
