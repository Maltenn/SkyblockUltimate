package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StorageStoreTest extends StorageReplay {
    @Test void sharedLabelAndRemoval() {
        start();
        profile("Apple", 1);
        open("Storage", 54, icon(29, "chest"));
        open("Jumbo Backpack (Slot #3)", 54, diamonds(2));
        assertEquals(1, saved.size());
        assertEquals(1, stat("used_slots"));
        game.accept(new Facts.Chat(GameText.of("Party > A: Removed backpack from slot 3!"), false));
        assertEquals(1, stat("used_slots"));
        game.accept(new Facts.Chat(GameText.of("Removed backpack from slot 3!"), false));
        assertEquals(0, stat("used_slots"));
        assertEquals(0L, values.get(StoragePreview.KNOWN).orElseThrow());
        game.services().flush();
        start();
        profile("Apple", 1);
        assertEquals(0, stat("used_slots"));
    }

    @Test void legacyTrackerLoadsAndWarpIsSilentEvenIfTheStackChanges() {
        start();
        profile("Apple", 1);
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("items.storage_preview"));
        tracker.setLabel("backpack.3", "v1\nPack|9|1\n0|minecraft:diamond|DIAMOND|1|Diamond");
        game.services().flush();
        start();
        profile("Apple", 1);
        assertEquals(1, stat("used_slots"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dynamic", null));
        profile("Apple", 1);
        open("Jumbo Backpack (Slot #3)", 54, diamonds(3));
        assertTrue(saved.isEmpty());
        contents(diamonds(4));
        assertEquals(1, saved.size());
    }
}
