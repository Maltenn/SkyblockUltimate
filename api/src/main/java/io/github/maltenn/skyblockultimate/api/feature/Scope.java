package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Set;

/**
 * Declares where a feature runs. The framework activates the feature when the scope starts to
 * match and deactivates it when it stops; feature code never checks its own scope.
 */
@Experimental
@FunctionalInterface
public interface Scope {
    boolean matches(GameContext context);

    /** Everywhere, including the title screen and other servers. */
    static Scope always() {
        return context -> true;
    }

    static Scope hypixel() {
        return GameContext::onHypixel;
    }

    static Scope skyblock() {
        return GameContext::onSkyblock;
    }

    /** Only on the given SkyBlock islands. */
    static Scope islands(String... islands) {
        Set<String> set = Set.of(islands);
        if (set.isEmpty()) {
            throw new IllegalArgumentException("at least one island is required");
        }
        return context -> context.island().filter(set::contains).isPresent();
    }

    /** The same, but not while visiting another player's island or Garden. */
    static Scope own(String... islands) {
        Scope scope = islands(islands);
        return context -> !context.visiting() && scope.matches(context);
    }
}
