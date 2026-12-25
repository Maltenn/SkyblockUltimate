package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class FortunePartsTest {
    private static SkyblockItem item(String data, String... lore) {
        return ItemReader.read(ItemReader.parseJson(data), "Thing", List.of(lore), 1).orElseThrow();
    }

    private static final SkyblockItem HELMET = item(
            "{\"id\":\"FERMENTO_HELMET\",\"modifier\":\"mossy\",\"gems\":{\"PERIDOT_0\":\"FINE\",\"PERIDOT_1\":\"PERFECT\"}}",
            "Farming Fortune: +68 (+25) (+13)", "LEGENDARY HELMET");

    @Test void onlyWhatTheItemPrintsCounts() {
        assertEquals(new FortuneParts(25, 13), FortuneParts.of(HELMET));
        // Another amount than the table's: it stays with the item.
        assertEquals(new FortuneParts(0, 13), FortuneParts.of(item(
                "{\"id\":\"A\",\"modifier\":\"mossy\",\"gems\":{\"PERIDOT_0\":\"FINE\",\"PERIDOT_1\":\"PERFECT\"}}",
                "Farming Fortune: +68 (+26) (+13)", "LEGENDARY HELMET")));
        assertEquals(FortuneParts.NONE, FortuneParts.of(item("{\"id\":\"A\",\"modifier\":\"mossy\"}", "LEGENDARY HELMET")));
        assertEquals(new FortuneParts(25, 0), FortuneParts.of(item("{\"id\":\"A\",\"modifier\":\"earthy\"}",
                "Farming Fortune: +56 (+30) (+25)", "LEGENDARY HOE")), "books come first");
    }

    @Test void whatWouldHelp() {
        var prices = new FixedPrices().bazaar("OVERGROWN_GRASS", 750_000, 1).bazaar("FLAWLESS_PERIDOT_GEM", 290_000, 1)
                .bazaar("LARGE_WALNUT", 100_000, 1).bazaar("OVERPRICED_DRINK", 9_000_000, 1);
        var gem = FortuneParts.advice(HELMET, "Helmet", "ARMOR", prices);
        assertEquals(1, gem.size(), "already Mossy");
        assertEquals("Helmet: Flawless Peridot +1", gem.getFirst().step());
        assertEquals(300_000, gem.getFirst().coins().orElseThrow(), "with taking the old one out");
        var hoe = item("{\"id\":\"HOE\",\"modifier\":\"bountiful\"}", "Farming Fortune: +56 (+7)", "LEGENDARY HOE");
        var reforge = FortuneParts.advice(hoe, "Tool", "FARMING_TOOL", prices);
        assertEquals("Tool: Earthy +18", reforge.getFirst().step(), "the cheaper of the two best");
        assertEquals(125_000, reforge.getFirst().coins().orElseThrow());
        assertTrue(FortuneParts.advice(hoe, "Tool", "FARMING_TOOL", prices.valuation(Valuation.NPC)).getFirst().coins().isEmpty());
        var pests = item("{\"id\":\"FERMENTO_BOOTS\",\"modifier\":\"mantid\"}", "Farming Fortune: +40 (+10)", "LEGENDARY BOOTS");
        assertTrue(FortuneParts.advice(pests, "Boots", "ARMOR", prices).isEmpty(), "worn for pests");
    }

    @Test void brassForTheNextCropUpgrade() {
        var five = new FortuneSnapshot.Upgrade(5, 9, 25);
        var next = FortuneAdvice.crop("Wheat", five, OptionalDouble.of(2000), 0).orElseThrow();
        assertEquals("Wheat tier 6 +5", next.step());
        assertEquals("500 Brass", next.cost());
        assertEquals(1_000_000, next.coins().orElseThrow());
        assertTrue(FortuneAdvice.crop("Wheat", five, OptionalDouble.empty(), 12).orElseThrow().coins().isEmpty());
        assertTrue(FortuneAdvice.crop("Wheat", five, OptionalDouble.of(2000), 11).isEmpty(), "Garden level 12 first");
        assertTrue(FortuneAdvice.crop("Wheat", new FortuneSnapshot.Upgrade(9, 9, 45), OptionalDouble.of(1), 0).isEmpty());
        assertTrue(FortuneAdvice.crop("Wheat", new FortuneSnapshot.Upgrade(3, 12, 15), OptionalDouble.of(1), 0).isEmpty());
    }
}
