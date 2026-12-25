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

    @Test void listNamesEveryRuleAndItsLimits() {
        var commands = start().services().modCommands();
        assertTrue(commands.run("replace list").text().startsWith("No replacements yet. "));
        for (int i = 1; i <= 6; i++) assertTrue(commands.run("replace add word" + i + " => w" + i).done());
        assertTrue(commands.run("replace add --case --anywhere AB => long").done());
        assertTrue(commands.run("replace where 7 sidebar,tab").done());
        assertTrue(commands.run("replace off 6").done());
        String first = commands.run("replace list").text();
        assertTrue(first.startsWith("Your replacements, page 1 of 2\n1 · word1 => w1 · all · whole words\n"), first);
        assertFalse(first.contains("word6"));
        assertEquals("Your replacements, page 2 of 2\n6 · off · word6 => w6 · all · whole words\n7 · AB => long · sidebar, tab · inside words too · same capitals",
                commands.run("replace list 2").text());
        assertFalse(commands.run("replace list 3").done());
        assertEquals("chat, tooltip, name_tag · xABx\nsidebar, tab · xlongx", order(commands.run("replace test xABx").text()));
    }

    /** Places come in the game's order, and each line lists them sorted. */
    private static String order(String preview) {
        return preview.lines().sorted().collect(java.util.stream.Collectors.joining("\n"));
    }

    @Test void wrongCommandsChangeNothingAndSayHow() {
        var game = start();
        var commands = game.services().modCommands();
        assertTrue(commands.run("replace add red => blue").done());
        var before = game.services().textRewrites().rules();
        for (String wrong : new String[]{"where 1", "off", "off 1 chat", "off x", "off 2", "nonsense", "test",
                "test " + "x".repeat(257), "edit"}) {
            var answer = commands.run("replace " + wrong);
            assertFalse(answer.done(), wrong);
            assertFalse(answer.text().isBlank(), wrong);
        }
        assertEquals(before, game.services().textRewrites().rules());
    }
}
