package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.List;
import java.util.Optional;

/** Active item timers, soonest first. Compare deadlines with the session clock between updates. */
@Experimental
public record AbilityCooldowns(List<Entry> entries) {
    public static final ValueKey<AbilityCooldowns> COOLDOWNS = ValueKey.of("cooldowns.state", AbilityCooldowns.class);

    public AbilityCooldowns {
        entries = List.copyOf(entries);
    }

    @Experimental
    public record Entry(String ability, String itemId, long startedMillis, long readyMillis) {}

    public Optional<Entry> forItem(String itemId) {
        return entries.stream().filter(entry -> entry.itemId().equals(itemId)).findFirst();
    }
}
