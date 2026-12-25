package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpraysTest {
    private Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void plot(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/16/26 mini70CE"), GameText.of("\u23e3 Plot - " + name))));
    }

    private void tab(String spray, String repellent) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of("               Info", "Area: Garden", " Server: mini70CE", "Pests:", " Alive: 0",
                        " Spray: " + spray, " Repellent: " + repellent).stream().map(GameText::of).toList()));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private static String plain(Element e) {
        return switch (e) {
            case Element.Text text -> text.spans().stream().map(Span::text).collect(Collectors.joining());
            case Element.Box box -> plain(box.child());
            case Element.Flow flow -> flow.children().stream().map(SpraysTest::plain)
                    .filter(s -> !s.isEmpty()).collect(Collectors.joining(" "));
            default -> "";
        };
    }

    @Test
    void plotTimersAndRules() {
        settings.set(Sprays.WARN_MINUTES, 2L);
        var events = new ArrayList<Map<String, Object>>();
        game.kernel().services().get(Triggers.class).listen(Id.of("garden.spray_ended"), events::add);
        settings.set(Sprays.AIM, "Earthworm");
        chat(SprayPatterns.SPRAYED.examples().getFirst());
        plot("6");
        assertEquals("Compost", values.get(Sprays.SPRAY_MATERIAL).orElseThrow());
        assertEquals(1800L, values.get(Sprays.SPRAY_LEFT).orElseThrow());
        assertEquals("Mosquito, Earthworm", values.get(Sprays.SPRAY_PESTS).orElseThrow());
        tab("Compost (5m)", "None");
        assertEquals(300L, values.get(Sprays.SPRAY_LEFT).orElseThrow());
        assertEquals("ok", values.get(Sprays.SPRAY_ADVICE_STATE).orElseThrow());
        String panel = plain(GardenHud.content(values));
        assertTrue(panel.contains("Spray Compost · 5m left"), panel);
        assertTrue(panel.contains("Spray for Earthworm Compost"), panel);
        advance(180);
        advance(1);
        assertEquals(1, game.alerts().stream().filter(s -> s.contains("Spray on Plot 6 (Compost) ends in 2m")).count());
        advance(120);
        advance(1);
        assertEquals(1, game.alerts().stream().filter("title Spray ended · Plot 6"::equals).count());
        assertEquals(List.of(Map.of("plot", "6", "material", "Compost")), events);
        assertTrue(plain(GardenHud.content(values)).contains("Spray ended Plot 6"));
        assertTrue(values.get(Sprays.SPRAY_LEFT).isEmpty());
    }

    @Test
    void jellyAndRepellentWithPrivateIcon() {
        chat("SPRAYONATOR! You sprayed Plot - 8 with 5 Jelly!");
        plot("8");
        assertEquals("Jelly", values.get(Sprays.SPRAY_MATERIAL).orElseThrow());
        chat("YUM! \uE018 Pests will now spawn 2x less while you break crops for the next 60m!");
        assertEquals("regular", values.get(Sprays.REPELLENT_TIER).orElseThrow());
        tab("Honey Jar (53s)", "MAX (1d 2h)");
        assertEquals(93600L, values.get(Sprays.REPELLENT_LEFT).orElseThrow());
    }

    @Test
    void independentPlotsAndRepellent() {
        chat(SprayPatterns.SPRAYED.examples().getFirst());
        chat("SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!");
        chat(SprayPatterns.DRANK.examples().getFirst());
        assertEquals("max", values.get(Sprays.REPELLENT_TIER).orElseThrow());
        assertEquals(3600L, values.get(Sprays.REPELLENT_LEFT).orElseThrow());
        tab("None", "Max (59m)");
        String overview = plain(GardenHud.content(values));
        assertTrue(overview.contains("Plot 6 · Compost 30m"), overview);
        assertTrue(overview.contains("Plot 7 · Plant Matter 30m"), overview);
        plot("7");
        assertEquals("Plant Matter", values.get(Sprays.SPRAY_MATERIAL).orElseThrow());
        tab("None", "Max (12s)");
        assertEquals(1L, values.get(Sprays.SPRAYED_PLOTS).orElseThrow());
        assertEquals(12L, values.get(Sprays.REPELLENT_LEFT).orElseThrow());
        chat(SprayPatterns.WASHED.examples().getFirst());
        assertEquals(0L, values.get(Sprays.SPRAYED_PLOTS).orElseThrow());
        advance(13);
        assertTrue(game.alerts().contains("title Repellent ended"));
    }

    @Test
    void lateProfileIdSwitchAndAwaySummary() {
        String first = "Profile ID: 00000000-0000-0000-0000-000000000001";
        chat("You are playing on profile: Banana");
        chat(SprayPatterns.SPRAYED.examples().getFirst());
        chat(first);
        assertEquals(1L, values.get(Sprays.SPRAYED_PLOTS).orElseThrow());
        chat("You are playing on profile: Kiwi");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        assertEquals(0L, values.get(Sprays.SPRAYED_PLOTS).orElseThrow());
        chat("You are playing on profile: Banana");
        chat(first);
        assertEquals(1L, values.get(Sprays.SPRAYED_PLOTS).orElseThrow());
        for (int i = 0; i < 2; i++) {
            game.accept(new Facts.Location("mini10", "SKYBLOCK", null, "hub", null));
            advance(1801);
            game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
        }
        assertEquals(1, game.alerts().stream().filter(s -> s.contains("while away: Plot 6")).count());
        assertEquals(List.of(), game.errors());
    }

    @Test
    void quietSettings() {
        settings.set(Sprays.HUD, false);
        settings.set(Sprays.WARN_MINUTES, 0L);
        settings.set(Sprays.ENDED_ALERT, false);
        settings.set(Sprays.REPELLENT_ALERT, false);
        plot("6");
        tab("Compost (1m)", "Regular (58m)");
        assertFalse(plain(GardenHud.content(values)).contains("Spray"));
        advance(3601);
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
    }

    @Test
    void patternsMatchExamples() {
        for (var pattern : List.of(SprayPatterns.SPRAYED, SprayPatterns.WASHED, SprayPatterns.DRANK,
                SprayPatterns.SPRAY, SprayPatterns.REPELLENT, SprayPatterns.PLOT)) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
    }

    @Test
    void aLateTabReadingOfTheLastSecondIsNoSecondEnd() {
        plot("6");
        now = now.plusMillis(950);
        tab("Compost (2s)", "MAX (2s)");
        now = now.plusMillis(1100);
        tab("Compost (1s)", "MAX (1s)");
        advance(1);
        advance(1);
        tab("None", "None");
        advance(1);
        assertEquals(1, game.alerts().stream().filter("title Spray ended · Plot 6"::equals).count(), game.alerts().toString());
        assertEquals(1, game.alerts().stream().filter("title Repellent ended"::equals).count(), game.alerts().toString());
        tab("Compost (30m)", "None");
        assertEquals(1800L, values.get(Sprays.SPRAY_LEFT).orElseThrow());
    }

    @Test
    void ownSpraysAreNotShownOnAVisitedGarden() {
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        chat(SprayPatterns.SPRAYED.examples().getFirst());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of(GameText.of("12/16/26 mini70CE"), GameText.of("\u23e3 Plot - 6"))));
        tab("None", "None");
        assertTrue(values.get(Sprays.SPRAY_MATERIAL).isEmpty());
        game.accept(new Facts.Location("mini10", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
        plot("6");
        assertEquals("Compost", values.get(Sprays.SPRAY_MATERIAL).orElseThrow());
    }

    /** The tab is not told again when the next plot has the same spray and time (SkyHanni b99a2a94). */
    @Test
    void readsTheSameTabLineForTheNextPlot() {
        plot("6");
        tab("Compost (12m)", "None");
        assertEquals(1L, values.get(Sprays.SPRAYED_PLOTS).orElseThrow());
        plot("7");
        assertTrue(values.get(Sprays.SPRAY_LEFT).isEmpty());
        for (int i = 0; i < 5; i++) advance(1);
        assertEquals("Compost", values.get(Sprays.SPRAY_MATERIAL).orElseThrow());
        assertEquals(720L, values.get(Sprays.SPRAY_LEFT).orElseThrow());
        assertEquals(2L, values.get(Sprays.SPRAYED_PLOTS).orElseThrow());
        for (int i = 0; i < 10; i++) advance(1);
        assertEquals(710L, values.get(Sprays.SPRAY_LEFT).orElseThrow());
    }

    /** What the tab said about the new plot in the meantime stays. */
    @Test
    void readsTheTabOnlyOnceForANewPlot() {
        plot("6");
        tab("Compost (12m)", "None");
        plot("7");
        advance(1);
        tab("Honey Jar (9m)", "None");
        for (int i = 0; i < 6; i++) advance(1);
        assertEquals("Honey Jar", values.get(Sprays.SPRAY_MATERIAL).orElseThrow());
        assertEquals(534L, values.get(Sprays.SPRAY_LEFT).orElseThrow());
    }

    /** The tab is seconds behind the chat: the second reading must not undo what was just done on a new plot. */
    @Test
    void theSecondReadingWaitsForWhatTheChatSaid() {
        plot("6");
        tab("None", "None");
        plot("8");
        for (int i = 0; i < 4; i++) advance(1);
        chat("SPRAYONATOR! You sprayed Plot - 8 with 5 Jelly!");
        chat("YUM! \uE018 Pests will now spawn 4x less while you break crops for the next 60m!");
        advance(1);
        assertEquals("Jelly", values.get(Sprays.SPRAY_MATERIAL).orElseThrow());
        assertEquals("max", values.get(Sprays.REPELLENT_TIER).orElseThrow());
        tab("Jelly (29m)", "MAX (59m)");
        for (int i = 0; i < 6; i++) advance(1);
        assertEquals("Jelly", values.get(Sprays.SPRAY_MATERIAL).orElseThrow());

        plot("7");
        for (int i = 0; i < 4; i++) advance(1);
        chat("SPLASH! Your Garden was cleared of all active Sprayonator effects!");
        advance(1);
        assertEquals(0L, values.get(Sprays.SPRAYED_PLOTS).orElseThrow(), "washed off");
    }
}
