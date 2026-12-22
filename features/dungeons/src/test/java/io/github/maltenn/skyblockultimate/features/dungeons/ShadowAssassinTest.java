package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ShadowAssassin.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ShadowAssassinTest {
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.shadow_assassin"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("dungeon.shadow_jump"), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1", "dungeon");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (F5)"))));
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void jump(long time) {
        now = time;
        game.accept(new Facts.Border(true, 10000, 0));
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test void warnsOnceThenExpires() {
        jump(2999);
        jump(3001);
        jump(4500);
        assertEquals(List.of("title Assassin behind you", "sound WARNING"), game.alerts());
        assertEquals(List.of(Map.of("floor", "F5", "jumps", 1L, "seen", false, "alerted", true)), events);
        assertTrue(values.get(ALERT).orElseThrow());
        now = 4501;
        game.ticks(1);
        assertTrue(values.get(ALERT).isEmpty());
        assertEquals(1L, values.get(JUMPS).orElseThrow());
    }

    @Test void bossAndRunEnd() {
        jump(4000);
        game.accept(new Facts.Chat(GameText.of("[BOSS] Livid: Welcome, you've arrived right on time..."), false));
        jump(6000);
        assertEquals(1, events.size());
        settings.set(BOSS_ROOMS, true);
        jump(8000);
        assertEquals(2, events.size());
        game.accept(new Facts.Chat(GameText.of(" ☠ Defeated Sadan in 03m 12s"), false));
        assertEquals(0L, values.get(JUMPS).orElseThrow());
        assertTrue(values.get(ALERT).isEmpty());
    }

    @Test void modesAndServerChanges() {
        jump(4000);
        location("mini2", "dungeon");
        game.accept(new Facts.Network(now, 1000, null, null, null, null, null, null, null, List.of(), null, 0));
        jump(6999);
        assertEquals(0L, values.get(JUMPS).orElseThrow());
        location("mini3", "hub");
        jump(11000);
        location("mini4", "combat_3");
        jump(16000);
        assertEquals(1, events.size());
        assertEquals(2, game.alerts().size());
        assertTrue(values.get(JUMPS).isEmpty());
        assertTrue(values.get(ALERT).isEmpty());
    }

    @Test void sidebarServerAndProfileResetRun() {
        jump(4000);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m77CK"), GameText.of("The Catacombs (F5)"))));
        assertEquals(0L, values.get(JUMPS).orElseThrow());
        jump(6999);
        assertEquals(1, events.size());
        jump(7001);
        assertEquals(1L, values.get(JUMPS).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        assertEquals(0L, values.get(JUMPS).orElseThrow());
        assertTrue(values.get(ALERT).isEmpty());
    }

    @Test void freshConnectionRestartsGrace() {
        now = 4000;
        game.kernel().events().post(new ConnectionSample(now, 1000, null, null, null, null, null, null,
                null, List.of(), null, 0, true));
        jump(6999);
        assertTrue(events.isEmpty());
        jump(7001);
        assertEquals(1, events.size());
    }

    @Test void independentOutputsAndDisable() {
        game.ticks(1);
        assertTrue(game.session().mobs().wanted());
        settings.set(TITLE, false);
        jump(4000);
        assertEquals(List.of("sound WARNING"), game.alerts());
        settings.set(SOUND, "none");
        jump(6000);
        assertEquals(false, events.getLast().get("alerted"));
        settings.set(TITLE, true);
        jump(8000);
        assertEquals(List.of("sound WARNING", "title Assassin behind you"), game.alerts());
        settings.set(Setting.toggle("dungeons.shadow_assassin.enabled", true), false);
        game.kernel().features().refresh();
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(JUMPS).isEmpty());
        assertTrue(values.get(ALERT).isEmpty());
    }

    @Test void requireRecentSighting() {
        settings.set(REQUIRE_SEEN, true);
        jump(4000);
        assertEquals(1L, values.get(JUMPS).orElseThrow());
        assertEquals(false, events.getFirst().get("alerted"));
        assertTrue(game.alerts().isEmpty());
        game.ticks(1);
        var tag = new SeenEntity(8, SeenEntity.NAME_TAG, "☠ Shadow Assassin 1.2M❤", 12, 64, 0, .5, 1);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(tag)));
        game.ticks(10);
        settings.set(RANGE, 8L);
        jump(6000);
        assertTrue(game.alerts().isEmpty());
        settings.set(RANGE, 12L);
        jump(8000);
        assertEquals(Map.of("floor", "F5", "jumps", 3L, "seen", true, "alerted", true), events.getLast());
        assertEquals(2, game.alerts().size());
    }
}
