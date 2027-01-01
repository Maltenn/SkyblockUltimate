package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Number formats shared by this module's widgets. */
@Experimental
public final class EstimateFormat {
    // Features format on the client thread. DecimalFormat itself is mutable.
    private static final ThreadLocal<DecimalFormat> ONE = ThreadLocal.withInitial(
            () -> {
                var symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
                symbols.setMinusSign('−');
                return new DecimalFormat("0.#", symbols);
            });
    private static final String[] UNITS = {"k", "M", "B", "T"};
    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};

    private EstimateFormat() {
    }

    /** 999, 1.2k, 12.3k, 1.2M, 4.5B; negative numbers keep their sign. */
    public static String shortNumber(double value) {
        return ShortNumber.of(value);
    }

    /** Coins: one decimal below 1,000 (170.5), otherwise short (1.2M). */
    public static String coins(double value) {
        if (Math.abs(value) < 1_000) {
            return one(value);
        }
        return shortNumber(value);
    }

    /** 1 to I, 5 to V, up to 12 (the highest minion tier); other numbers stay digits. */
    public static String roman(int value) {
        return value >= 1 && value <= 12 ? ROMAN[value] : Integer.toString(value);
    }

    private static String one(double value) {
        return ONE.get().format(value);
    }
}
