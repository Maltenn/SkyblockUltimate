package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AuctionPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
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

class AuctionsTest {
    private static final String BID = "Bid of 1,000,000 coins placed for Hyperion!";
    private static final String OUT = "[Auction] [MVP++] Alex outbid you by 100,000 coins for Hyperion CLICK";
    private static final String FIRST = "Profile ID: aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String SECOND = "Profile ID: bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private record Event(String id, Map<String, Object> fields) {}

    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-14T16:20:00Z");
    private final List<Event> events = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        settings.set(EventTimers.REMIND, false);
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("auction.")) events.add(new Event(id.value(), fields));
        });
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void menu(String title, String... lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(13, "minecraft:iron_sword", "HYPERION", 1,
                GameText.of("Hyperion"), List.of(lore).stream().map(GameText::of).toList()))));
        game.accept(new Facts.MenuClosed(1));
    }

    private Object value(String key) {
        return game.session().values().get(Id.of("auctions." + key)).orElse(null);
    }

    private String stored() {
        return game.services().trackers().tracker(Id.of("auctions")).label("bids").orElse("");
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    @Test
    void rankIsSeparateFromNamesAndPetLevelsStayOnItems() {
        for (String rank : List.of("", "[VIP+] ")) {
            var out = AuctionPatterns.OUTBID.compiled().matcher(OUT.replace("[MVP++] ", rank));
            assertTrue(out.matches());
            assertEquals("Alex", out.group("bidder"));
            assertEquals("Hyperion", out.group("item"));
            var sold = AuctionPatterns.SOLD.compiled().matcher("[Auction] " + rank + "Sky bought Book for 50 coins CLICK");
            assertTrue(sold.matches());
            assertEquals("Sky", sold.group("buyer"));
            var collected = AuctionPatterns.COLLECTED.compiled().matcher(
                    "You collected 1,732,500 coins from selling [Lvl 18] Griffin to " + rank + "Sky in an auction!");
            assertTrue(collected.matches());
            assertEquals("Sky", collected.group("buyer"));
            assertEquals("[Lvl 18] Griffin", collected.group("item"));
        }
        assertTrue(AuctionPatterns.BID_PLACED.compiled().matcher(BID).matches());
        assertFalse(AuctionPatterns.OUTBID.compiled().matcher("Sky: " + OUT).matches());
    }

    @Test
    void knownBidUsesMenuIdAndWarnsNearEnd() {
        game.prices().lowestBin("HYPERION", 1000000);
        menu("Auction View", "Top bid: 900,000 coins", "Bidder: [VIP] Sky", "Ends in: 1m 59s");
        assertEquals(false, value("happening"));
        chat(BID);
        assertEquals(1L, value("leading"));
        assertEquals(119L, value("next_end_seconds"));
        chat(OUT);
        assertEquals(0L, value("leading"));
        assertEquals("Hyperion", value("last_outbid_item"));
        assertEquals(100000L, value("last_outbid_by"));
        assertEquals(List.of(new Event("auction.outbid", Map.of("item", "Hyperion", "bidder", "Alex",
                "by", 100000L, "top_bid", 1100000L))), events);
        assertEquals(List.of("title Outbid on Hyperion", "chat [SBU] Alex bid 100,000 more · top bid 1,100,000 · 10% over lowest BIN",
                "sound WARNING"), game.alerts());
        assertTrue(game.hud().previewSize(Id.of("everyday.auctions")).width() > 0);
    }

    @Test
    void oneAbsurdListingIsNoLowestPrice() {
        game.prices().lowestBin("HYPERION", 90_000_000).averageBin("HYPERION", 3, 1_000_000);
        menu("Auction View", "Top bid: 900,000 coins", "Bidder: [VIP] Sky", "Ends in: 1m 59s");
        chat(BID);
        chat(OUT);
        assertTrue(game.alerts().contains(
                "chat [SBU] Alex bid 100,000 more · top bid 1,100,000 · 10% over the usual price"), game.alerts().toString());
    }

    @Test
    void aStarredItemIsNotCalledDearAgainstAPlainOne() {
        game.prices().lowestBin("HYPERION", 1_000_000);
        menu("Auction View", "Top bid: 900,000 coins", "Bidder: [VIP] Sky", "Ends in: 1m 59s");
        chat(BID.replace("Hyperion", "Hyperion ✪✪✪✪✪"));
        chat(OUT.replace("Hyperion", "Hyperion ✪✪✪✪✪"));
        assertEquals(1L, value("outbid"));
        assertTrue(game.alerts().stream().noneMatch(line -> line.startsWith("chat ")), game.alerts().toString());
    }

    @Test
    void unknownBidDoesNotInventAPriceAndCardSleepsAfterOneMinute() {
        chat(OUT);
        assertEquals(0L, events.getFirst().fields.get("top_bid"));
        assertEquals(List.of("title Outbid on Hyperion", "sound PING"), game.alerts());
        assertEquals(true, value("happening"));
        advance(60);
        assertEquals(false, value("happening"));
    }

    @Test
    void quickRebidUpdatesTheCardEvenWhenTheSecondNoticeIsSuppressed() {
        chat(OUT);
        chat(BID);
        chat(OUT);
        assertEquals(0L, value("leading"));
        assertEquals(1L, value("outbid"));
        assertEquals(1, events.size());
        assertTrue(stored().contains("1100000"));
    }

    @Test
    void duplicateWindowIsPerBidderAndTitleCooldownPerItem() {
        chat(OUT);
        advance(4);
        chat(OUT.replace("[MVP++] ", ""));
        assertEquals(1L, value("outbid"));
        chat(OUT.replace("Alex", "Sky"));
        advance(1);
        chat(OUT);
        assertEquals(3, events.size());
        assertEquals(2, game.alerts().size());
        chat(OUT.replace("Hyperion", "Book"));
        assertEquals(4, game.alerts().size());
        advance(25);
        chat(OUT);
        assertEquals(5L, value("outbid"));
        assertEquals(6, game.alerts().size());
    }

    @Test
    void labelsAndWarningFollowProfileAndExpireTenMinutesAfterEnd() {
        chat(FIRST);
        menu("(1/2) Your Bids", "Top bid: 1,000,000 coins", "Bidder: You", "Ends in: 11m");
        assertTrue(stored().contains("HYPERION"));
        assertEquals(false, value("happening"));
        advance(60);
        assertEquals(true, value("happening"));
        chat(SECOND);
        assertEquals("", stored());
        assertEquals(0L, value("leading"));
        chat(OUT);
        assertEquals(0L, events.removeFirst().fields.get("top_bid"));
        chat(FIRST);
        assertEquals(0L, value("outbid"));
        advance(540);
        assertEquals(List.of(new Event("auction.ending_soon",
                Map.of("item", "Hyperion", "seconds", 60L, "leading", true))), events);
        menu("Your Bids", "Status: Leading", "Ends in: 60s");
        chat(SECOND);
        chat(FIRST);
        advance(1);
        assertEquals(1, events.size());
        advance(59);
        assertEquals(0L, value("leading"));
        assertTrue(stored().contains("Hyperion"));
        advance(600);
        assertEquals("", stored());
    }

    @Test
    void menuReconcilesOutbidAndExpiryQuietly() {
        chat(BID);
        menu("Your Bids", "Top bid: 1,200,000 coins", "Bidder: [VIP] Sky", "Ends in: 45s");
        assertEquals(0L, value("leading"));
        assertEquals(45L, value("next_end_seconds"));
        assertTrue(events.isEmpty());
        menu("Manage Auctions", "Status: Expired!");
        menu("BIN Auction View", "Status: Expired!");
        assertEquals(List.of(), game.alerts(), "the menu shows it already");
        assertEquals(false, value("happening"));
    }

    @Test
    void saleAndCollectionHaveIndependentFieldsAndOnlySaleCounts() {
        chat("[Auction] [VIP] Sky bought Atmospheric Filter for 2,650,000 coins CLICK");
        chat("You collected 2,500,000 coins from selling Atmospheric Filter to Sky in an auction!");
        assertEquals(List.of(new Event("auction.sold", Map.of("item", "Atmospheric Filter",
                        "buyer", "Sky", "coins", 2650000L)),
                new Event("auction.collected", Map.of("item", "Atmospheric Filter", "coins", 2500000L))), events);
        assertEquals(2650000L, value("sold_coins"));
        assertEquals(List.of(), game.alerts(), "Hypixel's line says it, with the button");
    }

    @Test
    void quietSettingsKeepTriggersAndRespectCustomThreshold() {
        settings.set(Auctions.ENDING_SOON, false);
        settings.set(Auctions.WARN, 10L);
        settings.set(Auctions.OUTBID, false);
        settings.set(Auctions.SOLD, false);
        menu("Your Bids", "Your bid: 500 coins", "Top bid: 500 coins by [VIP] Sky", "Ends in: 11s");
        assertTrue(events.isEmpty());
        advance(1);
        chat(OUT);
        chat("[Auction] Sky bought Book for 1 coin CLICK");
        assertEquals(List.of("auction.ending_soon", "auction.outbid", "auction.sold"),
                events.stream().map(Event::id).toList());
        assertTrue(game.alerts().isEmpty());
    }

    private static SlotItem listing(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:iron_sword", null, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private void manage(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void endedAndExpiredAuctionsAreMarkedInTheirMenus() {
        var sold = new io.github.maltenn.skyblockultimate.api.skyblock.MenuItem(13, "minecraft:iron_sword",
                java.util.Optional.of("HYPERION"), 1, "Hyperion", List.of("Sold for: 5 coins", "Status: Sold!"));
        var expired = new io.github.maltenn.skyblockultimate.api.skyblock.MenuItem(14, "minecraft:iron_sword",
                java.util.Optional.of("HYPERION"), 1, "Hyperion", List.of("Status: Expired!"));
        var outbid = new io.github.maltenn.skyblockultimate.api.skyblock.MenuItem(15, "minecraft:iron_sword",
                java.util.Optional.of("HYPERION"), 1, "Hyperion", List.of("You have been outbid!"));
        var running = new io.github.maltenn.skyblockultimate.api.skyblock.MenuItem(16, "minecraft:iron_sword",
                java.util.Optional.of("HYPERION"), 1, "Hyperion", List.of("Ends in: 45s"));
        var own = new io.github.maltenn.skyblockultimate.api.skyblock.Menu("manage_auctions", "Manage Auctions",
                java.util.Optional.empty(), 54, List.of(sold, expired, outbid, running));
        var bids = new io.github.maltenn.skyblockultimate.api.skyblock.Menu("your_bids", "Your Bids",
                java.util.Optional.empty(), 54, List.of(sold, expired, outbid, running));
        var other = new io.github.maltenn.skyblockultimate.api.skyblock.Menu("auction_view", "Auction View",
                java.util.Optional.empty(), 54, List.of(sold));
        assertEquals(0x6050FA7B, Auctions.mark(sold, own).orElseThrow().highlight().getAsInt());
        assertEquals(0x60F7768E, Auctions.mark(expired, own).orElseThrow().highlight().getAsInt());
        assertTrue(Auctions.mark(outbid, own).isEmpty());
        assertTrue(Auctions.mark(running, own).isEmpty());
        assertEquals(0x60FF9E64, Auctions.mark(outbid, bids).orElseThrow().highlight().getAsInt());
        assertTrue(Auctions.mark(sold, other).isEmpty());
    }

    @Test
    void ownListingThatRunsOutIsToldOnceAlsoAfterAWarp() {
        chat(FIRST);
        manage("Manage Auctions",
                listing(10, "Hyperion", "Buy it now: 870,000,000 coins", "Ends in: 10m 5s"),
                listing(11, "Hyperion", "Buy it now: 880,000,000 coins", "Ends in: 1h 0m 0s"),
                listing(12, "Book", "Buy it now: 5,000 coins", "Status: Sold!"),
                listing(48, "Go Back", "To Auction House"));
        assertEquals(2L, value("listings"));
        game.warp("mini2", "hub", "Apple", "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        chat(FIRST);
        assertEquals(2L, value("listings"));
        advance(604);
        assertEquals(List.of(), game.alerts());
        advance(1);
        assertEquals(List.of("title Hyperion: auction over, collect at the Auction House"), game.alerts());
        assertEquals(List.of(new Event("auction.listing_ended", Map.of("item", "Hyperion", "price", 870000000L))), events);
        advance(60);
        assertEquals(1, game.alerts().size());
        assertEquals(1L, value("listings"));
    }

    @Test
    void soldListingIsNotToldAgainAndTheRightOneGoes() {
        manage("Manage Auctions",
                listing(10, "Hyperion", "Buy it now: 870,000,000 coins", "Ends in: 5m 0s"),
                listing(11, "Hyperion", "Buy it now: 880,000,000 coins", "Ends in: 6m 0s"));
        settings.set(Auctions.SOLD, false);
        chat("[Auction] Sky bought Hyperion for 870,000,000 coins CLICK");
        assertEquals(1L, value("listings"));
        advance(301);
        assertEquals(1, events.size());
        chat("[Auction] Sky bought Hyperion for 880,000,000 coins CLICK");
        advance(301);
        assertEquals(List.of("auction.sold", "auction.sold"), events.stream().map(Event::id).toList());
    }

    @Test
    void daysOnTheCountdownWaitForTheLatestEndAndPagesAdd() {
        manage("(1/2) Manage Auctions", listing(10, "Hyperion", "Buy it now: 870,000,000 coins", "Ends in: 1d 3h"));
        manage("(2/2) Manage Auctions", listing(10, "Book", "Starting bid: 5,000 coins", "Ends in: 1d 3h"));
        assertEquals(2L, value("listings"));
        advance(27 * 3600 + 3599);
        assertEquals(List.of(), game.alerts());
        advance(1);
        assertEquals(List.of("title 2 auctions over, collect at the Auction House"), game.alerts());
        manage("Manage Auctions", listing(10, "Book", "Starting bid: 5,000 coins", "Ends in: 2d"));
        manage("Manage Auctions", listing(48, "Go Back", "To Auction House"));
        assertEquals(0L, value("listings"));
    }

    @Test
    void bidReadDaysAheadSaysWhatIsKnown() {
        chat(FIRST);
        menu("Your Bids", "Top bid: 1,000,000 coins", "Bidder: You", "Ends in: 1d 3h");
        advance(27 * 3600 - 60);
        assertEquals(List.of("title Hyperion · your bid leads, ends within 1h 1m"), game.alerts());
        assertEquals(1L, value("leading"));
        advance(1800);
        assertEquals(1L, value("leading"), "it may still run");
        game.warp("mini2", "hub", "Apple", "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        assertEquals(1L, value("leading"));
        menu("Your Bids", "Top bid: 1,000,000 coins", "Bidder: You", "Ends in: 5m 0s");
        advance(250);
        assertEquals("title Hyperion · your bid leads, ends in 50s", game.alerts().getLast());
        advance(50);
        assertEquals(0L, value("leading"));
    }

    @Test
    void anUnclaimedExpiredAuctionInTheOpenMenuIsNoNews() {
        menu("Manage Auctions", "Status: Expired!");
        for (int visit = 0; visit < 4; visit++) {
            advance(900);
            menu("Manage Auctions", "Status: Expired!");
        }
        assertEquals(List.of(), game.alerts(), "the player is looking at it");
    }

    @Test
    void anotherPlayersExpiredAuctionIsNotAnnounced() {
        menu("BIN Auction View", "Status: Expired!");
        assertEquals(List.of(), game.alerts());
        menu("Manage Auctions", "Status: Expired!");
        assertEquals(List.of(), game.alerts(), "the player is looking at it");
    }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", "00000000-0000-0000-0000-000000000001");
    }

    @Test
    void newsOfARunComesOnOneCardAfterIt() {
        warp("mini2", "dungeon");
        assertEquals("dungeon run", game.session().values().get(InFight.WHAT).orElse(""));
        chat(OUT);
        chat("[Auction] Sky bought Book for 1,000,000 coins CLICK");
        chat("[Auction] Sky bought Atmospheric Filter for 2,650,000 coins CLICK");
        chat("You collected 2,500,000 coins from selling Atmospheric Filter to Sky in an auction!");
        advance(5);
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of("auction.outbid", "auction.sold", "auction.sold", "auction.collected"),
                events.stream().map(Event::id).toList(), "rules hear it at once");
        warp("mini3", "hub");
        game.ticks(100);
        assertEquals(List.of("title While you fought · Outbid on Hyperion · Sold Book for 1M", "sound BELL"), game.alerts());
        game.ticks(400);
        assertEquals(2, game.alerts().size());
    }

    @Test
    void theNextRunStillLetsTheNewsOutAndABidAgainSettlesIt() {
        warp("mini2", "dungeon");
        chat(OUT);
        chat("[Auction] Sky bought Book for 1,000,000 coins CLICK");
        game.services().triggers().fire(Id.of("dungeon.run_finished"), Map.of());
        chat(BID);
        game.ticks(80);
        assertEquals(List.of("title While you fought · Sold Book for 1M", "sound BELL"), game.alerts());
        warp("mini4", "dungeon");
        assertTrue(InFight.now(game.session().values()), "a new run on another server");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slay the boss!"))));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 1"))));
        warp("mini5", "hub");
        assertFalse(InFight.now(game.session().values()));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slay the boss!"))));
        assertEquals("slayer boss", game.session().values().get(InFight.WHAT).orElse(""));
    }

    @Test
    void inACoopTheyMayBeCollectedAlready() {
        game.warp("mini2", "hub", "Apple (Co-op)", "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        chat("[Auction] Sky bought Book for 5,000 coins CLICK");
        advance(3600);
        assertEquals(null, value("to_collect_seen_days"));
        advance(2 * 86_400);
        assertEquals(1L, value("to_collect"));
        assertEquals(2L, value("to_collect_seen_days"));
        chat("[Auction] Sky bought Hyperion for 870,000,000 coins CLICK");
        advance(60);
        var claims = new AuctionClaims();
        claims.restore(game.services().trackers().tracker(Id.of("auctions")).label("to_collect").orElse(""));
        assertEquals(new AuctionClaims.Part(1, 870_000_000, 0), claims.part(false, now.getEpochSecond()), "a sale from a minute ago");
        assertEquals(new AuctionClaims.Part(1, 5_000, 2), claims.part(true, now.getEpochSecond()));
        assertEquals(2L, value("to_collect_seen_days"));
        game.warp("mini3", "hub", "Apple", "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        advance(1);
        assertEquals(null, value("to_collect_seen_days"), "nobody else could");
    }

    @Test
    void whatWaitsAtTheAuctionHouseStaysUntilItIsCollected() {
        chat(FIRST);
        chat("[Auction] Sky bought Hyperion for 870,000,000 coins CLICK");
        chat("[Auction] Sky bought Book for 5,000 coins CLICK");
        assertEquals(2L, value("to_collect"));
        assertEquals(870_005_000L, value("to_collect_coins"));
        assertEquals(true, value("happening"));
        game.warp("mini2", "hub", "Apple", "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        advance(3600);
        assertEquals(2L, value("to_collect"), "an hour and a warp later");
        chat("You collected 861,300,000 coins from selling Hyperion to Sky in an auction!");
        assertEquals(1L, value("to_collect"));
        assertEquals(5_000L, value("to_collect_coins"));
        chat(SECOND);
        assertEquals(0L, value("to_collect"), "another profile's auctions");
        chat(FIRST);
        assertEquals(1L, value("to_collect"));
        advance(14 * 86_400);
        assertEquals(0L, value("to_collect"), "too long ago to be sure");
        assertEquals(false, value("happening"));
    }

    @Test
    void manageAuctionsIsTheTruthForWhatWaits() {
        chat("[Auction] Sky bought Hyperion for 870,000,000 coins CLICK");
        manage("Manage Auctions", listing(10, "Hyperion", "Buy it now: 870,000,000 coins", "Status: Sold!"),
                listing(11, "Book", "Buy it now: 5,000 coins", "Status: Expired!"),
                listing(12, "Bow", "Buy it now: 9,000 coins", "Ends in: 5m 0s"), listing(48, "Go Back", "To Auction House"));
        assertEquals(2L, value("to_collect"));
        assertEquals(870_000_000L, value("to_collect_coins"), "an expired one brings nothing");
        advance(301);
        assertEquals(3L, value("to_collect"));
        assertEquals(null, value("to_collect_coins"), "the menu has to say whether the bow sold");
        chat("[Auction] Sky bought Bow for 9,000 coins CLICK");
        assertEquals(3L, value("to_collect"), "one bow, not two");
        assertEquals(870_009_000L, value("to_collect_coins"));
        manage("BIN Auction View", listing(13, "Book", "Status: Expired!"));
        assertEquals(2L, value("to_collect"), "taken back, as far as anybody can tell");
        manage("Manage Auctions", listing(48, "Go Back", "To Auction House"));
        assertEquals(0L, value("to_collect"));
    }

    @Test
    void anAuctionOpenedFromManageAuctionsIsHandled() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Manage Auctions"), 54));
        game.accept(new Facts.MenuContents(1, List.of(listing(10, "Hyperion", "Buy it now: 7 coins", "Status: Sold!"),
                listing(11, "Book", "Buy it now: 5 coins", "Status: Expired!"))));
        // The game opens the next menu without closing this one.
        manage("BIN Auction View", listing(13, "Book", "Status: Expired!"));
        assertEquals(1L, value("to_collect"));
    }

    @Test
    void oneOfTwoSoldAuctionsWithTheSameNameIsCollected() {
        manage("Manage Auctions", listing(10, "Enchanted Book", "Buy it now: 7,000 coins", "Status: Sold!"),
                listing(11, "Enchanted Book", "Buy it now: 5,000 coins", "Status: Sold!"));
        manage("BIN Auction View", listing(13, "Enchanted Book", "Buy it now: 7,000 coins", "Status: Sold!"));
        chat("You collected 6,930 coins from selling Enchanted Book to Sky in an auction!");
        assertEquals(1L, value("to_collect"));
        assertEquals(5_000L, value("to_collect_coins"));
    }

    @Test
    void aRunEndsWithItsLastLineWithoutTheDungeonFeatures() {
        warp("mini2", "dungeon");
        chat("Guild > Sky: Team Score: 300 (S+)");
        assertEquals("dungeon run", game.session().values().get(InFight.WHAT).orElse(""));
        chat("                         Team Score: 300 (S+)");
        assertFalse(InFight.now(game.session().values()));
        warp("mini3", "kuudra");
        assertEquals("Kuudra run", game.session().values().get(InFight.WHAT).orElse(""));
        chat("                              KUUDRA DOWN!");
        assertFalse(InFight.now(game.session().values()));
    }

    @Test
    void anAuctionThatEndedInARunIsNotToldOnceItIsCollected() {
        warp("mini1", "hub");
        manage("Manage Auctions", listing(10, "Book", "Buy it now: 5,000 coins", "Ends in: 1m 0s"),
                listing(11, "Bow", "Buy it now: 9,000 coins", "Ends in: 1m 0s"));
        warp("mini2", "dungeon");
        advance(70);
        assertEquals(2L, value("to_collect"));
        chat("[Auction] Sky bought Bow for 9,000 coins CLICK");
        chat("You collected 4,950 coins from selling Book to Sky in an auction!");
        warp("mini3", "hub");
        game.ticks(100);
        assertEquals(List.of("title While you fought · Sold Bow for 9k", "sound BELL"), game.alerts());
    }

    @Test
    void pagesOfManageAuctionsKeepTheirOwn() {
        manage("(1/2) Manage Auctions", listing(10, "Hyperion", "Top bid: 7 coins", "Status: Ended!"));
        manage("(2/2) Manage Auctions", listing(10, "Book", "Top bid: 5 coins", "Status: Sold!"));
        assertEquals(12L, value("to_collect_coins"));
        manage("(1/2) Manage Auctions", listing(11, "Bow", "Ends in: 5m 0s"));
        assertEquals(1L, value("to_collect"));
        settings.set(Auctions.COLLECT, false);
        advance(1);
        assertEquals(false, value("happening"));
        assertEquals(1L, value("to_collect"), "the other cards still know");
    }
}
