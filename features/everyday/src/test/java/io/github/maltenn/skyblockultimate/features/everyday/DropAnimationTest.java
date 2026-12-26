package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.ItemFlourish.Request;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DropAnimationTest {
    private static final String CORE = "CRAZY RARE DROP! Judgement Core";
    @TempDir Path folder;
    private ReplayHarness game;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, Instant::now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        go("hub");
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        game.kernel().settings().set(ChatAlerts.ANIMATION, true);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void go(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void sidebar(String line) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"), GameText.of(line))));
    }

    private Optional<Request> shown() {
        return game.services().itemFlourish().take();
    }

    @Test
    void offUntilThePlayerWantsIt() {
        game.kernel().settings().reset(ChatAlerts.ANIMATION);
        chat(CORE);
        game.ticks(40);
        assertTrue(shown().isEmpty());
    }

    @Test
    void showsTheItemItself() {
        chat(CORE);
        assertEquals("JUDGEMENT_CORE", shown().orElseThrow().itemId());
        chat("PET DROP! Baby Yeti (+168 ✯ Magic Find)");
        assertEquals("PET:BABY_YETI", shown().orElseThrow().itemId());
        chat("RARE DROP! Enchanted Ender Pearl (+120% ✯ Magic Find)");
        assertTrue(shown().isEmpty(), "only what the notice tells of");
    }

    @Test
    void neverInADungeonOrAgainstKuudra() {
        for (String mode : List.of("dungeon", "kuudra")) {
            go(mode);
            chat(CORE);
            game.ticks(60);
            assertTrue(shown().isEmpty(), mode);
        }
    }

    @Test
    void waitsForTheBossAndGivesUpWhenTheFightGoesOn() {
        sidebar("Slay the boss!");
        chat(CORE);
        assertTrue(shown().isEmpty());
        sidebar("Boss slain!");
        game.ticks(25);
        assertTrue(shown().isPresent(), "the drop came with its death");
        sidebar("Slay the boss!");
        chat(CORE);
        game.ticks(60);
        assertTrue(shown().isEmpty());
        sidebar("Boss slain!");
        game.ticks(60);
        assertTrue(shown().isEmpty(), "too late to say anything");
    }
}
