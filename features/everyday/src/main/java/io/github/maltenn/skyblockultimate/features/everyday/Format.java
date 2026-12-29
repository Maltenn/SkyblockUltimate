package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Number formats shared by this module's widgets. */
final class Format {
    private Format() {
    }

    /** 999, 1.2k, 12.3k, 1.2M, 4.5B; negative numbers keep their sign. */
    static String shortNumber(double value) {
        return ShortNumber.of(value);
    }

    /** One decimal below 1,000 (170.5), otherwise short (1.2M). */
    static String coins(double value) {
        return Math.abs(value) < 1_000 ? one(value) : shortNumber(value);
    }

    /** {@code +1,234} or {@code −12}, with the minus sign losses have on every card. */
    static String signed(long value) {
        String digits = Long.toString(value);
        int start = value < 0 ? 1 : 0;
        var text = new StringBuilder(digits.length() + 8).append(value < 0 ? '−' : '+');
        for (int i = start; i < digits.length(); i++) {
            if (i > start && (digits.length() - i) % 3 == 0) text.append(',');
            text.append(digits.charAt(i));
        }
        return text.toString();
    }

    private static String one(double value) {
        return new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value);
    }
}
