package io.github.maltenn.skyblockultimate.features.dungeons;

final class MilestoneBook {
    DungeonClass cls, fallback;
    int step;
    boolean counted, noMilestone, boss, summarized;
    String verb, time;
    long seconds = -1;
    Long amount, teamDamage, teamHealing, damage, healing;

    DungeonClass playerClass() {
        return cls == null ? fallback : cls;
    }

    void record(DungeonClass player, String glyph, String action, long total, String elapsed, long runSeconds) {
        cls = player;
        var known = MilestonePatterns.step(glyph);
        if (known.isEmpty()) {
            step = Math.min(9, step + 1);
            counted = true;
        } else if (known.getAsInt() >= step) {
            step = known.getAsInt();
            counted = false;
        }
        verb = action;
        amount = total;
        time = elapsed;
        seconds = runSeconds;
        noMilestone = false;
    }

    /** The step in the tab list, for whoever came back into the run and did not see the chat lines. */
    void tab(String value) {
        var known = MilestonePatterns.step(value.substring(value.length() - 1));
        if (known.isEmpty() || known.getAsInt() < step) return;
        step = known.getAsInt();
        counted = false;
    }

    boolean useHealing() {
        return healing != null && (playerClass() == DungeonClass.HEALER || damage == null);
    }

    Long share() {
        Long own = useHealing() ? healing : damage;
        Long team = useHealing() ? teamHealing : teamDamage;
        return own == null || team == null || team <= 0 ? null : Math.round(100.0 * own / team);
    }

    void reset() {
        cls = fallback = null;
        step = 0;
        counted = noMilestone = false;
        verb = time = null;
        seconds = -1;
        amount = teamDamage = teamHealing = damage = healing = null;
    }
}
