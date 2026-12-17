package org.bigtows.rover.core;

/** Balance numbers shared by every platform. */
public final class RoverTuning {
    public static final double MAX_HEALTH = 30.0;
    public static final double MOVEMENT_SPEED = 0.3;
    /** Speed multiplier while driving away from danger. */
    public static final double FLEE_SPEED = 1.5;
    public static final double WATER_MOVEMENT_EFFICIENCY = 0.8;

    /** One in this many iron ingots tames the rover, like a wolf. */
    public static final int TAME_CHANCE = 3;
    public static final float REPAIR_AMOUNT = 10.0F;

    public static final int TRUNK_ROWS = 3;
    public static final int TRUNK_SIZE = TRUNK_ROWS * 9;

    /** Starts driving to the owner beyond this distance, in blocks; wolves wait until 10. */
    public static final float FOLLOW_START = 6.0F;
    public static final float FOLLOW_STOP = 2.5F;

    /** Light level around the rover at night; a torch is 14. */
    public static final int NIGHT_LIGHT = 12;

    public static final double JUKEBOX_RANGE = 3.46;

    /** The model is 1.4 blocks long; scaled down so it fits through one-block gaps. */
    public static final float MODEL_SCALE = 0.7F;

    private RoverTuning() {
    }
}
