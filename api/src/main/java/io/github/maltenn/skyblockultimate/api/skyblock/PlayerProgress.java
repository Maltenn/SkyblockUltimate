package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Collections and Slayer levels of the profile, as the game last showed them. {@link ProgressReading} publishes it.
 * What is absent was not read yet, which is not the same as not reached.
 *
 * @param collections by the name in the Collections menu, {@code Raw Cod}
 * @param categories the category pages read, {@code Mining}: a collection that one of them does not list is not started
 * @param slayers by the word of the level lines, {@code Zombie}
 */
@Experimental
public record PlayerProgress(Map<String, Collection> collections, Set<String> categories, Map<String, Integer> slayers) {
    public static final ValueKey<PlayerProgress> VALUE = ValueKey.of("skyblock.progress", PlayerProgress.class);
    public static final PlayerProgress NONE = new PlayerProgress(Map.of(), Set.of(), Map.of());

    /** @param amount of the whole co-op, as the menu last showed it */
    @Experimental
    public record Collection(int tier, long amount) {}

    public PlayerProgress {
        collections = Map.copyOf(collections);
        categories = Set.copyOf(categories);
        slayers = Map.copyOf(slayers);
    }

    /** Empty while neither the collection nor its category page was read. */
    public Optional<Collection> collection(String name, String category) {
        var known = collections.get(name);
        if (known != null) return Optional.of(known);
        return categories.contains(category) ? Optional.of(new Collection(0, 0)) : Optional.empty();
    }

    public OptionalInt slayer(String word) {
        Integer level = slayers.get(word);
        return level == null ? OptionalInt.empty() : OptionalInt.of(level);
    }
}
