package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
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

class VolcanoTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private final List<Object> lines = new ArrayList<>();
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private final List<Map<String, Object>> eruptions = new ArrayList<>();
    private final List<Map<String, Object>> openings = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "crimson_isle");
        settings = game.kernel().settings();
        settings.set(Volcano.CHANGE_ALERT, true);
        settings.set(Volcano.GUSHER_ALERT, true);
        values = game.kernel().services().get(Values.class);
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(lines::add));
        game.services().triggers().listen(Id.of("fishing.volcano_changed"), changes::add);
        game.services().triggers().listen(Id.of("fishing.volcano_eruption"), eruptions::add);
        game.services().triggers().listen(Id.of("fishing.gusher_window_open"), openings::add);
    }

    @AfterEach
    void clean() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        // The server value comes from the sidebar, independently of the location packet.
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server))));
    }

    private void tab(String... lines) {
        List<GameText> entries = new ArrayList<>();
        entries.add(GameText.of("Info"));
        for (String line : lines) entries.add(GameText.of(line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private VolcanoCard card() {
        return values.get(Volcano.CARD).orElseThrow();
    }

    private void clear() {
        for (var key : List.of(Volcano.CARD, Volcano.STATUS, Volcano.SECONDS, Volcano.KNOWN,
                Volcano.PREVIOUS, Volcano.ERUPTING, Volcano.WINDOW, Volcano.LEFT)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test
    void liveAreaWidgetLine() {
        // Live recording 2026-12-14, Crimson Isle: the status is an indented line of the Area widget.
        tab("Area: Crimson Isle", " Server: mini74K", " Gems: 298", " Ashfall: in 28m \uE091",
                " Volcano: INACTIVE", "", "Profile: Apple");
        assertEquals("INACTIVE", values.get(Volcano.STATUS).orElseThrow());
        tab("Area: Crimson Isle", " Server: mini74K", " Volcano: ACTIVE");
        assertEquals("ACTIVE", values.get(Volcano.STATUS).orElseThrow());
        assertEquals("INACTIVE", values.get(Volcano.PREVIOUS).orElseThrow());
    }

    @Test
    void transitionAndTransfer() {
        tab("Volcano: INACTIVE");
        assertEquals("INACTIVE", values.get(Volcano.STATUS).orElseThrow());
        assertEquals(false, values.get(Volcano.KNOWN).orElseThrow());
        tab("Volcano: INACTIVE", "Stats:");
        tab();
        advance(12);
        tab("Volcano: INACTIVE");
        assertTrue(game.alerts().isEmpty());
        tab("Volcano: ACTIVE");
        tab("Volcano: ACTIVE", "Stats:", " Test");
        assertEquals(List.of(Map.of("from", "INACTIVE", "to", "ACTIVE", "seconds", 12L, "known", false)), changes);
        assertEquals(List.of("Volcano · Inactive → Active"), lines);
        assertEquals("INACTIVE", values.get(Volcano.PREVIOUS).orElseThrow());
        assertEquals("Inactive · over 12s", card().before());
        advance(60);
        assertTrue(values.get(Volcano.CARD).isEmpty());
        location("mini2B", "crimson_isle");
        clear();
        tab("Volcano: Strange New Words");
        assertEquals("Strange New Words", values.get(Volcano.STATUS).orElseThrow());
        assertEquals(1, lines.size());
        settings.set(Volcano.SHOW, "always");
        assertEquals("over 0s", card().age());
        location("mini2B", "hub");
        clear();
    }

    @Test
    void visibility() {
        tab("Volcano: Odd", " One", " Two", " Three", " Four");
        assertTrue(values.get(Volcano.CARD).isEmpty());
        settings.set(Volcano.SHOW, "always");
        assertEquals(List.of("One", "Two", "Three"), card().hints());
        settings.set(Volcano.HUD, false);
        assertTrue(values.get(Volcano.CARD).isEmpty());
        settings.set(Volcano.HUD, true);
        assertEquals("Odd", card().status());
        settings.set(Volcano.SHOW, "auto");
        assertTrue(values.get(Volcano.CARD).isEmpty());
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        advance(1);
        var liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        liquid.set("lava");
        assertEquals("Odd", card().status());
        liquid.set("water");
        assertTrue(values.get(Volcano.CARD).isEmpty());
    }

    @Test
    void openingAndLiveSettings() {
        tab("Volcano: Calm");
        settings.set(Volcano.SOUND, true);
        tab("Volcano: ERUPTING");
        assertEquals(List.of(Map.of("status", "ERUPTING")), eruptions);
        assertEquals("sound PING", game.alerts().getLast());
        assertEquals("waiting", values.get(Volcano.WINDOW).orElseThrow());
        settings.set(Volcano.GUSHER, false);
        assertTrue(values.get(Volcano.WINDOW).isEmpty());
        assertEquals(VolcanoBook.Phase.NONE, card().phase());
        settings.set(Volcano.CHANGE_ALERT, false);
        tab("Volcano: Calm");
        advance(60);
        assertTrue(values.get(Volcano.CARD).isEmpty());
        settings.set(Volcano.GUSHER, true);
        assertEquals("about 6m", card().estimate());
        advance(360);
        assertEquals("open", values.get(Volcano.WINDOW).orElseThrow());
        assertEquals(List.of("Volcano · Calm → Erupting", "Gusher window open · about 9m"), lines);
        settings.set(Volcano.GUSHER, false);
        settings.set(Volcano.GUSHER, true);
        advance(1);
        assertEquals(List.of(Map.of("seconds", 540L)), openings);
        assertEquals(List.of("sound PING", "sound PING"), game.alerts());
        advance(539);
        assertTrue(values.get(Volcano.LEFT).isEmpty());
        assertTrue(values.get(Volcano.CARD).isEmpty());
    }

    @Test
    void silentWindowAfterGap() {
        settings.set(Volcano.GUSHER_ALERT, false);
        settings.set(Volcano.CHANGE_ALERT, false);
        tab("Volcano: Eruption");
        assertTrue(eruptions.isEmpty());
        assertTrue(values.get(Volcano.WINDOW).isEmpty());
        tab("Volcano: Idle");
        tab();
        advance(31);
        clear();
        tab("Volcano: Calm");
        advance(389);
        assertEquals(1, openings.size());
        assertTrue(lines.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }
}
