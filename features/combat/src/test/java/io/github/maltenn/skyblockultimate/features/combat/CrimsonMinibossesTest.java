package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrimsonMinibosses.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CrimsonMinibossesTest {
    private static final String DOWN = "                 BLADESOUL DOWN!";
    private static final String WARNING = "BEWARE - Bladesoul Is Spawning.";
    private final List<Map<String, Object>> killed = new ArrayList<>();
    private final List<Map<String, Object>> soon = new ArrayList<>();
    private final List<Map<String, Object>> spawning = new ArrayList<>();
    private final List<Map<String, Object>> spawned = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Tracker tracker;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(TITLE, true);
        settings.set(SOUND, true);
        settings.set(SCOPE, "all");
        tracker = game.services().trackers().tracker(Id.of("combat.crimson_minibosses"));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("mini1A", "Stronghold");
        game.services().triggers().listen(Id.of("crimson_miniboss.killed"), killed::add);
        game.services().triggers().listen(Id.of("crimson_miniboss.soon"), soon::add);
        game.services().triggers().listen(Id.of("crimson_miniboss.spawning"), spawning::add);
        game.services().triggers().listen(Id.of("crimson_miniboss.spawned"), spawned::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void visit(String server, String area) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, "crimson_isle", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server), GameText.of("⏣ " + area))));
    }

    private void chat(String message) {
        game.accept(new Facts.Chat(GameText.of(message), false));
    }

    private void read(String name, int x) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.MOB, null, x, 64, 0, 0.6, 2.9),
                new Facts.SeenEntity(101, Facts.SeenEntity.NAME_TAG, "[Lv500] ☠ " + name + " 50M/50M❤",
                        x, 66.5, 0, 0.1, 0.1))));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(21);
    }

    private Object value(String suffix) {
        return values.get(Id.of("crimson_miniboss." + suffix)).orElse(null);
    }

    /** The tag stays about a second after the body, first with the old health and then with none. */
    @Test
    void theTagOfTheDeadOneIsNotANewBoss() {
        read("Bladesoul", 2);
        assertEquals("alive", value("bladesoul_state"));
        chat(DOWN);
        for (String health : List.of("50M", "0")) {
            game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(new Facts.SeenEntity(101, Facts.SeenEntity.NAME_TAG,
                    "[Lv500] ☠ Bladesoul " + health + "/50M❤", 2, 66.5, 0, 0.1, 0.1))));
            assertEquals("waiting", value("bladesoul_state"), health);
        }
        assertEquals(1, spawned.size());
        assertEquals(300L, value("bladesoul_seconds"));
    }

    @Test
    void fullCycle() {
        chat(DOWN);
        assertEquals("waiting", value("bladesoul_state"));
        assertEquals(300L, value("bladesoul_seconds"), "the wiki gives him about five minutes, the others two");
        assertEquals(300L, value("bladesoul_earliest_seconds"));
        assertEquals("Bladesoul", value("zone_boss"));
        assertEquals("Bladesoul", value("next"));
        assertEquals(Map.of("boss", "Bladesoul", "seconds_alive", 0L, "respawn_min", 300L,
                "respawn_max", 300L, "learned", false), killed.getFirst());
        advance(105);
        assertTrue(soon.isEmpty(), "two minutes are the others' time");
        advance(180);
        assertEquals(Map.of("boss", "Bladesoul", "seconds", 15L), soon.getFirst());
        assertEquals(List.of("title Bladesoul soon", "sound WARNING"), game.alerts());
        advance(15);
        assertEquals("due", value("bladesoul_state"));
        assertTrue(content(values).toString().contains("Probably alive"));
        assertFalse(ElementLayout.warns(content(values)), "nobody may look for hours: that must not pin the card");
        chat(WARNING);
        assertEquals(Map.of("boss", "Bladesoul", "seconds", 0L), spawning.getFirst());
        assertEquals("spawning", value("bladesoul_state"));
        assertEquals(0L, value("next_seconds"));
        assertNull(value("bladesoul_seconds"));
        read("Bladesoul", 2);
        assertEquals("alive", value("bladesoul_state"));
        assertTrue(spawned.isEmpty());
        assertEquals(List.of("title Bladesoul soon", "sound WARNING", "title Bladesoul spawning", "sound MOB"),
                game.alerts());
    }

    @Test
    void swapAndHubTrip() {
        chat(DOWN);
        visit("mini2B", "Courtyard");
        assertEquals("unknown", value("bladesoul_state"));
        assertNull(value("next"));
        advance(10);
        visit("mini1A", "Stronghold");
        assertEquals(290L, value("bladesoul_seconds"));
        game.accept(new Facts.Location("mini3C", "SKYBLOCK", null, "hub", null));
        chat(DOWN);
        chat(WARNING);
        assertNull(value("bladesoul_state"));
        assertEquals(1, killed.size());
        assertTrue(spawning.isEmpty());
        advance(15);
        visit("mini1A", "Stronghold");
        assertEquals(275L, value("next_seconds"));
    }

    @Test
    void hiddenAndMutedKeepRules() {
        settings.set(SHOW_UNKNOWN, false);
        settings.set(BLADESOUL, false);
        chat(DOWN);
        advance(285);
        assertEquals(1, soon.size());
        assertEquals(15L, value("bladesoul_seconds"));
        assertNull(value("next"));
        assertEquals(Element.EMPTY, content(values));
        settings.set(BLADESOUL, true);
        settings.set(SCOPE, "off");
        chat(WARNING);
        assertTrue(game.alerts().isEmpty());
        assertEquals(1, spawning.size());
        settings.set(Setting.toggle("combat.crimson_minibosses.enabled", true), false);
        game.kernel().features().refresh();
        assertNull(value("bladesoul_state"));
        assertTrue(values.published().stream().noneMatch(id -> id.value().startsWith("crimson_miniboss.")));
    }

    @Test
    void learnsAndRestores() {
        for (int interval : new int[]{118, 120, 121}) {
            chat(DOWN);
            advance(interval);
            chat(WARNING);
            advance(12);
        }
        assertEquals("118,120,121", tracker.label("respawn.bladesoul").orElseThrow());
        assertEquals(1L, value("learned"));
        chat(DOWN);
        assertEquals(113L, value("bladesoul_earliest_seconds"));
        assertEquals(126L, value("bladesoul_seconds"));
        assertEquals(true, killed.getLast().get("learned"));
        settings.set(SHOW_UNKNOWN, false);
        assertEquals(Ui.card("Minibosses", Ui.row("Bladesoul", "in 1m 53s–2m 6s", Tone.NEUTRAL)), content(values));
        game.accept(new Facts.Location("mini3C", "SKYBLOCK", null, "hub", null));
        visit("mini1A", "Stronghold");
        assertEquals(1L, value("learned"));
        assertEquals(113L, value("bladesoul_earliest_seconds"));
        settings.set(LEARN, false);
        assertEquals(0L, value("learned"));
        assertEquals(300L, value("bladesoul_seconds"));
        assertEquals(300L, value("bladesoul_earliest_seconds"));
        advance(110);
        chat(WARNING);
        chat(DOWN);
        assertEquals(300L, value("bladesoul_seconds"));
        settings.set(RESPAWN, 150L);
        assertEquals(150L, value("bladesoul_seconds"), "a time the player chose counts for all five");
        assertEquals("118,120,121", tracker.label("respawn.bladesoul").orElseThrow());
    }

    @Test
    void zoneAlertsAndSortedRows() {
        settings.set(SCOPE, "zone");
        settings.set(CHAT, true);
        chat("ASHFANG DOWN!");
        advance(5);
        chat(DOWN);
        read("Magma Boss", 5);
        assertEquals(List.of("chat [SBU] Bladesoul down, back in about 5m"), game.alerts());
        assertEquals(Ui.card("Minibosses", Ui.row("Magma Boss", "Alive", Tone.SUCCESS),
                Ui.row("Ashfang", "in ~1m 55s", Tone.NEUTRAL), Ui.row("Bladesoul", "in ~5m", Tone.NEUTRAL),
                Ui.row("Mage Outlaw", "Not seen", Tone.NEUTRAL), Ui.row("Barbarian Duke X", "Not seen", Tone.NEUTRAL)),
                content(values));
        advance(285);
        assertEquals("chat [SBU] Bladesoul respawns in about 15s", game.alerts().getLast());
    }

    @Test
    void sightingsLearnSpotsAndDeathCountsOnce() {
        visit("mini1A", "Courtyard");
        read("Mage Outlaw", 2);
        assertEquals(1, spawned.size());
        assertEquals("2,64,0", tracker.label("spot.mage_outlaw").orElseThrow());
        read("Mage Outlaw", 24);
        assertEquals("2,64,0", tracker.label("spot.mage_outlaw").orElseThrow());
        read("Mage Outlaw", 25);
        assertEquals("25,64,0", tracker.label("spot.mage_outlaw").orElseThrow());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.DEAD, null, 25, 64, 0, 0.6, 2.9))));
        assertEquals(1, killed.size());
        chat("MAGE OUTLAW DOWN!");
        assertEquals(1, killed.size());
        assertEquals("waiting", value("mage_outlaw_state"));
    }

    @Test
    void seedWorksOutsideNamedZone() {
        visit("mini1A", "Wilderness");
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(-295, 83, -518)); }
        });
        for (int i = 0; i < 3; i++) {
            advance(2);
            game.accept(new Facts.Entities("Me", -295, 83, -518, List.of()));
        }
        assertEquals(0L, value("bladesoul_earliest_seconds"));
        assertEquals(300L, value("bladesoul_seconds"));
        assertTrue(game.alerts().isEmpty());
    }
}
