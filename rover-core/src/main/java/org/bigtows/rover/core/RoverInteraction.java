package org.bigtows.rover.core;

/** What a right click on the rover does. */
public enum RoverInteraction {
    NONE,
    TRY_TAME,
    REPAIR,
    TOGGLE_SIT,
    OPEN_TRUNK;

    /** Iron both tames a wild rover and repairs a tame one. */
    public static RoverInteraction resolve(boolean tame, boolean owner, boolean sneaking, boolean damaged, boolean holdingIron) {
        if (!tame) {
            return holdingIron ? TRY_TAME : NONE;
        }
        if (!owner) {
            return NONE;
        }
        if (sneaking) {
            return TOGGLE_SIT;
        }
        return holdingIron && damaged ? REPAIR : OPEN_TRUNK;
    }
}
