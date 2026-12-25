package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SackPins.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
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

class SackPinsTest {
    private static final Id ID = Id.of("items.sack_pins");
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private final List<Map<String, Object>> goals = new ArrayList<>();
    private final List<Map<String, Object>> lows = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now = 10000;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.prices().name("COAL", "Coal").bazaar("COAL", 6, 4).npc("COAL", 2);
        values = game.session().values();
        settings = game.kernel().settings();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("items.sack_pin_changed"), changes::add);
        game.services().triggers().listen(Id.of("items.sack_pin_goal"), goals::add);
        game.services().triggers().listen(Id.of("items.sack_pin_low"), lows::add);
        profile(1);
        settings.set(ITEMS, "Coal:20160<10");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text, String... hover) {
        game.accept(new Facts.Chat(GameText.of(text), false, List.of(hover)));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Pear"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void mining(int amount) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Mining Sack"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(11, "minecraft:coal", "COAL", 1,
                GameText.of("Coal"), List.of(GameText.of("Stored: " + amount + "/40,320"))))));
        game.accept(new Facts.MenuOpened(2, GameText.of("Sacks"), 54));
        // The next summary reports nothing from before this reading.
        now += 33_000;
    }

    private void move(String delta) {
        chat("[Sacks] " + delta + " items. (Last 30s.)", delta + " Coal (Mining Sack)");
    }

    private void enabled(String feature, boolean on) {
        settings.set(Setting.toggle(feature + ".enabled", true), on);
        game.kernel().features().refresh();
    }

    private void cleared() {
        for (var key : List.of(VALUE, COUNT, UNRESOLVED, LOW, DONE, TEXT, LAST)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
        assertEquals(Element.EMPTY, SackPins.content(values));
    }

    @Test
    void chatEdgesAndSilentReadings() {
        mining(20161);
        assertEquals(1L, values.get(DONE).orElseThrow());
        assertTrue(goals.isEmpty());
        assertTrue(values.get(LINE).isEmpty());
        mining(20156);
        assertEquals("Coal 20,156", values.get(TEXT).orElseThrow());
        assertEquals(1L, values.get(COUNT).orElseThrow());
        move("+4");
        assertEquals(List.of(Map.of("item", "Coal", "item_id", "COAL", "amount", 20160L,
                "goal", 20160L, "delta", 4L, "certain", true)), changes);
        assertEquals("+4 Coal", values.get(LAST).orElseThrow());
        assertTrue(SackPins.content(values).toString().contains("+4"));
        assertEquals("Coal goal reached · 20,160", values.get(LINE).orElseThrow());
        assertEquals(1, goals.size());
        move("+4");
        assertEquals(1, goals.size());
        assertEquals(1L, values.get(ValueKey.of("sbu.alert.line_count", Long.class)).orElseThrow());
        now += 4000;
        game.ticks(80);
        assertFalse(SackPins.content(values).toString().contains("+4"));
        mining(10);
        settings.set(SOUND, true);
        move("-4");
        assertEquals(List.of(Map.of("item", "Coal", "item_id", "COAL", "amount", 6L, "low", 10L)), lows);
        assertEquals(1L, values.get(LOW).orElseThrow());
        assertEquals("Coal low · 6 left", values.get(LINE).orElseThrow());
        assertTrue(game.alerts().contains("sound WARNING"));
        move("-4");
        assertEquals(1, lows.size());
        move("+8");
        move("-4");
        assertEquals(2, lows.size());
        mining(20156);
        move("+4");
        assertEquals(2, goals.size());
        assertTrue(game.alerts().contains("sound PING"));
    }

    private void key(String name) {
        game.kernel().events().post(new ItemKeyPressed("pin", Optional.empty(), name, List.of(), Optional.of("Mining Sack")));
    }

    @Test
    void theKeyPinsAndUnpins() {
        settings.set(ITEMS, "");
        key("Coal");
        assertEquals("Coal is in no sack you opened", values.get(LINE).orElseThrow());
        mining(20);
        key("Coal");
        assertEquals("COAL", settings.get(ITEMS));
        assertEquals("Pinned Coal · card in /sbu hud", values.get(LINE).orElseThrow());
        assertEquals(1L, values.get(COUNT).orElseThrow());
        key("Coal");
        assertEquals("", settings.get(ITEMS));
        settings.set(ITEMS, "Iron, Coal:20,160<10; Gold");
        key("Coal");
        assertEquals("Iron; Gold", settings.get(ITEMS));
        settings.set(ITEMS, "a,b,c,d,e,f,g,h,i,j,k,l");
        key("Coal");
        assertEquals("No room for more than 12 pins", values.get(LINE).orElseThrow());
    }

    /** Lapis is INK_SACK:4, and a colon starts the goal in the list of pins. */
    @Test
    void theKeyPinsAnItemWithAColonInItsId() {
        settings.set(ITEMS, "");
        game.accept(new Facts.MenuOpened(1, GameText.of("Mining Sack"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(11, "minecraft:lapis_lazuli", "INK_SACK:4", 1,
                GameText.of("Lapis Lazuli"), List.of(GameText.of("Stored: 20/40,320"))))));
        key("Lapis Lazuli");
        assertEquals("Pinned Lapis Lazuli · card in /sbu hud", values.get(LINE).orElseThrow());
        assertEquals("Lapis Lazuli", settings.get(ITEMS));
        assertEquals(1L, values.get(COUNT).orElseThrow());
        key("Lapis Lazuli");
        assertEquals("", settings.get(ITEMS));
    }

    @Test
    void takingItemsOutOfTheOpenSackCountsOnce() {
        mining(20);
        mining(6);
        now -= 31_000;
        move("-14");
        assertEquals("Coal ↻6", values.get(TEXT).orElseThrow());
        assertEquals(-14L, changes.getLast().get("delta"));
        assertEquals(List.of(Map.of("item", "Coal", "item_id", "COAL", "amount", 6L, "low", 10L)), lows);
    }

    @Test
    void mutedEdgesStillFireAndRateExpiresWithoutAnotherMessage() {
        settings.set(GOAL_ALERT, false);
        settings.set(LOW_ALERT, false);
        settings.set(FLASH, 0L);
        mining(20156);
        move("+4");
        assertEquals(1, goals.size());
        assertFalse(SackPins.content(values).toString().contains("+4"));
        mining(10);
        move("-4");
        assertEquals(1, lows.size());
        assertTrue(values.get(LINE).isEmpty());
        now += 60_000;
        move("+4");
        assertTrue(SackPins.content(values).toString().contains("Goal in "));
        now += 541_000;
        game.ticks(20);
        assertFalse(SackPins.content(values).toString().contains("Goal in "));
    }

    @Test
    void certaintyRestartAndProfileIsolation() {
        move("+4");
        assertFalse((boolean) changes.getFirst().get("certain"));
        assertEquals("Coal 4+", values.get(TEXT).orElseThrow());
        mining(42);
        now++;
        chat("[Sacks] +4 items. (Last 30s.)");
        assertEquals("Coal ~42", values.get(TEXT).orElseThrow());
        move("+4");
        assertFalse((boolean) changes.getLast().get("certain"));
        enabled("items.sack_pins", false);
        cleared();
        assertFalse(game.hud().widgets().contains(ID));
        enabled("items.sack_pins", true);
        assertEquals("Coal ~46", values.get(TEXT).orElseThrow());
        assertTrue(values.get(LAST).isEmpty());
        profile(2);
        assertEquals("", values.get(TEXT).orElseThrow());
        assertEquals(1L, values.get(UNRESOLVED).orElseThrow());
        profile(1);
        assertEquals("Coal ~46", values.get(TEXT).orElseThrow());
        game.services().triggers().fire(Id.of("items.sacks_forget"), Map.of());
        cleared();
        mining(12);
        assertEquals("Coal 12", values.get(TEXT).orElseThrow());
    }

    @Test
    void mirrorNeverWritesEvenWhileOwnerIsOff() {
        mining(42);
        enabled("items.sack_contents", false);
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("items.sack_contents"));
        String slug = tracker.label("sacks").orElseThrow();
        var keys = List.of("sacks", "meta", "sack." + slug);
        var before = keys.stream().map(tracker::label).toList();
        enabled("items.sack_pins", false);
        enabled("items.sack_pins", true);
        assertEquals("Coal 42", values.get(TEXT).orElseThrow());
        mining(120);
        move("+4");
        assertEquals("Coal ↻124", values.get(TEXT).orElseThrow());
        game.services().triggers().fire(Id.of("items.sacks_forget"), Map.of());
        cleared();
        assertEquals(before, keys.stream().map(tracker::label).toList());
    }

    @Test
    void settingsPricesAndRecentFill() {
        settings.set(ITEMS, "");
        move("+4");
        assertTrue(changes.isEmpty());
        assertTrue(SackPins.content(values).toString().contains("Recent items"));
        assertEquals(0L, values.get(COUNT).orElseThrow());
        assertEquals(0.0, values.get(VALUE).orElseThrow());
        settings.set(FILL, "none");
        assertTrue(SackPins.content(values).toString().contains("Pick items"));
        settings.set(ITEMS, "Coal,Unknown:bad");
        assertEquals(1L, values.get(UNRESOLVED).orElseThrow());
        assertTrue(SackPins.content(values).toString().contains("1 entry not read"));
        assertEquals(16.0, values.get(VALUE).orElseThrow());
        game.prices().bazaar("COAL", 6, 5);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(20.0, values.get(VALUE).orElseThrow());
        settings.set(PRICE, "npc");
        assertEquals(8.0, values.get(VALUE).orElseThrow());
        settings.set(PRICE, "off");
        assertTrue(values.get(VALUE).isEmpty());
        for (String mode : List.of("value", "fill", "rate")) {
            assertTrue(game.hud().click(ID));
            assertEquals(mode, settings.get(DETAIL));
        }
    }

    @Test
    void npcValuation() {
        game.prices().valuation(Valuation.NPC);
        move("+4");
        assertEquals(8, values.get(VALUE).orElseThrow());
        assertTrue(SackPins.content(values).toString().contains("NPC"));
        game.prices().npc("COAL", 0);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.NPC));
        assertTrue(values.get(VALUE).isEmpty());
        assertTrue(SackPins.content(values).toString().contains("no price"));
        settings.set(PRICE, "insta_sell");
        assertEquals(16, values.get(VALUE).orElseThrow());
    }

    /** One message can move two pins, and the second line would hide the first. */
    @Test
    void twoPinsCrossedTogetherShareTheLine() {
        game.prices().name("IRON", "Iron");
        settings.set(ITEMS, "Coal<10, Iron<10");
        List<String> said = new ArrayList<>();
        values.observe(LINE, line -> line.ifPresent(said::add));
        game.accept(new Facts.MenuOpened(1, GameText.of("Mining Sack"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(11, "minecraft:coal", "COAL", 1, GameText.of("Coal"), List.of(GameText.of("Stored: 12/40,320"))),
                new SlotItem(12, "minecraft:iron_ingot", "IRON", 1, GameText.of("Iron"), List.of(GameText.of("Stored: 12/40,320"))))));
        game.accept(new Facts.MenuOpened(2, GameText.of("Sacks"), 54));
        now += 33_000;
        chat("[Sacks] -8 items. (Last 30s.)", "-4 Coal (Mining Sack)", "-4 Iron (Mining Sack)");
        assertEquals(2, lows.size());
        assertEquals(List.of("Coal low · Iron low"), said);
    }
}
