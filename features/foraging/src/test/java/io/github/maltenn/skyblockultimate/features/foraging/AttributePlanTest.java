package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.AttributeBookTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class AttributePlanTest {
    private final FixedPrices prices = new FixedPrices().bazaar("SHARD_A", 20, 10).bazaar("SHARD_B", 10, 6)
            .bazaar("SHARD_C", 5, 3);
    private final AttributeBook book = new AttributeBook();

    private Map<String, Long> orders = Map.of();
    private long hunting = -1;

    private AttributePlan plan(String source, String sort, boolean hide) {
        return AttributePlan.build(book, hunting, Map.of("SHARD_A", 3L), orders, 0, prices, source, true, sort, "all", hide);
    }

    @Test void spendingAndPrices() {
        book.merge(page(1, 1, false, entry("A", 3, 2, 30)), 0);
        var ready = plan("insta_buy", "next", true);
        assertEquals(1, ready.ready());
        assertTrue(ready.ranked().isEmpty());
        assertEquals(27, ready.shardsToMax());
        assertEquals(540, ready.costToMax());
        book.syphon("A", 2, 4, 4, 3);
        var row = plan("insta_buy", "next", true).ranked().getFirst();
        assertEquals(1, row.owned());
        assertEquals(3, row.buyNext());
        assertEquals(60, row.costNext());
        assertEquals(38, row.buyMax());
        assertEquals(760, row.costMax());
        assertEquals(30, plan("buy_order", "next", true).ranked().getFirst().costNext());
        assertEquals(-1, plan("none", "next", true).costToMax());
        prices.valuation(Valuation.NPC);
        var npc = plan("insta_buy", "next", true);
        assertEquals(-1, npc.costToMax());
        assertEquals(-1, npc.ranked().getFirst().costNext());
        assertEquals(38, npc.shardsToMax());
    }

    private List<String> names(String sort, boolean hide) {
        return plan("insta_buy", sort, hide).ranked().stream().map(row -> row.entry().name()).toList();
    }

    @Test void rankingAndMissing() {
        book.merge(page(1, 1, false, entry("B", 6, 1, 27), entry("C", 4, 2, 37),
                entry("A", 5, 4, 8), entry("Packrat", 0, 1, 64), entry("Done", 10, 0, 0),
                entry("Reptiloid", -1, -1, -1)), 0);
        var plan = plan("insta_buy", "next", true);
        assertEquals(5, plan.all());
        assertEquals(4, plan.found());
        assertEquals(1, plan.maxed());
        assertEquals(25, plan.levels());
        assertEquals(List.of("Packrat"), plan.unpriced());
        assertEquals(-1, plan.byId().get("SHARD_PACKRAT_SKULL").costMax());
        assertEquals(555, plan.costToMax());
        assertEquals(List.of("B", "C", "A", "Packrat"), names("next", true));
        assertEquals(List.of("A", "C", "B", "Packrat"), names("max", true));
        assertEquals(List.of("Packrat", "C", "A", "B"), names("level", true));
        assertEquals(List.of("A", "B", "C", "Packrat", "Done"), names("name", false));
        assertFalse(plan.byId().get("SHARD_DONE").coming(), "Nothing is on order for a maxed one");
        var empty = new AttributeBook();
        empty.merge(page(1, 1, false, entry("Packrat", 0, 1, 64)), 0);
        var unknown = AttributePlan.build(empty, -1, Map.of(), Map.of(), -1, prices, "insta_buy", true, "next", "all", true);
        assertEquals(-1, unknown.costToMax());
        assertEquals(-1, unknown.ranked().getFirst().owned());
    }

    @Test void whatHuntingDoesNotAllowYetIsNoNextStep() {
        // Grove is Common, Tempest a Legendary from before the skill, Molthorn a Legendary that needs 20.
        book.merge(page(1, 1, false, entry("Grove", 3, 6, 80), entry("Tempest", 3, 2, 20), entry("Molthorn", 3, 2, 20)), 0);
        assertEquals(List.of("Grove", "Molthorn", "Tempest"), names("name", true), "an unknown level hides nothing");
        hunting = 19;
        assertEquals(List.of("Grove", "Tempest"), names("name", true));
        orders = Map.of("SHARD_MOLTHORN", 5L);
        var plan = plan("insta_buy", "next", true);
        var locked = plan.byId().get("SHARD_MOLTHORN");
        assertEquals(20, locked.hunting());
        assertFalse(locked.ready() || locked.coming());
        assertEquals(0, plan.coming());
        assertEquals(80 + 20 + 15, plan.shardsToMax(), "it is still part of the way to everything");
        assertTrue(AttributeCard.hover(locked, null).toString().contains("Hunting 20"));
        hunting = 20;
        assertEquals(1, plan("insta_buy", "next", true).coming());
        assertEquals(0, plan("insta_buy", "next", true).byId().get("SHARD_MOLTHORN").hunting());
    }

    @Test void ordersCoverWhatIsMissing() {
        book.merge(page(1, 1, false, entry("A", 3, 5, 30), entry("B", 6, 4, 27)), 0);
        orders = Map.of("SHARD_A", 2L, "SHARD_B", 1L);
        var plan = plan("insta_buy", "next", true);
        assertEquals(0, plan.ready());
        assertEquals(1, plan.coming());
        assertEquals(List.of("B"), names("next", true));
        assertEquals(3, plan.byId().get("SHARD_B").buyNext());
        assertEquals(25 + 26, plan.shardsToMax());
        assertEquals(25 * 20 + 26 * 10, plan.costToMax());
    }
}
