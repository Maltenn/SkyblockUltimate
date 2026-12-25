package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScrapTrackerTest {
    private static final String DROP = "EXCAVATOR! You found a Suspicious Scrap!";
    private static final String BUFF = "Your Suspicious Scrap chance was buffed by your Mineshaft Mayhem perk!";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-16T15:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.kernel().settings().set(ScrapTracker.CHAT_LINE, true);
        game.kernel().settings().set(ScrapTracker.BEST_ALERT, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mining_3");
        profile(1);
    }

    @AfterEach
    void clean() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, island, null));
    }

    private void profile(int id) {
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + id);
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void later(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private List<Map<String, Object>> listen(String key) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("mining.scrap_" + key), events::add);
        return events;
    }

    private void find(int seconds) {
        location("mineshaft");
        later(seconds);
        chat(DROP);
    }

    @Test
    void firstIsSilentBaseline() {
        var found = listen("found");
        find(43);
        assertEquals(List.of("chat [SBU] Scrap in 43s"), game.alerts());
        assertEquals(List.of(Map.of("index", 1, "seconds", 43L, "first", true, "best", false, "buffed", false)), found);
        assertEquals(43L, values.get(ScrapTracker.FIRST_SECONDS).orElseThrow());
        assertEquals(43L, values.get(ScrapTracker.BEST_FIRST).orElseThrow());
        assertEquals(1L, values.get(ScrapTracker.SCRAPS_SESSION).orElseThrow());
        assertTrue(values.get(ScrapTracker.PER_HOUR).isEmpty());
        later(209);
        location("mining_3");
        assertTrue(MiningTest.plain(MiningHud.content(values)).contains("Last shaft 1 scrap · 43s first · 4m 12s"));
    }

    @Test
    void laterDropKeepsFirst() {
        var found = listen("found");
        find(43);
        later(87);
        chat(DROP);
        assertTrue(game.alerts().contains("chat [SBU] Scrap #2 in 2m 10s"));
        assertEquals(false, found.getLast().get("first"));
        assertEquals(43L, values.get(ScrapTracker.AVG_FIRST).orElseThrow());
        assertEquals(2L, values.get(ScrapTracker.THIS_SHAFT).orElseThrow());
    }

    @Test
    void onlyImprovementsPing() {
        var found = listen("found");
        for (int seconds : List.of(43, 31, 70)) {
            find(seconds);
            location("mining_3");
        }
        assertEquals(true, found.get(1).get("best"));
        assertEquals(31L, values.get(ScrapTracker.BEST_FIRST).orElseThrow());
        assertEquals(48L, values.get(ScrapTracker.AVG_FIRST).orElseThrow());
        assertTrue(game.alerts().contains("chat [SBU] Scrap in 31s · New best! · avg 37s"));
        assertTrue(game.alerts().contains("chat [SBU] Scrap in 1m 10s · best 31s · avg 48s"));
        assertEquals(1, game.alerts().stream().filter("title Fastest scrap yet · 31s"::equals).count());
        assertEquals(1, game.alerts().stream().filter("sound PING"::equals).count());
    }

    @Test
    void excludesBaseCampAndIncludesLiveShaft() {
        for (int i = 0; i < 3; i++) {
            later(600);
            find(1200);
            location("mining_3");
        }
        assertEquals(3.0, values.get(ScrapTracker.PER_HOUR).orElseThrow());
        assertEquals(3.0, values.get(ScrapTracker.PER_HOUR_TOTAL).orElseThrow());
        location("mineshaft");
        later(1800);
        assertEquals(2.0, values.get(ScrapTracker.PER_HOUR).orElseThrow());
        game.services().triggers().fire(Id.of("mining.scrap_reset"), Map.of());
        assertTrue(values.get(ScrapTracker.PER_HOUR).isEmpty());
        later(60);
        chat(DROP);
        location("mining_3");
        assertEquals(60.0, values.get(ScrapTracker.PER_HOUR).orElseThrow());
        assertEquals(4L, values.get(ScrapTracker.SCRAPS_TOTAL).orElseThrow());
    }

    @Test
    void dryVisitCounts() {
        var left = listen("shaft_left");
        find(5);
        location("mining_3");
        location("mineshaft");
        later(9);
        location("mining_3");
        assertEquals(50.0, values.get(ScrapTracker.SHAFT_SHARE).orElseThrow());
        assertEquals(Map.of("seconds", 9L, "scraps", 0, "first_seconds", -1L, "buffed", false), left.getLast());
        assertTrue(values.get(ScrapTracker.IN_SHAFT).isEmpty());
    }

    @Test
    void mayhemSplit() {
        var buffs = listen("mayhem");
        var found = listen("found");
        find(64);
        location("mining_3");
        location("mineshaft");
        chat(BUFF);
        later(31);
        chat(DROP);
        assertEquals(List.of(Map.of()), buffs);
        assertEquals(true, found.getLast().get("buffed"));
        assertTrue(game.alerts().stream().anyMatch(line -> line.endsWith(" · Mayhem")));
        assertEquals(31L, values.get(ScrapTracker.BUFFED_AVG_FIRST).orElseThrow());
        assertEquals(64L, values.get(ScrapTracker.PLAIN_AVG_FIRST).orElseThrow());
    }

    @Test
    void gatesAndServerChanges() {
        var left = listen("shaft_left");
        chat(DROP);
        assertEquals(0L, values.get(ScrapTracker.SCRAPS_TOTAL).orElseThrow());
        location("mineshaft");
        var first = new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/16/26 m1A")));
        game.accept(first);
        later(12);
        profile(2);
        game.accept(first);
        assertEquals(12L, values.get(ScrapTracker.IN_SHAFT).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/16/26 m2B"))));
        assertEquals(0L, values.get(ScrapTracker.IN_SHAFT).orElseThrow());
        assertEquals(12L, left.getFirst().get("seconds"));
        location("mining_3");
        assertTrue(values.get(ScrapTracker.LAST_SHAFT).isPresent());
        profile(1);
        assertTrue(values.get(ScrapTracker.LAST_SHAFT).isEmpty());
    }

    @Test
    void settingsMuteOnlyOutput() {
        game.kernel().settings().set(ScrapTracker.CHAT_LINE, false);
        game.kernel().settings().set(ScrapTracker.BEST_ALERT, false);
        find(10);
        location("mining_3");
        find(5);
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        assertEquals(5L, values.get(ScrapTracker.BEST_FIRST).orElseThrow());
    }

    @Test
    void panelOrderAndVisibility() {
        Map<ValueKey<?>, Object> data = new HashMap<>();
        ValueReader preview = new ValueReader() {
            @Override
            public <T> Optional<T> get(ValueKey<T> key) {
                return Optional.ofNullable(key.type().cast(data.get(key)));
            }
        };
        data.put(Mineshafts.CAVE_IN, 0L);
        data.put(Mineshafts.ELAPSED, 95L);
        data.put(Mineshafts.PITY, 1L);
        data.put(Fetchur.SHOW, true);
        data.put(Fetchur.HAVE, 3L);
        data.put(ScrapTracker.SCRAP_SHOW, true);
        data.put(ScrapTracker.IN_SHAFT, 95L);
        data.put(ScrapTracker.THIS_SHAFT, 1L);
        data.put(ScrapTracker.FIRST_SECONDS, 43L);
        data.put(ScrapTracker.BEST_FIRST, 31L);
        data.put(ScrapTracker.AVG_FIRST, 58L);
        data.put(ScrapTracker.MAYHEM, false);
        data.put(ScrapTracker.PER_HOUR, 3.4);
        data.put(ScrapTracker.PER_HOUR_TOTAL, 2.9);
        data.put(ScrapTracker.BUFFED_AVG_FIRST, 31L);
        data.put(ScrapTracker.PLAIN_AVG_FIRST, 64L);
        data.put(ScrapTracker.SHAFT_SHARE, 62.0);
        data.put(HudWidget.EXPANDED, true);
        String panel = MiningTest.plain(MiningHud.content(preview));
        int last = -1;
        for (String row : List.of("Entrance", "Time in shaft", "Scrap 1 found · first after 43s", "Best first scrap 31s · avg 58s",
                "Scrap per hour 3.4 · 2.9 all time", "Shafts with scrap 62%", "First scrap, Mayhem avg 31s · 64s without", "Shaft pity", "Fetchur")) {
            assertTrue(panel.indexOf(row) > last, panel);
            last = panel.indexOf(row);
        }
        data.put(ScrapTracker.SCRAP_SHOW, false);
        String hidden = MiningTest.plain(MiningHud.content(preview));
        assertFalse(hidden.contains("Scrap") || hidden.contains("Best") || hidden.contains("Mayhem"));
    }
}
