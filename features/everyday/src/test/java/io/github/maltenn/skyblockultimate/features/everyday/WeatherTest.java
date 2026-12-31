package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WeatherTest {
    private static final Id CARD = Id.of("everyday.weather");
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private final List<String> events = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        game.showEveryCard();
        game.kernel().settings().set(Weather.TITLE, true);
        game.kernel().settings().set(Weather.SOUND, true);
        game.kernel().settings().set(Weather.START_ALERT, true);
        game.kernel().settings().set(Weather.END_ALERT, true);
        island("combat_1");
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("weather.")) {
                events.add(id.value() + " " + fields.get("type") + " " + fields.get("source"));
            }
        });
        game.session().values().observe(Id.of("sbu.alert.line"), value -> value.ifPresent(v -> lines.add(v.toString())));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private Object value(String id) {
        return game.session().values().get(Id.of("weather." + id)).orElse(null);
    }

    private void island(String id) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, id, null));
    }

    private void tab(String... body) {
        List<GameText> entries = new ArrayList<>(List.of(GameText.of("Info"), GameText.of("Weather:")));
        for (String line : body) entries.add(GameText.of(" " + line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private void sidebar(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(lines).stream().map(GameText::of).toList()));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private Optional<TextInputs.Hint> hint() {
        return game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, "/warp", List.of(), -1));
    }

    @Test
    void transitionsAndExpiry() {
        tab("Clear");
        assertEquals(false, value("active"));
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
        tab("Thunderstorm II: 1m 2s");
        assertTrue(events.contains("weather.started thunderstorm tab"));
        assertEquals(List.of("title Thunderstorm on Spider's Den started", "sound PING"), game.alerts());
        assertTrue(lines.isEmpty(), "the notice says it");
        assertEquals("thunderstorm", value("type"));
        assertEquals(true, value("active"));
        assertEquals(true, value("thunderstorm.active"));
        assertEquals(2L, value("intensity"));
        advance(1);
        assertEquals(61L, value("seconds_left"));
        advance(1);
        advance(1);
        assertEquals(1, events.stream().filter(e -> e.startsWith("weather.ending_soon")).count());
        assertEquals(1, lines.size());
        tab("Clear");
        assertTrue(events.contains("weather.ended thunderstorm tab"));
        assertNull(value("intensity"));
        assertEquals(1, lines.size());
    }

    @Test
    void feeshFormatLineInAnyWidget() {
        // Feesh WeatherTimer: one "Event: in 7m <icon>" line, read from the whole tab list.
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Area: Spider's Den"), GameText.of(" Thunderstorm: in 7m ☂"))));
        assertEquals("clear", value("type"));
        assertEquals("thunderstorm", value("next_type"));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Area: Spider's Den"), GameText.of(" Thunderstorm: for 1m 0s ☂"))));
        assertEquals("thunderstorm", value("type"));
        assertEquals(60L, value("seconds_left"));
        assertEquals(true, value("active"));
    }

    private boolean happening() {
        game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1), java.util.Map.of(), null);
        return game.hud().happening(CARD);
    }

    private void info(String line) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Area: Spider's Den"), GameText.of(line))));
    }

    @Test
    void cardShowsBeforeAndDuringAnyWeatherHere() {
        assertFalse(game.hud().widget(CARD).shownByDefault());
        info(" Rain: in 37m \ue09a"); // no news yet
        advance(1);
        assertFalse(happening());
        info(" Rain: in 2m \ue09a");
        advance(1);
        assertTrue(happening());
        info(" Rain: for 20m \ue09a");
        advance(1);
        assertTrue(happening());
        assertTrue(lines.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void theDryParkStaysKnownAndQuiet() {
        island("foraging_1");
        info(" Rain: No rain!");
        for (int i = 0; i < 6; i++) {
            advance(20);
            assertEquals("clear", value("type"));
            assertFalse(happening());
        }
        info(" Rain: 1m 24s");
        assertTrue(events.contains("weather.started rain tab"));
        advance(1);
        assertTrue(happening());
    }

    @Test
    void repeatedSidebarLinesRespectPatternChanges() {
        sidebar("Thunderstorm II: 4m 12s", "Purse: 1");
        assertEquals("thunderstorm", value("type"));
        var key = WeatherPatterns.CURRENT.key();
        try {
            io.github.maltenn.skyblockultimate.api.text.TextPattern.applyRemote(java.util.Map.of(), key::equals);
            sidebar("Thunderstorm II: 4m 12s", "Purse: 2");
            island("hub");
            sidebar("Thunderstorm II: 4m 12s", "Purse: 3");
            assertNotEquals("thunderstorm", value("type"));
        } finally {
            io.github.maltenn.skyblockultimate.api.text.TextPattern.applyRemote(java.util.Map.of(), ignored -> false);
        }
        sidebar("Thunderstorm II: 4m 12s", "Purse: 4");
        assertEquals("thunderstorm", value("type"));
    }

    @Test
    void sidebarAndPriority() {
        sidebar("☂ Thunder: 3m 2s");
        assertEquals("thunderstorm", value("type"));
        assertEquals(182L, value("seconds_left"));
        assertTrue(game.alerts().isEmpty());
        assertTrue(events.isEmpty());
        tab("Clear", "Next: Blizzard III in 8m");
        sidebar("Rain: 45s");
        assertEquals("clear", value("type"));
        assertEquals("tab", value("forecast_source"));
        assertEquals("blizzard", value("next_type"));
        assertEquals(3L, value("next_intensity"));
        advance(91);
        assertEquals(false, value("known"));
        assertNull(value("seconds_left"));
        assertNull(value("type"));
    }

    @Test
    void silentArrivalThenThresholdsAndLocalChannels() {
        tab("Blizzard: 30s", "Next: Thunderstorm in 30s");
        advance(1);
        assertTrue(events.isEmpty());
        assertTrue(lines.isEmpty());
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(Weather.ENDED_ALERT, true);
        game.kernel().settings().set(Weather.CHAT, true);
        game.kernel().settings().set(Weather.SOUND, false);
        tab("Clear", "Next: Tropical Rain (Light) in 2m 1s");
        assertEquals(1L, value("next_intensity"));
        assertEquals(121L, value("tropical_rain.seconds"));
        advance(1);
        tab("Clear", "Next: Tropical Rain (Light) in 1m 59s");
        game.readLines();
        assertEquals(List.of("Blizzard on Spider's Den ended", "Tropical Rain on Spider's Den in 2m"), lines);
        assertEquals(lines.stream().map(line -> "chat [SBU] " + line).toList(), game.alerts());
        assertEquals(1, events.stream().filter(e -> e.equals("weather.starting_soon tropical_rain tab")).count());
    }

    @Test
    void storedForecastReturnsWithoutAFalseLiveReading() {
        tab("Clear", "Next: Blizzard in 10m");
        advance(60);
        String saved = game.kernel().settings().get(Weather.LEARNED);
        assertFalse(saved.isBlank());
        tab("Clear", "Next: Blizzard in 8m");
        advance(10);
        assertEquals(saved, game.kernel().settings().get(Weather.LEARNED));
        island("hub");
        game.kernel().settings().set(Weather.LEARNED, "");
        assertNull(value("blizzard.seconds"));
        game.kernel().settings().set(Weather.LEARNED, saved);
        assertEquals(530L, value("blizzard.seconds"));
        assertNull(value("type"));
    }

    @Test
    void serverChangeBoundsTheNextReading() {
        sidebar("12/14/26 m1A", "Rain: 1m");
        sidebar("12/14/26 m2B", "Thunder: 45s");
        assertTrue(events.isEmpty());
        assertTrue(lines.isEmpty());
        assertEquals("thunderstorm", value("type"));
        assertNull(value("next_type"));
    }

    @Test
    void ruleAndSavedPhase() {
        tab("Clear");
        tab("Rain: 20m");
        assertTrue(events.contains("weather.started rain tab"));
        assertTrue(game.alerts().isEmpty());
        assertTrue(lines.isEmpty());
        assertEquals("rule", value("forecast_source"));
        assertEquals(3600L, value("next_seconds"));
        game.kernel().settings().set(Weather.TYPES, "rain");
        advance(60);
        String saved = game.kernel().settings().get(Weather.LEARNED);
        assertEquals(3600000, WeatherBook.decode(saved).next("spiders_den", now.toEpochMilli()).orElseThrow().startsAt());
        island("hub");
        assertNull(value("type"));
        assertNull(value("next_seconds"));
        advance(3420);
        assertEquals(120L, value("rain.seconds"));
        assertTrue(events.contains("weather.starting_soon rain rule"));
        advance(1);
        assertEquals(List.of("Rain on Spider's Den in 2m"), lines);
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test
    void learnedMutedByDefault() {
        learned(false);
    }

    @Test
    void learnedOptIn() {
        learned(true);
    }

    private void learned(boolean enabled) {
        island("galatea");
        game.kernel().settings().set(Weather.ALERT_LEARNED, enabled);
        game.kernel().settings().set(Weather.STARTED_ALERT, false);
        tab("Clear");
        tab("Blizzard");
        assertNull(value("forecast_source"));
        advance(60);
        tab("Clear");
        advance(540);
        tab("Blizzard II");
        assertEquals("learned", value("forecast_source"));
        assertEquals(600L, value("next_seconds"));
        advance(480);
        assertTrue(events.contains("weather.starting_soon blizzard learned"));
        assertEquals(enabled ? List.of("sound PING") : List.of(), game.alerts());
        assertEquals(enabled ? 1 : 0, lines.size());
    }

    @Test
    void localEditAndLifecycle() {
        tab("Thunderstorm: 5m");
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
        assertTrue(hint().isEmpty());
        island("hub");
        assertNull(value("active"));
        assertNull(value("thunderstorm.active"));
        assertEquals(0L, value("thunderstorm.seconds"));
        assertEquals("/warp spider", hint().orElseThrow().replacement().orElseThrow());
        assertTrue(game.hud().previewSize(CARD).width() > 0);
        game.kernel().settings().set(Weather.WARP_HINT, false);
        assertTrue(hint().isEmpty());
        game.kernel().settings().set(Weather.WARP_HINT, true);
        assertTrue(hint().isPresent());
        game.kernel().settings().set(Setting.toggle("everyday.weather.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(hint().isEmpty());
        assertFalse(game.hud().widgets().contains(CARD));
        assertNull(value("known"));
        assertNull(value("thunderstorm.seconds"));
    }

    @Test
    void warpDoesNotRepeatAStartWarning() {
        game.kernel().settings().set(Weather.START_MINUTES, 5L);
        tab("Clear", "Next: Blizzard in 5m 1s");
        advance(60);
        assertFalse(game.kernel().settings().get(Weather.LEARNED).isBlank());
        String warning = "weather.starting_soon blizzard tab";
        assertEquals(1, events.stream().filter(warning::equals).count());
        for (int i = 0; i < 2; i++) {
            game.accept(new Facts.Connection(true));
            game.accept(new Facts.HypixelHello("PRODUCTION"));
            island("hub");
            advance(5);
        }
        assertEquals(1, events.stream().filter(e -> e.startsWith("weather.starting_soon blizzard")).count());
    }

    @Test
    void wholeMinutesInTheTabListWarnOnce() {
        // The tab list drops the seconds: "in 2m" here stands for 2m 59s.
        info(" Thunderstorm: in 9m \ue09a");
        advance(1);
        info(" Thunderstorm: in 2m \ue09a");
        advance(60);
        info(" Thunderstorm: in 1m \ue09a");
        advance(60);
        info(" Thunderstorm: in 59s \ue09a");
        advance(1);
        assertEquals(1, events.stream().filter(e -> e.startsWith("weather.starting_soon")).count(), events.toString());
        assertEquals(List.of("Thunderstorm on Spider's Den in 2m"), lines);
    }
}
