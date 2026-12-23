package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.function.Consumer;

/** Lets the storage view ask for the outlines of {@code /sbu find}, which Island chests draws and removes. */
final class ChestMarks {
    private static final AcrossWarps<ChestMarks> GAMES = new AcrossWarps<>(ChestMarks::new);
    private Consumer<List<ChestSearch.Hit>> marker;

    private ChestMarks() {}

    static ChestMarks of(Values values) {
        return GAMES.of(values);
    }

    Subscription serve(Consumer<List<ChestSearch.Hit>> marker) {
        this.marker = marker;
        return () -> {
            if (this.marker == marker) this.marker = null;
        };
    }

    boolean available() {
        return marker != null;
    }

    /** In place of the marks there are, for the same time. */
    void show(List<ChestSearch.Hit> hits) {
        if (marker != null) marker.accept(hits);
    }
}
