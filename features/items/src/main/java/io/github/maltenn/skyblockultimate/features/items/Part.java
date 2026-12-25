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

    /**
     * The pet type behind a pet's name. Two keep an older id: the Iron Golem is GOLEM in the
     * recipe catalogue, the T-Rex is in Skysoft PetInternalNames.kt.
     */
    static String petType(String name) {
        String type = name.strip().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
        return switch (type) {
            case "IRON_GOLEM" -> "GOLEM";
            case "T_REX" -> "TYRANNOSAURUS";
            default -> type;
        };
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
