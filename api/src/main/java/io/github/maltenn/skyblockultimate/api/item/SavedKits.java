package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The kits the player saved on this profile, by the names they gave them. A menu that offers what fits an activity can
 * put {@code /sbu kit <name>} on a button when {@link #named} finds one.
 */
@Experimental
public record SavedKits(List<String> names) {
    /** Published by Kits while the profile is known. */
    public static final ValueKey<SavedKits> SAVED = ValueKey.of("items.saved_kits", SavedKits.class);

    public SavedKits {
        names = List.copyOf(names);
    }

    /** The kit of that name in any case, or the only one that begins with it. */
    public Optional<String> named(String words) {
        String wanted = words.strip().toLowerCase(Locale.ROOT);
        if (wanted.isEmpty()) return Optional.empty();
        for (String name : names) if (name.equalsIgnoreCase(wanted)) return Optional.of(name);
        var begin = names.stream().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(wanted)).toList();
        return begin.size() == 1 ? Optional.of(begin.getFirst()) : Optional.empty();
    }
}
