package org.bigtows.rover.core;

/** Decides when the wheels fold, without flickering while the rover bobs on the surface. */
public final class SwimTracker {
    private static final double START_DEPTH = 0.35;
    private static final int SURFACE_GRACE_TICKS = 8;

    private int graceTicks;

    /** Call once per tick. Shallow water does not count: the rover drives through it. */
    public void tick(double waterDepth, boolean onGround) {
        // Floating, it sits only 0.1-0.3 deep, so once it swims any contact with water counts.
        boolean afloat = isSwimming() && waterDepth > 0.0 && !onGround;
        if (waterDepth > START_DEPTH || afloat) {
            graceTicks = SURFACE_GRACE_TICKS;
        } else if (onGround) {
            graceTicks = 0;
        } else if (graceTicks > 0) {
            graceTicks--;
        }
    }

    public boolean isSwimming() {
        return graceTicks > 0;
    }
}
