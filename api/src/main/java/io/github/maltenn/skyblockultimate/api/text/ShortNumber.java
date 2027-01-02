package io.github.maltenn.skyblockultimate.api.text;

import java.util.Locale;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * The one short form of a number on cards, in tooltips and in alerts: {@code 999}, {@code 1.2k}, {@code 52k},
 * {@code 4.5B}. One decimal at most, halves up, and never a trailing zero; what rounds up to 1,000 moves to the next unit
 * ({@code 1M}, not {@code 1000k}). Use this instead of a formatter of your own, unless a number has to round
 * one way only (a stock that must not look larger than it is).
 */
@Experimental
public final class ShortNumber {
    private static final String[] UNITS = {"", "k", "M", "B", "T"};

    private ShortNumber() {
    }

    /** Whole below 1,000: {@code 170}. */
    public static String of(long value) {
        return value > -1_000 && value < 1_000 ? Long.toString(value) : of((double) value);
    }

    /** One decimal also below 1,000: {@code 170.5}. A loss has the real minus sign ({@code −1.2k}): this text is read, never parsed. */
    public static String of(double value) {
        double size = Math.abs(value);
        double step = 0.1; // a tenth of the unit; dividing once keeps 2,550,000 at exactly 25.5 steps
        int unit = 0;
        while (size / step >= 9_999.5 && unit < UNITS.length - 1) {
            step = unit == 0 ? 100 : step * 1_000;
            unit++;
        }
        long tenths = unit == 0 ? Math.round(size * 10) : Math.round(size / step);
        var text = new StringBuilder(8);
        if (value < 0 && tenths > 0) text.append('−');
        text.append(tenths / 10);
        if (tenths % 10 != 0) text.append('.').append(tenths % 10);
        return text.append(UNITS[unit]).toString();
    }

    /** Every digit, with a comma between the thousands: {@code 1,250}. */
    public static String grouped(long value) {
        return String.format(Locale.ROOT, "%,d", value).replace('-', '−');
    }
}
