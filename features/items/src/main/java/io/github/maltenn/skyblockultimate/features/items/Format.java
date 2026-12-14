package io.github.maltenn.skyblockultimate.features.items;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Number formats shared by this module's widgets. */
final class Format {
    private Format() {
    }

    /** 999, 1.2k, 12.3k, 1.2M, 4.5B; negative numbers keep their sign. */
    static String shortNumber(double value) {
        double abs = Math.abs(value);
        String sign = value < 0 ? "-" : "";
        if (abs < 1_000) {
            return sign + one(abs);
        }
        String[] units = {"k", "M", "B", "T"};
        double scaled = abs;
        int unit = -1;
        while (scaled >= 1_000 && unit < units.length - 1) {
            scaled /= 1_000;
            unit++;
        }
        if (scaled >= 999.95 && unit < units.length - 1) {
            scaled /= 1_000;
            unit++;
        }
        return sign + one(scaled) + units[unit];
    }

    /** Coins: one decimal below 1,000 (170.5), otherwise short (1.2M). */
    static String coins(double value) {
        if (Math.abs(value) < 1_000) {
            return new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value);
        }
        return shortNumber(value);
    }

    /** 1 to I, 5 to V, up to 12 (the highest minion tier); other numbers stay digits. */
    static String roman(int value) {
        String[] numerals = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};
        return value >= 1 && value <= 12 ? numerals[value] : Integer.toString(value);
    }

    private static String one(double value) {
        return new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value);
    }
}
