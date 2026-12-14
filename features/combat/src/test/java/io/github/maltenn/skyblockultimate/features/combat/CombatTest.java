package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The slayer tracker through the real wiring: sidebar quest lines, chat, alerts, triggers and values. */
class CombatTest {
    @TempDir
    Path folder;

    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness harness;
    private Values values;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now, modules.toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private static Facts.Scoreboard sidebar(String... quest) {
        List<GameText> lines = Stream.concat(Stream.of("12/14/26 m1A", " Late Winter 14th", "Purse: 1,000"),
                Stream.of(quest)).map(GameText::of).toList();
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines);
    }

    private static Facts.Chat chat(String text) {
        return new Facts.Chat(GameText.of(text), false);
    }

    @Test
    void readsTheQuestFromTheSidebar() {
        harness.accept(sidebar("Slayer Quest", " Revenant Horror IV", " (1,234/2,400) Combat XP"));
        assertEquals(Optional.of("Revenant Horror IV"), values.get(SlayerTracker.BOSS));
        assertEquals(Optional.of("1,234/2,400 Combat XP"), values.get(SlayerTracker.PROGRESS));
        harness.accept(sidebar());
        assertEquals(Optional.empty(), values.get(SlayerTracker.BOSS));
    }

    @Test
    void alertsOnceWhenTheBossSpawnsAndCountsKills() {
        List<Map<String, Object>> slain = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer.boss_slain"), slain::add);
        harness.accept(chat("  SLAYER QUEST STARTED!"));
        harness.accept(sidebar("Slayer Quest", "Voidgloom Seraph III", "(2,000/2,000) Combat XP"));
        now = now.plusSeconds(100);
        harness.accept(sidebar("Slayer Quest", "Voidgloom Seraph III", "Slay the boss!"));
        harness.accept(sidebar("Slayer Quest", "Voidgloom Seraph III", "Slay the boss!", "Purse: 1,001"));
        assertEquals(List.of("title Boss spawned!", "sound WARNING"), harness.alerts());
        now = now.plusSeconds(20);
        harness.accept(chat("  NICE! SLAYER BOSS SLAIN!"));
        assertEquals(1, slain.size());
        assertEquals("Voidgloom Seraph III", slain.get(0).get("boss"));
        assertEquals(120L, slain.get(0).get("seconds"));
        assertEquals(Optional.of(1L), values.get(SlayerTracker.SESSION));
        assertEquals(Optional.of(120L), values.get(SlayerTracker.AVERAGE));
    }

    @Test
    void spawnAlertCanBeSwitchedOff() {
        harness.kernel().services().get(Settings.class).set(SlayerTracker.SPAWN_ALERT, false);
        harness.accept(sidebar("Slayer Quest", "Tarantula Broodfather II", "Slay the boss!"));
        assertEquals(List.of(), harness.alerts());
    }

    @Test
    void aFailedQuestDoesNotCountTime() {
        harness.accept(chat("  SLAYER QUEST STARTED!"));
        now = now.plusSeconds(300);
        harness.accept(chat("  SLAYER QUEST FAILED!"));
        harness.accept(chat("  NICE! SLAYER BOSS SLAIN!"));
        assertEquals(Optional.of(1L), values.get(SlayerTracker.SESSION));
        assertEquals(Optional.empty(), values.get(SlayerTracker.AVERAGE));
    }
}
