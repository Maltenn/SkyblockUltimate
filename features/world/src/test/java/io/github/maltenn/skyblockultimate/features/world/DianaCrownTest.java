package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaCrown.*;
import static io.github.maltenn.skyblockultimate.features.world.DianaCrownReadingTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaCrownTest {
    @TempDir Path folder;
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private final List<Map<String, Object>> gains = new ArrayList<>(), digits = new ArrayList<>(), maxes = new ArrayList<>();
    private long now = 1750000000000L;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> helmet;

    @BeforeEach
    void setup() {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_crown"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only).showNotices();
        game.showEveryCard();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.services().triggers().listen(GAIN, gains::add);
        game.services().triggers().listen(DIGIT, digits::add);
        game.services().triggers().listen(MAXED, maxes::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "hub");
        helmet = values.publish(SkyblockValues.ARMOR_HELMET);
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 " + server))));
    }

    private void wear(long count) {
        helmet.set(item(CROWN, "a", count));
    }

    private Optional<Long> value(String key) {
        return values.get(ValueKey.of("diana.crown_" + key, Long.class));
    }

    private String hud(boolean expanded) {
        game.hud().setExpanded(expanded);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertFalse(game.alerts().stream().anyMatch(s -> s.startsWith("chat ")));
    }

    @Test
    void quietUntilGainThenRateDetailsAndExpiry() {
        wear(5_000_000);
        assertTrue(gains.isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(5_000_000L, value("coins").orElseThrow());
        assertTrue(value("session").isEmpty());
        assertTrue(values.get(ValueKey.of("diana.crown_percent", Double.class)).isEmpty());
        wear(5_200_000);
        assertEquals(List.of(Map.of("coins", 200000L, "crown", 5200000L, "session", 200000L, "term", 200000L)), gains);
        assertEquals(200000L, value("session").orElseThrow());
        String text = hud(false);
        assertTrue(text.contains("Gained"), text);
        assertFalse(text.contains("/h") || text.contains("Next digit") || text.contains("This event"));
        assertFalse(hud(true).contains("Crowns maxed"));
        now += 30_000;
        helmet.set(item(CROWN, "a", 5_300_000, "Coins Consumed: 5,300,000", "+9✯ Magic Find"));
        game.ticks(20);
        text = hud(true);
        for (String row : List.of("Next digit", "Maxed in", "Magic Find", "+9", "/h", "All time", "This event"))
            assertTrue(text.contains(row), text);
        for (String key : List.of("per_hour", "next_digit_seconds", "maxed_seconds")) assertTrue(value(key).isPresent());
        assertTrue(values.get(RECENT).orElseThrow());
        now += 600_001;
        game.ticks(20);
        assertTrue(values.get(RECENT).isEmpty());
        assertTrue(values.get(CARD).isPresent());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(HUD, true);
        assertTrue(values.get(CARD).isPresent());
        helmet.clear();
        assertTrue(values.get(CARD).isEmpty());
        wear(5_300_000);
        assertEquals(2, gains.size());
    }

    @Test
    void worldsAndServerNeedFreshSamples() {
        wear(1);
        wear(2);
        long n = 2;
        for (String mode : List.of("dynamic", "combat_3")) {
            location("mini1A", mode);
            wear(++n);
            assertTrue(value("coins").isEmpty());
            assertTrue(values.get(CARD).isEmpty());
            location("mini1A", "hub");
            int count = gains.size();
            wear(++n);
            assertEquals(count, gains.size());
            assertEquals(count, value("session").orElseThrow());
            wear(++n);
            assertEquals(count + 1, gains.size());
        }
        location("mini2B", "hub");
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(value("total").isEmpty());
        wear(500);
        assertEquals(3, gains.size());
        wear(501);
        assertEquals(4, gains.size());
    }

    /** Live the helmet is read as soon as you land, the profile id seconds later, and the count then waits for a kill. */
    @Test
    void firstGainAfterAWarpCountsAlthoughTheProfileComesLate() {
        String id = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1A", "hub", "Apple", id);
        wear(100);
        wear(150);
        assertEquals(1, gains.size());
        helmet.clear();
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini2B", "hub");
        wear(150);
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false, List.of()));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + id), false, List.of()));
        assertEquals(1, gains.size());
        assertEquals(150L, value("coins").orElseThrow());
        wear(170);
        assertEquals(2, gains.size());
        assertEquals(20L, gains.getLast().get("coins"));
        assertEquals(70L, value("total").orElseThrow());
        assertTrue(values.get(CARD).isPresent());
    }

    @Test
    void profilesAndRitual() {
        var ritual = values.publish(ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class));
        wear(1);
        wear(2);
        ritual.set(false);
        wear(10);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(value("coins").isEmpty());
        ritual.set(true);
        wear(20);
        assertEquals(1, gains.size());
        wear(21);
        int id = 0;
        for (String name : List.of("Apple", "Banana")) {
            game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false, List.of()));
            game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + ++id), false, List.of()));
            int before = gains.size();
            wear(100 + before * 10);
            assertEquals(before, gains.size());
            wear(101 + before * 10);
            assertEquals(1L, value("total").orElseThrow());
            assertEquals(1L, value("term").orElseThrow());
        }
    }

    @Test
    void compactValuesAndSessionReset() {
        assertEquals("1.2k", DianaCrownCard.compact(1200));
        assertEquals("48.3M", DianaCrownCard.compact(48_300_000));
        assertEquals("999.9M", DianaCrownCard.compact(999_999_999));
        assertEquals("1B", DianaCrownCard.compact(1_000_000_000));
        wear(9_999_999);
        wear(10_000_000);
        assertEquals(1, digits.size());
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(LINE).isEmpty());
        game.services().trackers().tracker(Id.of("diana_crown")).resetSession();
        game.ticks(20);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(RECENT).isEmpty());
        assertTrue(value("session").isEmpty());
        assertEquals(1L, value("term").orElseThrow());
        assertEquals(1L, value("total").orElseThrow());
    }

    @Test
    void capAndDigitOnlyOnce() {
        wear(1_000_000_000);
        assertTrue(values.get(LINE).isEmpty());
        wear(999_900_000);
        assertEquals(99.9, new DianaCrownCard(999_999_999, 0, 1, 0, 0, 0, 0, 0, CrownWorth.UNKNOWN).percent());
        helmet.set(item(CROWN, "a", null));
        wear(1_000_050_000);
        assertEquals("Crown of Avarice maxed · swap to your next crown", values.get(LINE).orElseThrow());
        wear(1_000_060_000);
        assertEquals(100000L, value("session").orElseThrow());
        assertEquals(List.of(Map.of("maxed", 1L)), maxes);
        assertEquals(List.of(Map.of("digits", 10L, "crown", 1_000_000_000L)), digits);
        assertTrue(game.alerts().isEmpty());
        assertTrue(hud(true).contains("Crowns maxed"));
        settings.set(SOUND, true);
        wear(999_999_999);
        wear(1_000_000_000);
        assertEquals(List.of("sound LEVEL_UP"), game.alerts());
        settings.set(MAXED_LINE, false);
        wear(999_999_999);
        wear(1_000_000_000);
        assertEquals(1, game.alerts().size());
    }

    @Test
    void termAndToggleKeepTotals() {
        wear(10);
        wear(20);
        now += 124 * 3600000L;
        game.ticks(20);
        assertTrue(value("term").isEmpty());
        assertEquals(10L, value("total").orElseThrow());
        var enabled = Setting.toggle("world.diana_crown.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        wear(30);
        assertTrue(value("total").isEmpty());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        wear(40);
        assertEquals(10L, value("total").orElseThrow());
        wear(50);
        assertEquals(20L, value("total").orElseThrow());
        assertEquals(10L, value("term").orElseThrow());
    }

    private String command(String input) {
        return game.services().modCommands().run("crown " + input).text();
    }

    @Test
    void profitNeedsBothCrownsAndTheMarket() {
        wear(1);
        wear(100_000_001);
        assertTrue(value("profit").isEmpty());
        assertFalse(hud(true).contains("Profit"));
        game.prices().lowestBin("CROWN_OF_AVARICE", 900_000_000);
        game.ticks(20);
        assertTrue(value("profit").isEmpty());
        game.prices().lowestBin("CROWN_OF_AVARICE_CELEBRATION", 5_000_000_000d)
                .averageBin("CROWN_OF_AVARICE_CELEBRATION", 0, 2_400_000_000d);
        game.ticks(20);
        assertEquals(150_000_000L, value("profit").orElseThrow());
        assertTrue(hud(true).contains("150M"), hud(true));
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        game.ticks(20);
        assertTrue(value("profit").isEmpty());
    }

    @Test
    void everyViewResetsOnItsOwn() {
        wear(100);
        wear(150);
        assertEquals("This event's crown coins start from zero", command("reset event"));
        assertTrue(value("term").isEmpty());
        assertEquals(50L, value("session").orElseThrow());
        assertEquals(50L, value("total").orElseThrow());
        command("reset profile");
        assertTrue(value("total").isEmpty());
        assertEquals(50L, value("session").orElseThrow());
        wear(170);
        assertEquals(20L, value("term").orElseThrow());
        assertEquals(20L, value("total").orElseThrow());
        command("reset session");
        assertTrue(value("session").isEmpty());
        assertEquals(20L, value("total").orElseThrow());
        assertTrue(command("reset").startsWith("Start a count over with /sbu crown reset session"));
    }

    @Test
    void saysOnceThatTheCrownIsNotOn() {
        String dug = "You dug out a Griffin Burrow! (2/4)";
        settings.set(REMIND, true);
        helmet.set(item("DIRT", "b", 0));
        game.accept(new Facts.Chat(GameText.of(dug), false));
        assertTrue(values.get(LINE).isEmpty(), "never wore one");
        wear(1_000_000);
        wear(1_100_000);
        game.accept(new Facts.Chat(GameText.of(dug), false));
        assertTrue(values.get(LINE).isEmpty(), "it is on");
        helmet.set(item("DIRT", "b", 0));
        game.accept(new Facts.Chat(GameText.of(dug), false));
        assertEquals("Crown of Avarice is not on", values.get(LINE).orElseThrow());
        now += 10_000;
        game.ticks(200);
        game.accept(new Facts.Chat(GameText.of(dug), false));
        assertTrue(values.get(LINE).isEmpty(), "once is enough");
    }
}
