package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;

final class PetItemLabel {
    private PetItemLabel() {}

    static String of(String id, Prices prices) {
        return switch (id) {
            case "PET_ITEM_EXP_SHARE" -> "ES";
            case "PET_ITEM_TIER_BOOST" -> "TB";
            case "PET_ITEM_LUCKY_CLOVER" -> "LC";
            case "PET_ITEM_TEXTBOOK" -> "TX";
            case "MINOS_RELIC" -> "MR";
            case "DWARF_TURTLE_SHELMET" -> "DS";
            case "CROCHET_TIGER_PLUSHIE" -> "CP";
            case "ANTIQUE_REMEDIES" -> "AR";
            case "GREEN_BANDANA" -> "GB";
            default -> {
                String fallback = id.startsWith("PET_ITEM_") ? id.substring(9) : id;
                yield initials(prices == null ? fallback : prices.nameForId(id).orElse(fallback));
            }
        };
    }

    private static String initials(String name) {
        char first = 0, second = 0;
        boolean space = false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!Character.isLetterOrDigit(c)) {
                space = first != 0;
            } else if (first == 0) {
                first = Character.toUpperCase(c);
            } else if (space) {
                second = Character.toUpperCase(c);
                break;
            } else if (second == 0) {
                second = Character.toUpperCase(c);
            }
        }
        return second == 0 ? "" : "" + first + second;
    }
}
