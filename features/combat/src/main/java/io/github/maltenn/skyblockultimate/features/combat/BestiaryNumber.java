package io.github.maltenn.skyblockultimate.features.combat;

import java.math.BigDecimal;
import java.util.OptionalInt;

final class BestiaryNumber {
    record Amount(long value, boolean exact) {}

    private BestiaryNumber() {}

    // Called only for numeric captures. Out-of-range items are rejected at the reader boundary.
    private static int scale(String input) {
        return switch (Character.toLowerCase(input.charAt(input.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            case 'b' -> 9;
            default -> 0;
        };
    }

    static long rounding(String input) {
        int decimals = input.contains(".") ? input.length() - input.indexOf('.') - 2 : 0;
        return (long) (Math.pow(10, scale(input) - decimals) / 2);
    }

    /** The value of digits and commas alone, as most counts are, or -1 for anything else. */
    private static long whole(String input) {
        if (input.isEmpty() || input.length() > 18) return -1;
        long value = -1;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == ',') continue;
            if (c < '0' || c > '9') return -1;
            value = Math.max(0, value) * 10 + c - '0';
        }
        return value;
    }

    static Amount amount(String input) {
        long whole = whole(input);
        if (whole >= 0) return new Amount(whole, true);
        int scale = scale(input);
        String digits = scale == 0 ? input : input.substring(0, input.length() - 1);
        var value = new BigDecimal(digits.replace(",", "")).movePointRight(scale);
        return new Amount(value.setScale(0, java.math.RoundingMode.HALF_UP).longValueExact(),
                scale == 0 && value.stripTrailingZeros().scale() <= 0);
    }

    private static final String[] SYMBOL = {"M","CM","D","CD","C","XC","L","XL","X","IX","V","IV","I"};
    private static final int[] VALUE = {1000,900,500,400,100,90,50,40,10,9,5,4,1};

    static String roman(int n) {
        if (n <= 0 || n > 3999) return Integer.toString(n);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < VALUE.length; i++) {
            while (n >= VALUE[i]) {
                out.append(SYMBOL[i]);
                n -= VALUE[i];
            }
        }
        return out.toString();
    }

    static OptionalInt tier(String s) {
        if (s == null || s.isEmpty()) return OptionalInt.empty();
        if (Character.isDigit(s.charAt(0))) {
            try {
                int n = Integer.parseInt(s);
                return n < Integer.MAX_VALUE ? OptionalInt.of(n) : OptionalInt.empty();
            } catch (NumberFormatException ignored) {
                return OptionalInt.empty();
            }
        }
        int n = 0;
        int pos = 0;
        for (int i = 0; i < VALUE.length; i++) {
            while (s.startsWith(SYMBOL[i], pos)) {
                n += VALUE[i];
                if (n > 3999) return OptionalInt.empty();
                pos += SYMBOL[i].length();
            }
        }
        return n > 0 && roman(n).equals(s) ? OptionalInt.of(n) : OptionalInt.empty();
    }
}
