package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class WinterPatterns {
    /** Source: SkyHanni WinterApi.kt and Feesh ReindrakeSummonedPublisher.kt; OBSERVED */
    static final TextPattern SPAWN = TextPattern.anchored("chat.winter.reindrake", "from the depths!",
            "^ *WOAH! (?:\\[[^]]+] )?(?<player>\\w+) summoned (?<count>a|(?i:two)) Reindrakes? from the depths! *$",
            "WOAH! [VIP] Georeek summoned a Reindrake from the depths!",
            "WOAH! [MVP+] DulceLyncis summoned TWO Reindrakes from the depths!",
            "WOAH! [MVP++] Dulkir summoned a Reindrake from the depths!",
            "WOAH! [MVP+] MoonTheSadFisher summoned TWO Reindrakes from the depths!");
    /** Source: Skyblocker SeaCreature.java REINDRAKE; OBSERVED */
    static final TextPattern CAUGHT = TextPattern.anchored("chat.winter.reindrake_caught", "Reindrake forms",
            "^ *A Reindrake forms from the depths\\. *$", "A Reindrake forms from the depths.");
    /** Source: SkyHanni TabWidget.kt and Feesh JerryWorkshopTracker.kt; OBSERVED */
    static final TextPattern CLOSE = TextPattern.of("tab.winter.closes_in",
            "^ *Island closes in: *(?<time>.+)$", "Island closes in: 1h");
    /** Source: SkyHanni 9 ScoreboardPattern.kt, gone since 10.0; not in our copy; UNVERIFIED */
    static final TextPattern START = TextPattern.of("sidebar.winter.event_start",
            "^ *Event Start: (?<time>\\d+:[0-5]\\d) *$", "Event Start: 2:38");
    /** Source: SkyHanni 9 ScoreboardPattern.kt, gone since 10.0; not in our copy; UNVERIFIED */
    static final TextPattern NEXT = TextPattern.of("sidebar.winter.next_wave",
            "^ *Next Wave: (?<time>\\d+:[0-5]\\d|Soon!) *$", "Next Wave: Soon!", "Next Wave: 0:32");
    /** Source: SkyHanni 9 ScoreboardPattern.kt, gone since 10.0; not in our copy; UNVERIFIED */
    static final TextPattern WAVE = TextPattern.of("sidebar.winter.wave", "^ *Wave (?<wave>\\d+) *$", "Wave 5");
    /** Source: SkyHanni 9 ScoreboardPattern.kt, gone since 10.0; not in our copy; UNVERIFIED */
    static final TextPattern LEFT = TextPattern.of("sidebar.winter.magma_left",
            "^ *Magma Cubes Left: (?<left>-?\\d+) *$", "Magma Cubes Left: -4", "Magma Cubes Left: 3");
    private static final String DAMAGE = "(?<damage>\\+?[\\d,]+(?:\\.\\d+)?[kKmM]?)";
    /** Source: SkyHanni 9 ScoreboardPattern.kt, gone since 10.0; not in our copy; UNVERIFIED */
    static final TextPattern TOTAL = TextPattern.of("sidebar.winter.total_damage",
            "^ *Your Total Damage: " + DAMAGE + ".*$", "Your Total Damage: 13,804 (#");
    /** Source: SkyHanni 9 ScoreboardPattern.kt, gone since 10.0; not in our copy; UNVERIFIED */
    static final TextPattern CUBE = TextPattern.of("sidebar.winter.cube_damage",
            "^ *Your Cube Damage: " + DAMAGE + " *$", "Your Cube Damage: 303");

    static final List<TextPattern> ALL = List.of(SPAWN, CAUGHT, CLOSE, START, NEXT, WAVE, LEFT, TOTAL, CUBE);

    private WinterPatterns() {}

    static Long seconds(String text) {
        String s = text.strip();
        try {
            if (s.contains(":")) {
                String[] parts = s.split(":", -1);
                if (parts.length < 2 || parts.length > 3) return null;
                long total = 0;
                for (int i = 0; i < parts.length; i++) {
                    String part = parts[i];
                    if (!part.chars().allMatch(Character::isDigit)) return null;
                    int value = Integer.parseInt(part);
                    if (i > 0 && (part.length() != 2 || value >= 60)) return null;
                    total = total * 60 + value;
                }
                return total;
            }
            long total = 0;
            int previous = -1;
            while (!s.isEmpty()) {
                int i = 0;
                while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
                if (i == 0 || i == s.length()) return null;
                int unit = "dhms".indexOf(s.charAt(i));
                if (unit <= previous) return null;
                previous = unit;
                total += Integer.parseInt(s.substring(0, i)) * switch (unit) {
                    case 0 -> 86400L;
                    case 1 -> 3600L;
                    case 2 -> 60L;
                    default -> 1L;
                };
                s = s.substring(i + 1).stripLeading();
            }
            return previous < 0 ? null : total;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
