package io.github.maltenn.skyblockultimate.features.items;

import java.util.Locale;

final class SearchShorthand {
    private SearchShorthand() {}

    static String expand(String text) {
        String first = text.substring(0, (text + " ").indexOf(' ')).toLowerCase(Locale.ROOT);
        String last = text.substring(text.lastIndexOf(' ') + 1);
        if (last.endsWith("*")) {
            int stars = number(last.substring(0, last.length() - 1), 10);
            if (stars > 0) {
                text = text.substring(0, text.length() - last.length()) + "✪".repeat(Math.min(stars, 5))
                        + (stars > 5 ? "➊➋➌➍➎".substring(stars - 6, stars - 5) : "");
            }
        }
        if (first.startsWith("l")) {
            int level = number(first.substring(first.startsWith("lvl") ? 3 : 1), 200);
            if (level > 0) text = "[Lvl " + level + "]" + text.substring(first.length());
        }
        return first.equals("null") ? "\"" + text + "\"" : text;
    }

    private static int number(String digits, int max) {
        if (digits.isEmpty() || digits.length() > 3 || digits.startsWith("0")) return 0;
        int n = 0;
        for (char c : digits.toCharArray()) {
            if (c < '0' || c > '9') return 0;
            n = n * 10 + c - '0';
        }
        return n <= max ? n : 0;
    }
}
