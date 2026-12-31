package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CustomProfitTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private String clipboard;
    private final List<Map<String, Object>> gains = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "mining_3", "Apple", APPLE);
        game.prices().name("COAL", "Coal").name("ENCHANTED_COAL", "Enchanted Coal").name("ICE", "Ice")
                .npc("COAL", 2).bazaar("COAL", 8, 6).lowestBin("COAL", 12);
        game.services().modCommands().installClipboard(() -> clipboard, text -> clipboard = text);
        game.services().triggers().listen(Id.of("everyday.custom_profit_gain"), gains::add);
        values = game.session().values();
        settings = game.kernel().settings();
        now = now.plusSeconds(4);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private String run(String input) {
        var reply = game.services().modCommands().run("profit " + input);
        assertTrue(reply.done(), input + " " + reply.text());
        return reply.text();
    }

    private void reject(String input) {
        assertFalse(game.services().modCommands().run("profit " + input).done(), input);
    }

    private void make(String name) {
        run("new " + name);
        run("add " + name + " Coal");
    }

    private void post(Event event) { game.kernel().events().post(event); }
    private void gain(int count) { post(new ItemGained("COAL", "COAL", "Coal", count)); game.ticks(1); }
    private void area(String area) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + area))));
    }
    private void sack(String... lines) {
        post(new ChatReceived("[Sacks] +1,187 items, -1,280 items. (Last 17s.)", List.of(lines)));
    }
    private long items(String id) { return values.get(ValueKey.of("profit." + id + ".items", Long.class)).orElse(-1L); }
    private double coins(String key) { return values.get(ValueKey.of("profit.mine." + key, Double.class)).orElseThrow(); }
    private CustomProfit.Panel card() { return values.get(CustomProfit.CARD).orElseThrow(); }

    @Test void answersNameTheWordsOfTheHelp() {
        make("Mine");
        var modCommands = game.services().modCommands();
        assertEquals("No /sbu profit nonsense. Try /sbu profit list, or see /sbu help profit", modCommands.run("profit nonsense").text());
        assertEquals("Type only /sbu profit import", modCommands.run("profit import now").text());
        // The usual words reach the command as its own, so asking twice still deletes.
        assertEquals("Type it again within 10 seconds to delete Mine", run("remove Mine"));
        assertEquals("Deleted Mine", run("remove Mine"));
    }

    @Test void liveModeAreasAndCorrectionsAway() {
        area("Village");
        make("Mine");
        run("here Mine");
        assertTrue(settings.get(CustomProfit.TRACKERS).contains("dwarven_mines"));
        gain(6);
        assertEquals(6, items("mine"));
        area("Bank");
        post(new ItemLost("COAL", "COAL", "Coal", 2));
        game.ticks(1);
        gain(7);
        assertEquals(4, items("mine"));
        assertTrue(values.get(CustomProfit.CARD).isEmpty());
        now = now.plusSeconds(16);
        sack("+4 Coal (Mining Sack)");
        assertEquals(8, items("mine"));
        now = now.plusSeconds(2);
        sack("+5 Coal (Mining Sack)");
        assertEquals(8, items("mine"));
        run("anywhere Mine");
        gain(1);
        assertEquals(9, items("mine"));
    }

    @Test void warpWindowAndProfile() {
        make("Mine");
        run("here Mine");
        gain(3);
        game.warp("mini2", "hub", "Apple", APPLE);
        gain(90);
        sack("+7 Coal (Mining Sack)");
        assertEquals(10, items("mine"));
        now = now.plusSeconds(20);
        gain(4);
        sack("+2 Coal (Mining Sack)");
        assertEquals(10, items("mine"));
        game.warp("mini3", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        sack("+2 Coal (Mining Sack)");
        assertEquals(0, items("mine"));
        assertEquals(0, coins("total"));
    }

    @Test void shardsCountFromChat() {
        game.prices().name("SHARD_BIRRIES", "Birries Shard").npc("SHARD_BIRRIES", 100);
        run("new Mine");
        run("add Mine Birries Shard");
        game.accept(new Facts.Chat(GameText.of("CHARM! You charmed the Birries and received 3 Birries Shards!"), false));
        now = now.plusMillis(600);
        game.ticks(20);
        assertEquals(3, items("mine"));
        game.accept(new Facts.Chat(GameText.of("FUSION! You obtained Birries Shard x2!"), false));
        game.accept(new Facts.Chat(GameText.of("You sent 2 Birries Shards to your Hunting Box."), false));
        now = now.plusMillis(600);
        game.ticks(20);
        assertEquals(3, items("mine"), "fused and moved shards are not found");
    }

    @Test void transfersMenuAndRebound() {
        make("Mine");
        post(new InventoryShifted(Map.of("COAL", 50)));
        assertEquals(0, items("mine"));
        now = now.plusSeconds(40);
        gain(6);
        now = now.plusSeconds(30);
        post(new ChatReceived("[Sacks] -6 items. (Last 30s.)", List.of("-6 Coal (Mining Sack)")));
        assertEquals(0, items("mine"));
        post(new ItemLost("COAL", "COAL", "Coal", 8));
        gain(8);
        assertEquals(0, items("mine"));
        post(new ItemLost("COAL", "COAL", "Coal", 12));
        game.ticks(1);
        now = now.plusSeconds(30);
        sack("+12 Coal (Mining Sack)");
        assertEquals(0, items("mine"));
        sack("+5 Coal (Mining Sack)");
        assertEquals(5, items("mine"));
    }

    @Test void pickupMovedIntoSackOnceAndWithdrawnElsewhere() {
        make("Mine");
        gain(5);
        post(new ItemLost("COAL", "COAL", "Coal", 5));
        game.ticks(1);
        now = now.plusSeconds(30);
        sack("+5 Coal (Mining Sack)");
        assertEquals(5, items("mine"));
        sack("+10 Coal (Mining Sack)", "-10 Coal (Mining Sack)");
        assertEquals(5, items("mine"));
        run("here Mine");
        gain(9);
        game.warp("mini2", "hub", "Apple", APPLE);
        now = now.plusSeconds(30);
        post(new ChatReceived("[Sacks] -9 items. (Last 30s.)", List.of("-9 Coal (Mining Sack)")));
        assertEquals(5, items("mine"));
    }

    @Test void cardFollowsLatestGainAndClickThenGoesQuiet() {
        var id = Id.of("everyday.custom_profit");
        make("Mine");
        run("new Cold");
        run("add Cold Ice");
        var active = game.hud().widget(id).happening();
        assertFalse(active.test(values));
        gain(2);
        assertEquals("Mine", card().name());
        now = now.plusSeconds(1);
        post(new ItemGained("ICE", "ICE", "Ice", 1));
        game.ticks(1);
        assertEquals("Cold", card().name());
        assertTrue(game.hud().click(id));
        assertEquals("Mine", card().name());
        assertTrue(active.test(values));
        now = now.plusSeconds(181);
        game.ticks(20);
        assertFalse(active.test(values));
    }

    @Test void strictSizesAndCodeFields() {
        String json = """
                {"id":"mine","name":"Mine","items":{"COAL":"inherit"},"price":"sell","places":{}}
                """;
        for (String bad : List.of(json.replace("mine", "a.b"), json.replace("COAL", "bad id"),
                json.replace("sell", "-5"), json.replace("inherit", "NaN"), json.replace("\"Mine\"", "5"),
                json.replace("\"places\"", "\"count\":10,\"places\""))) {
            clipboard = "sbu-profit1:" + Base64.getEncoder().encodeToString(bad.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            reject("paste");
        }
        for (int i = 0; i < 10; i++) make("Mine " + i);
        reject("new Extra");
        var map = new HashMap<String, String>();
        for (int i = 0; i < 61; i++) map.put("ITEM_" + i, "sell");
        assertThrows(IllegalArgumentException.class, () -> new ProfitBook.Spec("a", "A", "default", map, Map.of()));
    }

    @Test void compactionAndIncompleteRows() {
        make("Raw");
        make("Both");
        run("add Both ENCHANTED_COAL");
        run("new Product");
        run("add Product Enchanted Coal");
        run("new Neither");
        run("add Neither Ice");
        gain(100);
        sack("-25,600 Coal (Mining Sack)", "+160 Enchanted Coal (Mining Sack)",
                "+25,500 Coal (Mining Sack)", "and 2 other items");
        assertEquals(25600, items("raw"));
        assertEquals(160, items("both"));
        assertEquals(160, items("product"));
        assertEquals(0, items("neither"));
        assertTrue(card().partial());
        run("reset Raw");
        sack("+5 Coal (Mining Sack)", "damaged");
        assertEquals(5, items("raw"));
        assertTrue(card().partial());
    }

    @Test void personalCompactorBothOrders() {
        make("Both");
        make("Raw");
        run("add Both Enchanted Coal");
        var loss = new ItemLost("COAL", "COAL", "Coal", 160);
        var product = new ItemGained("ENCHANTED_COAL", "ENCHANTED_COAL", "Enchanted Coal", 1);
        for (boolean reverse : List.of(false, true)) {
            gain(160);
            post(reverse ? loss : product);
            post(reverse ? product : loss);
            game.ticks(1);
            assertEquals(reverse ? 2 : 1, items("both"));
            assertEquals(reverse ? 320 : 160, items("raw"));
        }
    }

    @Test void priceChangesAndTrigger() {
        make("Mine");
        gain(3);
        assertEquals(Map.of("tracker", "mine", "item", "Coal", "item_id", "COAL", "count", 3L, "value", 18.0), gains.getFirst());
        for (var source : Map.of("sell", 18, "offer", 24, "bin", 36, "npc", 6, "50", 150).entrySet()) {
            run("price Mine " + source.getKey());
            assertEquals(source.getValue().doubleValue(), coins("coins"));
        }
        run("price Mine Coal 3.5");
        assertEquals(10.5, coins("coins"));
        run("price Mine Coal default");
        game.prices().valuation(Valuation.NPC);
        post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertEquals(6, coins("coins"));
        now = now.plusSeconds(30);
        game.ticks(20);
        assertEquals(0, coins("per_hour"), "half a minute says nothing about an hour");
        now = now.plusSeconds(30);
        game.ticks(20);
        assertEquals(360, coins("per_hour"));
        run("reset Mine");
        assertEquals(6, coins("total"));
        assertEquals(0, coins("coins"));
        assertTrue(values.get(CustomProfit.CARD).isEmpty());
        assertEquals(1, gains.size());
    }

    @Test void unpricedAndFallback() {
        make("Mine");
        run("add Mine Ice");
        run("price Mine sell");
        post(new ItemGained("ICE", "ICE", "Ice", 2));
        game.ticks(1);
        assertEquals(1, card().missing());
        assertTrue(card().draw(true).toString().contains("No price"));
        game.prices().lowestBin("ICE", 20);
        post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertTrue(card().rows().getFirst().fallback());
        assertEquals(40, coins("coins"));
    }

    @Test void invalidCommandsAndSuggestions() {
        make("My mine");
        for (String input : List.of("what", "new", "new my MINE", "new " + "x".repeat(33),
                "add My mine", "add My mine held", "add My mine Coal", "drop My mine Ice", "drop My mine Coal",
                "price My mine Ice sell", "price My mine NaN", "price My mine 0", "here My mine extra",
                "anywhere none", "list extra", "reset", "delete", "copy unknown", "paste", "paste code")) reject(input);
        assertEquals(run("list"), run(""));
        var commands = game.services().modCommands();
        assertTrue(commands.run("profit add My mine Col").text().contains("Coal"));
        assertTrue(commands.suggest("profit add My").contains("profit add My mine"));
        assertTrue(commands.suggest("profit add My mine E").isEmpty());
        assertTrue(commands.suggest("profit add My mine En").contains("profit add My mine Enchanted Coal"));
        for (int i = 0; i < 30; i++) game.prices().name("ROCK_" + i, "Rock " + i);
        assertEquals(20, commands.suggest("profit add My mine Ro").size());
        values.publish(SkyblockValues.HELD_ITEM).set(AbilityLoreTest.item());
        run("add My mine held");
        assertTrue(run("list").contains("TEST_WAND"));
        run("drop My mine TEST_WAND");
    }

    @Test void shareDeleteAndRetire() {
        assertTrue(run("new Mine").contains("/sbu hud"));
        run("add Mine Coal");
        gain(4);
        run("copy Mine");
        assertTrue(clipboard.startsWith("sbu-profit1:"));
        run("paste");
        assertEquals(0, items("mine_2"));
        assertTrue(run("list").contains("Mine 2"));
        run("add Mine Ice");
        post(new ItemGained("ICE", "ICE", "Ice", 3));
        game.ticks(1);
        run("drop Mine Ice");
        run("delete Mine");
        now = now.plusSeconds(11);
        run("delete Mine");
        assertEquals(4, items("mine"));
        run("delete Mine");
        assertEquals(-1, items("mine"));
        var deleted = game.kernel().services().get(Trackers.class).tracker(Id.of("custom_profit.mine"));
        assertEquals(0, deleted.total("COAL"));
        assertEquals(0, deleted.total("ICE"));
        assertTrue(deleted.label("removed").isEmpty());
        make("Mine");
        assertEquals(0, items("mine_3"));
        clipboard = clipboard.replace("profit1", "profit2");
        reject("paste");
        clipboard = "sbu-profit1:" + "a".repeat(16384);
        reject("paste");
        clipboard = "sbu-profit1:!";
        reject("paste");
    }

    @Test void emptyAndDamagedSettings() {
        gain(20);
        assertTrue(gains.isEmpty());
        settings.set(CustomProfit.TRACKERS, "{bad");
        assertTrue(run("list").contains("cannot be read"));
        make("Mine");
        settings.set(CustomProfit.TRACKERS, "[null,{}," + settings.get(CustomProfit.TRACKERS).substring(1));
        assertTrue(run("list").contains("2 saved lists cannot be read"));
        gain(3);
        assertEquals(3, items("mine"));
        settings.reset(CustomProfit.TRACKERS);
        gain(5);
        assertEquals(1, gains.size());
        assertEquals(-1, items("mine"));
    }

    @Test void gemstoneSackRowsWithIcons() {
        game.prices().name("ROUGH_RUBY_GEM", "\u2764 Rough Ruby Gemstone").name("FINE_JADE_GEM", "Fine Jade Gemstone");
        run("new Gems");
        run("add Gems ROUGH_RUBY_GEM");
        run("add Gems FINE_JADE_GEM");
        sack(" +24 \uE010 Rough Ruby Gemstone (Gemstone Sack)", " +2 \uE053 Fine Jade Gemstone (Gemstone Sack)");
        assertEquals(26, items("gems"));
        assertFalse(card().partial());
    }

    @Test void editingKeepsEntriesItCannotRead() {
        make("Mine");
        String broken = "{\"id\":\"later\",\"name\":\"Later\",\"items\":{\"COAL\":\"inherit\"},\"price\":\"selll\",\"places\":{}}";
        settings.set(CustomProfit.TRACKERS, "[" + broken + "," + settings.get(CustomProfit.TRACKERS).substring(1));
        run("add Mine Ice");
        assertTrue(settings.get(CustomProfit.TRACKERS).contains(broken));
        settings.set(CustomProfit.TRACKERS, settings.get(CustomProfit.TRACKERS).replace("selll", "sell"));
        gain(2);
        assertEquals(2, items("later"));
        assertEquals(2, items("mine"));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false, List.of())); }
    private void purse(long coins) { post(new PurseChanged(1000, 1000 + coins)); }
    private double period(String name) { return coins(name); }

    @Test void coinsFromMobsButNotFromMenus() {
        make("Mine");
        purse(500);
        assertEquals(0, items("mine"));
        assertTrue(run("coins Mine").contains("also counts coins"));
        purse(500);
        assertEquals(500, coins("coins"));
        assertEquals("Coins", card().rows().getFirst().label());
        purse(-300);
        assertEquals(500, coins("coins"));
        game.accept(new Facts.MenuOpened(1, GameText.of("Shop"), 54));
        purse(9000);
        game.accept(new Facts.MenuClosed(1));
        purse(9000);
        assertEquals(500, coins("coins"));
        now = now.plusSeconds(4);
        purse(20);
        gain(2);
        assertEquals(532, coins("coins"));
        run("cost Mine 600");
        assertEquals(-68, coins("coins"));
        assertTrue(card().draw(true).toString().contains("Costs"));
        run("count Mine Coal 10");
        assertEquals(10, items("mine"));
        reject("count Mine Ice 4");
        reject("cost Mine many");
        game.warp("mini9", "mining_3", "Apple", APPLE);
        purse(700);
        assertEquals(-20, coins("coins"));
        run("coins Mine");
        now = now.plusSeconds(9);
        purse(700);
        assertEquals(-20, coins("coins"));
    }

    @Test void todayWeekAndMonthBeginOnTheirOwn() {
        // 1970-01-01 is a Thursday.
        now = Instant.parse("1970-01-01T12:00:00Z");
        make("Mine");
        gain(10);
        assertEquals(60, period("today"));
        now = Instant.parse("1970-01-02T12:00:00Z");
        game.ticks(1200);
        assertEquals(0, period("today"));
        assertEquals(60, period("week"));
        gain(1);
        assertEquals(6, period("today"));
        run("period today");
        assertEquals(1, card().rows().getFirst().count());
        assertEquals(TrackPeriod.TODAY, card().period());
        game.warp("mini3", "hub", "Apple", APPLE);
        now = now.plusSeconds(9);
        gain(1);
        assertEquals(12, period("today"));
        now = Instant.parse("1970-01-06T12:00:00Z");
        gain(3);
        assertEquals(18, period("week"));
        assertEquals(90, period("month"));
        now = Instant.parse("1970-02-03T12:00:00Z");
        gain(1);
        assertEquals(6, period("month"));
        assertEquals(96, coins("total"));
        run("reset Mine");
        assertEquals(6, period("today"), "a new session leaves the day alone");
        reject("period year");
        run("period total");
        assertEquals(96, card().coins());
        assertEquals(0, card().rate());
    }

    @Test void supercraftIsNotAFind() {
        make("Both");
        run("add Both Enchanted Coal");
        gain(10);
        chat("You Supercrafted Enchanted Coal x3!");
        now = now.plusSeconds(20);
        sack("+5 Enchanted Coal (Mining Sack)", "+4 Coal (Mining Sack)");
        assertEquals(16, items("both"));
        sack("+3 Enchanted Coal (Mining Sack)");
        assertEquals(19, items("both"), "only once");
        chat("You Supercrafted Enchanted Coal!");
        post(new InventoryShifted(Map.of("ENCHANTED_COAL", 1)));
        sack("+1 Enchanted Coal (Mining Sack)");
        now = now.plusSeconds(61);
        chat("You Supercrafted Enchanted Coal!");
        now = now.plusSeconds(61);
        sack("+2 Enchanted Coal (Mining Sack)");
        assertTrue(items("both") >= 21);
    }

    @Test void editor() {
        game.services().installListEditor(list -> { editing = list; return true; });
        assertEquals("", run("edit"));
        assertTrue(editing.entries().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> editing.add(Map.of("list", " ", "item", "Coal")));
        assertThrows(IllegalArgumentException.class, () -> editing.add(Map.of("list", "Ore", "item", "Dirt")));
        assertEquals("ore COAL", editing.add(Map.of("list", "Ore", "item", "coal")));
        editing.add(Map.of("list", "ore", "item", "Ice"));
        assertThrows(IllegalArgumentException.class, () -> editing.add(Map.of("list", "Ore", "item", "Ice")));
        assertEquals(List.of("Options", "Coal", "Ice"), editing.entries().stream().map(e -> e.name()).toList());
        for (var entry : editing.entries()) {
            assertTrue(entry.fields().size() <= 7);
            for (var field : entry.fields()) editing.set(entry.id(), field.id(), field.value());
        }
        gain(4);
        editing.set("ore COAL", "count", "7");
        assertEquals(7, items("ore"));
        editing.set("ore COAL", "price", "own");
        editing.set("ore COAL", "each", "2.5");
        editing.set("ore COAL", "price", "own");
        assertEquals(17.5, values.get(ValueKey.of("profit.ore.coins", Double.class)).orElseThrow());
        area("Village");
        editing.set("ore", "where", "area");
        assertTrue(settings.get(CustomProfit.TRACKERS).contains("Village"));
        editing.set("ore", "where", "island");
        assertFalse(settings.get(CustomProfit.TRACKERS).contains("Village"));
        editing.set("ore", "where", "any");
        editing.set("ore", "costs", "10");
        editing.set("ore", "coins", "true");
        editing.set("ore", "name", "Rocks");
        editing.show("Rocks", false);
        gain(5);
        assertEquals(7, items("ore"), "a list that is off counts nothing");
        run("copy Rocks");
        editing.show("Rocks", true);
        gain(1);
        assertEquals(8, items("ore"));
        editing.remove("ore ICE");
        editing.set("ore", "coins", "false");
        assertThrows(IllegalArgumentException.class, () -> editing.remove("ore COAL"));
        editing.remove("ore");
        assertTrue(editing.entries().isEmpty());
        assertEquals(-1, items("ore"));
    }

    private io.github.maltenn.skyblockultimate.api.ui.EditList editing;

    @Test void turningItOffAndOnCountsNoTimeTwice() {
        var enabled = Setting.toggle("everyday.custom_profit.enabled", true);
        make("Mine");
        run("period today");
        for (int i = 0; i < 5; i++) {
            gain(1);
            now = now.plusSeconds(20);
        }
        gain(1);
        game.ticks(20);
        long before = card().seconds();
        assertEquals(100, before);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        settings.set(enabled, true);
        game.kernel().features().refresh();
        now = now.plusSeconds(10);
        gain(1);
        game.ticks(20);
        assertEquals(before + 10, card().seconds());
    }
}
