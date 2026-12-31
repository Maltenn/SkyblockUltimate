package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Arrays;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

class WinterTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-21T00:00:00Z");
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> payloads = new ArrayList<>();
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("winter.")) {
                events.add(id.value());
                payloads.add(fields);
            }
        });
        location("winter");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void tab(String time) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Island closes in: " + time))));
    }

    private void sidebar(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    private boolean visible() {
        game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return game.hud().happening(Id.of("everyday.winter"));
    }

    @Test
    void closure() {
        tab("6m");
        assertEquals(360L, values.get(Winter.WORKSHOP_CLOSES_IN).orElseThrow());
        tab("4m");
        assertEquals(List.of("winter.closing"), events);
        assertEquals(Map.of("seconds", 240L), payloads.getFirst());
        assertEquals("Jerry's Workshop closes in 5m", values.get(LINE).orElseThrow());
        assertTrue(visible());
        game.kernel().settings().set(Winter.CLOSE_CARD_MINUTES, 0L);
        assertFalse(visible());
        tab("6m");
        tab("4m");
        assertEquals(1, events.size());
        tab("unknown");
        assertTrue(values.get(Winter.WORKSHOP_CLOSES_IN).isEmpty());
    }

    @Test
    void arrival() {
        tab("4m");
        assertTrue(events.isEmpty());
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void spawn() {
        chat(WinterPatterns.SPAWN.examples().getFirst());
        assertEquals(List.of("title Reindrake! Georeek"), game.alerts());
        assertEquals(List.of("winter.reindrake"), events);
        assertEquals(Map.of("player", "Georeek", "double", false, "own", false), payloads.getFirst());
        assertTrue(values.get(Winter.REINDRAKE_ACTIVE).orElseThrow());
        assertTrue(visible());
        game.kernel().settings().set(Winter.HUD, false);
        assertFalse(visible());
        game.kernel().settings().set(Winter.HUD, true);
        now = now.plusSeconds(90);
        game.ticks(20);
        assertFalse(visible());
        assertTrue(values.get(Winter.REINDRAKE_ACTIVE).isEmpty());
        assertTrue(values.get(Winter.REINDRAKE_BY).isEmpty());
        assertTrue(values.get(Winter.REINDRAKE_DOUBLE).isEmpty());
        assertTrue(values.get(Winter.REINDRAKE_OWN).isEmpty());
        assertEquals(1L, values.get(Winter.REINDRAKES_SEEN).orElseThrow());
        location("hub");
        chat(WinterPatterns.SPAWN.examples().getFirst());
        assertEquals(1, events.size());
        assertTrue(values.get(Winter.REINDRAKES_SEEN).isEmpty());
    }

    @Test
    void ownCatch() {
        chat(WinterPatterns.CAUGHT.examples().getFirst());
        chat(WinterPatterns.SPAWN.examples().get(1));
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(Winter.REINDRAKE_OWN).orElseThrow());
        assertTrue(values.get(Winter.REINDRAKE_DOUBLE).orElseThrow());
        assertEquals(2L, values.get(Winter.REINDRAKES_SEEN).orElseThrow());
        game.kernel().settings().set(Winter.OWN_ALERT, true);
        game.kernel().settings().set(Winter.SOUND, true);
        chat(WinterPatterns.CAUGHT.examples().getFirst());
        chat(WinterPatterns.SPAWN.examples().get(1));
        assertEquals(List.of("title Two Reindrakes! DulceLyncis", "sound PING"), game.alerts());
        game.kernel().settings().set(Setting.toggle("everyday.winter.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(Winter.REINDRAKE_ACTIVE).isEmpty());
        assertTrue(values.get(Winter.CARD).isEmpty());
    }

    @Test
    void defense() {
        sidebar("Event Start: 2:38", "Your Total Damage: 0", "Wave 3");
        assertEquals(158L, values.get(Winter.EVENT_START).orElseThrow());
        assertFalse(visible());
        sidebar("Wave 3", "Next Wave: 0:32", "Your Total Damage: 13,804 (#12)", "Your Cube Damage: 303",
                "Magma Cubes Left: 3");
        assertFalse(visible(), "the scoreboard says all of it");
        game.kernel().settings().set(Winter.DEFENSE_CARD, true);
        assertTrue(visible());
        assertTrue(values.get(Winter.EVENT_START).isEmpty());
        String rows = WinterCard.content(values).toString();
        for (String text : List.of("13,804", "in 32s", "303", "Magma Cubes")) assertTrue(rows.contains(text), rows);
        game.kernel().settings().set(Winter.DEFENSE_CARD, false);
        assertFalse(visible());
        game.kernel().settings().set(Winter.WAVE_ALERT, true);
        sidebar("Wave 4", "Your Total Damage: 13,804");
        assertEquals(List.of("winter.wave"), events);
        assertEquals("Wave 4", values.get(LINE).orElseThrow());
        assertTrue(values.get(Winter.NEXT_WAVE).isEmpty());
        assertTrue(values.get(Winter.CUBE_DAMAGE).isEmpty());
        assertTrue(values.get(Winter.MAGMA_LEFT).isEmpty());
    }

    /** Turning the built-in alert off is what a player with an own rule for it does. */
    @Test
    void closingStillFiresForOwnRulesWithTheLineOff() {
        game.kernel().settings().set(Winter.CLOSE_ALERT, false);
        tab("6m");
        tab("4m");
        assertEquals(List.of("winter.closing"), events);
        assertTrue(values.get(LINE).isEmpty());
    }
}
