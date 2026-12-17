package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.OptionalInt;

final class Roman {
    private static final String[] TENS = {"", "X", "XX", "XXX", "XL", "L"};
    private static final String[] ONES = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};

    private Roman() {}

    static OptionalInt parse(String text) {
        if (text == null || text.isEmpty()) return OptionalInt.empty();
        for (int i = TENS.length - 1; i >= 0; i--) {
            if (!text.startsWith(TENS[i])) continue;
            String rest = text.substring(TENS[i].length());
            for (int j = 0; j < ONES.length && i * 10 + j <= 50; j++) {
                if (ONES[j].equals(rest)) return OptionalInt.of(i * 10 + j);
            }
            break;
        }
        return OptionalInt.empty();
    }
}
