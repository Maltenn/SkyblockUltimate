package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ExperimentProfit.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ExperimentProfitTest {
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private final List<Map<String, Object>> claims = new ArrayList<>();
    private final List<Map<String, Object>> seen = new ArrayList<>();
    private final List<Map<String, Object>> ends = new ArrayList<>();
    private final List<Map<String, Object>> valuable = new ArrayList<>();
    private static final String CLAIM = "You claimed the Superpairs rewards!";
    private static final String CHARGE = "☕ You bought a bonus charge for the Experimentation Table! (2/3)";

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("experiments"));
        var triggers = game.services().triggers();
        triggers.listen(Id.of("items.experiment_claimed"), claims::add);
        triggers.listen(Id.of("items.experiment_rare_seen"), seen::add);
        triggers.listen(Id.of("items.experiment_dry_ended"), ends::add);
        triggers.listen(Id.of("items.experiment_valuable"), valuable::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("dynamic");
        profile(1);
        game.prices().bazaar("ENCHANTMENT_SMITE_7", 1500, 1200).bazaar("TITANIC_EXP_BOTTLE", 200, 150)
                .bazaar("METAPHYSICAL_SERUM", 100, 90).lowestBin("GUARDIAN;2", 50).lowestBin("GUARDIAN;4", 300);
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void island(String id) { game.accept(new Facts.Location("mini1", "SKYBLOCK", null, id, null)); }
    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }
    private void advance(int seconds) { now = now.plusSeconds(seconds); game.ticks(6); }
    private void open(String title) { game.accept(new Facts.MenuOpened(1, GameText.of(title), 54)); }
    private void close() { game.accept(new Facts.MenuClosed(1)); }
    private void show(String name, String... lines) {
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(13, "minecraft:book", null, 1,
                GameText.of(name), Arrays.stream(lines).map(GameText::of).toList(), false))));
    }
    private void over(String reward) {
        open("Experiment Over");
        show("Superpairs", "Stakes: Supreme", "Rewards:", " +300,000 Enchanting Exp (Stakes)",
                " + " + reward, "Click to claim rewards!");
    }
    private void board() {
        open("Superpairs (Supreme)");
        for (int i = 0; i < 2; i++) show("Book", "XX ULTRA-RARE BOOK! XX", "", "Smite VII");
    }

    private String draw(boolean hover) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var canvas = new TextCanvas(420, 360);
        if (hover) {
            panels.hover(menu, menu.item(13).orElseThrow(), false, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        } else {
            panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        }
        return canvas.toString();
    }

    @Test void previewClaimAndProfile() {
        settings.set(PANEL, true);
        over("Smite VII");
        assertEquals(1200L, values.get(PENDING_VALUE).orElseThrow());
        assertTrue(draw(true).contains("Smite VII"));
        assertTrue(draw(false).contains("Total value") && !draw(false).contains("Session profit"), "zero rows stay out");
        settings.set(PRICE, "buy");
        settings.set(ALERT_VALUE, 1500L);
        assertEquals(1500L, values.get(PENDING_VALUE).orElseThrow());
        settings.set(PANEL, false);
        settings.set(HOVER, false);
        assertFalse(draw(false).contains("Total value"));
        assertFalse(draw(true).contains("Smite VII"));
        close();
        chat(CLAIM);
        chat(" +Smite VII");
        advance(4);
        assertEquals(1, claims.size());
        assertEquals(1, valuable.size());
        assertEquals(1, game.alerts().size());
        assertEquals(1L, values.get(ATTEMPTS_TOTAL).orElseThrow());
        assertEquals(1500L, values.get(PROFIT_TOTAL).orElseThrow());
        profile(2);
        assertEquals(0L, values.get(PROFIT_TOTAL).orElseThrow());
        profile(1);
        assertEquals(1500L, values.get(PROFIT_TOTAL).orElseThrow());
        assertEquals(0L, values.get(PROFIT_SESSION).orElseThrow());
    }

    @Test void timePlayed() {
        game.prices().bazaar("ENCHANTMENT_SMITE_7", 1_500_000, 1_200_000);
        for (int i = 0; i < 4; i++) {
            board();
            advance(100);
            over("Smite VII");
            advance(20);
            chat(CLAIM);
            close();
            advance(5);
        }
        assertEquals(400L, values.get(SECONDS_TOTAL).orElseThrow(), "the rewards screen is no play");
        assertEquals(4 * 1_200_000L * 3600 / 400, values.get(PROFIT_PER_HOUR).orElseThrow());
        assertTrue(game.hovers().getLast().contains("Took 1m 40s"), game.hovers().getLast());
        open("Chronomatron (Supreme)");
        advance(3600);
        close();
        assertEquals(1000L, values.get(SECONDS_TOTAL).orElseThrow(), "left open");
    }

    @Test void noClaimAndTimeout() {
        over("Smite VII");
        close();
        chat("You claimed the Ultrasequencer rewards!");
        advance(61);
        assertTrue(claims.isEmpty());
        assertEquals(1, tracker.total("unclaimed"));
        assertEquals(0, tracker.total("loot"));
        advance(540);
        assertFalse(values.get(SESSION_OPEN).orElseThrow());
        chat(CLAIM);
        advance(6);
        assertTrue(claims.isEmpty());
    }

    @Test void supersededScreenExpiresIndependently() {
        over("Growth VI");
        close();
        advance(30);
        board();
        over("Smite VII");
        assertEquals(0, tracker.total("unclaimed"));
        advance(31);
        assertEquals(1, tracker.total("unclaimed"));
        chat(CLAIM);
        assertEquals(1, ends.size());
        assertEquals(1200, tracker.total("loot"));
    }

    @Test void onlyClaimOpensDropWindow() {
        open("Experimentation Table");
        close();
        chat(" +5 Strength");
        chat(CLAIM);
        chat(" +149k Enchanting Exp");
        chat(" +Smite VII");
        advance(5);
        chat(" +5 Strength");
        assertEquals(1, claims.size());
        assertEquals(149000L, claims.getFirst().get("xp"));
        assertEquals(1200L, claims.getFirst().get("value"));
        assertEquals(0, tracker.total("items.5 Strength"));
    }

    @Test void rareWinMissAndSpecial() {
        board();
        over("Smite VII");
        close();
        chat(CLAIM);
        assertEquals(1, seen.size());
        assertEquals(1L, ends.getFirst().get("attempts"));
        settings.set(RARE_ALERT, false);
        settings.set(CLAIM_SUMMARY, false);
        int messages = game.alerts().size();
        board();
        over("Growth VI");
        close();
        chat(CLAIM);
        assertEquals(1L, values.get(RARE_MISSED).orElseThrow());
        assertEquals(1L, values.get(DRY_ATTEMPTS).orElseThrow());
        for (String name : List.of("Experiment the Fish", "Colossal Experience Bottle Upgrade")) {
            over(name);
            chat(CLAIM);
            close();
            assertEquals(name, values.get(LAST_RARE).orElseThrow());
            assertEquals(1, tracker.total("items." + name));
        }
        assertEquals(messages, game.alerts().size());
        assertEquals(2L, values.get(DRY_BEST).orElseThrow());
    }

    @Test void costsAndGates() {
        open("Bottles of Enchanting");
        chat(CHARGE);
        assertEquals(300L, values.get(BITS_TOTAL).orElseThrow());
        settings.set(BITS_AS_COINS, 2L);
        var bus = game.kernel().events();
        bus.post(new PurseChanged(2000000, 0));
        settings.set(COUNT_BOTTLES_BOUGHT, false);
        bus.post(new PurseChanged(2000000, 0));
        close();
        var lost = new ItemLost("TITANIC_EXP_BOTTLE", "TITANIC_EXP_BOTTLE", "Titanic Experience Bottle", 2);
        var serum = new ItemLost("METAPHYSICAL_SERUM", "METAPHYSICAL_SERUM", "Metaphysical Serum", 1);
        bus.post(lost);
        bus.post(serum);
        settings.set(COUNT_BOTTLES_USED, false);
        settings.set(COUNT_SERUM, false);
        bus.post(lost);
        bus.post(serum);
        assertEquals(-2000990L, values.get(PROFIT_TOTAL).orElseThrow());
        island("hub");
        settings.set(COUNT_BOTTLES_USED, true);
        open("Rewards:");
        bus.post(lost);
        chat(CHARGE);
        chat(CLAIM);
        advance(6);
        assertTrue(claims.isEmpty());
        assertEquals(-2000990L, values.get(PROFIT_TOTAL).orElseThrow());
    }

    @Test void delayedInventoryAndMenuDiff() {
        over("Titanic Experience Bottle");
        close();
        chat(CLAIM);
        game.kernel().events().post(new ItemGained("TITANIC_EXP_BOTTLE", "TITANIC_EXP_BOTTLE", "Bottle", 2));
        advance(6);
        assertEquals(300, tracker.total("loot"));
        over("[Lvl 1] Guardian");
        chat(CLAIM);
        advance(7);
        close();
        game.kernel().events().post(new InventoryShifted(Map.of("GUARDIAN;4", 1)));
        advance(2);
        assertEquals(600, tracker.total("loot"));
    }

    @Test void addonOptIn() {
        open("Experimentation Table");
        close();
        chat("You claimed the Ultrasequencer rewards!");
        chat(" +6.5k Enchanting Exp");
        advance(4);
        assertTrue(game.alerts().isEmpty());
        settings.set(ADDON_SUMMARY, true);
        chat("You claimed the Chronomatron rewards!");
        chat(" +5.5k Enchanting Exp");
        advance(4);
        assertEquals(1, game.alerts().size());
        assertEquals(12000L, values.get(DRY_XP).orElseThrow());
        assertEquals(0L, values.get(DRY_ATTEMPTS).orElseThrow());
    }

    @Test void firstGainAfterCloseAndNoSecondReading() {
        over("Titanic Experience Bottle");
        chat(CLAIM);
        show("Superpairs", "Stakes: Supreme", "Rewards:", " + Titanic Experience Bottle", "Click to claim rewards!");
        advance(8);
        close();
        game.kernel().events().post(new ItemGained("TITANIC_EXP_BOTTLE", "TITANIC_EXP_BOTTLE", "Bottle", 2));
        advance(61);
        assertEquals(300, tracker.total("loot"));
        assertEquals(0, tracker.total("unclaimed"));
        assertEquals(1, claims.size());
    }

    @Test void privateIslandAndRecentHud() {
        island("private_island");
        open("Experimentation Table");
        close();
        advance(598);
        chat(CLAIM);
        chat(" +Smite VII");
        advance(4);
        assertEquals(1200, tracker.total("loot"));
        assertFalse(values.get(SESSION_OPEN).orElseThrow());
        assertTrue(values.get(VISIBLE).orElseThrow());
        advance(60);
        assertFalse(values.get(VISIBLE).orElseThrow());
    }

    @Test void profileDropsPendingAndSwitchRemovesFeature() {
        over("Smite VII");
        profile(2);
        chat(CLAIM);
        advance(6);
        assertTrue(claims.isEmpty());
        assertEquals(0L, values.get(PENDING_VALUE).orElseThrow());
        settings.set(Setting.toggle("items.experiment_profit.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(SESSION_OPEN).isEmpty());
    }

    /** SkyHanni #52b99ddd: these ultra-rares have no ULTRA-RARE line on the board. */
    @Test void rareItemsAreSeenOnTheBoard() {
        for (String name : List.of("Experiment the Fish", "Colossal Experience Bottle Upgrade")) {
            seen.clear();
            open("Superpairs (Supreme)");
            for (int i = 0; i < 2; i++) show(name, "", "Some lore");
            assertEquals(1, seen.size());
            assertEquals(name, seen.getFirst().get("name"));
            over(name);
            close();
            chat(CLAIM);
            assertEquals(0L, values.get(RARE_MISSED).orElse(0L));
            assertEquals(name, values.get(LAST_RARE).orElseThrow());
        }
    }
}
