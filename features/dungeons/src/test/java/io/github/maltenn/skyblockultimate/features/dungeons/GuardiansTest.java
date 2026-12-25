package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.Guardians.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class GuardiansTest {
    private static final String ENTRY = "[BOSS] The Professor: I was burdened with terrible news recently...";
    private static final String DONE = "[BOSS] The Professor: Oh? You found my Guardians' one weakness?";
    private static final String END = " ☠ Defeated The Professor in 03m 12s (NEW RECORD!)";
    private static final Setting<Boolean> ENABLED = Setting.toggle("dungeons.guardians.enabled", true);
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.guardians"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1", "dungeon");
    }

    @AfterEach
    void clean() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void side(String floor, int minutes, String... extra) {
        var lines = new ArrayList<>(List.of(GameText.of("The Catacombs (" + floor + ")"),
                GameText.of("Time Elapsed: " + minutes + "m")));
        for (var line : extra) lines.add(GameText.of(line));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines));
    }

    private void tags(String... names) {
        var rows = new ArrayList<SeenEntity>();
        int id = 1;
        for (String name : names) {
            rows.add(new SeenEntity(id, SeenEntity.NAME_TAG, name, id, 66, 0, 0, 0));
            if (name.contains("Professor"))
                rows.add(new SeenEntity(id + 10, SeenEntity.PLAYER, null, id, 64, 0, .6, 2));
            id++;
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private void four(int h, int r, int l, int c) {
        tags("Healthy Guardian " + h + "k/1M❤", "Reinforced Guardian " + r + "k/1M❤",
                "Laser Guardian " + l + "k/1M❤", "Chaos Guardian " + c + "k/1M❤", "Rogue Guardian 500k❤");
    }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon." + name), events::add);
        return events;
    }

    private void value(String key, Object expected) {
        assertEquals(expected, values.get(Id.of("dungeon." + key)).orElse(null), key);
    }

    private void card(String... expected) {
        String tree = content(values).toString();
        // The words as they stand beside each other on a line, across their colours.
        String line = java.util.regex.Pattern.compile("text=(.*?), color=").matcher(tree).results()
                .map(m -> m.group(1)).collect(java.util.stream.Collectors.joining());
        for (String text : expected) {
            assertTrue(tree.contains(text) || line.contains(text), text + " missing from " + tree);
        }
    }

    private void absent() {
        assertEquals(Element.EMPTY, content(values));
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        value("guardians_health", null);
        value("professor_health", null);
    }

    @Test
    void entireFight() {
        var starts = listen("guardians_start");
        var downs = listen("guardian_down");
        var returned = listen("guardian_revived");
        var ahead = listen("guardian_ahead");
        var ready = listen("guardians_ready");
        var done = listen("guardians_done");
        side("F3", 2);
        absent();
        game.accept(chat(ENTRY));
        game.accept(chat(ENTRY));
        assertEquals(List.of(Map.of("floor", "F3")), starts);
        assertTrue(game.session().mobs().wanted());
        value("guardians_known", 0L);
        value("guardian_healthy_health", null);
        settings.set(SOUND, true);
        four(680, 710, 120, 700);
        four(680, 710, 120, 700);
        card("Guardians", "2.2M · 55%", "Hold Laser", "Healthy 68% · Reinforced 71%", "Laser 12% · Chaos 70%");
        value("guardians_health", 2210000L);
        value("guardians_max", 4000000L);
        value("guardians_percent", 55.3);
        value("guardians_known", 4L);
        value("guardians_alive", 4L);
        value("guardians_lowest", "laser");
        value("guardians_highest", "reinforced");
        value("guardians_spread", 59.0);
        value("guardians_ready", false);
        value("guardians_revives", 0L);
        value("guardians_window_tenths", null);
        int[] hp = {680, 710, 120, 700};
        for (var kind : GuardianKind.values()) {
            value("guardian_" + kind.id() + "_health", hp[kind.ordinal()] * 1000L);
            value("guardian_" + kind.id() + "_percent", hp[kind.ordinal()] / 10.0);
        }
        assertEquals(List.of(Map.of("kind", "laser", "percent", 12.0, "highest", "reinforced",
                "highest_percent", 71.0)), ahead);
        assertEquals("Hold Laser: Reinforced at 71%", values.get(Id.of("sbu.alert.line")).orElseThrow());
        var shapes = game.services().worldShapes().shapes();
        assertEquals(4, shapes.size());
        for (var shape : shapes) {
            var label = assertInstanceOf(Shape.Label.class, shape);
            assertFalse(label.throughWalls());
            assertFalse(label.showDistance());
            assertEquals(66.8, label.position().y());
            assertEquals(label.text().startsWith("Laser") ? 0xFFF7768E : 0xFF9ECE6A, label.argb());
        }
        SafeMarks.check(game, 0xF7768E, Tone.DANGER, "Hold");
        settings.set(LABELS, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(LABELS, true);
        assertEquals(4, game.services().worldShapes().shapes().size());
        values.publish(HudWidget.EXPANDED).set(true);
        card("59% apart · 0 revived", "Healthy 680k · Reinforced 710k", "Laser 120k · Chaos 700k");
        settings.set(NUMBERS, "health");
        card("2.2M HP", "Healthy 680k · Reinforced 710k", "Laser 120k · Chaos 700k");
        settings.set(NUMBERS, "percent");
        card("55%", "Healthy 68% · Reinforced 71%", "Laser 12% · Chaos 70%");
        assertFalse(content(values).toString().contains("680k"));
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, content(values));
        four(150, 130, 120, 100);
        four(150, 130, 120, 100);
        settings.set(HUD, true);
        card("Kill now");
        assertEquals(List.of(Map.of("percent", 15.0)), ready);
        assertEquals("Guardians low: finish together", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(2, game.alerts().stream().filter("sound PING"::equals).count());
        four(150, 130, 0, 100);
        assertEquals(List.of(Map.of("kind", "laser", "alive", 3L, "window_seconds", 10.0)), downs);
        value("guardian_laser_health", 0L);
        value("guardian_laser_percent", 0.0);
        card("Revive in 10.0s");
        now = 3800;
        game.ticks(2);
        value("guardians_window_tenths", 62L);
        card("Revive in 6.2s");
        now = 10000;
        game.ticks(2);
        card("Too late");
        four(150, 130, 800, 100);
        card("Laser revived");
        value("guardians_revives", 1L);
        assertEquals(List.of(Map.of("kind", "laser", "revives", 1L)), returned);
        now = 13000;
        game.ticks(60);
        card("Hold Chaos");
        now = 42000;
        game.accept(chat(DONE));
        game.accept(chat(DONE));
        game.accept(chat(ENTRY));
        side("F3", 3, "- Healthy 1M", "- Chaos 1M");
        assertEquals(1, starts.size());
        assertEquals(List.of(Map.of("seconds", 42L, "revives", 1L)), done);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        for (var key : values.published()) if (key.value().startsWith("dungeon.guardian"))
            assertTrue(values.get(key).isEmpty(), key.value());
        assertTrue(game.session().mobs().wanted());
        tags("﴾ The Professor 3M❤ ﴿");
        card("Professor", "3M · 100%");
        value("professor_health", 3000000L);
        now += 10000;
        game.ticks(200);
        assertEquals(Element.EMPTY, content(values));
        value("professor_percent", null);
        tags("﴾ The Professor 1.5M❤ ﴿");
        value("professor_percent", 50.0);
        game.accept(chat(END));
        absent();
    }

    @Test
    void floorsAndWindowSettings() {
        for (String floor : List.of("F5", "F7")) {
            side(floor, 2, "- Healthy 1M", "- Reinforced 1M");
            game.accept(chat(ENTRY));
            absent();
        }
        side("M3", 2);
        game.accept(chat(ENTRY));
        assertTrue(game.session().mobs().wanted());
        four(0, 710, 120, 700);
        value("guardians_window_tenths", 70L);
        settings.set(MASTER, 9.5);
        value("guardians_window_tenths", 95L);
        side("M3", 1);
        absent();
        side("F3", 2, "- Chaos 1M");
        absent();
        side("F3", 2, "- Chaos 1M", "- Laser 700k");
        value("guardians_health", 1700000L);
        tags("Rogue Guardian 500k❤");
        value("guardians_health", 1700000L);
        values.publish(HudWidget.EXPANDED).set(true);
        card("2 read from the sidebar", "Healthy – · Reinforced –", "Laser 100% · Chaos 100%");
        tags("Laser Guardian 350k❤");
        value("guardian_laser_percent", 50.0);
        tags();
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        value("guardian_laser_percent", 100.0);
        side("F7", 2);
        absent();
    }

    @Test
    void silentCallsAndAutomaticCompletion() {
        settings.set(ALERT_AHEAD, false);
        settings.set(ALERT_READY, false);
        settings.set(SOUND, true);
        var done = listen("guardians_done");
        game.accept(chat(ENTRY));
        side("F3", 2);
        four(100, 500, 500, 500);
        card("Hold Healthy");
        settings.set(AHEAD_GAP, 40L);
        assertFalse(content(values).toString().contains("Hold Healthy"));
        settings.set(READY_PERCENT, 50L);
        card("Kill now");
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        assertTrue(game.alerts().isEmpty());
        four(0, 0, 0, 0);
        now = 3000;
        game.ticks(60);
        assertEquals(1, done.size());
        settings.set(PROFESSOR, false);
        card("Done", "0:03 · 0 revives");
        tags("﴾ The Professor 3M❤ ﴿");
        settings.set(PROFESSOR, true);
        card("Professor");
        settings.set(PROFESSOR, false);
        now += 3000;
        game.ticks(60);
        assertEquals(Element.EMPTY, content(values));
        game.accept(chat(END));
    }

    @Test
    void defaultBadgeLookPaintsBothRowsAndDetails() {
        side("M3", 2);
        game.accept(chat(ENTRY));
        game.hud().setCardLook(CardLook.BADGE);
        settings.set(MASTER, 10.0);
        four(1000, 0, 1000, 1000);
        painted("Revive in 10.0s", "Healthy 100% · Reinforced 0%", "Laser 100% · Chaos 100%");
        four(1000, 1000, 1000, 1000);
        painted("Reinforced revived", "Healthy 100% · Reinforced 100%", "Laser 100% · Chaos 100%");
        game.accept(chat(END));
    }

    private void painted(String chip, String... lines) {
        for (boolean expanded : List.of(false, true)) {
            game.hud().setExpanded(expanded);
            var canvas = new TextCanvas(200, 100);
            game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
            String text = canvas.toString();
            assertTrue(text.contains(chip), text);
            for (String line : lines) assertTrue(text.contains(line), text);
            assertEquals(expanded, text.contains("% apart"), text);
            assertEquals(expanded, text.contains("Healthy 1M"), text);
            assertFalse(text.contains("more"), text);
        }
    }

    @Test
    void lifecycleAndSwitchingOnMidFight() {
        side("F3", 2);
        game.accept(chat(ENTRY));
        four(100, 100, 100, 100);
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        absent();
        side("F3", 2, "- Laser 1M", "- Chaos 1M");
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        value("guardians_known", 2L);
        game.kernel().events().post(new ProfileChanged(Optional.of("A"), "B"));
        absent();
        game.accept(chat(ENTRY));
        assertTrue(game.session().mobs().wanted());
        side("F3", 2, "12/14/26 m1A");
        absent();
        game.accept(chat(ENTRY));
        side("F3", 2, "11/15/24 m10DH");
        absent();
        game.accept(chat(ENTRY));
        four(100, 100, 100, 100);
        var downs = listen("guardian_down");
        location("mini2", "dungeon");
        assertTrue(downs.isEmpty());
        absent();
        side("F3", 2);
        game.accept(chat(ENTRY));
        four(100, 100, 100, 100);
        location("mini3", "hub");
        absent();
        side("F3", 2, "- Laser 1M", "- Chaos 1M");
        game.accept(chat(ENTRY));
        absent();
    }
}
