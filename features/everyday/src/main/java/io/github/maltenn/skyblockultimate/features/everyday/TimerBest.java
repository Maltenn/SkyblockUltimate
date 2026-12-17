package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Locale;
import java.util.OptionalLong;

final class TimerBest {
    private TimerBest() {}

    static String key(String name) {
        String key = name.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        return key.substring(0, Math.min(40, key.length()));
    }

    static String key(String name, String letter) {
        return name.isBlank() ? letter : key(name);
    }

    static String encode(long tenths) { return Long.toString(tenths); }

    static OptionalLong decode(String text) {
        try {
            long value = Long.parseLong(text);
            if (value > 0 && value <= Long.MAX_VALUE / 100) return OptionalLong.of(value);
        } catch (NumberFormatException ignored) {
            // A damaged label must not block the next valid run.
        }
        return OptionalLong.empty();
    }

    static boolean better(String kind, long candidate, long previous) {
        return candidate >= 10 && switch (kind) {
            case "fastest" -> previous < 0 || candidate < previous;
            case "longest" -> candidate > previous;
            default -> false;
        };
    }
}
