package org.bigtows.rover.common;

import org.bigtows.rover.core.RoverTuning;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;

/** The cargo box. Keeps the lid open while somebody looks inside. */
final class RoverTrunk extends SimpleContainer {
    private static final double REACH_BUFFER = 4.0;

    private final RoverEntity rover;
    private int viewers;

    RoverTrunk(RoverEntity rover) {
        super(RoverTuning.TRUNK_SIZE);
        this.rover = rover;
    }

    @Override
    public boolean stillValid(Player player) {
        return rover.isAlive() && rover.isOwnedBy(player) && player.canInteractWithEntity(rover, REACH_BUFFER);
    }

    @Override
    public void startOpen(Player user) {
        viewers++;
        rover.setTrunkOpen(true);
    }

    @Override
    public void stopOpen(Player user) {
        viewers = Math.max(0, viewers - 1);
        rover.setTrunkOpen(viewers > 0);
    }
}
