package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.features.everyday.profile.SkillXp;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;

/**
 * XP, level and goal of each skill on this profile. Everything lives in the tracker, so another profile or a restart
 * needs no care here.
 */
final class SkillBook {
    private enum State { OPEN, LOCKED, MAX }

    /** The counter names of one skill, made once: this runs with every block broken. */
    private record Keys(String xp, String level, String state, String goal) {}

    private static final Map<String, Keys> KEYS = new HashMap<>();

    static {
        for (String skill : SkillXp.SKILLS) {
            KEYS.put(skill, new Keys("xp." + skill, "level." + skill, "state." + skill, "goal." + skill));
        }
    }

    private final Tracker tracker;

    SkillBook(Tracker tracker) {
        this.tracker = tracker;
    }

    static boolean covers(String skill) {
        return KEYS.containsKey(skill);
    }

    /** All XP ever earned, or 0 when unknown. */
    double xp(String skill) {
        return tracker.total(KEYS.get(skill).xp);
    }

    /** The level Hypixel shows, or -1. */
    int level(String skill) {
        // A damaged file may hold any number here, and the level is an index into the table.
        return (int) Math.clamp(tracker.total(KEYS.get(skill).level) - 1, -1, SkillLevels.LAST);
    }

    /** At its maximum: levels beyond are ours, not Hypixel's. */
    boolean max(String skill) {
        return state(skill) == State.MAX;
    }

    /** XP for the next level is there, but the level cap has to be raised first. */
    boolean locked(String skill) {
        return state(skill) == State.LOCKED;
    }

    private State state(String skill) {
        int saved = (int) tracker.total(KEYS.get(skill).state);
        return saved == 1 ? State.LOCKED : saved == 2 ? State.MAX : State.OPEN;
    }

    /** The level a goal starts from: Hypixel's, or past the maximum the one the XP is worth. */
    int reached(String skill) {
        int level = level(skill);
        return max(skill) && xp(skill) > 0 ? Math.max(level, SkillLevels.at(xp(skill))) : level;
    }

    OptionalInt goal(String skill) {
        var saved = tracker.label(KEYS.get(skill).goal).flatMap(SavedNumbers::whole)
                .filter(level -> level > 0 && level <= SkillLevels.LIMIT);
        return saved.isPresent() ? OptionalInt.of(saved.get().intValue()) : OptionalInt.empty();
    }

    void setGoal(String skill, int level) {
        tracker.setLabel(KEYS.get(skill).goal, Integer.toString(level));
    }

    void removeGoal(String skill) {
        tracker.removeLabel(KEYS.get(skill).goal);
    }

    /** XP from here to a level; 0 when there already. */
    double left(String skill, int level) {
        return Math.max(0, SkillLevels.total(level) - xp(skill));
    }

    void read(SkillXp.Reading reading) {
        String skill = reading.skill();
        int level = Math.min(reading.level(), SkillLevels.LAST);
        if (reading.total() >= 0) {
            save(skill, reading.total(), level, State.MAX);
        } else if (reading.into() >= 0) {
            boolean locked = level < SkillLevels.LAST && reading.into() >= SkillLevels.cost(level + 1);
            save(skill, SkillLevels.total(level) + reading.into(), level, locked ? State.LOCKED : State.OPEN);
        } else if (xp(skill) <= 0 || level > level(skill)) { // the tab list is rounded: a start, or levels gained unseen
            if (reading.max()) {
                save(skill, 0, level, State.MAX);
            } else if (level < SkillLevels.LAST && reading.percent() >= 0 && reading.percent() < 100) {
                save(skill, SkillLevels.total(level) + SkillLevels.cost(level + 1) * reading.percent() / 100, level, State.OPEN);
            }
        }
    }

    void gained(SkillXpGained event) {
        String skill = event.skill();
        double before = xp(skill);
        int level = level(skill);
        double guess = before + event.gained();
        if (event.needed().isPresent() && event.progress().isPresent()) {
            double need = event.needed().getAsDouble();
            double into = event.progress().getAsDouble();
            if (need <= 0) {
                // At the maximum the bar counts from there (VERIFIED 2026-12-17). Which level that is, only a menu or the tab list says.
                if (level < 0) return;
                double past = SkillLevels.total(level) + into;
                // Should it ever count from zero, what we know tells the two apart.
                boolean whole = before > 0 && Math.abs(into - guess) < Math.abs(past - guess);
                save(skill, whole ? into : past, level, State.MAX);
                return;
            }
            int next = SkillLevels.forNeed(need);
            if (next > 0) {
                save(skill, SkillLevels.total(next - 1) + into, next - 1, into >= need ? State.LOCKED : State.OPEN);
                return;
            }
        }
        if (before <= 0 || level < 0) return;
        double percent = event.percent().orElse(-1);
        if (percent < 0 || percent >= 100 || state(skill) != State.OPEN || level >= SkillLevels.LAST) {
            save(skill, guess, level, state(skill));
            return;
        }
        // The share has two decimals, our sum has none missing: correct it only when XP came in elsewhere.
        double here = share(level, percent);
        int at = level;
        if (level + 1 < SkillLevels.LAST && Math.abs(share(level + 1, percent) - guess) < Math.abs(here - guess)) {
            here = share(level + 1, percent);
            at = level + 1;
        }
        boolean close = Math.abs(here - guess) <= SkillLevels.cost(at + 1) * 0.0002 + 1;
        save(skill, close ? guess : here, at, State.OPEN);
    }

    private static double share(int level, double percent) {
        return SkillLevels.total(level) + SkillLevels.cost(level + 1) * percent / 100;
    }

    private void save(String skill, double xp, int level, State state) {
        Keys keys = KEYS.get(skill);
        tracker.replace(keys.xp, xp);
        tracker.replace(keys.level, level + 1);
        tracker.replace(keys.state, state.ordinal());
    }
}
