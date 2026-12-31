package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FusionListTest {
    private static final FusionList LIST = FusionList.BUNDLED;

    private static FusionList.Shard shard(String name) {
        return LIST.shard(ShardIds.productId(name)).orElseThrow();
    }

    private static List<String> of(String a, String b) {
        var forward = LIST.of(shard(a), shard(b)).stream().map(f -> f.makes() + " " + f.result().name()).toList();
        assertEquals(forward, LIST.of(shard(b), shard(a)).stream().map(f -> f.makes() + " " + f.result().name()).toList());
        return forward;
    }

    private static List<String> possible(Map<String, Integer> owned) {
        return LIST.possible(s -> owned.getOrDefault(s.name(), 0), FusionList.Shard::need, s -> 1).stream()
                .map(f -> f.makes() + " " + f.result().name() + " = " + f.first().name() + " + " + f.second().name()).sorted().toList();
    }

    @Test
    void theQuickLookSaysWhatTheListSays() {
        var shards = List.copyOf(LIST.shards());
        int offered = 0;
        for (int i = 0; i < shards.size(); i += 3) for (int j = i; j < shards.size(); j += 5) {
            var a = shards.get(i);
            var b = shards.get(j);
            var results = LIST.of(a, b).stream().map(FusionList.Fusion::result).toList();
            for (var result : shards) {
                assertEquals(results.contains(result), LIST.offered(result, a, b), () -> result + " of " + a + " and " + b);
            }
            offered += results.size();
        }
        assertTrue(offered > 100, "pairs that make something: " + offered);
    }

    @Test void theListIsWholeAndCarriesItsNotice() throws IOException {
        assertEquals(ShardCatalog.all().size(), LIST.shards().size());
        assertEquals(69, LIST.recipes());
        assertEquals(List.of("Queen Snake", "Water Snake"), LIST.shards().stream().filter(s -> s.need() == 0)
                .map(FusionList.Shard::name).sorted().toList());
        // A misspelled family or shard would make a recipe that fits nothing.
        var plenty = LIST.possible(s -> 99, s -> Math.max(1, s.need()), s -> 1);
        for (var shard : LIST.shards()) {
            if (LIST.words(shard.id()).isPresent()) {
                assertTrue(plenty.stream().anyMatch(f -> f.result() == shard), shard.name());
            }
        }
        try (var notice = FusionList.class.getResourceAsStream("/data/foraging/fusions.LICENSE.txt")) {
            String text = new String(notice.readAllBytes(), StandardCharsets.UTF_8);
            for (String part : List.of("NotEnoughUpdates/NotEnoughUpdates-REPO", "MIT License", "Copyright (c) 2020 Moulberry")) {
                assertTrue(text.contains(part), part);
            }
        }
    }

    @Test void atMostThreeResultsTheRarestFirstAndNeverAnInput() {
        assertEquals(List.of("2 Tiamat", "2 Troglobyte"), of("Caiman", "Ghost"));
        assertEquals(List.of("2 Daemon"), of("Kraken", "Kraken"));
        // Bird with a Legendary: Condor, Toucan and Falcon fill the three places, so Kiwi and Boreal Owl are not offered.
        assertEquals(List.of("2 Dodo", "2 Toucan", "2 Falcon"), of("Condor", "Molthorn"));
        assertFalse(of("Falcon", "Ghost").contains("2 Falcon"));
    }

    @Test void aChameleonMakesTheNextThreeNumbers() {
        assertEquals(List.of("1 Mist", "1 Flash", "1 Phanpyre"), of("Chameleon", "Grove"));
        // Behind the last Rare the first Epics follow.
        assertEquals(List.of("1 Terra", "1 Cryo", "1 Aero"), of("Chameleon", "Drybark"));
        assertEquals(List.of(), of("Chameleon", "Chameleon"));
    }

    @Test void onlyWhatTheShardsAllow() {
        assertEquals(List.of(), possible(Map.of()));
        assertEquals(List.of(), possible(Map.of("Kraken", 9)));
        assertEquals(List.of("2 Daemon = Kraken + Kraken"), possible(Map.of("Kraken", 10)));
        assertEquals(List.of("2 Alligator = Crocodile + Chuckwalla"), possible(Map.of("Crocodile", 2, "Chuckwalla", 2)).stream()
                .filter(line -> line.contains("Alligator")).toList());
        // Water Snake's price is not known, so it is no material until the player's menu told it.
        assertTrue(possible(Map.of("Eel", 2, "Water Snake", 99)).isEmpty());
    }

    @Test void recipesInWords() {
        assertEquals("Shulker family, Rare or better + Epic or better", LIST.words(ShardIds.productId("Hideonsack")).orElseThrow());
        assertEquals("Phanpyre or Phanflare + Rare or better", LIST.words(ShardIds.productId("Dreadwing")).orElseThrow());
        assertEquals("Bird family + any shard", LIST.words(ShardIds.productId("Boreal Owl")).orElseThrow());
        assertEquals("Combat, Epic + Legendary", LIST.words(ShardIds.productId("Aero")).orElseThrow());
        assertTrue(LIST.words(ShardIds.productId("Cod")).isEmpty());
        assertEquals(0, new FusionList("K\tbroken\nF\tGrove\tc:Forest\n").recipes());
    }

    // In the Fusion Box and beside the goals.

    private final FixedPrices prices = new FixedPrices().bazaar("SHARD_KRAKEN", 120, 100).bazaar("SHARD_DAEMON", 700, 600);
    private final FusionBook book = new FusionBook();
    private final BoxBook box = new BoxBook();

    private void own(long kraken, boolean maxed) {
        box.merge(new BoxReading.Reading(1, 1, false, List.of(new BoxShard("Kraken", "SHARD_KRAKEN", kraken, maxed ? 10 : 3,
                maxed ? OptionalInt.empty() : OptionalInt.of(18), Optional.empty(), false, maxed, 1, 3)), 0), 1);
    }

    private List<FusionPlan.Preview> again(FusionList list) {
        return new FusionPlan(book, box, FusionPlan.rows(box), 2, 2, prices, "insta_sell", -1, new SaleFees(true, .01, 0), list)
                .again(List.of());
    }

    private static FusionRead.Input kraken(long required) {
        return new FusionRead.Input(new FusionRead.Icon(-1, "Kraken", OptionalLong.empty()), required);
    }

    @Test void theListSaysWhatWasNeverTriedAndTheProfitIsAfterTax() {
        own(25, false);
        assertTrue(again(null).isEmpty());
        var found = again(LIST);
        assertEquals(1, found.size());
        var daemon = found.getFirst();
        assertEquals("Daemon", daemon.output().orElseThrow().icon().name());
        assertEquals(2, daemon.repeats().orElseThrow());
        // Two at 600 for ten at 100, and the tax of one percent on both.
        assertEquals(198, daemon.value().profit().orElseThrow());
        assertTrue(daemon.listed());
        var card = FusionCard.page(new FusionPlan(book, box, 2, 2, prices, "insta_sell"), List.of(), List.of(), found, true, 5).toString();
        assertTrue(card.contains("10 Kraken · not tried yet"), card);

        prices.bazaar("SHARD_DAEMON", 700, 499);
        assertTrue(again(LIST).isEmpty(), "a loss is not worth a line");
    }

    @Test void whatThePlayerDidWinsOverTheList() {
        own(25, false);
        book.log(List.of(kraken(10)), "Daemon", 1, new FusionPlan.Value(OptionalLong.empty(), OptionalLong.empty(), ""));
        own(25, false);
        // One came out in this game, whatever the list says: 600 for 1,000 is no offer any more.
        assertTrue(again(LIST).isEmpty());
        prices.bazaar("SHARD_DAEMON", 2100, 2000);
        assertEquals(List.of(false), again(LIST).stream().map(FusionPlan.Preview::listed).toList());
    }

    @Test void withoutAMarketOnlyShardsThatAreLeftOver() {
        prices.valuation(Valuation.NPC);
        own(25, false);
        assertTrue(again(LIST).isEmpty(), "still to be syphoned");
        own(25, true);
        assertEquals(List.of("Daemon"), again(LIST).stream().map(p -> p.output().orElseThrow().icon().name()).toList());
    }

    private String goal(Map<String, Long> stock, GoalPlan.Row... rows) {
        var lines = GoalFusion.ways(new GoalPlan(List.of(rows), true), book, id -> stock.getOrDefault(id, 0L),
                id -> id.equals("SHARD_KRAKEN") ? OptionalDouble.of(100) : OptionalDouble.empty());
        return lines.getOrDefault("SHARD_DAEMON", List.of()).toString();
    }

    private static GoalPlan.Row row(String name, long have, long need) {
        return new GoalPlan.Row(new GoalBook.Goal(ShardIds.productId(name), name, need, false), have, need, -1);
    }

    @Test void aGoalSaysHowItIsFused() {
        String way = goal(Map.of("SHARD_KRAKEN", 10L), row("Daemon", 0, 5));
        assertTrue(way.contains("makes 2 · 500 coins each") && way.contains("10 Kraken · not tried yet"), way);
        assertTrue(goal(Map.of(), row("Daemon", 0, 5)).contains("Fuse Kraken + Kraken"));
        assertTrue(goal(Map.of("SHARD_KRAKEN", 10L), row("Daemon", 0, 5), row("Kraken", 10, 4))
                .contains("Fuse Kraken + Kraken"), "the other goal keeps its shards");
        assertEquals("[]", goal(Map.of("SHARD_KRAKEN", 10L), row("Daemon", 5, 5)));
        book.log(List.of(kraken(10)), "Daemon", 2, new FusionPlan.Value(OptionalLong.empty(), OptionalLong.empty(), ""));
        assertFalse(goal(Map.of("SHARD_KRAKEN", 10L), row("Daemon", 0, 5)).contains("not tried"));
    }
}
