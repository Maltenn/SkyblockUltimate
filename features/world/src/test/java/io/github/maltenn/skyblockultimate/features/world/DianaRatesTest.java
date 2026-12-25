package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaRates.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaRatesTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("world.diana_rates.enabled", true);
    private long now = 1750000000000L;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_rates"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        game.showEveryCard();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dynamic");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 mini1A"))));
    }

    private void profile(String name, int id) {
        for (String line : List.of("You are playing on profile: " + name,
                "Profile ID: 00000000-0000-0000-0000-00000000000" + id))
            game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void menu(String name, String stat) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Stats & Equipment"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(25, "minecraft:paper", null, 1,
                GameText.of(name), List.of(GameText.of(" \uE01A Magic Find 68.9"), GameText.of(stat))))));
    }

    private void enabled(boolean on) {
        settings.set(ENABLED, on);
        game.kernel().features().refresh();
    }

    private void dig() {
        game.services().triggers().fire(DianaCreatures.DUG, Map.of("species", "minotaur"));
    }

    private String hud(boolean details) {
        game.hud().setExpanded(details);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    private Optional<Double> number(String name) {
        return values.get(ValueKey.of("diana." + name, Double.class));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void profileReadingsAndActivation() {
        profile("Apple", 1);
        menu("Miscellaneous Stats", " \uE077 Tracking 17.5");
        assertEquals(17.5, values.get(TOTAL).orElseThrow());
        assertEquals(68.9, values.get(FIND).orElseThrow());
        menu("Hunting Stats", "  Tracking 83.05");
        assertEquals(17.5, values.get(TOTAL).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        assertTrue(number("chance_sphinx").isEmpty());
        location("hub");
        assertEquals(17.5, values.get(TOTAL).orElseThrow());
        profile("Banana", 2);
        assertEquals(0, values.get(TOTAL).orElseThrow());
        enabled(false);
        menu("Miscellaneous Stats", "  Tracking 83.05");
        enabled(true);
        assertEquals(83.05, values.get(TOTAL).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        profile("Apple", 1);
        assertEquals(17.5, values.get(TOTAL).orElseThrow());
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Stats:"), GameText.of(" Tracking: 30"), GameText.of(" Magic Find: 1,204"))));
        assertEquals(30, values.get(TOTAL).orElseThrow());
        assertEquals(1204, values.get(FIND).orElseThrow());
        dig();
        now += 7_200_000;
        game.ticks(20);
        dig();
        assertTrue(values.get(CARD).orElseThrow().hint().contains("Tracking from tab 2h ago"));
        values.publish(DianaMagicFind.LAST).set(566L);
        assertEquals(566, values.get(FIND).orElseThrow());
    }

    @Test
    void lateAlphaSignalDropsTheMainReadings() {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        menu("Miscellaneous Stats", "  Tracking 17.5");
        assertEquals(17.5, values.get(TOTAL).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("alpha.hypixel.net"))));
        assertEquals(0, values.get(TOTAL).orElseThrow());
    }

    @Test
    void onlyWhileHunting() {
        dig();
        location("hub");
        assertTrue(values.get(CARD).isEmpty());
        var held = values.publish(DianaCreatures.SPADE);
        held.set(true);
        assertTrue(values.get(CARD).isPresent());
        held.set(false);
        assertTrue(values.get(CARD).isEmpty());
        dig();
        assertTrue(values.get(CARD).isPresent());
        now += 599_000;
        game.ticks(20);
        assertTrue(values.get(CARD).isPresent());
        now += 1000;
        game.ticks(20);
        assertTrue(values.get(CARD).isEmpty());
        held.set(true);
        var ritual = values.publish(DianaCreatures.RITUAL);
        ritual.set(false);
        assertTrue(values.get(CARD).isEmpty());
        ritual.clear();
        var pet = values.publish(DianaCreatures.GRIFFIN);
        pet.set("EPIC");
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(number("chance_sphinx").isEmpty());
        assertEquals(.3, number("drop_chance_stick").orElseThrow());
        pet.set("MYTHIC");
        pet.clear();
        assertEquals("mythic", values.get(TIER).orElseThrow());
        assertTrue(values.get(CARD).isPresent());
        location("dynamic");
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(number("chance_sphinx").isEmpty());
        assertTrue(number("drop_chance_stick").isEmpty());
        assertEquals("mythic", values.get(TIER).orElseThrow());
    }

    @Test
    void rowsOverridesAndValues() {
        location("hub");
        dig();
        String compact = hud(false);
        assertTrue(compact.contains("Inquisitor") && compact.contains("Sphinx"), compact);
        assertFalse(compact.contains("Manticore") || compact.contains("King Minos"));
        assertTrue(number("chance_king_minos").isEmpty());
        settings.set(GRIFFIN, "mythic");
        settings.set(TRACKING, 15.0);
        settings.set(BURROW, 15.0);
        settings.set(MF, 100.0);
        String details = hud(true);
        assertTrue(details.contains("Manticore") && details.contains("King Minos"), details);
        assertTrue(details.contains("1.67%") && details.contains("1 in 60"), details);
        assertTrue(details.contains("Chimera") && details.contains("share 1.00%"), details);
        assertEquals(5, number("drop_chance_chimera").orElseThrow());
        assertEquals(100 * 19.5 / 5834, number("chance_king_minos").orElseThrow(), 1e-9);
        var rate = values.publish(RATE);
        rate.set(120.0);
        assertEquals(120 * 97.5 / 5834, number("expected_sphinx_per_hour").orElseThrow(), 1e-9);
        rate.set(0.0);
        assertTrue(number("expected_sphinx_per_hour").isEmpty());
        var since = values.publish(ValueKey.of("diana.since_sphinx", Long.class));
        since.set(59L);
        assertFalse(hud(true).contains("since"));
        assertTrue(number("dry_sphinx").isEmpty());
        since.set(240L);
        assertTrue(hud(true).contains("since 240"));
        assertFalse(hud(false).contains("since"));
        assertEquals(100 * Math.pow(1 - 97.5 / 5834, 240), number("dry_sphinx").orElseThrow(), 1e-9);
        settings.set(STREAK, false);
        assertFalse(hud(true).contains("since"));
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(HUD, true);
        assertTrue(values.get(CARD).isPresent());
        enabled(false);
        dig();
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(number("dry_sphinx").isEmpty());
        assertTrue(number("drop_chance_greed").isEmpty());
    }

    @Test
    void corruptLabels() {
        enabled(false);
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("diana_rates"));
        tracker.setLabel("tracking", "NaN");
        tracker.setLabel("menu_magic_find", "40");
        tracker.setLabel("menu_magic_find_at", "oops");
        tracker.setLabel("griffin", "broken");
        enabled(true);
        assertEquals(0, values.get(TOTAL).orElseThrow());
        assertEquals(0, values.get(FIND).orElseThrow());
        assertEquals("legendary", values.get(TIER).orElseThrow());
    }
}
