package com.promise.backend.submission;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class DropSchedule {
    private static final int DROP_LENGTH_DAYS = 14;

    public record DropWindow(OffsetDateTime start, OffsetDateTime end) {}

    private final LocalDate firstDropStart;
    private final ZoneId timezone;

    public DropSchedule(@Value("${drop.start-date}") String startDate, @Value("${drop.timezone}") String timezone) {
        this.firstDropStart = LocalDate.parse(startDate);
        this.timezone = ZoneId.of(timezone);
    }

    public DropWindow windowAt(Instant moment) {
        long days =
                ChronoUnit.DAYS.between(firstDropStart, moment.atZone(timezone).toLocalDate());
        long dropsSinceFirst = Math.floorDiv(days, DROP_LENGTH_DAYS);
        LocalDate start = firstDropStart.plusDays(dropsSinceFirst * DROP_LENGTH_DAYS);
        return new DropWindow(midnight(start), midnight(start.plusDays(DROP_LENGTH_DAYS)));
    }

    private OffsetDateTime midnight(LocalDate date) {
        return date.atStartOfDay(timezone).toOffsetDateTime();
    }
}
