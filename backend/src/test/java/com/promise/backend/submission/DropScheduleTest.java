package com.promise.backend.submission;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class DropScheduleTest {
    private final DropSchedule schedule = new DropSchedule("2026-12-21", "America/New_York");

    @Test
    void firstDropStartsAtLocalMidnightAndLastsTwoWeeks() {
        var drop = schedule.windowAt(Instant.parse("2026-12-21T05:00:00Z"));
        assertEquals(Instant.parse("2026-12-21T05:00:00Z"), drop.start().toInstant());
        assertEquals(Instant.parse("2027-01-04T05:00:00Z"), drop.end().toInstant());
        assertEquals(drop, schedule.windowAt(Instant.parse("2027-01-04T04:59:59Z")));
    }

    @Test
    void nextDropStartsWhenThePreviousOneEnds() {
        var drop = schedule.windowAt(Instant.parse("2027-01-04T05:00:00Z"));
        assertEquals(Instant.parse("2027-01-04T05:00:00Z"), drop.start().toInstant());
    }

    @Test
    void dropsStillStartAtLocalMidnightAfterDaylightSavingChanges() {
        var drop = schedule.windowAt(Instant.parse("2027-03-20T12:00:00Z"));
        assertEquals(Instant.parse("2027-03-15T04:00:00Z"), drop.start().toInstant());
    }
}
