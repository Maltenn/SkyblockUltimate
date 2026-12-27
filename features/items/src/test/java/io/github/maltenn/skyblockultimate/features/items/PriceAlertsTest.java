package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.features.items.AlertList.Alert;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceAlertsTest {
    private ReplayHarness game;
    private Instant now = Instant.parse("2026-12-25T12:00:00Z");

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.prices().name("BOOSTER_COOKIE", "Booster Cookie").bazaar("BOOSTER_COOKIE", 9_400_000, 9_300_000)
                .name("HYPERION", "Hyperion").lowestBin("HYPERION", 950_000_000)
                .name("ENCHANTED_COOKIE", "Enchanted Cookie").bazaar("ENCHANTED_COOKIE", 60_000, 59_000);
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private String command(String line) {
        return game.services().modCommands().run(line).text();
    }

    private void cookie(double buy) {
        game.prices().bazaar("BOOSTER_COOKIE", buy, buy - 100_000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
    }

    private long told(String words) {
        return game.said().stream().filter(line -> line.contains(words)).count();
    }

    @Test
    void anAlertSpeaksOnceWhenThePriceArrives() {
        assertEquals("Alert: Booster Cookie below 9M · now 9.4M", command("alert booster cookie below 9m"));
        assertEquals("BOOSTER_COOKIE<9000000", game.kernel().settings().get(PriceAlerts.LIST));
        assertEquals(0, told("Booster Cookie is"));
        cookie(8_900_000);
        assertEquals(1, told("Booster Cookie is 8.9M"), game.said().toString());
        cookie(8_800_000);
        cookie(9_050_000);
        cookie(8_950_000);
        assertEquals(1, told("Booster Cookie is"), "half a percent back up is no new arrival");
        cookie(9_300_000);
        cookie(8_990_000);
        assertEquals(2, told("Booster Cookie is"));
        game.warp("mini2B", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        cookie(8_980_000);
        assertEquals(2, told("Booster Cookie is"), "a warp is no news");
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void aPriceThatLeavesAfterAWarpAndComesBackIsNews() {
        command("alert booster cookie below 9m");
        cookie(8_900_000);
        assertEquals(1, told("Booster Cookie is"));
        game.warp("mini2B", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        cookie(9_300_000);
        cookie(8_800_000);
        assertEquals(1, told("Booster Cookie is 8.8M"), game.said().toString());
        assertEquals(2, told("Booster Cookie is"));
    }

    @Test
    void aPriceThatStaysForHoursIsNoNewsAfterAWarp() {
        command("alert booster cookie below 9m");
        for (int hour = 0; hour < 8; hour++) {
            cookie(8_900_000);
            now = now.plusSeconds(3600);
        }
        assertEquals(1, told("Booster Cookie is"));
        game.warp("mini2B", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        cookie(8_900_000);
        assertEquals(1, told("Booster Cookie is"), game.said().toString());
    }

    @Test
    void clearingOneByNameKeepsTheRest() {
        command("alert Booster Cookie Below 9m");
        command("alert hyperion above 10000b");
        assertEquals("That removes every alert. For one: /sbu alert remove hyperion", command("alert clear hyperion"));
        assertEquals("Booster Cookie below 9M · now 9.4M", command("alert").split("\n")[0]);
        assertEquals(2, command("alert").split("\n").length, "the highest price allowed is kept too");
    }

    @Test
    void aSaleOnTheBazaarAndALowestBin() {
        assertEquals("Alert: Hyperion above 1B · now 950M", command("alert hyperion above 1b"));
        assertEquals("Alert: Booster Cookie above 9.5M · now 9.3M", command("alert BOOSTER_COOKIE > 9.5m"));
        assertEquals("Hyperion above 1B · now 950M\nBooster Cookie above 9.5M · now 9.3M", command("alert"));
        game.prices().lowestBin("HYPERION", 1_100_000_000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(1, told("Hyperion is 1.1B"), game.said().toString());
        // What a sale gives at once counts, not what a purchase costs.
        cookie(9_550_000);
        assertEquals(0, told("Booster Cookie is"));
        cookie(9_700_000);
        assertEquals(1, told("Booster Cookie is 9.6M"), game.said().toString());
        // A new target is a new alert, also for a price that is already there.
        assertEquals("Alert: Hyperion above 1B · now 1.1B", command("alert hyperion above 1.02b"));
        assertEquals(2, told("Hyperion is 1.1B"));
        assertEquals("Removed the alert for Hyperion", command("alert remove hyperion"));
        assertEquals("This deletes your 1 alert. To do it: /sbu alert clear confirm", command("alert clear"));
        assertEquals("Removed 1 alert", command("alert clear confirm"));
        assertEquals("No alerts yet. Try /sbu alert booster cookie below 9m", command("alert list"));
    }

    @Test
    void wrongWordsGetOneHelpfulLine() {
        assertEquals("Several items fit: Booster Cookie, Enchanted Cookie", command("alert cookie below 9m"));
        assertEquals("No item called \"cooky\". Type its name as the game writes it", command("alert cooky below 9m"));
        assertTrue(command("alert booster cookie below cheap").startsWith("Type a price such as 9m"));
        assertTrue(command("alert booster cookie").startsWith("Say the item, below or above"));
        assertTrue(command("alert below 9m").startsWith("Say which item"), "no Bazaar page is open");
        assertEquals("", game.kernel().settings().get(PriceAlerts.LIST));
    }

    @Test
    void theListIsReadAndWrittenAsText() {
        var list = AlertList.parse("BOOSTER_COOKIE<9000000, HYPERION>1.5,,nonsense,X<0,BAT;4>12.25,BOOSTER_COOKIE<8000000");
        assertEquals(List.of(new Alert("BOOSTER_COOKIE", true, 8_000_000), new Alert("HYPERION", false, 1.5),
                new Alert("BAT;4", false, 12.25)), list);
        assertEquals("BOOSTER_COOKIE<8000000,HYPERION>1.5,BAT;4>12.25", AlertList.save(list));
        assertEquals(12_500, AlertList.coins("12,500"));
        assertEquals(0.7, AlertList.coins("0.7"));
        assertEquals(2_500_000_000.0, AlertList.coins("2.5B"));
        assertThrows(IllegalArgumentException.class, () -> AlertList.coins("-5"));
        assertEquals("Bank III", AlertList.name("ENCHANTMENT_ULTIMATE_BANK_3", game.prices()));
    }

    @Test
    void theEditorChangesTheSameList() {
        var settings = game.kernel().settings();
        var editor = new AlertEditList(settings, game.prices(), () -> now);
        assertTrue(editor.entries().isEmpty());
        String id = editor.add(Map.of("item", "booster cookie", "side", "below", "price", "9m"));
        assertEquals("Booster Cookie below 9M", editor.entries().getFirst().name());
        assertEquals("Now 9.4M", editor.entries().getFirst().detail());
        editor.set(id, "price", "8.5m");
        editor.set(id, "side", "above");
        assertEquals("BOOSTER_COOKIE>8500000", settings.get(PriceAlerts.LIST));
        assertThrows(IllegalArgumentException.class, () -> editor.set(id, "price", "soon"));
        assertThrows(IllegalArgumentException.class, () -> editor.add(Map.of("item", "", "price", "1")));
        editor.remove(id);
        assertEquals("", settings.get(PriceAlerts.LIST));
    }

    private void market(long buysWeek, long sellsWeek, BazaarBook.Level... offers) {
        game.prices().bazaarBook("ENCHANTED_COOKIE", new BazaarBook(List.of(new BazaarBook.Level(59_000, 10, 1)),
                List.of(offers), sellsWeek, buysWeek, now));
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
    }

    @Test
    void aThinMarketWaitsUntilItIsBigEnough() {
        assertEquals("Alert: Enchanted Cookie below 61k, 1k traded a day, 100 for sale · now 60k",
                command("alert enchanted cookie below 61k amount 100 volume 1000"));
        assertEquals("ENCHANTED_COOKIE<61000;v1000;a100", game.kernel().settings().get(PriceAlerts.LIST));
        assertEquals(0, told("Enchanted Cookie is"), "the market is not known");
        market(3000, 3000, new BazaarBook.Level(60_000, 500, 3));
        assertEquals(0, told("Enchanted Cookie is"), "too little is traded");
        market(4000, 4000, new BazaarBook.Level(60_000, 60, 3), new BazaarBook.Level(62_000, 900, 3));
        assertEquals(0, told("Enchanted Cookie is"), "only 60 at that price");
        market(4000, 4000, new BazaarBook.Level(60_000, 60, 3), new BazaarBook.Level(61_000, 40, 3));
        assertEquals(1, told("Enchanted Cookie is 60k"), game.said().toString());
        market(10, 10, new BazaarBook.Level(60_000, 1, 1));
        market(4000, 4000, new BazaarBook.Level(60_000, 600, 3));
        assertEquals(1, told("Enchanted Cookie is"), "the price never left");
        assertEquals("Volume and amount work for Bazaar items only", command("alert hyperion below 1b volume 5"));
        assertEquals("Type a number such as 160 or 5k", command("alert enchanted cookie below 61k amount many"));
        var list = game.kernel().settings().get(PriceAlerts.LIST);
        assertEquals(list, AlertList.save(AlertList.parse(list)));
    }

    @Test
    void theHistoryKeepsWhatWentOffAcrossAWarp() {
        assertEquals("No alert has gone off yet", command("alert history"));
        command("alert booster cookie below 9m");
        cookie(8_900_000);
        now = now.plusSeconds(3 * 3600);
        game.warp("mini2B", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        command("alert hyperion below 1b");
        assertEquals("Hyperion was 950M · just now\nBooster Cookie was 8.9M · 3h ago", command("alert history"));
        var editor = new AlertEditList(game.kernel().settings(), game.prices(), () -> now);
        assertEquals("Now 8.9M · went off 3h ago", editor.entries().getFirst().detail());
        assertEquals(4, editor.entries().getFirst().fields().size());
        assertEquals(2, editor.entries().getLast().fields().size(), "no volume for the Auction House");
        assertEquals("No alert has gone off yet", command("alert history clear"));
        var many = java.util.stream.IntStream.range(0, 40).mapToObj(i -> new AlertLog.Fired(i, "A;1", false, 1.5)).toList();
        assertEquals(AlertLog.LIMIT, AlertLog.parse(AlertLog.save(many)).size());
    }

    @Test
    void theLargestNumberTypedCanBeReadAgain() {
        var typed = AlertList.typed("enchanted cookie below 61k volume 10000b");
        var alert = new AlertList.Alert("ENCHANTED_COOKIE", true, 61_000, typed.traded(), 0);
        assertEquals(List.of(alert), AlertList.parse(AlertList.save(List.of(alert))));
    }

    @Test
    void inARunItWaitsAndAPriceThatLeftIsNoNews() {
        command("alert booster cookie below 9m");
        command("alert hyperion below 900m");
        game.warp("mini2B", "dungeon", "Apple", "00000000-0000-0000-0000-000000000001");
        cookie(8_900_000);
        game.prices().lowestBin("HYPERION", 890_000_000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        cookie(9_400_000);
        assertEquals(0, told(" is "), game.said().toString());
        game.warp("mini3C", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(100);
        assertEquals(0, told("Booster Cookie is"), game.said().toString());
        assertEquals(1, told("Hyperion is 890M"), game.said().toString());
    }
}
