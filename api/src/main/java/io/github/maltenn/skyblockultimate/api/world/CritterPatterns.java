package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Names shared by mob labels and the shard reader. */
@Experimental
public final class CritterPatterns {
    private CritterPatterns() {}

    public static final TextPattern NAME = TextPattern.of("foraging.critter.name",
            "(?i)(?<kind>Birries|Hideonleaf|Hideonsun|Lotum|Shellwise|Coralot|Blue Jay)(?: Shards?)?",
            "Birries", "Hideonleaf", "Hideonsun Shards", "Lotum", "Lotum Shard",
            "Shellwise", "Coralot", "Blue Jay");
}
