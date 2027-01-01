package net.cytonic.cytosis.utils;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jetbrains.annotations.Nullable;

/**
 * A class handling parsing of duration strings
 */
public final class DurationParser {

    private static final Pattern PATTERN = Pattern.compile("(\\d+)([ydhms])");

    /**
     * The default constructor
     */
    private DurationParser() {
    }

    /**
     * Parses a duration from a string akin to "1y5d6h23m12s" `-1` provides a null, representing a permanant value
     *
     * @param input The string to parse the value from
     * @return null if the duration is permanant, returns {@link Instant#now()} if the input doesn't contain any
     * parsable data, or an {@link Instant} with the specified duration from now.
     */
    @Nullable
    public static Instant parseInstant(String input) {
        if (input == null) {
            return null;
        }
        Duration duration = parse(input);
        if (duration == null) {
            return null;
        }
        try {
            return Instant.now().plus(duration);
        } catch (DateTimeException | ArithmeticException e) {
            throw new IllegalArgumentException("Duration is too long: " + input, e);
        }
    }

    /**
     * Parses a duration from a string akin to "1y5d6h23m12s" `-1` provides a null, representing a permanant value
     *
     * @param input The string to parse the value from
     * @return null if the duration is permanant, returns {@link Instant#now()} if the input doesn't contain any
     * parsable data, or an {@link Instant} with the specified duration from now.
     */
    @Nullable
    public static Duration parse(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("Duration must not be empty");
        }
        if (input.equalsIgnoreCase("-1")) {
            return null;
        }

        String normalized = input.trim();
        Matcher matcher = PATTERN.matcher(normalized);
        Duration duration = Duration.ZERO;
        int position = 0;

        while (matcher.find()) {
            String separator = normalized.substring(position, matcher.start());
            if (!separator.isEmpty() && !separator.isBlank()) {
                throw new IllegalArgumentException("Invalid duration: " + input);
            }
            long amount = Long.parseLong(matcher.group(1));
            String unit = matcher.group(2);

            duration = switch (unit) {
                case "y" -> duration.plusDays(Math.multiplyExact(amount, 365));
                case "d" -> duration.plusDays(amount);
                case "h" -> duration.plusHours(amount);
                case "m" -> duration.plusMinutes(amount);
                case "s" -> duration.plusSeconds(amount);
                default -> duration;
            };
            position = matcher.end();
        }
        String remainder = normalized.substring(position);
        if (!remainder.isEmpty() && !remainder.isBlank()) {
            throw new IllegalArgumentException("Invalid duration: " + input);
        }
        return duration;
    }

    /**
     * Converts an Instant to a duration string
     *
     * @param instant The instant to convert to duration string
     * @param spacing The spacing between tokens; a spacing of " " would result a string similar to "1y 29d 4h 10m 3s"
     * @return The duration string representing the duration from now to the given instant
     */
    public static String unparse(@Nullable Instant instant, String spacing) {
        if (instant == null) {
            return null;
        }

        Duration duration = Duration.between(Instant.now(), instant);
        if (duration.isNegative()) {
            duration = Duration.between(instant, Instant.now()); // work for inverted durations
        }
        return unparse(duration, spacing);
    }

    /**
     * Converts an duration to a string
     *
     * @param duration The duration to convert to string
     * @param spacing  The spacing between tokens; a spacing of " " would result a string similar to "1y 29d 4h 10m 3s"
     * @return The duration string representing the duration
     */
    public static String unparse(@Nullable Duration duration, String spacing) {
        if (duration == null) {
            return null;
        }

        long years = Math.abs(duration.toDays() / 365);
        long days = Math.abs(duration.toDays() % 365);
        long hours = Math.abs(duration.toHours() % 24);
        long minutes = Math.abs(duration.toMinutes() % 60);
        long seconds = Math.abs(duration.getSeconds() % 60);

        StringBuilder builder = new StringBuilder();

        if (years > 0) {
            builder.append(years).append("y").append(spacing);
        }
        if (days > 0) {
            builder.append(days).append("d").append(spacing);
        }
        if (hours > 0) {
            builder.append(hours).append("h").append(spacing);
        }
        if (minutes > 0) {
            builder.append(minutes).append("m").append(spacing);
        }
        if (seconds > 0) {
            builder.append(seconds).append("s").append(spacing);
        } else {
            builder.append("<1s").append(spacing);
        }

        return builder.toString().trim();
    }

    /**
     * Converts an Instant to a duration string with full timeunits written out
     *
     * @param instant The instant to convert to duration string
     * @return The duration string representing the duration from now to the given instant
     */
    public static String unparseFull(@Nullable Instant instant) {
        if (instant == null) {
            return null;
        }
        Duration duration = Duration.between(Instant.now(), instant);
        if (duration.isNegative()) {
            duration = Duration.between(instant, Instant.now()); // work for inverted durations
        }

        long years = duration.toDays() / 365;
        long days = duration.toDays() % 365;
        long hours = duration.toHours() % 24;
        long minutes = duration.toMinutes() % 60;
        long seconds = duration.getSeconds() % 60;

        StringBuilder builder = new StringBuilder();

        if (years > 1) {
            builder.append(years).append(" Years ");
        } else if (years == 1) {
            builder.append(years).append(" Year ");
        }
        if (days > 1) {
            builder.append(days).append(" Days ");
        } else if (days == 1) {
            builder.append(days).append(" Day ");
        }
        if (hours > 1) {
            builder.append(hours).append(" Hours ");
        } else if (hours == 1) {
            builder.append(hours).append(" Hour ");
        }
        if (minutes > 1) {
            builder.append(minutes).append(" Minutes ");
        } else if (minutes == 1) {
            builder.append(minutes).append(" Minute ");
        }
        if (seconds > 1) {
            builder.append(seconds).append(" Seconds");
        } else if (seconds == 1) {
            builder.append(seconds).append(" Second");
        } else {
            builder.append("Less than 1 Second");
        }

        return builder.toString();
    }

    /**
     * Describes how long a punishment lasts, for use in a sentence.
     *
     * @param expiry when the punishment ends, or null if it is permanent
     * @return "permanently", or "for" followed by the full duration
     */
    public static String describePunishment(@Nullable Instant expiry) {
        return expiry == null ? "permanently" : "for " + unparseFull(expiry);
    }
}
