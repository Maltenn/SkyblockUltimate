package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class Exceptions {
    record Rules(Set<String> names) {
        Rules(String text) {
            this(Set.copyOf(entries(text)));
        }
    }

    private Exceptions() {}

    static List<String> entries(String text) {
        if (text == null || text.isBlank()) return List.of();
        return Arrays.stream(text.split(",")).map(String::strip).filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT)).distinct().toList();
    }

    static Set<String> keepPlayers(String text) {
        return Set.copyOf(entries(text));
    }

    static Set<Integer> keepIds(List<Mob> mobs, Rules rules) {
        return keepIds(mobs, rules, true, new IdSet());
    }

    /** {@code ids} belongs to the caller, so unchanged ids come back as the same set. */
    static Set<Integer> keepIds(List<Mob> mobs, Rules rules, boolean keepBosses, IdSet ids) {
        for (int i = 0; i < mobs.size(); i++) {
            Mob mob = mobs.get(i);
            if (keep(mob, rules, keepBosses)) ids.add(mob.id());
        }
        return ids.take();
    }

    static boolean keep(Mob mob, Rules rules, boolean keepBosses) {
        return (keepBosses && mob.boss()) || mob.ownedByPlayer() || mob.spawnedBy().isPresent()
                || starred(mob.lines()) || named(mob.name(), rules.names());
    }

    private static boolean starred(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            // Starred dungeon mobs carry the Magic Find glyph U+E01A since the stat icon update (SBO DianaMobDetect.kt).
            if (line.contains("✯") || line.indexOf('\uE01A') >= 0) return true;
        }
        return false;
    }

    private static boolean named(String name, Set<String> names) {
        if (names.isEmpty()) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        for (String part : names) {
            if (lower.contains(part)) return true;
        }
        return false;
    }
}
