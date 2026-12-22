package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Map;

/** Observed attributes by Bazaar shard product. Missing keys have no known level. */
@Experimental
public record AttributeLevels(Map<String, Level> byShard, boolean complete, long readAtMillis) {
    public AttributeLevels {
        byShard = Map.copyOf(byShard);
    }

    @Experimental
    public record Level(String name, int level, int need, int toMax, boolean enabled) {}
}
