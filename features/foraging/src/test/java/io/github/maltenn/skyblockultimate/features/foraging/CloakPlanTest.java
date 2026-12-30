package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.AttributeBookTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class CloakPlanTest {
    private final AttributeBook book = new AttributeBook();
    private final FixedPrices prices = new FixedPrices().bazaar("SHARD_GROVE", 9, 6)
            .bazaar("SHARD_MOLTHORN", 3, 2).bazaar("SHARD_CHAMELEON", 1, 1);
    private final Map<String, Long> box = new HashMap<>(), orders = new HashMap<>();
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private long hunting = -1;
    private String panel;

    private Optional<CloakPlan> plan() {
        var stock = new AttributePlan.Stock(hunting, box, orders, 0, prices, "insta_buy", true);
        var plan = AttributePlan.build(book, stock, "cloak", "fishing", true);
        var coverage = book.coverage(1);
        var step = CloakPlan.build(book, coverage, plan, stock);
        panel = AttributeCard.overview(plan, coverage, 12, 24, null, parts, step,
                step.map(CloakPlan::shopping).orElse(List.of()), true).toString();
        return step;
    }

    @Test void track() {
        assertTrue(CloakPlan.next(-1).isEmpty());
        assertEquals(2, CloakPlan.next(0).orElseThrow().missing());
        assertEquals(1, CloakPlan.next(1).orElseThrow().missing());
        assertEquals(4, CloakPlan.next(2).orElseThrow().target());
        assertEquals(150, CloakPlan.next(149).orElseThrow().target());
        assertTrue(CloakPlan.next(150).isEmpty());
        int found = 0, sum = 0;
        var totals = new ArrayList<Integer>();
        for (int i = 1; i <= 30; i++) {
            var step = CloakPlan.next(found).orElseThrow();
            found = step.target();
            sum += step.sweep();
            if (i % 5 == 0) totals.add(sum);
        }
        assertEquals(150, found);
        assertEquals(List.of(5, 15, 30, 50, 75, 100), totals);
    }

    @Test void freeFirstAndOrdersNeverCountAsReady() {
        book.merge(page(1, 1, false, entry("A", 0, 1, 8), entry("Grove", 0, 1, 8),
                entry("Molthorn", 0, 1, 8), entry("Chameleon", -1, -1, -1)), 0);
        var step = plan().orElseThrow();
        assertEquals(List.of("Molthorn", "Grove"), step.shopping().stream().map(r -> r.entry().shard()).toList());
        assertEquals(12, step.coins());
        box.put("SHARD_A", 10L);
        step = plan().orElseThrow();
        assertEquals(1, step.ready());
        assertEquals(1, step.buy());
        assertEquals(3, step.coins());
        assertEquals("bz Molthorn Shard", parts.values().iterator().next().click().orElseThrow().command());
        orders.put("SHARD_GROVE", 2L);
        step = plan().orElseThrow();
        assertEquals(1, step.ready());
        assertEquals(0, step.buy());
        assertEquals(0, step.coins());
        assertTrue(parts.isEmpty());
    }

    @Test void huntingAndPartialPrices() {
        book.merge(page(1, 1, false, entry("Molthorn", 0, 1, 8), entry("A", 0, 1, 8)), 0);
        hunting = 19;
        var step = plan().orElseThrow();
        assertEquals(20, step.hunting());
        assertEquals(-1, step.coins());
        assertTrue(panel.contains("Needs Hunting 20"));
        assertEquals(1, step.shopping().size());
        hunting = 20;
        step = plan().orElseThrow();
        assertEquals(3, step.coins());
        assertTrue(step.partial());
        assertTrue(panel.contains("3+"));
        assertEquals("Molthorn", step.shopping().getFirst().entry().name());
        box.put("SHARD_MOLTHORN", 1L);
        assertEquals(-1, plan().orElseThrow().coins());
        prices.valuation(Valuation.NPC);
        step = plan().orElseThrow();
        assertEquals(-1, step.coins());
        assertEquals(1, step.buy());
        assertTrue(parts.values().iterator().next().click().isEmpty());
        assertFalse(panel.contains("to buy"));
    }

    @Test void incompleteOrFilteredCannotGuessAndCompleteCanUseCatalog() {
        var first = entry("A", 1, 2, 8);
        book.merge(page(1, 2, false, first), 0);
        assertTrue(plan().isEmpty());
        book.merge(new AttributeRead.Page(1, 2, false, AttributeRead.Advanced.OFF,
                Optional.of(new AttributeRead.Total(1, 325)), Optional.empty(), Optional.empty(), List.of(first), 0), 1);
        var incomplete = plan().orElseThrow();
        assertEquals(1, incomplete.missing());
        assertEquals(-1, incomplete.buy());
        assertEquals(-1, incomplete.coins());
        assertTrue(parts.isEmpty());
        for (boolean filtered : List.of(true, false)) {
            book.merge(new AttributeRead.Page(1, 1, filtered, AttributeRead.Advanced.OFF,
                    Optional.of(new AttributeRead.Total(1, 325)), Optional.empty(), Optional.empty(), List.of(first), 0), 1);
            var step = plan().orElseThrow();
            assertEquals(1, step.missing());
            if (filtered) {
                assertEquals(-1, step.coins());
                assertTrue(parts.isEmpty());
            } else {
                assertEquals(3, step.coins());
                assertEquals("Almighty Echo", step.shopping().getFirst().entry().name());
            }
        }
        assertEquals(0, book.syphon("Almighty Echo", 1, 1, 2, 3).orElseThrow());
        assertEquals(4, plan().orElseThrow().target());
        assertTrue(book.more(4));
        assertEquals(-1, plan().orElseThrow().buy());
        assertTrue(parts.isEmpty());
    }

    @Test void tenPurchasesStillFitWithHeaderAndHint() {
        var entries = new ArrayList<AttributeEntry>();
        for (int i = 0; i < 110; i++) entries.add(entry("A" + i, i < 100 ? 1 : 0, 1, 8));
        book.merge(page(1, 1, false, entries.toArray(AttributeEntry[]::new)), 0);
        var stock = new AttributePlan.Stock(-1, box, orders, -1, prices, "insta_buy", true);
        var plan = AttributePlan.build(book, stock, "cloak", "all", true);
        var coverage = book.coverage(1);
        var step = CloakPlan.build(book, coverage, plan, stock);
        var list = step.orElseThrow().shopping();
        assertEquals(10, list.size());
        for (boolean show : List.of(true, false)) {
            var card = (Element.Box) AttributeCard.overview(plan, coverage, 12, 24, null, parts,
                    show ? step : Optional.empty(), list, true);
            assertEquals(9, ((Element.Flow) card.child()).children().size());
            assertEquals(show ? 4 : 5, parts.size());
        }
    }
}
