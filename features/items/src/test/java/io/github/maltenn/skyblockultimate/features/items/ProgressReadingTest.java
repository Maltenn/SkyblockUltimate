package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProgressReadingTest {
    @TempDir Path folder;

    @Test void aRealSessionTeachesTheCollections() {
        var player = AccessoryBags.recorded(new FixedPrices(), folder);
        var progress = player.progress();
        var unknown = new java.util.TreeSet<String>();
        for (var unlock : AccessoryChains.bundled().unlocks()) {
            if (progress.categories().contains(unlock.category()) && !progress.collections().containsKey(unlock.collection())) unknown.add(unlock.collection());
        }
        // These four were still locked on that day, so the menu shows no name for them.
        assertEquals(java.util.Set.of("Copper Ingot", "Hemovibe", "Living Metal Heart", "Timite"), unknown);
        assertEquals(9, progress.collections().get("Coal").tier());
    }
}
