package org.bigtows.rover.core;

import java.time.LocalDate;
import java.time.MonthDay;

/** When the rover wears its New Year garland. */
public final class RoverSeason {
    /** Both days are included. The season runs over the end of the year. */
    public static final MonthDay GARLAND_FROM = MonthDay.of(12, 17);
    public static final MonthDay GARLAND_UNTIL = MonthDay.of(1, 10);

    private RoverSeason() {
    }

    /** By the clock of the computer this runs on. */
    public static boolean isGarlandTime() {
        return isGarlandTime(LocalDate.now());
    }

    public static boolean isGarlandTime(LocalDate date) {
        MonthDay day = MonthDay.from(date);
        return !day.isBefore(GARLAND_FROM) || !day.isAfter(GARLAND_UNTIL);
    }
}
