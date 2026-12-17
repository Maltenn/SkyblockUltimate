package io.github.maltenn.skyblockultimate.features.combat;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

final class CompactNumber {
    private static final String[] UNITS = {"", "k", "M", "B", "T"};

    static String format(long value, int digits) {
        if (value < 1000) {
            return Long.toString(value);
        }
        // Choose the unit after rounding, including carries across powers of a thousand.
        BigDecimal rounded = BigDecimal.valueOf(value).round(new MathContext(digits, RoundingMode.HALF_UP));
        int unit = Math.min(4, (rounded.precision() - rounded.scale() - 1) / 3);
        return rounded.movePointLeft(3 * unit).stripTrailingZeros().toPlainString() + UNITS[unit];
    }
}
