package io.github.maltenn.skyblockultimate.features.world;

import java.math.BigDecimal;
import java.util.Optional;

final class MythTag {
    private MythTag() {}

    // Missing quantities are -1. A real zero health reading ends a fight.
    record Parsed(String name, long level, long health, long max, long hits, boolean shuriken, boolean typeIcon) {}

    static Optional<Parsed> parse(String text) {
        if (text == null || text.isBlank() || text.length() > 256) return Optional.empty();
        String line = text.strip();
        var match = InfoPatterns.HITS.compiled().matcher(line);
        boolean hits = match.matches();
        if (!hits) {
            match = InfoPatterns.TAG.compiled().matcher(line);
            if (!match.matches()) return Optional.empty();
        }
        String icons = match.group("before");
        try {
            return Optional.of(new Parsed(match.group("name"), number(match.group("level")),
                    hits ? -1 : number(match.group("health")), hits ? -1 : number(match.group("max")),
                    hits ? number(match.group("hits")) : -1,
                    InfoPatterns.SHURIKEN.compiled().matcher(icons + match.group("after")).matches(),
                    InfoPatterns.TYPE_ICON.compiled().matcher(icons).matches()));
        } catch (ArithmeticException | NumberFormatException invalid) {
            return Optional.empty();
        }
    }

    private static long number(String raw) {
        if (raw == null) return -1;
        int power = switch (Character.toUpperCase(raw.charAt(raw.length() - 1))) {
            case 'K' -> 3;
            case 'M' -> 6;
            case 'B' -> 9;
            default -> 0;
        };
        String digits = power == 0 ? raw : raw.substring(0, raw.length() - 1);
        return new BigDecimal(digits.replace(",", "")).movePointRight(power).longValueExact();
    }
}
