package io.github.maltenn.skyblockultimate.features.items;

import java.util.Locale;
import java.util.OptionalDouble;

record Part(String group, String label, String id, int count, OptionalDouble unitPrice) {
    double coins() {
        return unitPrice.orElse(0) * count;
    }

    boolean priced() {
        return unitPrice.isPresent();
    }

    static String name(String id) {
        String text = id.replace('_', ' ').toLowerCase(Locale.ROOT);
        StringBuilder result = new StringBuilder(text.length());
        boolean initial = true;
        for (char c : text.toCharArray()) {
            result.append(initial ? Character.toUpperCase(c) : c);
            initial = c == ' ' || c == '-';
        }
        return result.toString();
    }
}
