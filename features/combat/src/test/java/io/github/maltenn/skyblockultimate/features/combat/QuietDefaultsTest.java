package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What a player who changed nothing sees and hears (docs/settings-search.md, "Quiet by default"). */
class QuietDefaultsTest {
    private Instant now = Instant.parse("2026-12-23T12:00:00Z");
    private ReplayHarness game;
    private List<String> lines;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        lines = Lines.of(game);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void sidebar(String... rows) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                Stream.concat(Stream.of("12/23/26 m1A"), Stream.of(rows)).map(GameText::of).toList()));
    }

    private void tab(String... rows) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                Stream.concat(Stream.of("Info"), Stream.of(rows)).map(GameText::of).toList()));
    }

    @Test
    void aFirstSlayerQuestHasOneBanner() {
        chat("  SLAYER QUEST STARTED!");
        for (int xp : List.of(0, 50, 100, 140, 150)) {
            now = now.plusSeconds(5);
            sidebar("Slayer Quest", "Revenant Horror I", "(" + xp + "/150) Combat XP");
        }
        sidebar("Slayer Quest", "Revenant Horror I", "Slay the boss!");
        now = now.plusSeconds(20);
        game.ticks(20);
        chat("  NICE! SLAYER BOSS SLAIN!");
        chat("  LVL UP! ➜ Zombie Slayer LVL 1");
        assertEquals(List.of("title Boss spawned!", "sound WARNING"), game.alerts());
        assertTrue(lines.size() <= 4, lines.toString());
    }

    @Test
    void theSpidersDenAndTheEndHaveNoBannerOrSound() {
        location("combat_1");
        sidebar("⏣ Spider's Den");
        for (String stage : List.of("Dormant", "Soon", "Awakening", "Imminent", "Alive!")) {
            now = now.plusSeconds(5);
            tab("Broodmother: " + stage);
            game.ticks(21);
        }
        location("combat_3");
        sidebar("⏣ Dragon's Nest");
        tab("Protector: Stage: 5");
        chat("☬ Alex placed a Summoning Eye! Brace yourselves! (8/8)");
        chat("☬ The Wise Dragon has spawned!");
        game.ticks(20);
        assertEquals(List.of(), game.alerts());
        assertTrue(lines.contains("Broodmother!"), lines.toString());
    }
}
