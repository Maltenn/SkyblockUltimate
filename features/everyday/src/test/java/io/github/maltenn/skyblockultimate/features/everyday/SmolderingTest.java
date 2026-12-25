package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SmolderingTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        island("hub");
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void island(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private SlotItem item(int slot, String name, String time) {
        return new SlotItem(slot, "minecraft:potion", null, 1, GameText.of(name),
                List.of(GameText.of("Remaining: " + time)));
    }

    @Test
    void partialListsNeverProveAbsence() {
        assertTrue(game.session().patterns().entries().stream().anyMatch(entry ->
                entry.declared() == EffectPatterns.GUMMY && entry.confidence() == Confidence.OBSERVED));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.of("You have 1 non-god effect."),
                List.of(GameText.of("Info"), GameText.of("Active Effects:"), GameText.of(" Mushed Glowy Tonic I 43m"),
                        GameText.of(" Wisp's Ice-Flavored Water I 10m"))));
        advance(1);
        assertTrue(values.get(ActiveEffects.SMOLDERING).isEmpty());
        game.accept(new Facts.MenuOpened(1, GameText.of("Active Effects"), 54));
        var god = item(1, "God Potion", "2h");
        game.accept(new Facts.MenuContents(1, List.of(god, item(2, "Next Page", "1m"))));
        assertTrue(values.get(ActiveEffects.SMOLDERING).isEmpty());
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(4, "minecraft:potion", null, 1,
                GameText.of("Active Effects"), List.of(GameText.of("Currently Active: 1"))), god)));
        assertEquals(0L, values.get(ActiveEffects.SMOLDERING).orElseThrow());
    }

    @Test
    void tabCountdownAndStackedBears() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Active Effects:"), GameText.of(" Smoldering Polarization I: 58s"))));
        assertEquals(58L, values.get(ActiveEffects.SMOLDERING).orElseThrow());
        advance(58);
        assertEquals(0L, values.get(ActiveEffects.SMOLDERING).orElseThrow());
        chat("You ate a Re-heated Gummy Polar Bear!");
        chat("You ate a Re-Heated Gummy Polar Bear!");
        assertEquals(7200L, values.get(ActiveEffects.SMOLDERING).orElseThrow());
        chat("You cleared all of your active effects!");
        assertEquals(0L, values.get(ActiveEffects.SMOLDERING).orElseThrow());
        for (String mode : List.of("rift", "the_rift", "dungeon")) {
            island(mode);
            chat("You ate a Re-heated Gummy Polar Bear!");
            assertTrue(values.get(ActiveEffects.SMOLDERING).isEmpty());
        }
    }

    @Test
    void noneRunningStaysKnownAcrossAWarp() {
        chat("You ate a Re-heated Gummy Polar Bear!");
        advance(1800);
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(1800L, values.get(ActiveEffects.SMOLDERING).orElseThrow());
        advance(1801);
        assertEquals(0L, values.get(ActiveEffects.SMOLDERING).orElseThrow());
        for (int i = 0; i < 2; i++) {
            game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
            assertEquals(0L, values.get(ActiveEffects.SMOLDERING).orElseThrow());
        }
    }
}
