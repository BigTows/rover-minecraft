package org.bigtows.rover.common;

import org.bigtows.rover.core.RoverInteraction;
import org.bigtows.rover.core.RoverMotion;
import org.bigtows.rover.core.RoverTuning;
import org.bigtows.rover.core.SwimTracker;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/** Delivery rover: follows its owner like a wolf but never fights, floats with folded wheels and carries a chest. */
public class RoverEntity extends RoverPlatform {
    private static final double MOVING_THRESHOLD = 0.01;
    private final SwimTracker swimTracker = new SwimTracker();
    private final RoverTrunk trunk = new RoverTrunk(this);
    private @Nullable BlockPos jukebox;

    public RoverEntity(EntityType<? extends RoverEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, createFleeGoal(RoverTuning.FLEE_SPEED));
        goalSelector.addGoal(2, new WaitWhileTrunkOpenGoal());
        goalSelector.addGoal(3, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(4, createFollowGoal(1.0, RoverTuning.FOLLOW_START, RoverTuning.FOLLOW_STOP));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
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
        takeOne(player, ingot);
        if (random.nextInt(RoverTuning.TAME_CHANCE) == 0) {
            tame(player);
            navigation.stop();
            level().broadcastEntityEvent(this, (byte) 7);
        } else {
            level().broadcastEntityEvent(this, (byte) 6);
        }
    }

    private void repair(Player player, ItemStack ingot) {
        takeOne(player, ingot);
        heal(RoverTuning.REPAIR_AMOUNT);
        playSound(SoundEvents.IRON_GOLEM_REPAIR, 0.7F, 1.3F);
    }

    private void toggleSit(Player player) {
        setOrderedToSit(!isOrderedToSit());
        jumping = false;
        navigation.stop();
        showHint(player, Component.translatable(isOrderedToSit() ? "message.rover.stay" : "message.rover.follow"));
    }

    private void openTrunk(Player player) {
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, viewer) -> ChestMenu.threeRows(id, inventory, trunk), getDisplayName()));
    }

    // --- trunk -------------------------------------------------------------------------------

    @Override
    public SimpleContainer getTrunk() {
        return trunk;
    }

    void setTrunkOpen(boolean open) {
        if (open != isTrunkOpen()) {
            syncTrunkOpen(open);
            playSound(open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, 0.5F, 1.2F);
        }
    }

    // --- behaviour ---------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        swimTracker.tick(getFluidHeight(FluidTags.WATER), onGround());
        if (!level().isClientSide() && !isRemoved()) {
            light.update(level(), blockPosition(), isAlive() && isNight());
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        // An unloaded rover keeps its light: the chunk is already being saved, and the place is saved with the rover.
        if (!level().isClientSide() && reason.shouldDestroy()) {
            light.remove(level());
        }
        super.remove(reason);
    }

    /** In another dimension the game makes a copy and drops the old rover without calling remove. */
    @Override
    public void restoreFrom(Entity original) {
        super.restoreFrom(original);
        light.setPlaced(null);
        if (original instanceof RoverEntity rover) {
            rover.light.remove(rover.level());
        }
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

    @Override
    public RoverMotion getMotion() {
        return RoverMotion.resolve(swimTracker.isSwimming(), horizontalStep() > MOVING_THRESHOLD, jukebox != null,
                isInSittingPose());
    }

    @Override
    protected double horizontalStep() {
        return Math.hypot(getX() - xo, getZ() - zo);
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
}
