package io.github.maltenn.skyblockultimate.features.items;

import java.util.Locale;
import java.util.Optional;

enum WornKind {
    NECKLACE, CLOAK, BELT, GLOVES;

    static Optional<WornKind> ofTypeLine(String line) {
        return typeLine(line).flatMap(WornKind::ofType);
    }

    static Optional<String> typeLine(String line) {
        var match = EquipmentPatterns.TYPE_LINE.compiled().matcher(line.strip());
        return match.matches() ? Optional.of(match.group("type")) : Optional.empty();
    }

    static String word(String type) {
        String text = type.strip();
        if (text.endsWith(" a")) text = text.substring(0, text.length() - 2).stripTrailing();
        return text.substring(text.lastIndexOf(' ') + 1).toUpperCase(Locale.ROOT);
    }

    static Optional<WornKind> ofType(String type) {
        return switch (word(type)) {
            case "NECKLACE" -> Optional.of(NECKLACE);
            case "CLOAK" -> Optional.of(CLOAK);
            case "BELT" -> Optional.of(BELT);
            case "GLOVES", "BRACELET" -> Optional.of(GLOVES);
            default -> Optional.empty();
        };
    }

    String label(String type) {
        return switch (this) {
            case NECKLACE -> "Necklace";
            case CLOAK -> "Cloak";
            case BELT -> "Belt";
            case GLOVES -> word(type).equals("BRACELET") ? "Bracelet" : "Gloves";
        };
    }
}
