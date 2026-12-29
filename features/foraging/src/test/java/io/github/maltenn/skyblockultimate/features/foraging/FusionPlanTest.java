package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.FusionRead.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class FusionPlanTest {
    private final FixedPrices prices = new FixedPrices().bazaar("SHARD_BAT", 20, 10).bazaar("SHARD_BOLT", 100, 80);
    private final FusionBook book = new FusionBook();
    private final BoxBook box = new BoxBook();
    private final Input bat = new Input(new Icon(3, "Bat", OptionalLong.empty()), 5);
    private final Input bolt = new Input(new Icon(4, "Bolt", OptionalLong.of(5)), 2);

    private FusionPlan model() {
        return new FusionPlan(book, box, 10800001, 2, prices, "insta_sell");
    }

    private Plan plan(String output, Input... inputs) {
        return new Plan(List.of(inputs), Optional.of(new Output(output, false)));
    }

    private void readBox() {
        box.merge(new BoxReading.Reading(1, 1, false, List.of(
                new BoxShard("Bat", "SHARD_BAT", 17, 3, OptionalInt.of(18), Optional.empty(), false, false, 1, 3),
                new BoxShard("Bolt", "SHARD_BOLT", 1, 10, OptionalInt.empty(), Optional.empty(), false, true, 1, 4)), 0), 1);
    }

    @Test void valuesAndOwnership() {
        var plan = plan("Bolt", bat, bolt);
        assertTrue(model().preview(plan).repeats().isEmpty());
        readBox();
        var preview = model().preview(plan);
        assertEquals(210, preview.value().used().orElseThrow());
        assertEquals(80, preview.value().made().orElseThrow());
        assertEquals(-130, preview.value().profit().orElseThrow());
        assertEquals(2, preview.repeats().orElseThrow());
        assertEquals(-260, preview.all().orElseThrow());
        assertEquals(1, model().preview(plan("Bolt", new Input(bat.icon(), 10))).repeats().orElseThrow());
        assertEquals("Hunting Box read 3h ago", preview.inputs().getFirst().stock().age());
        assertEquals("", preview.inputs().getLast().stock().age());
        assertTrue(preview.output().orElseThrow().attribute().orElseThrow().maxed());
        assertTrue(model().preview(plan("Bat", bolt)).output().orElseThrow().ready().orElseThrow());
        book.log(plan.inputs(), "Bolt", 2, preview.value());
        assertEquals(12, model().stock(bat.icon(), false).owned().orElseThrow());
        assertFalse(model().preview(plan("Bat", bolt)).output().orElseThrow().ready().orElseThrow());
    }

    /** Molthorn is a Legendary, which needs Hunting 20. The Hunting Box says the same. */
    @Test void aMissingHuntingLevelIsNotReady() {
        box.merge(new BoxReading.Reading(1, 1, false, List.of(
                new BoxShard("Molthorn", "SHARD_MOLTHORN", 5, 1, OptionalInt.of(2), Optional.empty(), false, false, 1, 3)), 0), 1);
        var plan = plan("Molthorn", bolt);
        for (long level : new long[]{-1, 19, 20}) {
            var model = new FusionPlan(book, box, FusionPlan.rows(box), 2, 2, prices, "insta_sell", level,
                    io.github.maltenn.skyblockultimate.api.price.SaleFees.NONE, null);
            var preview = model.preview(plan);
            assertEquals(level != 19, preview.output().orElseThrow().ready().orElseThrow());
            String card = FusionCard.confirm(model, preview).toString();
            assertEquals(level != 19, card.contains("ready to level"), card);
            assertEquals(level == 19, card.contains("needs Hunting 20"), card);
        }
    }

    @Test void unknownAndNpc() {
        readBox();
        var result = model().preview(plan("Condor", bat));
        assertEquals("Condor", result.value().missing());
        assertTrue(result.value().profit().isEmpty());
        assertTrue(result.output().orElseThrow().fresh().orElseThrow());
        prices.valuation(Valuation.NPC);
        assertTrue(model().noMarket);
        var value = model().preview(plan("Bolt", bat)).value();
        assertTrue(value.used().isEmpty());
        assertTrue(value.made().isEmpty());
        assertEquals("", value.missing());
    }

    /** The shard just made is new by definition: the line above the list does not say so again. */
    @Test void aShardJustMadeIsNotCalledNew() {
        readBox();
        var stock = model().stock(new Icon(-1, "Condor", OptionalLong.empty()), false);
        assertTrue(stock.fresh().orElseThrow());
        String line = FusionCard.made(stock, 0).toString();
        assertTrue(line.contains("Condor"), line);
        assertFalse(line.toLowerCase(Locale.ROOT).contains("new"), line);
    }
}
