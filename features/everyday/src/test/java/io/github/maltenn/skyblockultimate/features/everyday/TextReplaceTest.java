package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TextReplaceTest {
    @TempDir Path folder;

    private ReplayHarness start() {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().textRewrites().account(new UUID(0, 1));
        return game.warp("mini70CE", "hub", "Lime", "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
    }

    @Test void placesCommandsAndWarp() {
        var game = start();
        var commands = game.services().modCommands();
        var store = game.services().textRewrites();
        for (Place place : Place.values()) assertFalse(store.enabled(place));
        assertTrue(commands.run("replace add red apple => &aPear").done());
        for (Place place : Place.values()) assertEquals("&aPear", store.preview(place, "Red Apple"));
        assertTrue(commands.run("replace where 1 chat, tooltip nametag").done());
        assertTrue(commands.run("replace list").text().contains("red apple"));
        assertTrue(commands.run("replace test RED APPLE").text().contains("&aPear"));
        assertFalse(commands.run("replace where 1 input").done());
        assertFalse(commands.run("replace remove 0").done());
        game.warp("mini71CE", "garden", "Pear", "bbbbbbbb-bbbb-cccc-dddd-eeeeeeeeeeee");
        assertEquals("Red Apple", store.preview(Place.SIDEBAR, "Red Apple"));
        assertFalse(store.enabled(Place.TAB));
        assertTrue(store.enabled(Place.TOOLTIP));
        assertTrue(store.enabled(Place.NAME_TAG));
        assertTrue(store.enabled(Place.CHAT));
        assertTrue(commands.run("replace off 1").done());
        for (Place place : Place.values()) assertFalse(store.enabled(place));
        assertTrue(commands.run("replace on 1").done());
        assertTrue(commands.run("replace where 1 all").done());
        assertTrue(store.enabled(Place.TAB));
        assertTrue(commands.run("replace remove 1").done());
        assertTrue(store.rules().isEmpty());
    }

    @Test void leftmostLongestOnePassAndWordEdges() {
        var game = start();
        var commands = game.services().modCommands();
        for (String rule : new String[]{"cat => dog", "cat food => X", "dog => cat", "Été => summer",
                "--case --anywhere AB => long", "🚀 => star", "a.b => literal"}) {
            assertTrue(commands.run("replace add " + rule).done());
        }
        var store = game.services().textRewrites();
        String line = "✦CAT food! cat, dog cat2 _cat 猫cat cat́ été ABab 🚀 a.b axb";
        assertEquals("✦X! dog, cat cat2 _cat 猫cat cat́ summer longab star literal axb",
                store.preview(Place.CHAT, line));
        assertSame(store.edits(Place.CHAT, line), store.edits(Place.CHAT, line));
    }

    @Test void rejectsInvalidRules() {
        var commands = start().services().modCommands();
        for (String rule : new String[]{"missing", "=> x", "x =>", "x => §bX", "x => &Kfoo",
                "x".repeat(65) + " => x", "x => " + "y".repeat(129)}) {
            assertFalse(commands.run("replace add " + rule).done(), rule);
        }
    }
}
