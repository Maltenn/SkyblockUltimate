package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LastStorageTest {
    private static final String APPLE = "12345678-1234-1234-1234-123456789012";
    @TempDir Path folder;
    private ReplayHarness game;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", APPLE);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of()));
        game.accept(new Facts.MenuClosed(1));
    }

    private String sent(String typed) {
        String[] words = typed.split(" ", 2);
        return game.services().commandAliases().replace(words[0], words.length > 1 ? " " + words[1] : "").orElse(typed);
    }

    @Test
    void theStorageMenuUntilAPageIsKnown() {
        assertEquals("storage", sent("last"));
        assertEquals("storage", sent("last 2"));
        assertEquals("last night", sent("last night"));
    }

    @Test
    void lastPageAndTheOneBeforeSwap() {
        open("Ender Chest (2/9)");
        open("Jumbo Backpack (Slot #5)");
        assertEquals("backpack 5", sent("last"));
        assertEquals("enderchest 2", sent("last 2"));
        open("Ender Chest (2/9)");
        assertEquals("enderchest 2", sent("last"));
        assertEquals("backpack 5", sent("last 2"));
        assertEquals("backpack 5", sent("last bp"));
        assertEquals("enderchest 2", sent("last ec"));
        game.warp("mini2", "combat_3", "Apple", APPLE);
        assertEquals("enderchest 2", sent("last"));
        game.warp("mini3", "hub", "Banana", APPLE.replace('1', '2'));
        assertEquals("storage", sent("last"));
    }

    @Test
    void otherMenusAndRiftStorageDoNotCount() {
        open("Ender Chest (1/9)");
        open("Storage");
        open("Rift Storage (1/2)");
        assertEquals("enderchest 1", sent("last"));
    }
}
