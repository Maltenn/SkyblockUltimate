package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.DungeonBossPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class BossDeathCues {
    static final TextPattern DEATH = DungeonBossPatterns.DEATH;

    private BossDeathCues() {}

    static boolean ends(String floor, TextMatch match) {
        // On M7 this starts the Wither King phase.
        if (match.pattern().equals(SplitCues.NECRON.cue())) return floor.equals("F7");
        if (match.pattern().equals(LividPatterns.FOUND)) return floor.equals("F5") || floor.equals("M5");
        if (!match.pattern().equals(DEATH)) return false;
        return switch (floor) {
            case "F1", "M1" -> "Bonzo".equals(match.group("boss"));
            case "F2", "M2" -> "Scarf".equals(match.group("boss"));
            case "F3", "M3" -> "The Professor".equals(match.group("boss"));
            case "F6", "M6" -> "Sadan".equals(match.group("boss"));
            default -> false;
        };
    }
}
