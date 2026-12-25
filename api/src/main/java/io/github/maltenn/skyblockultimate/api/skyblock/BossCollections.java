package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Map;
import java.util.OptionalLong;

/**
 * The count of each boss in Boss Collections, by its name there ({@code Bonzo}, {@code Kuudra}). Above zero means
 * the floor or Kuudra was finished. It is not the number of runs: a Master Mode run counts twice, and a higher
 * Kuudra tier counts more.
 */
@Experimental
public record BossCollections(Map<String, Long> kills) {
    public BossCollections {
        kills = Map.copyOf(kills);
    }

    public OptionalLong count(String boss) {
        Long count = kills.get(boss);
        return count == null ? OptionalLong.empty() : OptionalLong.of(count);
    }
}
