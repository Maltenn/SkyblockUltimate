package io.github.maltenn.skyblockultimate.features.items;

import java.util.Locale;
import java.util.OptionalDouble;

/** @param substitute which stand-in price was used ({@link PartPrice}), or empty */
record Part(String group, String label, String id, int count, OptionalDouble unitPrice, String substitute) {
    Part(String group, String label, String id, int count, PartPrice price) {
        this(group, label, id, count, price.coins(), price.substitute());
    }

    double coins() {
        return unitPrice.orElse(0) * count;
    }

    boolean priced() {
        return unitPrice.isPresent();
    }

    static String name(String id) {
        // Hypixel's key for today's Looting; the game shows it as Looting.
        if (id.equalsIgnoreCase("looting_new")) return "Looting";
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
