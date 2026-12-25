package io.github.maltenn.skyblockultimate.features.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** Unclaimed Boss Collection rewards of one profile, as the menus last showed them. */
final class BossRewardBook {
    /** What was read in this session, zeros included: it wins over a save that loads later. */
    private final Map<String, Integer> read = new TreeMap<>();
    private final Map<String, Integer> waiting = new TreeMap<>();
    /** Per boss, the tiers its collection page listed. */
    private final Map<String, Map<String, Integer>> tiers = new HashMap<>();

    void boss(String boss, int count) {
        read.put(boss, count);
        if (count > 0) waiting.put(boss, count);
        else waiting.remove(boss);
    }

    void collection(String boss, int count, Map<String, Integer> perTier) {
        tiers.put(boss, new HashMap<>(perTier));
        boss(boss, count);
    }

    /** One tier's own page. Without the collection page before it, the other tiers are unknown. */
    void tier(String boss, String tier, int count) {
        var known = tiers.get(boss);
        if (known != null) {
            known.put(tier, count);
            boss(boss, known.values().stream().mapToInt(Integer::intValue).sum());
        } else if (count > waiting.getOrDefault(boss, 0)) {
            boss(boss, count);
        }
    }

    boolean looked() {
        return !read.isEmpty();
    }

    Map<String, Integer> waiting() {
        return waiting;
    }

    int total() {
        return waiting.values().stream().mapToInt(Integer::intValue).sum();
    }

    String save() {
        var text = new StringBuilder();
        waiting.forEach((boss, count) -> text.append(text.isEmpty() ? "" : ",").append(boss).append(':').append(count));
        return text.toString();
    }

    void load(String saved) {
        for (String entry : saved.split(",")) {
            var match = BossRewardPatterns.ICON.compiled().matcher(entry.replaceFirst(":.*", ""));
            String count = entry.replaceFirst("^[^:]*:?", "");
            if (!match.matches() || !count.matches("[1-9]\\d{0,2}")) continue;
            if (!read.containsKey(match.group("boss"))) waiting.put(match.group("boss"), Integer.parseInt(count));
        }
    }
}
