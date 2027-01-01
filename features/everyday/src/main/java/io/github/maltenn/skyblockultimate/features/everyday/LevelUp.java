package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** A skill, SkyBlock or collection level-up between two borders: the new level and what it unlocks. */
final class LevelUp extends RewardMessages {
    private static final int MOST = 3;
    /** Every profile gets these early, and Bingo has neither. */
    private static final Set<String> COMMON = Set.of("Bazaar", "Community Shop");

    private String title;
    private final List<String> unlocks = new ArrayList<>();
    private String previous = "";

    private LevelUp(List<String> prefix, String line, String title) {
        super(prefix, line, "level_up");
        this.title = title;
    }

    static LevelUp start(List<String> prefix, String line) {
        for (var pattern : List.of(SKILL_UP, SKYBLOCK_UP, COLLECTION_UP)) {
            var match = pattern.compiled().matcher(line);
            if (match.matches()) {
                String what = match.group("what");
                return new LevelUp(prefix, line, pattern != SKYBLOCK_UP ? what : "SkyBlock " + (what == null ? "level up" : what));
            }
        }
        return null;
    }

    @Override
    boolean accept(String line) {
        if (!line.startsWith(" ")) return false;
        var level = SKYBLOCK_LEVEL.compiled().matcher(line);
        if (level.matches()) title = "SkyBlock " + level.group("what");
        var unlock = UNLOCK.compiled().matcher(line);
        if (RECIPE.compiled().matcher(line).matches()) add(previous);
        else if (unlock.matches()) add(unlock.group("place") == null ? unlock.group("enchantment") : unlock.group("place"));
        previous = line.strip();
        return true;
    }

    private void add(String what) {
        if (!what.isEmpty() && !COMMON.contains(what) && !unlocks.contains(what)) unlocks.add(what);
    }

    @Override
    String summary(boolean border) {
        if (!border) return null;
        var parts = new ArrayList<>(unlocks.subList(0, Math.min(MOST, unlocks.size())));
        if (unlocks.size() > MOST) parts.add(unlocks.size() - MOST + " more");
        parts.addFirst(title);
        return String.join(" · ", parts);
    }
}
