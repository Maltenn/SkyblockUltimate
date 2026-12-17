package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Optional;

final class DamageSplash {
    // Synthetic examples, unverified. ASCII digits make parsing locale independent.
    static final TextPattern PATTERN = TextPattern.of("combat.damage_splash",
            "(?<frame>[✧✯]?)(?<amount>[0-9]{1,3}(?:,[0-9]{3})++|[0-9]++)\\k<frame>(?<suffix>[❤⚔☄♞+]?)",
            "12,345", "987", "✧1,234,567✧", "✯98,765,432✯", "5,000❤", "✧45,210✧♞");

    record Splash(long amount, String frame, String suffix) {
        boolean crit() {
            return !frame.isEmpty();
        }
    }

    static Optional<Splash> parse(String text) {
        if (text.isEmpty() || "0123456789✧✯".indexOf(text.charAt(0)) < 0) {
            return Optional.empty();
        }
        var match = PATTERN.compiled().matcher(text);
        if (!match.matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new Splash(Long.parseLong(match.group("amount").replace(",", "")),
                    match.group("frame"), match.group("suffix")));
        } catch (NumberFormatException overflow) {
            return Optional.empty();
        }
    }
}
