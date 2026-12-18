package io.github.maltenn.skyblockultimate.features.world;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class PadLabel {
    private static final Map<String, String> NUMBERS = numbers();

    private PadLabel() {}

    private static Map<String, String> numbers() {
        String[] small = {"", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
                "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
                "eighteen", "nineteen"};
        String[] tens = {"", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};
        Map<String, String> words = new HashMap<>();
        for (int n = 1; n < 100; n++) {
            String digits = Integer.toString(n);
            if (n < 20) {
                words.put(small[n], digits);
            } else {
                String ten = tens[n / 10];
                String unit = small[n % 10];
                words.put(ten + unit, digits);
                if (!unit.isEmpty()) {
                    words.put(ten + " " + unit, digits);
                    words.put(ten + "-" + unit, digits);
                }
            }
        }
        return Map.copyOf(words);
    }

    static Optional<String> of(String menuName) {
        var match = PadPatterns.MENU_ITEM.compiled().matcher(menuName);
        if (!match.matches()) return Optional.empty();
        String name = match.group("name").strip();
        if (name.isEmpty()) return Optional.empty();
        String number = NUMBERS.get(name.toLowerCase(Locale.ROOT));
        if (number != null) return Optional.of(number);

        StringBuilder initials = new StringBuilder();
        boolean start = true;
        int count = 0;
        for (int i = 0; i < name.length() && count < 3;) {
            int cp = name.codePointAt(i);
            if (start && !Character.isWhitespace(cp)) {
                initials.appendCodePoint(cp);
                count++;
            }
            start = Character.isWhitespace(cp);
            i += Character.charCount(cp);
        }
        String label = count > 1 ? initials.toString().toUpperCase(Locale.ROOT) : name;
        int length = Math.min(3, label.codePointCount(0, label.length()));
        return Optional.of(label.substring(0, label.offsetByCodePoints(0, length)));
    }
}
