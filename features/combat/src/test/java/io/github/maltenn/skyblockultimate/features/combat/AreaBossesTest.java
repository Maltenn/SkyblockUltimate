package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AreaBossesTest {
    private final List<Map<String, Object>> soon = new ArrayList<>();
    private final List<Map<String, Object>> spawned = new ArrayList<>();
    private final List<Map<String, Object>> killed = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(AreaBosses.TITLE, true);
        settings.set(AreaBosses.SOUND, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("combat_1");
        game.services().triggers().listen(Id.of("area_boss.spawning"), soon::add);
        game.services().triggers().listen(Id.of("area_boss.spawned"), spawned::add);
        game.services().triggers().listen(Id.of("area_boss.killed"), killed::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void tab(String... lines) {
        List<GameText> entries = new ArrayList<>();
        entries.add(GameText.of("Info"));
        for (String line : lines) entries.add(GameText.of(line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void board(String server, String area) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server), GameText.of("⏣ " + area))));
    }

    @Test
    void protectorLocationIsOptionalOnTheSameRow() {
        location("combat_3");
        tab("Protector: Stage: 4");
        assertEquals(Ui.card("Bosses", Ui.row("Protector", "Stage 4/5", Tone.NEUTRAL)), AreaBosses.content(values));
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.world.BlockChanged(
                "minecraft:air", "minecraft:player_head",
                new io.github.maltenn.skyblockultimate.api.world.Vec3(-639, 8, -328), 0));
        assertEquals(Ui.card("Bosses", Ui.row("Protector", "Stage 4/5 · North-east", Tone.NEUTRAL)),
                AreaBosses.content(values));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(21);
    }

    @Test
    void broodCycle() {
        tab("Broodmother: Dormant");
        assertTrue(game.alerts().isEmpty());
        assertTrue(soon.isEmpty());
        assertEquals("dormant", values.get(AreaBosses.BROOD_STAGE).orElseThrow());
        assertEquals(120L, values.get(AreaBosses.LATEST).orElseThrow());
        assertEquals(90L, values.get(AreaBosses.EARLIEST).orElseThrow());
        tab("Broodmother: Awakening");
        assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "in 0:30–1:00", Tone.NEUTRAL)),
                AreaBosses.content(values));
        tab("Broodmother: Imminent");
        assertEquals(List.of(Map.of("boss", "Broodmother", "seconds", 30L)), soon);
        assertEquals(List.of("title Broodmother soon", "sound WARNING"), game.alerts());
        tab("Broodmother: Alive!");
        assertEquals(List.of(Map.of("boss", "Broodmother")), spawned);
        assertTrue(values.get(AreaBosses.LATEST).isEmpty());
        assertTrue(values.get(AreaBosses.EARLIEST).isEmpty());
        assertEquals(List.of("title Broodmother soon", "sound WARNING", "title Broodmother spawned", "sound MOB"),
                game.alerts());
        assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "Alive", Tone.SUCCESS)), AreaBosses.content(values));
        advance(7);
        tab("Broodmother: Slain");
        assertEquals(List.of(Map.of("boss", "Broodmother", "seconds_alive", 7L)), killed);
    }

    @Test
    void switchesKeepRulesAndSilenceTheRow() {
        settings.set(AreaBosses.BROODMOTHER, false);
        tab("Broodmother: Imminent");
        assertEquals(1, soon.size());
        assertEquals(Element.EMPTY, AreaBosses.content(values));
        tab("Broodmother: Alive!");
        assertTrue(game.alerts().isEmpty());
        settings.set(AreaBosses.BROODMOTHER, true);
        assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "Alive", Tone.SUCCESS)), AreaBosses.content(values));
    }

    @Test
    void customThresholdAlertsOnlyOnce() {
        settings.set(AreaBosses.REMIND, 45L);
        settings.set(AreaBosses.CHAT, true);
        settings.set(AreaBosses.TITLE, false);
        settings.set(AreaBosses.SOUND, false);
        tab("Broodmother: Awakening");
        advance(15);
        assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "in 0:15–0:45", Tone.WARNING)), AreaBosses.content(values));
        tab("Broodmother: Imminent");
        assertEquals(List.of("chat [SBU] Broodmother spawns within 0:45"), game.alerts());
        assertEquals(1, soon.size());
    }

    @Test
    void endSignalsShareTheCard() {
        tab("Broodmother: Soon");
        location("combat_3");
        tab("Broodmother: Imminent", "Protector:", " Stage: 3", "Eyes placed: 0/8");
        chat("Alex placed an Arachne Crystal! Something is awakening!");
        assertEquals(Ui.card("Bosses", Ui.row("Protector", "Stage 3/5", Tone.NEUTRAL)), AreaBosses.content(values));
        tab("Eyes placed: 6/8");
        assertEquals(6, values.get(AreaBosses.EYES).orElseThrow());
        assertEquals(Ui.card("Bosses", Ui.row("Protector", "Stage 3/5", Tone.NEUTRAL),
                Ui.row("Dragon", "6/8 eyes", Tone.NEUTRAL)), AreaBosses.content(values));
        chat("☬ Alex placed a Summoning Eye! (7/8)");
        assertEquals(7, values.get(AreaBosses.EYES).orElseThrow());
        chat("☬ [MVP+] Alex placed a Summoning Eye! (8/8)");
        assertEquals("spawning", values.get(AreaBosses.DRAGON_STATE).orElseThrow());
        chat("☬ The Dragon Egg has spawned!");
        tab("Eyes placed: 8/8");
        assertEquals(List.of(Map.of("boss", "Dragon", "seconds", 0L)), soon);
        chat("☬ The Strong Dragon has spawned!");
        tab("Dragon: Alive!");
        assertEquals(List.of(Map.of("boss", "Dragon", "kind", "Strong")), spawned);
        assertEquals("Strong", values.get(AreaBosses.KIND).orElseThrow());
        advance(12);
        chat("STRONG DRAGON DOWN!");
        assertEquals(List.of(Map.of("boss", "Dragon", "seconds_alive", 12L)), killed);
        assertEquals("down", values.get(AreaBosses.DRAGON_STATE).orElseThrow());
    }

    @Test
    void dragonTabBeforeChatKeepsKindOnTheSpawnEvent() {
        location("combat_3");
        chat("☬ The Dragon Egg has spawned!");
        tab("Dragon: Alive!");
        assertEquals("alive", values.get(AreaBosses.DRAGON_STATE).orElseThrow());
        assertTrue(spawned.isEmpty());
        chat("☬ The Wise Dragon has spawned!");
        chat("☬ The Wise Dragon has spawned!");
        assertEquals(List.of(Map.of("boss", "Dragon", "kind", "Wise")), spawned);
    }

    @Test
    void protectorWordsAreReadAndRestIsQuiet() {
        location("combat_3");
        tab("Protector: Resting");
        assertEquals(Element.EMPTY, AreaBosses.content(values));
        tab("Protector: Agitated");
        assertEquals(Ui.card("Bosses", Ui.row("Protector", "Stage 2/5", Tone.NEUTRAL)), AreaBosses.content(values));
    }

    @Test
    void nestAndServerChanges() {
        location("combat_3");
        board("m1A", "Dragon's Nest");
        tab("Eyes placed: 0/8");
        assertEquals(Ui.card("Bosses", Ui.row("Dragon", "0/8 eyes", Tone.NEUTRAL)), AreaBosses.content(values));
        board("m1A", "The End");
        assertEquals(Element.EMPTY, AreaBosses.content(values));
        tab("Protector: Awakening", "Dragon: Wise Dragon");
        assertEquals("imminent", values.get(AreaBosses.PROTECTOR_STAGE).orElseThrow());
        assertEquals("Wise", values.get(AreaBosses.KIND).orElseThrow());
        board("m2B", "The End");
        advance(4);
        assertCleared();
    }

    private void assertCleared() {
        assertEquals(Element.EMPTY, AreaBosses.content(values));
        for (Id id : values.published()) {
            if (id.value().startsWith("area_boss.")) assertTrue(values.get(id).isEmpty(), id.toString());
        }
    }

    @Test
    void summonIsLocalToIslandAndProfile() {
        chat("☬ The Dragon Egg has spawned!");
        chat("Player: Alex placed an Arachne's Calling! Something is awakening!");
        assertCleared();
        chat("Alex placed an Arachne's Calling! (4/4) Something is awakening!");
        assertEquals(20, values.get(AreaBosses.ARACHNE_SECONDS).orElseThrow());
        advance(8);
        assertEquals(Ui.card("Bosses", Ui.row("Arachne", "in ~0:12", Tone.WARNING)), AreaBosses.content(values));
        assertEquals("Arachne", values.get(AreaBosses.NEXT).orElseThrow());
        chat("[BOSS] Arachne: A befitting welcome!");
        chat("[BOSS] Arachne: Another line");
        assertEquals(1, spawned.size());
        chat("ARACHNE DOWN!");
        assertEquals(1, killed.size());
        advance(60);
        assertCleared();
        chat("Alex placed an Arachne Crystal! Something is awakening!");
        assertEquals(40, values.get(AreaBosses.ARACHNE_SECONDS).orElseThrow());
        tab("Broodmother: Soon");
        // The first profile line says nothing new about this server; another profile does.
        chat("Profile ID: 11111111-1111-1111-1111-111111111111");
        assertEquals("soon", values.get(AreaBosses.BROOD_STAGE).orElseThrow());
        assertEquals(40, values.get(AreaBosses.ARACHNE_SECONDS).orElseThrow());
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        assertCleared();
    }

    @Test
    void awakeningLinesKeepTheCountdown() {
        chat("Alex placed an Arachne's Calling! Something is awakening! (4/4)");
        chat("[BOSS] Arachne: Ahhhh...A Calling...");
        chat("[BOSS] Arachne: So it is time.");
        chat("[BOSS] Arachne: A line nobody has recorded.");
        chat("[BOSS] Arachne: The Era of Spiders begins now.");
        assertEquals("summoning", values.get(AreaBosses.ARACHNE_STATE).orElseThrow());
        assertEquals(20, values.get(AreaBosses.ARACHNE_SECONDS).orElseThrow());
        assertEquals(List.of(), spawned);
        advance(19);
        chat("[BOSS] Arachne: A befitting welcome!");
        assertEquals("alive", values.get(AreaBosses.ARACHNE_STATE).orElseThrow());
        assertEquals(1, spawned.size());
    }

    @Test
    void liveFightJoinedMidwayShowsAliveThenDown() {
        // Wording from a live recording (2026-12-17): the player arrived after the crystal was placed.
        chat("[BOSS] Arachne: Can you compete with this!");
        assertEquals(Ui.card("Bosses", Ui.row("Arachne", "Alive", Tone.SUCCESS)), AreaBosses.content(values));
        chat("[BOSS] Arachne: Don't you see? You are trapped.");
        assertEquals(1, spawned.size());
        chat("                              ARACHNE DOWN!");
        assertEquals(1, killed.size());
        chat("[BOSS] Arachne: How can this be...what a humiliation.");
        assertEquals(Ui.card("Bosses", Ui.row("Arachne", "Down", Tone.NEUTRAL)), AreaBosses.content(values));
        chat("\u2604 DylanIsSpeed placed an Arachne Crystal! Something is awakening!");
        assertEquals(40, values.get(AreaBosses.ARACHNE_SECONDS).orElseThrow());
    }

    @Test
    void lastEyeAndStandaloneDragonWidgets() {
        location("combat_3");
        chat("☬ You placed a Summoning Eye! Brace yourselves! (8/8)");
        assertEquals("spawning", values.get(AreaBosses.DRAGON_STATE).orElseThrow());
        tab("Dragon spawned!");
        assertEquals("alive", values.get(AreaBosses.DRAGON_STATE).orElseThrow());
        tab("Dragon: (Wise)");
        assertEquals("Wise", values.get(AreaBosses.KIND).orElseThrow());
        tab("Egg respawning!");
        assertEquals("down", values.get(AreaBosses.DRAGON_STATE).orElseThrow());
    }

    @Test
    void fallbackAndMeasuredRow() {
        settings.set(Setting.toggle("combat.broodmother.enabled", true), false);
        game.kernel().features().refresh();
        tab("Broodmother: Soon");
        assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "in 1:00–1:30", Tone.NEUTRAL)), AreaBosses.content(values));
        try (var latest = values.publish(Broodmother.LATEST);
                var earliest = values.publish(Broodmother.EARLIEST);
                var precise = values.publish(Broodmother.PRECISE);
                var hp = values.publish(Broodmother.HP);
                var max = values.publish(Broodmother.MAX_HP)) {
            latest.set(42L);
            earliest.set(32L);
            assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "in 0:32–0:42", Tone.NEUTRAL)), AreaBosses.content(values));
            precise.set(true);
            earliest.set(40L);
            assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "in 0:42", Tone.NEUTRAL)), AreaBosses.content(values));
            tab("Broodmother: Imminent");
            assertEquals(1, soon.size());
            assertTrue(game.alerts().isEmpty());
            tab("Broodmother: Alive!");
            hp.set(3200L);
            max.set(6000L);
            assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "Alive · 3.2k/6k", Tone.SUCCESS)), AreaBosses.content(values));
        }
    }

    @Test
    void fallbackWarningWithoutMeasuredPublisher() {
        settings.set(Setting.toggle("combat.broodmother.enabled", true), false);
        game.kernel().features().refresh();
        tab("Broodmother: Imminent");
        assertTrue(values.get(Broodmother.LATEST).isEmpty());
        assertEquals(1, soon.size());
        assertEquals(List.of("title Broodmother soon", "sound WARNING"), game.alerts());
    }

    @Test
    void boredArachneLeavesTheCard() {
        chat("[BOSS] Arachne: Arachne is bored with your feeble attempt!");
        assertCleared();
        assertEquals(List.of(), spawned);
        chat("Alex placed an Arachne Crystal! Something is awakening!");
        advance(38);
        chat("[BOSS] Arachne: With your sacrifice.");
        assertEquals("alive", values.get(AreaBosses.ARACHNE_STATE).orElseThrow());
        chat("Arachne is bored with your feeble attempt!");
        assertCleared();
        assertEquals(List.of(), killed);
        chat("Alex placed an Arachne Crystal! Something is awakening!");
        assertEquals(40, values.get(AreaBosses.ARACHNE_SECONDS).orElseThrow());
        assertEquals(2, soon.size());
    }

    /** Live the bosses stand under the Area line (recording 2026-12-17). */
    @Test
    void bossLinesUnderTheArea() {
        tab("Area: Spider's Den", " Server: mini1A", " Broodmother: Awakening");
        assertEquals("awakening", values.get(AreaBosses.BROOD_STAGE).orElseThrow());
        tab("Area: Spider's Den", " Server: mini1A", " Broodmother: Imminent");
        assertEquals(1, soon.size());
        location("combat_3");
        tab("Area: The End", " Eyes placed: 0/8", " Protector: Agitated");
        assertEquals("2", values.get(AreaBosses.PROTECTOR_STAGE).orElseThrow());
        tab("Area: The End", " Eyes placed: 5/8", " Protector: Disturbed");
        assertEquals("3", values.get(AreaBosses.PROTECTOR_STAGE).orElseThrow());
        assertEquals(5, values.get(AreaBosses.EYES).orElseThrow());
        chat("☬ Alex placed a Summoning Eye! (6/8)");
        tab("Area: The End", " Gems: 5", " Eyes placed: 5/8", " Protector: Resting");
        assertEquals(6, values.get(AreaBosses.EYES).orElseThrow());
        assertEquals(Ui.card("Bosses", Ui.row("Dragon", "6/8 eyes", Tone.NEUTRAL)), AreaBosses.content(values));
        tab("Area: The End", " Dragon spawned!", " Dragon: (Wise)");
        assertEquals("Wise", values.get(AreaBosses.KIND).orElseThrow());
        tab("Area: The End", " Egg respawning!");
        assertEquals("down", values.get(AreaBosses.DRAGON_STATE).orElseThrow());
    }
}
