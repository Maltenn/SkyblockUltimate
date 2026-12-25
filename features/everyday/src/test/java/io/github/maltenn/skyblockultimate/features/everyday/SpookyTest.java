package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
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

class SpookyTest {
    private static final String TRICK = "SPOOKY! A Trick or Treat Chest has appeared!";
    private static final String PARTY = "PARTY! A Party Chest has appeared!";
    private static final String RESULT = "                   Your Candy: 4,036 (Position #342)";
    @TempDir Path folder;
    private Instant now = SkyblockCalendar.startOfDay(255L * 372 + 88);
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> payloads = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("spooky.")) {
                events.add(id.value());
                payloads.add(fields);
            }
        });
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        identify(id);
    }

    private void identify(int id) {
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private String card() {
        return SpookyCard.content(values).toString();
    }

    @Test
    void bonusChestAndExpiry() {
        chat("[MVP+] Name: " + TRICK);
        assertTrue(events.isEmpty());
        assertTrue(values.get(Spooky.ACTIVE).isEmpty());
        chat(TRICK);
        chat(TRICK);
        assertEquals(List.of("spooky.chest"), events);
        assertEquals(Map.of("kind", "trick", "session", 1L, "total", 1L, "seconds_since", -1L,
                "seconds_left", -1L), payloads.getFirst());
        assertEquals(List.of("title Trick or Treat chest", "sound BELL"), game.alerts());
        assertEquals("trick", values.get(Spooky.LAST_CHEST).orElseThrow());
        advance(12);
        assertTrue(card().contains("12s ago"));
        assertTrue(values.get(Spooky.CHEST_UP).orElseThrow());
        game.kernel().settings().set(Spooky.WINDOW, 10L);
        assertFalse(values.get(Spooky.CHEST_UP).orElseThrow());
        assertFalse(card().contains("12s ago"));
        assertTrue(card().contains("Chests"));
        advance(287);
        assertTrue(values.get(Spooky.ACTIVE).orElseThrow());
        advance(1);
        assertEquals(Element.EMPTY, SpookyCard.content(values));
        assertTrue(values.get(Spooky.CHESTS).isEmpty());
        assertEquals(1L, values.get(Spooky.CHESTS_TOTAL).orElseThrow());
    }

    @Test
    void alertControlsDoNotFilterRules() {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "combat_1", null));
        var settings = game.kernel().settings();
        settings.set(Spooky.PARTY_ONLY, true);
        chat(TRICK);
        assertTrue(game.alerts().isEmpty());
        settings.set(Spooky.SOUND, "rare");
        advance(4);
        chat(PARTY);
        assertEquals(4L, payloads.getLast().get("seconds_since"));
        assertTrue(card().contains("Party chest"));
        settings.set(Spooky.TITLE, false);
        settings.set(Spooky.SOUND, "off");
        advance(2);
        chat(PARTY);
        assertEquals(List.of("title Party chest", "sound RARE"), game.alerts());
        assertEquals(3, events.size());
        assertEquals(3L, values.get(Spooky.CHESTS).orElseThrow());
        assertEquals(2L, values.get(Spooky.PARTY_CHESTS).orElseThrow());
        settings.set(Spooky.HUD, false);
        assertEquals(Element.EMPTY, SpookyCard.content(values));
    }

    @Test
    void repeatedFestivalLineUsesTheNewObservationTime() {
        var line = GameText.of("Spooky Festival 50:54");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(line)));
        advance(5);
        assertEquals(3049L, values.get(Spooky.SECONDS_LEFT).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(line, GameText.of("Purse: 1"))));
        assertEquals(3054L, values.get(Spooky.SECONDS_LEFT).orElseThrow());
    }

    @Test
    void liveCountdownAndCandy() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Spooky Festival 50:54"))));
        assertEquals(3054L, values.get(Spooky.SECONDS_LEFT).orElseThrow());
        assertTrue(values.get(Spooky.SINCE_CHEST).isEmpty());
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.of("Your Candy: 12 Green, 3 Purple (27 pts.)"),
                List.of(GameText.of("Info"))));
        advance(5);
        assertEquals(3049L, values.get(Spooky.SECONDS_LEFT).orElseThrow());
        assertEquals(12L, values.get(Spooky.CANDY_GREEN).orElseThrow());
        assertEquals(3L, values.get(Spooky.CANDY_PURPLE).orElseThrow());
        assertEquals(27L, values.get(Spooky.CANDY_POINTS).orElseThrow());
        assertTrue(card().contains("12 green"));
        game.kernel().settings().set(Spooky.CANDY, false);
        assertFalse(card().contains("12 green"));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"))));
        advance(1);
        assertTrue(values.get(Spooky.CANDY_GREEN).isEmpty());
        assertTrue(values.get(Spooky.CANDY_PURPLE).isEmpty());
        assertTrue(values.get(Spooky.CANDY_POINTS).isEmpty());
    }

    private void candy(int points) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.of("Your Candy: " + points + " Green, 0 Purple (" + points + " pts.)"),
                List.of(GameText.of("Info"))));
        advance(0);
    }

    @Test
    void nextBracketAndNight() {
        // 10 minutes into the hour: day, and the next night begins at 15:50.
        now = now.plusSeconds(600);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Spooky Festival 50:00"))));
        assertFalse(card().contains("Spooky mobs"), "not for who has no candy");
        candy(1640);
        assertTrue(card().contains("To Gold") && card().contains("110 · 3/min"), card());
        assertTrue(card().contains("Spooky mobs") && card().contains("in 5m 50s"), card());
        assertTrue(card().contains("1,640"), card());
        advance(360);
        assertTrue(card().contains("9m 50s left"), card());
        candy(1750);
        assertTrue(card().contains("To Diamond"), card());
        candy(5000);
        assertFalse(card().contains("To "), card());
        game.kernel().settings().set(Spooky.CANDY, false);
        assertFalse(card().contains("Spooky mobs"));
    }

    @Test
    void brackets() {
        assertEquals("Wood", SpookyBracket.after(0).label());
        assertEquals("Stone", SpookyBracket.after(100).label());
        assertEquals("Emerald", SpookyBracket.after(4999).label());
        long day = SkyblockCalendar.startOfDay(255L * 372 + 88).getEpochSecond();
        assertEquals(-350, SpookyBracket.night(day, 3600));
        assertEquals(600, SpookyBracket.night(day + 350, 3250));
        assertEquals(-600, SpookyBracket.night(day + 950, 2650));
        // The last night ends with the festival, and after the last one none comes.
        assertEquals(-250, SpookyBracket.night(day + 3350, 250));
        org.junit.jupiter.api.Assertions.assertNull(SpookyBracket.night(day + 400, 300));
    }

    @Test
    void resultOutlivesFestival() {
        chat(RESULT);
        assertEquals(List.of("spooky.result"), events);
        assertEquals(Map.of("candy", 4036L, "position", 342L), payloads.getFirst());
        assertEquals(4036L, values.get(Spooky.FINAL_CANDY).orElseThrow());
        assertEquals(342L, values.get(Spooky.FINAL_POSITION).orElseThrow());
        var tracker = game.services().trackers().tracker(Id.of("everyday.spooky"));
        assertEquals("4036", tracker.label("last_candy").orElseThrow());
        assertEquals("342", tracker.label("last_position").orElseThrow());
        advance(299);
        assertTrue(card().contains("4,036 · #342"));
        advance(1);
        assertTrue(values.get(Spooky.FINAL_CANDY).isEmpty());
        assertEquals(Element.EMPTY, SpookyCard.content(values));
    }

    @Test
    void profileHandoffAndDisable() {
        chat(TRICK);
        chat("You are playing on profile: Banana");
        chat(PARTY);
        chat(RESULT);
        assertEquals(1L, values.get(Spooky.CHESTS).orElseThrow());
        assertTrue(values.get(Spooky.CHESTS_TOTAL).isEmpty());
        identify(2);
        assertEquals(1L, values.get(Spooky.CHESTS_TOTAL).orElseThrow());
        chat(TRICK);
        profile("Apple", 1);
        assertEquals(1L, values.get(Spooky.CHESTS_TOTAL).orElseThrow());
        assertTrue(game.services().trackers().tracker(Id.of("everyday.spooky")).label("last_candy").isEmpty());
        profile("Banana", 2);
        assertEquals(2L, values.get(Spooky.CHESTS_TOTAL).orElseThrow());
        chat(PARTY);
        chat(RESULT);
        game.kernel().settings().set(Setting.toggle("everyday.spooky.enabled", true), false);
        game.kernel().features().refresh();
        advance(1);
        for (var key : List.of(Spooky.ACTIVE, Spooky.SECONDS_LEFT, Spooky.CHEST_UP, Spooky.SINCE_CHEST,
                Spooky.LAST_CHEST, Spooky.CHESTS, Spooky.CHESTS_TOTAL, Spooky.PARTY_CHESTS, Spooky.CANDY_GREEN,
                Spooky.CANDY_PURPLE, Spooky.CANDY_POINTS, Spooky.FINAL_CANDY, Spooky.FINAL_POSITION)) {
            assertTrue(values.get(key).isEmpty());
        }
        assertEquals(Element.EMPTY, SpookyCard.content(values));
        assertEquals("unknown", values.get(HiddenJerry.STATE).orElseThrow());
        assertTrue(values.get(EventTimers.DATE).isPresent());
    }

    @Test
    void cardIsOnlyForThoseTakingPart() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Spooky Festival 42:10"))));
        assertTrue(values.get(Spooky.ACTIVE).orElseThrow());
        assertFalse(card().contains("Chests"));
        game.ticks(20);
        assertFalse(game.hud().happening(Id.of("everyday.spooky")));
        chat(TRICK);
        assertTrue(Spooky.takingPart(values));
        assertTrue(card().contains("Chests"));
    }

    private void warp(int id) {
        game.warp("mini7", "hub", "Apple", "00000000-0000-0000-0000-00000000000" + id);
        advance(1);
    }

    @Test
    void theAverageGoesOnAfterAWarp() {
        chat(TRICK);
        advance(120);
        chat(TRICK);
        advance(120);
        assertEquals(120L, values.get(Spooky.GAP).orElseThrow());
        chat(TRICK);
        warp(1);
        assertEquals(3L, values.get(Spooky.CHESTS).orElseThrow());
        assertEquals(80L, values.get(Spooky.GAP).orElseThrow());
        assertFalse(values.get(Spooky.CHEST_UP).orElseThrow(), "the chest stands on the server just left");
        assertFalse(card().contains("Last 0s ago"), card());
        warp(2);
        assertTrue(values.get(Spooky.GAP).isEmpty());
        assertTrue(values.get(Spooky.LAST_CHEST).isEmpty());
    }

    @Test
    void theResultStaysOnTheCardAfterAWarp() {
        chat(RESULT);
        warp(1);
        assertTrue(card().contains("4,036 · #342"));
        advance(300);
        assertTrue(values.get(Spooky.FINAL_CANDY).isEmpty());
    }
}
