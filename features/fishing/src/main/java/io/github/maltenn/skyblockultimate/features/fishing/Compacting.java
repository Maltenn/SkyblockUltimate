package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * Tells what a Personal Compactor made from what was caught. The raw items counted when they came in, so what they
 * turn into is no second catch, whether it lands in the inventory or in a sack.
 */
final class Compacting {
    private static final Duration REMEMBERED = Duration.ofSeconds(65);

    /** Raw loot that left the inventory outside menus. */
    private static final class Used {
        final String key;
        final Instant at;
        long left;

        Used(String key, long left, Instant at) {
            this.key = key;
            this.left = left;
            this.at = at;
        }
    }

    private final ArrayDeque<Used> used = new ArrayDeque<>();

    void lost(String key, long count, Instant now) {
        while (!used.isEmpty() && (used.size() >= 256 || used.getFirst().at.isBefore(now.minus(REMEMBERED)))) {
            used.removeFirst();
        }
        used.addLast(new Used(key, count, now));
    }

    /** The loot one of these is compacted from, and how many it takes. */
    static Map<String, Long> sources(Recipes recipes, String key) {
        var sources = new HashMap<String, Long>();
        for (var recipe : recipes.producing(key)) {
            if (recipe.kind() != RecipeKind.CRAFTING || recipe.outputs().getFirst().count() != 1
                    || recipe.inputs().stream().map(part -> part.key()).distinct().count() != 1) continue;
            String raw = recipe.inputs().getFirst().key();
            long needed = recipe.inputs().stream().mapToLong(part -> part.count()).sum();
            if (needed > 1 && FishingLoot.kind(raw).isPresent()) sources.put(raw, needed);
        }
        return sources;
    }

    /**
     * How many of these the raw items lost since then explain, which are used up by it. The catch that filled the last
     * stack arrives in the same tick and hides a part of the loss, so half of it is enough.
     */
    long made(Map<String, Long> sources, long count, Instant since) {
        long made = 0;
        for (var source : sources.entrySet()) {
            long lost = 0;
            for (Used raw : used) if (raw.key.equals(source.getKey()) && !raw.at.isBefore(since)) lost += raw.left;
            long units = Math.min(count - made, (lost + source.getValue() / 2) / source.getValue());
            made += units;
            long spent = units * source.getValue();
            for (Used raw : used) {
                if (!raw.key.equals(source.getKey()) || raw.at.isBefore(since)) continue;
                long part = Math.min(spent, raw.left);
                raw.left -= part;
                spent -= part;
            }
        }
        return made;
    }
}
