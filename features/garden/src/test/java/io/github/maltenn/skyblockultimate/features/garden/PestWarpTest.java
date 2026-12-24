package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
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

class PestWarpTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now = 100_000;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("garden.pest_warp_ready"), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void move(double x) {
        game.accept(new Facts.Entities("Me", x, 68, 0, List.of()));
        game.ticks(5);
    }

    private void tab(int alive, String plots) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of("               Info", "Area: Garden", " Server: mini70CE", "Pests:",
                        " Alive: " + alive, " Plots: " + plots, " Spray: None").stream().map(GameText::of).toList()));
        move(0);
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void spawn(String name) {
        chat("GROSS! A  Pest has appeared in Plot - " + name + "!");
    }

    private void target(String name) {
        assertEquals(name, values.get(PestWarp.PLOT).orElse(null), () -> values.get(PestFinder.ROUTE).toString());
        assertEquals(name != null, values.get(PestWarp.PESTS).isPresent());
        assertEquals(name != null, values.get(PestWarp.WHY).isPresent());
    }

    private void disable(String id) {
        settings.set(Setting.toggle("garden." + id + ".enabled", true), false);
        game.kernel().features().refresh();
    }

    @Test
    void settingsQuotesAndTransitions() {
        tab(2, "3, 11");
        target("3");
        spawn("11");
        target("11");
        chat("From [MVP+] ThePleader: GROSS! A  Pest has appeared in Plot - 67!");
        chat("Party > Marc: GROSS! A  Pest has appeared in Plot - 67!");
        target("11");
        assertEquals("11", values.get(PestWarp.HINT_PLOT).orElseThrow());
        settings.set(PestWarp.HINT, false);
        assertTrue(values.get(PestWarp.HINT_PLOT).isEmpty());
        settings.set(PestWarp.TARGET, "nearest");
        target("3");
        assertEquals(1, events.size());
        tab(1, "3");
        settings.set(PestWarp.SKIP_SINGLE, true);
        target(null);
        settings.set(PestWarp.SKIP_SINGLE, false);
        target("3");
        assertEquals(2, events.size());
        assertEquals(Map.of("plot", "3", "pests", 1L, "why", "nearest"), events.getLast());
        disable("pest_warp");
        target(null);
    }

    @Test
    void graceAndOfflineGroup() {
        tab(2, "3, 11");
        spawn("11");
        spawn("14");
        target("14");
        now += 5_000;
        game.ticks(100);
        target("11");
        chat("GROSS! While you were offline,  Pest spawned in Plots 11 and 3!");
        target("3");
        tab(0, "");
        target(null);
    }

    @Test
    void learnedNameMatchesTabNumber() {
        tab(3, "3, 11");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("8:50am"), GameText.of("Plot - S 4  x1"))));
        move(192);
        spawn("S 4");
        target("3");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("8:50am"), GameText.of("The Garden  x3"))));
        move(0);
        now += 6_000;
        game.ticks(120);
        target("S 4");
        tab(1, "3");
        target("3");
    }

    @Test
    void hiddenOrDisabled() {
        tab(1, "3");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Area: Garden"))));
        target(null);
        chat("YUCK! 4  Pests have spawned in The Barn!");
        target("barn");
        assertEquals(4L, values.get(PestWarp.PESTS).orElseThrow());
        now += 60_000;
        game.ticks(1200);
        target(null);
        disable("pest_finder");
        tab(2, "3");
        spawn("11");
        now += 6_000;
        game.ticks(120);
        target("11");
        for (String mode : List.of("most", "nearest")) {
            settings.set(PestWarp.TARGET, mode);
            target(null);
        }
    }

    @Test
    void confirmedClearEndsGraceAndChatAloneStillShowsHint() {
        tab(2, "3, 11");
        spawn("11");
        target("11");
        tab(1, "3");
        target("3");
        tab(0, "");
        disable("pest_finder");
        var sample = new Facts.Network(now, 1000, 20, null, null, null, null, null, null, List.of(), null, 50);
        game.accept(sample);
        spawn("11");
        target("11");
        assertTrue(GardenHud.happening(values));
        game.accept(new Facts.Location("mini71CE", "SKYBLOCK", null, "garden", null));
        game.accept(sample);
        target(null);
    }

    @Test
    void contextChanges() {
        chat("Profile ID: 12345678-1234-1234-1234-123456789abb");
        tab(1, "3");
        spawn("3");
        chat("Profile ID: 12345678-1234-1234-1234-123456789abc");
        game.ticks(5);
        target(null);
        move(0);
        spawn("11");
        target("11");
        game.accept(new Facts.Location("mini71CE", "SKYBLOCK", null, "garden", null));
        target(null);
        spawn("14");
        target("14");
        game.accept(new Facts.Location("mini72CE", "SKYBLOCK", null, "hub", null));
        target(null);
    }

    /** Live recording 2026-12-14: the tab list came 48 ticks before the id, and with eight pests it never changed again. */
    @Test
    void theFirstProfileIdKeepsWhatCameBeforeIt() {
        chat("GROSS! While you were offline,  Pest spawned in Plots 11 and 13!");
        tab(8, "3, 11, 13");
        target("11");
        chat("Profile ID: 12345678-1234-1234-1234-123456789abc");
        move(0);
        target("11");
    }

    @Test
    void anotherPlayersPlotNamesAreNotLearned() {
        tab(1, "3");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"),
                List.of(GameText.of("8:50am"), GameText.of("Plot - Theirs"))));
        move(192);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("8:50am"), GameText.of("The Garden  x1"))));
        tab(1, "11");
        target("11");
    }
}
