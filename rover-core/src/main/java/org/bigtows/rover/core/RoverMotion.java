package org.bigtows.rover.core;

/** The looping motion the rover shows right now. */
public enum RoverMotion {
    IDLE,
    WALK,
    SWIM,
    DANCE,
    SIT;

    /** Distance one wheel turn covers, in blocks, for the unscaled model (7 px wheels). */
    private static final double WHEEL_TURN_BLOCKS = Math.PI * 7.0 / 16.0;

    public static RoverMotion resolve(boolean swimming, boolean moving, boolean musicNearby, boolean sitting) {
        if (swimming) {
            return SWIM;
        }
        // A sitting rover only moves when somebody pushes it, which is not driving.
        if (moving && !sitting) {
            return WALK;
        }
        if (musicNearby) {
            return DANCE;
        }
        return sitting ? SIT : IDLE;
    }

    /** Playback speed that keeps the wheels from sliding; the walk animation turns them once a second. */
    public static double walkPlaybackSpeed(double blocksPerTick) {
        double turnsPerSecond = blocksPerTick * 20.0 / (WHEEL_TURN_BLOCKS * RoverTuning.MODEL_SCALE);
        return Math.max(0.5, Math.min(turnsPerSecond, 3.0));
    }
}
