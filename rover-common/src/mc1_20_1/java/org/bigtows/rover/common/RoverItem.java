package org.bigtows.rover.common;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.gameevent.GameEvent;

/** The crafted rover. Unlike the spawn egg, it belongs to whoever puts it down. */
public final class RoverItem extends Item {
    private final Supplier<EntityType<RoverEntity>> rover;

    RoverItem(Properties properties, Supplier<EntityType<RoverEntity>> rover) {
        super(properties);
        this.rover = rover;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos clicked = context.getClickedPos();
        boolean replaceable = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty();
        BlockPos target = replaceable ? clicked : clicked.relative(context.getClickedFace());
        RoverEntity placed = rover.get().spawn(level, context.getItemInHand(), player, target,
                MobSpawnType.SPAWN_EGG, true, !replaceable);
        if (placed == null) {
            return InteractionResult.FAIL;
        }
        placed.tame(player);
        if (!player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        level.gameEvent(player, GameEvent.ENTITY_PLACE, target);
        return InteractionResult.SUCCESS;
    }
}
