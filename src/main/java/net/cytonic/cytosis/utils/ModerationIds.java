package net.cytonic.cytosis.utils;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;

import lombok.experimental.UtilityClass;

import static java.time.temporal.ChronoField.DAY_OF_MONTH;
import static java.time.temporal.ChronoField.MONTH_OF_YEAR;
import static java.time.temporal.ChronoField.YEAR;

@UtilityClass
public final class ModerationIds {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final DateTimeFormatter DATE_FORMAT =
        new DateTimeFormatterBuilder()
            .appendValueReduced(YEAR, 2, 2, 2000)
            .appendValue(MONTH_OF_YEAR, 2)
            .appendValue(DAY_OF_MONTH, 2)
            .toFormatter();

    public static String newMuteId() {
        return newId("M");
    }

    public static String newBanId() {
        return newId("B");
    }

    private static String newId(String prefix) {
        StringBuilder suffix = new StringBuilder(4);

        for (int i = 0; i < 5; i++) {
            suffix.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }

        return prefix + LocalDate.now().format(DATE_FORMAT)
            + "-" + suffix;
    }
}
