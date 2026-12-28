package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.features.world.DianaGearRead.Piece;
import java.util.*;
import org.junit.jupiter.api.Test;

class DianaGearPlanTest {
    private final DianaGearBook book = new DianaGearBook();
    private final DianaGearMath math = new DianaGearMath(300d, 30d, Rarity.MYTHIC);

    private DianaGearPlan plan(Valuation valuation, long max, String... hide) {
        return DianaGearPlan.build(book, math, null, new DianaGearPlan.Options(valuation, "value", max, Set.of(hide)),
                id -> id.equals("GOLDEN_FLEECE") ? Optional.of(new CraftQuote(id, 2e6, CraftQuote.Route.CRAFT,
                        Optional.empty(), List.of(), false, Optional.empty(), Optional.empty())) : Optional.empty());
    }

    @Test void missingOwnedAndCraft() {
        assertTrue(plan(Valuation.MARKET, 0).rows().isEmpty());
        for (String slot : List.of("helmet", "cloak")) book.read(slot, Piece.named("EMPTY", "Empty"), 10);
        var rows = plan(Valuation.MARKET, 0).rows();
        assertEquals("GOLDEN_FLEECE", rows.getFirst().id());
        assertEquals(2000000L, rows.getFirst().cost());
        assertNull(rows.getLast().cost());
        assertTrue(plan(Valuation.MARKET, 1).rows().isEmpty());
        assertEquals(1, plan(Valuation.MARKET, 0, "GOLDEN_FLEECE").rows().size());
        var npc = plan(Valuation.NPC, 1);
        assertEquals("gain", npc.order());
        assertNull(npc.rows().getFirst().cost());
        book.read("storage/GOLDEN_FLEECE", Piece.named("GOLDEN_FLEECE", "Fleece"), 10);
        assertEquals("CROWN_OF_GREED", plan(Valuation.MARKET, 0).rows().getFirst().id());
    }

    @Test void unlockIsSeparateAndHigherOwnedGearSuppressesLower() {
        book.read("griffin", Piece.named("GRIFFIN;4", "Griffin"), 1);
        book.read("petsComplete", Piece.named("PETS", "Pets"), 1);
        book.read("helmet", Piece.named("EMPTY", "Empty"), 1);
        book.read("storage/crown", Piece.named("CROWN_OF_AVARICE", "Crown"), 1);
        var rows = DianaGearPlan.build(book, new DianaGearMath(100d, 30d, Rarity.LEGENDARY), null,
                new DianaGearPlan.Options(Valuation.NPC, "gain", 0, Set.of()), id -> fail("NPC quote")).rows();
        assertEquals(2, rows.size());
        assertEquals("FOUR_EYED_FISH", rows.getFirst().id());
        assertEquals("GRIFFIN;5", rows.getLast().id(), "67M of upgrade stones without a known gain are no next step");
        assertNull(rows.getLast().percent());
    }

    @Test void unknownReplacementThenMenuAndItemPrecedence() {
        book.read("cloak", Piece.named("CLOAK", "Cloak"), 1);
        assertTrue(plan(Valuation.NPC, 0).rows().isEmpty());
        for (String stat : List.of("Magic Find", "Tracking"))
            book.read("flat/" + stat + "/Cloak", new Piece("SOURCE", stat, 1d, null, -1, 0, -1, -1, ""), 1);
        assertEquals(1, plan(Valuation.NPC, 0).rows().size());
        book.read("cloak", new Piece("CLOAK", "Cloak", 5d, 15d, -1, 0, -1, -1, ""), 2);
        assertTrue(plan(Valuation.NPC, 0).rows().isEmpty());
    }

    @Test void setStep() {
        for (var slot : DianaGearRead.SLOTS) book.read(slot, new Piece(slot.equals("gloves") ? "MYTHOS_BRACELET" : "MYTHOS_" + slot.toUpperCase(Locale.ROOT),
                slot, 0d, 0d, -1, 0, -1, -1, ""), 10);
        assertTrue(plan(Valuation.MARKET, 0).rows().getFirst().name().contains("Mythos 8 to 7"));
    }

    @Test void tiesAndQuantity() {
        var level = new AttributeLevels.Level("Tracking", 9, 3, 3, true);
        var levels = new AttributeLevels(Map.of("SHARD_DODO", level, "SHARD_SPHINX", level), false, 10);
        var rows = DianaGearPlan.build(book, math, levels, new DianaGearPlan.Options(Valuation.MARKET,
                "value", 0, Set.of()), id -> Optional.of(new CraftQuote(id, 500, CraftQuote.Route.INSTANT_BUY,
                Optional.empty(), List.of(), false, Optional.empty(), Optional.empty()))).rows();
        assertEquals("SHARD_DODO", rows.getFirst().id());
        assertEquals(1500, rows.getFirst().cost());
    }

    /** SBO ItemPrices.kt: the old id is a leftover without orders. */
    @Test void lootingIsPricedUnderItsNewId() {
        var sold = new java.util.HashMap<String, Double>(Map.of("ENCHANTMENT_LOOTING_7", 5d, "ENCHANTMENT_LOOTING_NEW_7", 9d));
        java.util.function.Function<String, Optional<CraftQuote>> quotes = id -> Optional.ofNullable(sold.get(id))
                .map(cost -> new CraftQuote(id, cost, CraftQuote.Route.INSTANT_BUY, Optional.empty(), List.of(), false,
                        Optional.empty(), Optional.empty()));
        assertEquals(9, DianaGear.quote(quotes, "ENCHANTMENT_LOOTING_7").orElseThrow().unitCost());
        sold.remove("ENCHANTMENT_LOOTING_NEW_7");
        assertEquals(5, DianaGear.quote(quotes, "ENCHANTMENT_LOOTING_7").orElseThrow().unitCost());
        assertTrue(DianaGear.quote(quotes, "GOLDEN_FLEECE").isEmpty());
    }
}
