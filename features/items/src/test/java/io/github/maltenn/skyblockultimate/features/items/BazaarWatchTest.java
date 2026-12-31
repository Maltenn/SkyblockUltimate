package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarWatch.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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

class BazaarWatchTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private long now = 1000;
    private final List<String> lines = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        game.prices().name("WHEAT", "Wheat");
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        values.observe(ValueKey.of("sbu.alert.line", String.class), text -> text.ifPresent(lines::add));
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().startsWith("items.bazaar_order_")) {
                events.add(id.value());
                fields.add(data);
            }
        });
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        // HUD lines are values. The harness separately records chat, sounds and titles.
        assertEquals(List.of(), game.alerts());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void menu(boolean full) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Co-op Bazaar Orders"), 54));
        var lore = new ArrayList<>(List.of(GameText.of("Order amount: 64x"), GameText.of("Price per unit: 5 coins")));
        if (full) {
            lore.add(GameText.of("Filled: 64/64 (100%)"));
            lore.add(GameText.of("To claim: 64x Wheat"));
        }
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(10, "minecraft:wheat", null, 1, GameText.of("BUY Wheat"), lore))));
        game.accept(new Facts.MenuClosed(1));
    }

    private long value(ValueKey<Long> key) {
        return values.get(key).orElseThrow();
    }

    private void refresh(double top) {
        game.prices().bazaar("WHEAT", 8, top);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
    }

    @Test
    void persistentAndIsolated() {
        profile(1);
        assertTrue(values.get(READ_HOURS).isEmpty());
        menu(false);
        assertEquals(1, value(OPEN));
        assertEquals(List.of(64L), values.get(BUYING).orElseThrow().orders().stream().map(o -> o.amount()).toList());
        assertEquals(320, value(COINS));
        assertEquals(0, value(READ_HOURS));
        game.services().flush();
        healthy();
        now += OrderBook.HOUR;
        start();
        profile(1);
        assertEquals(1, value(READ_HOURS));
        assertEquals(320, value(COINS));
        profile(2);
        assertEquals(0, value(OPEN));
        assertTrue(values.get(READ_HOURS).isEmpty());
        profile(1);
        assertEquals(320, value(COINS));
        game.kernel().settings().set(Setting.toggle("items.bazaar_watch.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(OPEN, CLAIMABLE, OUTBID, STALE, COINS, OFFER_VALUE, READ_HOURS)) {
            assertTrue(values.get(key).isEmpty());
        }
    }

    @Test
    void aBookOrderIsWatchedByItsName() {
        profile(1);
        game.accept(new Facts.MenuOpened(1, GameText.of("Co-op Bazaar Orders"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:enchanted_book",
                "ENCHANTED_BOOK", 1, GameText.of("BUY Ultimate Wise V"),
                List.of(GameText.of("Order amount: 4x"), GameText.of("Price per unit: 5 coins"))))));
        game.accept(new Facts.MenuClosed(1));
        game.prices().bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 8, 5.3);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(List.of("items.bazaar_order_outbid"), events);
    }

    /** There is one line above the action bar, so the second order must not hide the first. */
    @Test
    void twoOrdersBeatenAtOnceShareTheLine() {
        profile(1);
        game.prices().name("CARROT_ITEM", "Carrot");
        game.accept(new Facts.MenuOpened(1, GameText.of("Co-op Bazaar Orders"), 54));
        var lore = List.of(GameText.of("Order amount: 64x"), GameText.of("Price per unit: 5 coins"));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(10, "minecraft:wheat", null, 1, GameText.of("BUY Wheat"), lore),
                new SlotItem(11, "minecraft:carrot", null, 1, GameText.of("BUY Carrot"), lore))));
        game.accept(new Facts.MenuClosed(1));
        game.prices().bazaar("CARROT_ITEM", 8, 5.3);
        refresh(5.3);
        assertEquals(2, events.size());
        assertEquals(1, lines.size(), lines.toString());
        assertTrue(lines.getFirst().endsWith(" · best price now 5.3 · +1 more"), lines.toString());
    }

    @Test
    void closedMenuEpisodesAndCooldown() {
        profile(1);
        menu(false);
        refresh(5.3);
        refresh(5.4);
        assertEquals(List.of("Outbid · Wheat · best price now 5.3"), lines);
        assertEquals(List.of("items.bazaar_order_outbid"), events);
        assertEquals(Map.of("item", "Wheat", "side", "buy", "best", 5.3, "price", 5.0), fields.getFirst());
        refresh(5);
        assertEquals(0, value(OUTBID));
        refresh(5.6);
        assertEquals(1, lines.size());
        refresh(4);
        now += 600000;
        refresh(5.7);
        assertEquals(2, lines.size());
        game.kernel().settings().set(ALERT_OUTBID, false);
        refresh(5);
        now += 600000;
        refresh(6);
        assertEquals(1, value(OUTBID));
        assertEquals(2, lines.size());
        assertEquals(4, events.size());
    }

    /** Hypixel's item list names no single shard or book, so their orders were never checked. */
    @Test
    void shardAndBookOrdersAreCheckedToo() {
        profile(1);
        game.accept(new Facts.MenuOpened(1, GameText.of("Co-op Bazaar Orders"), 54));
        var lore = List.of(GameText.of("Order amount: 64x"), GameText.of("Price per unit: 5 coins"));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(10, "minecraft:prismarine_shard", null, 1, GameText.of("BUY Nessie Shard"), lore),
                new SlotItem(11, "minecraft:enchanted_book", null, 1, GameText.of("BUY Ultimate Wise V"), lore))));
        game.accept(new Facts.MenuClosed(1));
        game.prices().bazaar("SHARD_NESSIE", 8, 5.3).bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 8, 5.4);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(List.of("Outbid · Nessie Shard · best price now 5.3 · +1 more"), lines);
        assertEquals(2, value(OUTBID));
    }

    @Test
    void fillThenMenuThenClaim() {
        game.kernel().settings().set(ALERT_FILLED, true);
        profile(1);
        menu(false);
        chat("[Bazaar] Your Buy Order for 64x Wheat was filled!");
        menu(true);
        assertEquals(List.of("Buy order filled · Wheat ×64"), lines);
        assertEquals(List.of("items.bazaar_order_filled"), events);
        assertEquals(1, value(CLAIMABLE));
        assertEquals(0, value(COINS));
        chat("[Bazaar] Claimed 64x Wheat worth 320 coins bought at 5 coins each!");
        assertEquals(0, value(OPEN));
        assertEquals(List.of(), values.get(BUYING).orElseThrow().orders());
        assertEquals("items.bazaar_order_claimed", events.getLast());
    }

    @Test
    void whatWasTurnedOnShowsWithoutSmallNotices() {
        game.kernel().settings().set(Setting.toggle("appearance.notices.show", false), false);
        profile(1);
        menu(false);
        chat("[Bazaar] Your Buy Order for 64x Wheat was filled!");
        assertEquals("", game.lastLine());
        game.kernel().settings().set(ALERT_FILLED, true);
        chat("[Bazaar] Buy Order Setup! 10x Coal for 44 coins.");
        chat("[Bazaar] Your Buy Order for 10x Coal was filled!");
        assertEquals("Buy order filled · Coal ×10", game.lastLine());
    }

    @Test
    void menuOnlyFillAndJoinReminder() {
        profile(1);
        menu(false);
        menu(true);
        assertEquals(List.of("items.bazaar_order_filled"), events);
        game.services().flush();
        healthy();
        lines.clear();
        start();
        profile(1);
        assertEquals(List.of("1 Bazaar order ready to claim"), lines);
        game.ticks(100);
        profile(2);
        profile(1);
        assertEquals(1, lines.size());
        assertEquals(1, value(CLAIMABLE));
    }

    @Test
    void pendingSellAndTimeout() {
        chat("[Bazaar] Buy Order Setup! 64x Wheat for 320 coins!");
        now += 120001;
        chat("[Bazaar] Sell Offer Setup! 8x Red Sand for 1,012.8 coins.");
        profile(1);
        assertEquals(1, value(OPEN));
        assertEquals(1013, value(OFFER_VALUE));
        chat("[Bazaar] Sell Offer Cancelled! Refunded 8x Red Sand!");
        assertEquals(0, value(OPEN));
    }

    @Test
    void tooltipOnlyInOrderList() {
        profile(1);
        chat("[Bazaar] Buy Order Setup! 1,500x Wheat for 7,500 coins!");
        now += 52 * OrderBook.HOUR;
        var item = BazaarOrdersTest.item("BUY", "Filled: 1.2k/1.5k (80%)");
        var slot = new SlotItem(11, "minecraft:wheat", "WHEAT", 1, GameText.of(item.name()),
                item.lore().stream().map(GameText::of).toList());
        game.accept(new Facts.MenuOpened(2, GameText.of("Your Bazaar Orders"), 54));
        assertEquals(1, value(OPEN));
        game.accept(new Facts.MenuContents(2, List.of(slot)));
        now += 3 * OrderBook.HOUR;
        var tips = game.services().tooltips();
        assertTrue(tips.lines(item).stream().anyMatch(t -> t.text().equals("Placed 2d 7h ago · last fill 3h ago")));
        game.kernel().settings().set(TOOLTIP, false);
        assertTrue(tips.lines(item).stream().noneMatch(t -> t.text().startsWith("Placed ")));
        game.kernel().settings().set(TOOLTIP, true);
        game.accept(new Facts.MenuClosed(2));
        assertTrue(tips.lines(item).stream().noneMatch(t -> t.text().startsWith("Placed ")));
    }

    @Test
    void timerWarningsOnce() {
        profile(1);
        menu(false);
        game.kernel().settings().set(ALERT_STALE, true);
        now += 25 * OrderBook.HOUR;
        game.ticks(1200);
        assertEquals(1, value(STALE));
        now += 133 * OrderBook.HOUR;
        game.ticks(2400);
        assertEquals(List.of("items.bazaar_order_stale", "items.bazaar_order_expiring"), events);
        assertEquals(2, lines.size());
    }

    @Test
    void ownBuyOrdersForOtherFeatures() {
        game.prices().name("WHEAT", "Wheat");
        profile(1);
        menu(false);
        chat("[Bazaar] Buy Order Setup! 10x Coal for 44 coins.");
        assertEquals(List.of(64L, 10L), values.get(BUYING).orElseThrow().orders().stream().map(o -> o.amount()).toList());
        // A co-op names everybody: only the one this player set up counts.
        game.accept(new Facts.MenuOpened(1, GameText.of("Co-op Bazaar Orders"), 54));
        game.accept(new Facts.MenuContents(1, List.of(order("BUY Wheat", "64x", "5", "Cloud9"),
                order("BUY Coal", "10x", "4.4", "BlueJay"))));
        assertEquals(List.of("Coal"), values.get(BUYING).orElseThrow().orders().stream().map(o -> o.name()).toList());
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(1, values.get(BUYING).orElseThrow().orders().size());
        now += 169 * OrderBook.HOUR;
        refresh(4);
        assertEquals(0, values.get(BUYING).orElseThrow().orders().size());
        profile(2);
        assertTrue(values.get(BUYING).orElseThrow().orders().isEmpty());
    }

    @Test
    void playersInAnOrderHideOnRequest() {
        game.services().setParty(new io.github.maltenn.skyblockultimate.api.skyblock.Party() {
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { return false; }
            @Override public Optional<String> localName() { return Optional.of("Cloud9"); }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<io.github.maltenn.skyblockultimate.api.world.Vec3> position(String uuid) {
                return Optional.empty();
            }
        });
        var mine = BazaarMenusTest.button("BUY Wheat", "Order amount: 64x", "Price per unit: 5 coins", "", "Vendors:",
                "10x [VIP] Ann", "", "By: [MVP+] Cloud9", "", "Click to view options!");
        var theirs = BazaarMenusTest.button("SELL Coal", "Offer amount: 64x", "Price per unit: 5 coins", "", "By: BlueJay");
        var own = BazaarMenusTest.menu("Co-op Bazaar Orders", mine);
        var tips = game.services().tooltips();
        assertTrue(tips.hiddenLore(own, mine).isEmpty());
        game.kernel().settings().set(HIDE_PARTNERS, true);
        assertEquals("{3, 4, 5}", tips.hiddenLore(own, mine).toString());
        game.kernel().settings().set(HIDE_OWNER, true);
        assertEquals("{3, 4, 5, 6, 7}", tips.hiddenLore(own, mine).toString());
        var shared = BazaarMenusTest.menu("Co-op Bazaar Orders", mine, theirs);
        assertEquals("{3, 4, 5}", tips.hiddenLore(shared, mine).toString(), "the owner matters in a mixed list");
        assertTrue(tips.hiddenLore(BazaarMenusTest.menu("Storage", mine), mine).isEmpty());
        // An order as the live recordings show it: what to claim stays, every name goes.
        var recorded = BazaarMenusTest.button("BUY Enchanted String", "Worth 7,000 coins", "", "Order amount: 1,000x",
                "Filled: 39/1k (4%)", "", "Price per unit: 7 coins", "", "Vendors:", "- 28x [VIP] Player1 26m ago",
                "- 4x Player2 27m ago", " + 4 others", "", "By: [MVP+] Cloud9", "", "You have 39 items to claim!");
        assertEquals("{7, 8, 9, 10, 11, 12, 13}",
                tips.hiddenLore(BazaarMenusTest.menu("Co-op Bazaar Orders", recorded), recorded).toString());
    }

    private SlotItem order(String name, String amount, String price, String owner) {
        return new SlotItem(name.length(), "minecraft:wheat", null, 1, GameText.of(name),
                List.of(GameText.of("Order amount: " + amount), GameText.of("Price per unit: " + price + " coins"),
                        GameText.of("By: " + owner)));
    }

    @Test
    void ordersWaitForTheEndOfARunAndAClaimedOneIsNotTold() {
        profile(1);
        menu(false);
        game.warp("mini2", "dungeon", "Apple", "00000000-0000-0000-0000-000000000001");
        refresh(6);
        refresh(6);
        assertEquals(List.of("items.bazaar_order_outbid"), events.stream().distinct().toList());
        assertEquals(List.of(), lines);
        menu(false);
        game.warp("mini3", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(100);
        assertEquals(List.of(), lines, "he looked at his orders");
        assertEquals(0, game.said().stream().filter(s -> s.contains("Outbid") || s.contains("Undercut")).count(), game.said().toString());
    }
}
