package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import java.util.Locale;
import java.util.OptionalDouble;

/** @param substitute which stand-in price was used ({@link PartPrice}), or empty */
@Experimental
public record Part(String group, String label, String id, int count, OptionalDouble unitPrice, String substitute) {
    public Part(String group, String label, String id, int count, PartPrice price) {
        this(group, label, id, count, price.coins(), price.substitute());
    }

    public double coins() {
        return unitPrice.orElse(0) * count;
    }

    public boolean priced() {
        return unitPrice.isPresent();
    }

    public static String name(String id) {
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
