package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;

/** Exact skill XP as the Your Skills menu and the tab list give it, for goals. */
public final class SkillXp {
    /** The ten skills that count for the skill average and share one level table. */
    public static final List<String> SKILLS = SkillReaders.COUNTED;

    /**
     * @param level the level Hypixel shows
     * @param into XP into that level, or -1 when the text does not say
     * @param total all XP earned, or -1 unless the skill is at its maximum and the menu says so
     * @param percent progress to the next level, or -1
     */
    public record Reading(String skill, int level, double into, double total, double percent, boolean max) {}

    private SkillXp() {}

    public static Optional<Reading> menu(MenuItem item) {
        var skill = SkillReaders.menu(item).filter(s -> SKILLS.contains(s.name())).orElse(null);
        if (skill == null) return Optional.empty();
        double into = -1;
        double total = -1;
        boolean afterMax = false;
        for (String line : item.lore()) {
            if (afterMax) {
                var all = ProfilePatterns.TOTAL.compiled().matcher(line.strip());
                if (all.matches()) total = SkillReaders.amount(all.group("total"));
                break;
            }
            afterMax = ProfilePatterns.MAX.compiled().matcher(line.strip()).matches();
            if (afterMax) continue;
            var counter = ProfilePatterns.COUNTER.compiled().matcher(line.strip());
            if (counter.matches()) into = SkillReaders.amount(counter.group("have"));
        }
        // Without its bar this is another icon with a skill's name, not a reading.
        if (into < 0 && total < 0) return Optional.empty();
        return Optional.of(new Reading(skill.name(), skill.level(), into, total, -1, skill.max()));
    }

    public static Optional<Reading> tab(String line) {
        return SkillReaders.tab(line).filter(s -> SKILLS.contains(s.name()))
                .map(s -> new Reading(s.name(), s.level(), -1, -1, s.percent(), s.max()));
    }
}
