package com.codelab.web;

import com.codelab.config.CodeLabProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Formats times for pages, in the school's time zone. Templates use it as {@code @dates}, e.g.
 * {@code ${@dates.format(assignment.dueAt)}}: Thymeleaf can call any Spring bean by name.
 */
@Component("dates")
public class Dates {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("EEE d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);

    private final ZoneId zone;
    private final Clock clock;

    public Dates(CodeLabProperties properties, Clock clock) {
        this.zone = properties.timeZone();
        this.clock = clock;
    }

    public ZoneId zone() {
        return zone;
    }

    /** "Mon 12 Jan 2027, 11:59 PM" */
    public String format(Instant instant) {
        return instant == null ? "" : FULL.format(instant.atZone(zone));
    }

    /** "12 Jan, 11:59 PM" */
    public String brief(Instant instant) {
        return instant == null ? "" : SHORT.format(instant.atZone(zone));
    }

    /** "in 3 days", "in 5 hours", "2 minutes ago" */
    public String relative(Instant instant) {
        if (instant == null) {
            return "";
        }
        Duration difference = Duration.between(Instant.now(clock), instant);
        boolean future = !difference.isNegative();
        Duration size = difference.abs();
        String amount;
        if (size.toDays() >= 1) {
            amount = plural(size.toDays(), "day");
        } else if (size.toHours() >= 1) {
            amount = plural(size.toHours(), "hour");
        } else if (size.toMinutes() >= 1) {
            amount = plural(size.toMinutes(), "minute");
        } else {
            return future ? "in less than a minute" : "just now";
        }
        return future ? "in " + amount : amount + " ago";
    }

    public boolean isPast(Instant instant) {
        return instant != null && instant.isBefore(Instant.now(clock));
    }

    private static String plural(long count, String unit) {
        return count + " " + unit + (count == 1 ? "" : "s");
    }
}
