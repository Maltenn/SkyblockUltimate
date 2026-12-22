package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;

/** Share classifications across identical names, never across changes to the extra names. */
final class RareNames {
    private Set<String> extras = Set.of();
    private final TextMemo<Optional<RareKind>> kinds = new TextMemo<>(name -> RareKind.match(name, extras));
    private String lastName;
    private RareKind lastKind;
    // Only custom fights need an ID lookup when the player edits the list off screen.
    private final Map<Integer, String> custom = new HashMap<>();

    void begin(Set<String> names) {
        lastName = null;
        extras = names;
        kinds.begin(names, RarePatterns.MOB.compiled());
    }

    RareKind kind(Mob mob) {
        // Groups of identical mobs often arrive together. Avoid hashing each name in the group.
        if (!mob.name().equals(lastName)) {
            lastName = mob.name();
            lastKind = kinds.get(lastName).orElse(null);
        }
        return lastKind;
    }

    void retain(IntPredicate needed) {
        if (!custom.isEmpty()) custom.keySet().removeIf(id -> !needed.test(id));
    }

    boolean visible(Mob mob) {
        RareKind kind = kind(mob);
        if (kind == RareKind.OTHER_RARE || !custom.isEmpty() && custom.containsKey(mob.id()))
            custom.put(mob.id(), mob.name());
        return kind != null;
    }

    boolean removed(int id) {
        String name = custom.get(id);
        return name == null || kinds.get(name).isEmpty();
    }

    void clear() {
        lastName = null;
        kinds.clear();
        custom.clear();
    }
}
