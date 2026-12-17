package org.bigtows.rover.common;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import org.bigtows.rover.core.RoverTuning;
import org.jspecify.annotations.Nullable;

/**
 * Light around the rover. The game only lights the world from blocks, so an invisible light block follows the rover.
 * Server side only. Its place is saved with the rover, otherwise unloading the chunk would leave the block behind.
 */
final class RoverLight {
    private static final int FLAGS = Block.UPDATE_CLIENTS;
    private @Nullable BlockPos placed;

    void update(Level level, BlockPos feet, boolean shining) {
        if (placed != null && !level.getBlockState(placed).is(Blocks.LIGHT)) {
            placed = null; // somebody built there
        }
        if (!shining) {
            remove(level);
            return;
        }
        if (placed != null && (placed.equals(feet) || placed.equals(feet.above()) && !isFree(level, feet))) {
            return;
        }
        BlockPos next = isFree(level, feet) ? feet.immutable() : isFree(level, feet.above()) ? feet.above() : null;
        BlockPos previous = placed;
        if (next != null) {
            boolean water = level.getBlockState(next).is(Blocks.WATER);
            level.setBlock(next, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, RoverTuning.NIGHT_LIGHT)
                    .setValue(LightBlock.WATERLOGGED, water), FLAGS);
        }
        // After the new one is there, so that it does not go dark in between.
        remove(level, previous);
        placed = next;
    }

    void remove(Level level) {
        remove(level, placed);
        placed = null;
    }

    private static void remove(Level level, @Nullable BlockPos pos) {
        if (pos == null) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.LIGHT)) {
            level.setBlock(pos, state.getValue(LightBlock.WATERLOGGED) ? Blocks.WATER.defaultBlockState()
                    : Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    private static boolean isFree(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.is(Blocks.WATER) && state.getFluidState().is(Fluids.WATER);
    }

    @Nullable BlockPos getPlaced() {
        return placed;
    }

    void setPlaced(@Nullable BlockPos pos) {
        placed = pos;
    }
}
