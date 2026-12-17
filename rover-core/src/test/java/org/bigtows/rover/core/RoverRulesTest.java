package org.bigtows.rover.core;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RoverRulesTest {
    @Test
    void wildRoverIsTamedWithIronOnly() {
        assertEquals(RoverInteraction.TRY_TAME, RoverInteraction.resolve(false, false, false, true, true));
        assertEquals(RoverInteraction.NONE, RoverInteraction.resolve(false, false, false, false, false));
        assertEquals(RoverInteraction.NONE, RoverInteraction.resolve(false, false, true, false, false));
    }

    @Test
    void strangersCannotOpenTrunkOrCommand() {
        for (boolean sneaking : new boolean[] {true, false}) {
            for (boolean iron : new boolean[] {true, false}) {
                assertEquals(RoverInteraction.NONE, RoverInteraction.resolve(true, false, sneaking, true, iron));
            }
        }
    }

    @Test
    void ownerControls() {
        assertEquals(RoverInteraction.OPEN_TRUNK, RoverInteraction.resolve(true, true, false, true, false));
        assertEquals(RoverInteraction.TOGGLE_SIT, RoverInteraction.resolve(true, true, true, true, true));
        assertEquals(RoverInteraction.REPAIR, RoverInteraction.resolve(true, true, false, true, true));
        assertEquals(RoverInteraction.OPEN_TRUNK, RoverInteraction.resolve(true, true, false, false, true));
    }

    @Test
    void motionPriority() {
        assertEquals(RoverMotion.SWIM, RoverMotion.resolve(true, true, true, true));
        assertEquals(RoverMotion.WALK, RoverMotion.resolve(false, true, true, false));
        assertEquals(RoverMotion.SIT, RoverMotion.resolve(false, true, false, true), "pushed while sitting");
        assertEquals(RoverMotion.DANCE, RoverMotion.resolve(false, false, true, true));
        assertEquals(RoverMotion.SIT, RoverMotion.resolve(false, false, false, true));
        assertEquals(RoverMotion.IDLE, RoverMotion.resolve(false, false, false, false));
    }

    @Test
    void wheelsKeepFoldedWhileBobbingButUnfoldAshore() {
        SwimTracker swim = new SwimTracker();
        swim.tick(0.2, true);
        assertFalse(swim.isSwimming(), "shallow water");
        swim.tick(0.6, false);
        assertTrue(swim.isSwimming());
        for (int tick = 0; tick < 100; tick++) {
            swim.tick(0.1, false);
        }
        assertTrue(swim.isSwimming(), "floating high in the water");
        swim.tick(0.0, false);
        assertTrue(swim.isSwimming(), "bobbing above the surface");
        swim.tick(0.0, true);
        assertFalse(swim.isSwimming(), "ashore");
    }

    @Test
    void garlandSeason() {
        for (String day : new String[] {"2026-12-17", "2026-12-31", "2027-01-01", "2027-01-10", "2027-12-17"}) {
            assertTrue(RoverSeason.isGarlandTime(LocalDate.parse(day)), day);
        }
        for (String day : new String[] {"2026-12-16", "2027-01-11", "2028-02-29", "2027-07-01"}) {
            assertFalse(RoverSeason.isGarlandTime(LocalDate.parse(day)), day);
        }
    }
}
