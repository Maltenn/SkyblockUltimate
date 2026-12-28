package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheet.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheet.Upgrade.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterPayback.*;

class ComposterPaybackTest {
    private final FixedPrices prices = new FixedPrices().bazaar("ENCHANTED_SEEDS", 160, 80)
            .bazaar("BIOFUEL", 3000, 2400).bazaar("COMPOST", 12000, 10000)
            .name("WHEAT", "Wheat").bazaar("WHEAT", 1000, 800);
    private final Map<Upgrade, Entry> entries = new EnumMap<>(Upgrade.class);

    ComposterPaybackTest() {
        for (var key : Upgrade.values()) cost(key, 0, new Part("Wheat", 480));
    }

    private void cost(Upgrade key, long brass, Part... parts) {
        entries.put(key, new Entry(1, List.of(), 0, Optional.of(new Cost(brass, List.of(parts))), false));
    }

    private ComposterPayback plan(long hours, boolean order, boolean count) {
        return calculate(new ComposterUpgradeSheet(entries), prices,
                ComposterQuote.read(ComposterInputs.load(), prices, order, order, 0), order, count, hours,
                new VisitorQuote.Fees(0, 0));
    }

    private Result row(ComposterPayback plan, Upgrade key) {
        return plan.ranked().stream().filter(r -> r.upgrade() == key).findFirst().orElseThrow();
    }

    @Test void continuous() {
        var p = plan(0, false, true);
        assertEquals(SPEED, p.best().orElseThrow().upgrade());
        assertEquals(24000, row(p, SPEED).before(), .001);
        assertEquals(4800, row(p, SPEED).gain(), .001);
        assertEquals(360000, row(p, SPEED).seconds());
        assertEquals(1800, row(p, MULTI).gain(), .001);
        assertEquals(960000, row(p, MULTI).seconds());
        assertEquals(360, row(p, REDUCTION).gain(), .001);
        for (var key : List.of(FUEL, MATTER)) {
            assertEquals(0, row(p, key).gain());
            assertEquals(Verdict.NO_GAIN, row(p, key).verdict());
        }
        assertEquals(6000, row(p, MATTER).tankBefore());
        assertEquals(10200, row(p, MATTER).tankAfter());
    }

    @Test void daily() {
        var p = plan(24, false, true);
        var best = p.best().orElseThrow();
        assertEquals(MATTER, best.upgrade());
        assertEquals(1666.67, best.before(), .01);
        assertEquals(1166.67, best.gain(), .01);
        assertEquals(1481143, best.seconds());
        assertEquals(125, row(p, MULTI).gain(), .001);
        assertEquals(25, row(p, REDUCTION).gain(), .001);
        assertEquals(0, row(p, SPEED).gain());
        assertEquals(0, row(p, FUEL).gain());
    }

    @Test void lossAndMissing() {
        prices.bazaar("COMPOST", 12000, 5000);
        var p = plan(0, false, true);
        assertTrue(p.best().isEmpty());
        assertEquals(Verdict.NO_GAIN, row(p, SPEED).verdict());
        assertEquals(Verdict.LOSS, row(p, MULTI).verdict());
        assertEquals(Verdict.LOSS, row(p, REDUCTION).verdict());
        prices.bazaar("COMPOST", 12000, 0);
        assertEquals(Verdict.NO_QUOTE, row(plan(0, false, true), SPEED).verdict());
        cost(SPEED, 100, new Part("Wheat", 5), new Part("Unknown", 2));
        var missing = row(plan(0, false, true), SPEED);
        assertEquals(Verdict.UNPRICED, missing.verdict());
        assertTrue(missing.total().isEmpty());
        assertTrue(missing.coins().isEmpty());
    }

    @Test void brassAndOrder() {
        cost(SPEED, 100, new Part("Wheat", 380));
        assertTrue(row(plan(0, false, true), SPEED).withoutBrass());
        prices.npc("LARGE_WALNUT", 150000);
        assertEquals(480000, row(plan(0, false, true), SPEED).total().orElseThrow());
        assertEquals(380000, row(plan(0, false, false), SPEED).total().orElseThrow());
        assertEquals(404000, row(plan(0, true, true), SPEED).total().orElseThrow());
        prices.bazaar("WHEAT", Double.NaN, -1).lowestBin("WHEAT", 10);
        assertEquals(3800, row(plan(0, false, false), SPEED).total().orElseThrow());
    }

    /** An Ironman can neither buy the crops nor sell the Compost: no profit, and inputs ranked by what is given up. */
    @Test void ironman() {
        prices.valuation(Valuation.NPC).npc("ENCHANTED_SEEDS", 160).npc("WHEAT", 3);
        var quote = ComposterQuote.read(ComposterInputs.load(), prices, false, false, 0.0125);
        assertTrue(quote.output().isEmpty());
        assertEquals(160, quote.matter().getFirst().price());
        assertTrue(quote.fuel().stream().anyMatch(input -> input.id().equals("BIOFUEL")), "sold by an NPC");
        var row = row(calculate(new ComposterUpgradeSheet(entries), prices, quote, false, true, 0,
                new VisitorQuote.Fees(125, .01)), SPEED);
        assertEquals(1440, row.total().orElseThrow());
        assertEquals(Verdict.NO_QUOTE, row.verdict());
    }

    @Test void theBazaarKeepsItsTaxOnTheCompost() {
        var quote = ComposterQuote.read(ComposterInputs.load(), prices, false, false, 0.0125);
        assertEquals(9875, quote.output().orElseThrow(), 1e-6);
    }

    @Test void tiesAndIncomplete() {
        cost(MULTI, 0, new Part("Wheat", 180));
        assertEquals(MULTI, plan(0, false, true).best().orElseThrow().upgrade());
        entries.remove(FUEL);
        var p = plan(0, false, true);
        assertTrue(p.best().isEmpty());
        assertTrue(p.ranked().stream().allMatch(r -> r.seconds() == 0 && r.total().isPresent()));
    }
}
