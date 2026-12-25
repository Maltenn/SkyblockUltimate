package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.math.BigDecimal;
import java.util.Optional;

@Experimental
public final class DamageSplash {
    private DamageSplash() {}

    // Name tag of an invisible armor stand, read as plain text (crit digits are coloured one by one).
    // Uncommaed digits: SkyHanni REGEX-TEST; commas and suffixes: Skyblocker CompactDamageTest.java inputs;
    // Spaces inside the frame and a decimal comma: other mods, SBO LootshareDisplay.kt normalizeSplash;
    // k/M/B: SBO LootshareDisplay.kt and Skysoft DamageSplashText.kt accept compacted splashes.
    /** Source: SkyHanni DamageIndicatorManager.kt (damage), Skyblocker CompactDamage.java, SBO LootshareDisplay.kt; OBSERVED */
    public static final TextPattern PATTERN = TextPattern.of("combat.damage_splash",
            "(?<frame>[✧✯]?)(?:(?<=[✧✯]) )?(?<amount>(?:[0-9]{1,3}(?:,[0-9]{3})++|[0-9]++)"
                    + "(?:\\.[0-9]+|,[0-9]{1,2}(?=[kKmMbB]))?[kKmMbB]?)(?: (?=[✧✯]))?(?<close>[✧✯]?)(?<suffix>[❤⚔☄♞+✷ﬗ✧✯]*)",
            "86761", "✧3470472✧", "133,972⚔", "✧4,949✧☄", "✧7,214✧", "179,481,824,995",
            "✧1.25M✧✷", "3.5kﬗ+", "2B", "✧ 3,7M ✧", "✧3,7M✧",
            "12,345", "987", "✧1,234,567✧", "✯98,765,432✯", "5,000❤", "✧45,210✧♞");

    public record Splash(long amount, String frame, String close, String suffix) {
        public Splash(long amount, String frame, String suffix) {
            this(amount, frame, frame, suffix);
        }

        public boolean crit() {
            return !frame.isEmpty() || !close.isEmpty();
        }
    }

    public static Optional<Splash> parse(String text) {
        if (text.length() > 64 || text.isEmpty() || "0123456789✧✯".indexOf(text.charAt(0)) < 0) {
            return Optional.empty();
        }
        var match = PATTERN.compiled().matcher(text);
        if (!match.matches()) {
            return Optional.empty();
        }
        try {
            String raw = match.group("amount");
            // One comma before k, M or B is a decimal comma ("3,7M", "3,750M"). Shortened numbers have no thousands.
            boolean decimal = Character.isLetter(raw.charAt(raw.length() - 1)) && raw.indexOf('.') < 0
                    && raw.indexOf(',') == raw.lastIndexOf(',');
            raw = raw.replace(",", decimal ? "." : "");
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
