package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Optional;

/** One item or one membership of a piece in a Museum set. XP belongs to the whole set. */
@Experimental
public record MuseumEntry(String id, String skillCategory, String gameStage, int xp,
                          Optional<String> set, Optional<String> upgradeTo, List<String> mapped,
                          boolean special, boolean soulbound) {
    public MuseumEntry {
        mapped = List.copyOf(mapped);
    }
}
