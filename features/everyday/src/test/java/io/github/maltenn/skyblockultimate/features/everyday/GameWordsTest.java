package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.text.Glossary.Place;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameWordsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.game_language.enabled", false);
    @TempDir Path folder;

    @Test void offUntilTurnedOnThenFollowsMinecraftAndAWarp() {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var words = game.services().glossaries();
        var commands = game.services().modCommands();
        words.language("de_de");
        game.warp("mini70CE", "hub", "Lime", "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        assertFalse(words.enabled());
        game.kernel().settings().set(ENABLED, true);
        game.kernel().features().refresh();
        assertTrue(words.enabled());
        assertEquals("Klick: öffnen", words.plain(Place.LINES, "Click to open!"));

        assertTrue(commands.run("language").text().contains(" texts in de"));
        assertTrue(commands.run("language add Combat = Kampf").done());
        assertFalse(commands.run("language add Combat").done());
        assertFalse(commands.run("language sing").done());
        game.warp("mini71CE", "garden", "Lime", "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        assertEquals("Kampf", words.plain(Place.LINES, "Combat"));
        assertTrue(commands.run("language remove Combat").done());
        assertFalse(commands.run("language remove Combat").done());
        words.language("pl_pl");
        assertTrue(commands.run("language reload").text().contains("Nothing built in for pl"));
        words.language("en_us");
        assertTrue(commands.run("language").text().contains("German, Spanish and French"));
    }
}
