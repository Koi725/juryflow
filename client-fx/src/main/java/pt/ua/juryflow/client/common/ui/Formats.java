package pt.ua.juryflow.client.common.ui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Display formats: dates in the computer's time zone, grades with two decimals. */
public final class Formats {

    public static final String EMPTY = "—";
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.UK);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK);

    private Formats() {
    }

    public static String dateTime(Instant instant) {
        return instant == null ? EMPTY : DATE_TIME.format(instant.atZone(ZoneId.systemDefault()));
    }

    /** "30 Dec 2026, 14:00" in the given zone. */
    public static String dateTime(Instant instant, ZoneId zone) {
        return instant == null ? EMPTY : DATE_TIME.format(instant.atZone(zone));
    }

    /** A sortable value for text made by {@link #dateTime}: the time it shows, or the earliest for a dash. */
    public static java.time.LocalDateTime dateTimeOrder(String shown) {
        try {
            return java.time.LocalDateTime.parse(shown, DATE_TIME);
        } catch (RuntimeException e) {
            return java.time.LocalDateTime.MIN;
        }
    }

    public static String date(Instant instant) {
        return instant == null ? EMPTY : DATE.format(instant.atZone(ZoneId.systemDefault()));
    }

    /** "14.37"; a dash when there is no grade. */
    public static String grade(BigDecimal value) {
        return value == null ? EMPTY : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public static String grade(Double value) {
        return value == null ? EMPTY : grade(BigDecimal.valueOf(value));
    }

    /** "92.9%" from a 0-1 ratio. */
    public static String percent(double ratio) {
        return BigDecimal.valueOf(ratio * 100).setScale(1, RoundingMode.HALF_UP).toPlainString() + "%";
    }

    /** "1.2 MB", "340 KB". */
    public static String fileSize(long bytes) {
        if (bytes >= 1024 * 1024) {
            return BigDecimal.valueOf(bytes / (1024.0 * 1024.0)).setScale(1, RoundingMode.HALF_UP) + " MB";
        }
        return Math.max(1, Math.round(bytes / 1024.0)) + " KB";
    }

    public static String orDash(String text) {
        return text == null || text.isBlank() ? EMPTY : text;
    }
}
