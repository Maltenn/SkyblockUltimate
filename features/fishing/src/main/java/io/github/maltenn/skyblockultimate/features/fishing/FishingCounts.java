package io.github.maltenn.skyblockultimate.features.fishing;

import java.math.BigDecimal;

/** Whole item counts. Never replace a saved count with zero on a malformed or overflowing line. */
final class FishingCounts {
    static final String NUMBER = "(?:[0-9]{1,13}|[0-9]{1,3}(?:,[0-9]{3}){1,3})(?:\\.[0-9]+)?[kKmMbB]?";

    private FishingCounts() {}

    static long parse(String text) {
        String digits = text.replace(",", "");
        if (digits.isEmpty()) return -1;
        int scale = switch (Character.toLowerCase(digits.charAt(digits.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            case 'b' -> 9;
            default -> 0;
        };
        if (scale > 0) digits = digits.substring(0, digits.length() - 1);
        try {
            return new BigDecimal(digits).movePointRight(scale).longValueExact();
        } catch (NumberFormatException | ArithmeticException ignored) {
            return -1;
        }
    }
}
