package io.github.maltenn.skyblockultimate.features.items;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Number formats shared by this module's widgets. */
final class Format {
    // Features format on the client thread. DecimalFormat itself is mutable.
    private static final ThreadLocal<DecimalFormat> ONE = ThreadLocal.withInitial(
            () -> new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)));
    private static final String[] UNITS = {"k", "M", "B", "T"};
    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};

    private Format() {
    }

    /** 999, 1.2k, 12.3k, 1.2M, 4.5B; negative numbers keep their sign. */
    static String shortNumber(double value) {
        double abs = Math.abs(value);
        String sign = value < 0 ? "-" : "";
        if (abs < 1_000) {
            return sign + one(abs);
        }
        double scaled = abs;
        int unit = -1;
        while (scaled >= 1_000 && unit < UNITS.length - 1) {
            scaled /= 1_000;
            unit++;
        }
        if (scaled >= 999.95 && unit < UNITS.length - 1) {
            scaled /= 1_000;
            unit++;
        }
        return sign + one(scaled) + UNITS[unit];
    }

    /** Coins: one decimal below 1,000 (170.5), otherwise short (1.2M). */
    static String coins(double value) {
        if (Math.abs(value) < 1_000) {
            return one(value);
        }
        return shortNumber(value);
    }

    /** 1 to I, 5 to V, up to 12 (the highest minion tier); other numbers stay digits. */
    static String roman(int value) {
        return value >= 1 && value <= 12 ? ROMAN[value] : Integer.toString(value);
    }

    private static String one(double value) {
        return ONE.get().format(value);
    }
}
