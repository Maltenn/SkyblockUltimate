package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Client-thread snapshots. An empty selection means the favorite was reset. */
@Experimental
public interface QuiverHistory {
    @Experimental
    record Snapshot(String selected, Map<String, Long> counts) {
        public Snapshot {
            Objects.requireNonNull(selected);
            counts = Map.copyOf(counts);
        }
    }

    Optional<Snapshot> last(String profile);

    void remember(String profile, Snapshot reading);
}
