package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.math.BigDecimal;
import java.util.Optional;

final class DamageSplash {
    /** Source: SBO LootshareDisplay.kt, Skyblocker CompactDamage.java, SkyHanni DamageIndicatorManager.kt; OBSERVED */
    static final TextPattern PATTERN = TextPattern.of("combat.damage_splash",
            "(?<frame>[✧✯]?)(?<amount>(?:[0-9]{1,3}(?:,[0-9]{3})++|[0-9]++)(?:\\.[0-9]+)?[kKmMbB]?)"
                    + "(?<close>[✧✯]?)(?<suffix>[❤⚔☄♞+✷ﬗ✧✯]*)",
            "✧1.25M✧✷", "3.5kﬗ+", "2B",
            "12,345", "987", "✧1,234,567✧", "✯98,765,432✯", "5,000❤", "✧45,210✧♞");

    record Splash(long amount, String frame, String close, String suffix) {
        Splash(long amount, String frame, String suffix) {
            this(amount, frame, frame, suffix);
        }

        boolean crit() {
            return !frame.isEmpty() || !close.isEmpty();
        }
    }

    static Optional<Splash> parse(String text) {
        if (text.length() > 64 || text.isEmpty() || "0123456789✧✯".indexOf(text.charAt(0)) < 0) {
            return Optional.empty();
        }
        var match = PATTERN.compiled().matcher(text);
        if (!match.matches()) {
            return Optional.empty();
        }
        try {
            String raw = match.group("amount").replace(",", "");
            int power = switch (raw.charAt(raw.length() - 1)) {
                case 'k', 'K' -> 3;
                case 'm', 'M' -> 6;
                case 'b', 'B' -> 9;
                default -> 0;
            };
            long amount = power == 0 ? Long.parseLong(raw)
                    : new BigDecimal(raw.substring(0, raw.length() - 1)).movePointRight(power).longValueExact();
            return Optional.of(new Splash(amount, match.group("frame"), match.group("close"), match.group("suffix")));
        } catch (ArithmeticException | NumberFormatException overflow) {
            return Optional.empty();
        }
    }
}
