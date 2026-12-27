package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The player's own tags for other players ({@code /sbu tag}), for a feature that shows a name. They are private: show
 * them on the player's own screen only, never while {@code DisplayMasks.STREAMER} is on, and never send or export them.
 */
@Experimental
public record PlayerNotes(Map<String, String> byName) {
    /** Absent while nobody has a tag or the tags are off. */
    public static final ValueKey<PlayerNotes> KEY = ValueKey.of("combat.player_notes", PlayerNotes.class);

    /** @param byName the note under each lower-case name, never empty */
    public PlayerNotes {
        byName = Map.copyOf(byName);
    }

    public Optional<String> of(String name) {
        return Optional.ofNullable(byName.get(name.toLowerCase(Locale.ROOT)));
    }

    /** Names only how many there are: this text may end up in a list of values. */
    @Override
    public String toString() {
        return byName.size() + " tags";
    }
}
