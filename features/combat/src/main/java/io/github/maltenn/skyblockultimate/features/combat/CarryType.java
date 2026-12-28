package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * What is carried: a slayer boss of one tier, a dungeon floor or a Kuudra tier.
 *
 * @param id how it is typed and saved, such as {@code eman4}, {@code m7} or {@code k5}
 * @param name how it is shown
 */
record CarryType(String id, String name) {
    /** The only fight that hides its boss in the middle, so its end is believed after a short wait. */
    static final String WOLF_FIVE = "sven5";
    private static final Pattern TYPED = Pattern.compile("([a-z]{1,12})([0-9])");

    static CarryType parse(String text) {
        var match = TYPED.matcher(text.toLowerCase(Locale.ROOT));
        if (match.matches()) {
            int number = match.group(2).charAt(0) - '0';
            switch (match.group(1)) {
                case "f", "m" -> {
                    if (number >= 1 && number <= 7) return new CarryType(match.group(), match.group().toUpperCase(Locale.ROOT));
                }
                case "k", "kuudra" -> {
                    if (number >= 1 && number <= 5) return new CarryType("k" + number, "Kuudra T" + number);
                }
                default -> {
                    var line = line(match.group(1));
                    if (line != null && number >= 1 && number <= line.maxTier()) return slayer(line, number);
                }
            }
        }
        throw new IllegalArgumentException("Unknown carry. Try eman4, f7 or k5");
    }

    private static SlayerLevels line(String word) {
        return switch (word) {
            case "rev", "revenant", "zombie" -> SlayerLevels.ZOMBIE;
            case "tara", "tarantula", "spider" -> SlayerLevels.SPIDER;
            case "sven", "wolf" -> SlayerLevels.WOLF;
            case "eman", "void", "voidgloom", "enderman" -> SlayerLevels.ENDERMAN;
            case "blaze", "inferno", "demonlord" -> SlayerLevels.BLAZE;
            case "vamp", "vampire", "bloodfiend" -> SlayerLevels.VAMPIRE;
            default -> null;
        };
    }

    private static CarryType slayer(SlayerLevels line, int tier) {
        String word = switch (line) {
            case ZOMBIE -> "rev";
            case SPIDER -> "tara";
            case WOLF -> "sven";
            case ENDERMAN -> "eman";
            case BLAZE -> "blaze";
            case VAMPIRE -> "vamp";
        };
        String boss = line == SlayerLevels.VAMPIRE ? "Bloodfiend" : line.boss.substring(0, line.boss.indexOf(' '));
        return new CarryType(word + tier, boss + " " + new SlayerLevels.Tier(line, tier).roman());
    }

    /** A dungeon or Kuudra run, which everybody in the party shares; otherwise a slayer boss. */
    boolean run() {
        return id.length() == 2;
    }

    /**
     * The boss whose death ends a carry. Empty without a tier in its tag, which is never guessed, and for the
     * Tarantula Broodfather and Sven Packmaster of tier V: the Conjoined Brood and the Packmaster Soul end those.
     */
    static Optional<CarryType> of(Mob boss) {
        switch (boss.name()) {
            case "Atoned Horror", "Conjoined Brood", "Packmaster Soul" -> {
                return Optional.of(slayer(SlayerLevels.fromBoss(boss.name()), 5));
            }
            default -> { }
        }
        for (String text : boss.lines()) {
            var match = CarryPatterns.TIER.compiled().matcher(text.strip());
            if (!match.matches()) continue;
            var tier = SlayerLevels.Tier.parse(match.group("boss") + " " + match.group("tier"));
            if (tier == null || tier.number() == 5 && (tier.line() == SlayerLevels.SPIDER || tier.line() == SlayerLevels.WOLF)) {
                return Optional.empty();
            }
            return Optional.of(slayer(tier.line(), tier.number()));
        }
        return Optional.empty();
    }
}
