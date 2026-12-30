package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.AccessoryBag.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.price.Valuation;

class AccessoryAdviceTest {
    static final String WITHER = "WITHER_ARTIFACT", TAL = "SCAVENGER_TALISMAN", RING = "SCAVENGER_RING";
    final FixedPrices prices = new FixedPrices();
    static final ItemUpgrades ITEMS = new ItemUpgrades() {
        public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
        public Optional<Prestige> prestige(String id) { return Optional.empty(); }
        public Optional<String> previousTier(String id) { return Optional.empty(); }
        public Optional<CatalogFacts> facts(String id) {
            Rarity tier = switch (id) {
                case WITHER, "EPIC" -> Rarity.EPIC;
                case "WITHER_RELIC" -> Rarity.LEGENDARY;
                case "MASTER_SKULL_TIER_2", RING -> Rarity.UNCOMMON;
                case "SCAVENGER_ARTIFACT" -> Rarity.RARE;
                default -> null;
            };
            return Optional.of(new CatalogFacts("ACCESSORY", Optional.ofNullable(tier), Optional.empty(),
                    false, Optional.of(!id.equals("LOCKED"))));
        }
    };

    static Owned owned(int slot, String id, Rarity rarity) {
        return new Owned(slot, id, Optional.of(rarity), false, AccessoryPower.of(rarity, id).orElseThrow(), false, "Hint");
    }

    static Missing dye(int slot, String id) { return new Missing(slot, id, id, "", "Get it"); }

    static AccessoryBook book(List<Owned> owned, Missing... missing) {
        var book = new AccessoryBook();
        book.put(new Page(owned, List.of(missing), Optional.of(new Slots(2, 3)), 1, 1, ""), 10);
        return book;
    }

    @Test void onlyOneBaseCopyIsAlreadyPaidFor() {
        String base = "MASTER_SKULL_TIER_1";
        var book = book(List.of(owned(10, base, Rarity.COMMON)));
        prices.lowestBin(base, 50000);
        var advice = AccessoryFixture.advice(book, prices, ITEMS, false, 125, .01);
        assertEquals(150000, advice.ranked.getFirst().coins().orElseThrow());
        assertTrue(advice.plan(100000, 2).isEmpty());
    }

    @Test void bestTierAndCraft() {
        prices.lowestBin(WITHER, 40e6).lowestBin("WITHER_RELIC", 60e6).lowestBin(RING, 300000)
                .bazaar(TAL, 60000, 50000).bazaar("BLOOD_STAINED_COINS", 10000, 1)
                .bazaar("FRESHLY_MINTED_COINS", 20000, 1);
        var book = book(List.of(owned(12, TAL, Rarity.COMMON)), dye(10, WITHER));
        var advice = AccessoryFixture.advice(book, prices, ITEMS, false, 125, .01);
        assertEquals(3, AccessoryPower.forecast(ITEMS, TAL));
        assertEquals(2, advice.ranked.size());
        assertEquals(RING, advice.ranked.getFirst().target());
        assertEquals(100000, advice.ranked.getFirst().rate());
        assertEquals(WITHER, advice.ranked.getLast().target());
        assertEquals(40e6 / 12, advice.ranked.getLast().rate());
        prices.lowestBin(RING, 150000);
        // Buy the ring for 150,000, sell the talisman for 50,000 less 1.25% tax.
        assertEquals((150000 - 49375) / 2.0, AccessoryFixture.advice(book, prices, ITEMS, false, 125, .01).ranked.getFirst().rate());
        prices.valuation(Valuation.NPC);
        advice = AccessoryFixture.advice(book, prices, ITEMS, false, 125, .01);
        assertEquals(WITHER, advice.ranked.getFirst().target(), "one tier after the other without a market");
        assertTrue(advice.ranked.stream().allMatch(c -> c.coins().isEmpty()));
        assertTrue(advice.plan(100000000, 5).isEmpty());
    }

    @Test void craftingKeepsTheRecombobulator() {
        // A recombobulated talisman already has the power of a plain ring.
        var recombed = new Owned(12, TAL, Optional.of(Rarity.UNCOMMON), true, 5, false, "Hint");
        prices.lowestBin(RING, 100).lowestBin(TAL, 50).bazaar("BLOOD_STAINED_COINS", 10000, 1)
                .bazaar("FRESHLY_MINTED_COINS", 20000, 1);
        var advice = AccessoryFixture.advice(book(List.of(recombed)), prices, ITEMS, true, 125, .01);
        var ring = advice.details.get(new AccessoryAdvice.Position(1, 12)).stream()
                .filter(c -> c.target().equals(RING)).findFirst().orElseThrow();
        assertEquals(3, ring.gain());
        assertTrue(ring.coins().orElseThrow() > 1000, "the price of crafting, not of buying a plain ring");
        // The artifact can be bought plain (+3) or crafted all the way (+7): the better rate wins.
        prices.lowestBin("SCAVENGER_ARTIFACT", 60);
        var artifact = AccessoryFixture.advice(book(List.of(recombed)), prices, ITEMS, true, 125, .01).details
                .get(new AccessoryAdvice.Position(1, 12)).stream()
                .filter(c -> c.target().equals("SCAVENGER_ARTIFACT")).findFirst().orElseThrow();
        assertEquals(3, artifact.gain());
        prices.valuation(Valuation.NPC);
        artifact = AccessoryFixture.advice(book(List.of(recombed)), prices, ITEMS, true, 125, .01).details
                .get(new AccessoryAdvice.Position(1, 12)).stream()
                .filter(c -> c.target().equals("SCAVENGER_ARTIFACT")).findFirst().orElseThrow();
        assertEquals(7, artifact.gain());
    }

    /** Patch 0.27.3, docs/game/guides/accessories.md; the prism's own lore says +8 (NotEnoughUpdates-REPO). */
    @Test void specialGivesNoneAndThePrismIsRare() {
        for (var rarity : List.of(Rarity.SPECIAL, Rarity.VERY_SPECIAL)) {
            assertTrue(AccessoryPower.of(rarity, "A").isEmpty());
            assertEquals(0, AccessoryPower.recomb(rarity, "A"));
        }
        assertEquals(8, AccessoryPower.of(Rarity.RARE, "RIFT_PRISM").orElseThrow());
        assertEquals(4, AccessoryPower.recomb(Rarity.RARE, "RIFT_PRISM"));
        assertEquals(6, AccessoryPower.recomb(Rarity.LEGENDARY, "A"));
    }

    @Test void recombsAndSlots() {
        prices.lowestBin("RECOMBOBULATOR_3000", 6e6).lowestBin("A", 1e6).lowestBin("B", 2e6);
        var book = book(List.of(owned(11, "EPIC", Rarity.EPIC), owned(12, "HEGEMONY_ARTIFACT", Rarity.LEGENDARY),
                owned(13, "LOCKED", Rarity.COMMON), owned(14, "RIFT_PRISM", Rarity.RARE)), dye(15, "A"), dye(16, "B"));
        var advice = AccessoryFixture.advice(book, prices, ITEMS, true, 125, .01);
        assertEquals(5, advice.ranked.size());
        assertEquals(4, advice.ranked.getLast().gain());
        assertEquals(1.5e6, advice.ranked.getLast().rate());
        assertEquals(12, advice.ranked.get(1).gain());
        var plan = advice.plan(10000000, 1).orElseThrow();
        assertEquals(15, plan.mp());
        assertEquals(7e6, plan.coins());
        assertEquals(2, plan.steps().size());
    }

    @Test void duplicatesAndUnknownCost() {
        prices.lowestBin(RING, 300000).lowestBin("A", 1).bazaar("BLOOD_STAINED_COINS", 10000, 1);
        var duplicate = AccessoryFixture.advice(book(List.of(owned(10, RING, Rarity.UNCOMMON),
                owned(11, "SCAVENGER_ARTIFACT", Rarity.RARE))), prices, ITEMS, false, 125, .01);
        // One coin under the lowest BIN, less the 1% listing fee.
        assertEquals(296999, duplicate.duplicates.getFirst().coins().orElseThrow());
        assertTrue(duplicate.ranked.isEmpty());
        assertTrue(duplicate.plan(500, 1).isEmpty());
        var advice = AccessoryFixture.advice(book(List.of(owned(12, TAL, Rarity.COMMON)), dye(10, "A")), prices, ITEMS, false, 125, .01);
        assertEquals(2, advice.ranked.size());
        assertEquals(300000, advice.ranked.getLast().coins().orElseThrow(), "a tier nobody buys back brings nothing");
    }

    /** Taking an accessory out pulls the next page's first item forward, so a page read earlier still lists it. */
    @Test void anItemSeenOnTwoPagesIsRankedOnce() {
        prices.lowestBin(RING, 150000).bazaar(TAL, 60000, 50000);
        var book = new AccessoryBook();
        var slots = Optional.of(new Slots(2, 3));
        var before = new Owned(10, TAL, Optional.of(Rarity.COMMON), false, 3, false, "Hint");
        book.put(new Page(List.of(before), List.of(), slots, 2, 2, ""), 10);
        book.put(new Page(List.of(owned(44, TAL, Rarity.COMMON)), List.of(), slots, 1, 2, ""), 20);
        var advice = AccessoryFixture.advice(book, prices, ITEMS, false, 125, .01);
        assertEquals(1, advice.ranked.size());
        assertEquals(1, advice.upgradable);
        assertEquals(new AccessoryAdvice.Position(1, 44), advice.ranked.getFirst().position(), "the latest sighting");
        var plan = advice.plan(100000000, 1).orElseThrow();
        assertEquals(advice.ranked.getFirst().gain(), plan.mp());
        assertEquals(150000 - 49375, plan.coins());
        assertEquals(2, advice.details.size(), "both slots still explain themselves");
    }

    /** Taking one out moves the rest up a slot, so a page read before still shows what is now on the page before it. */
    @Test void anAccessorySeenOnTwoPagesIsOneAccessory() {
        prices.lowestBin("RECOMBOBULATOR_3000", 6e6);
        var book = new AccessoryBook();
        book.put(new Page(List.of(owned(44, "EPIC", Rarity.EPIC)), List.of(), Optional.of(new Slots(37, 80)), 1, 2, ""), 1);
        book.put(new Page(List.of(owned(10, "EPIC", Rarity.EPIC)), List.of(), Optional.of(new Slots(37, 80)), 2, 2, ""), 1);
        var advice = AccessoryFixture.advice(book, prices, ITEMS, true, 125, .01);
        assertEquals(1, advice.ranked.size());
        assertEquals(4, advice.plan(100_000_000, 5).orElseThrow().mp());
        assertEquals(6e6, advice.plan(100_000_000, 5).orElseThrow().coins());
    }

    @Test void twoMissingTiersOfOneFamilyAreOneSuggestion() {
        prices.lowestBin(TAL, 100).lowestBin(RING, 200);
        var advice = AccessoryFixture.advice(book(List.of(), dye(10, TAL), dye(11, RING)), prices, ITEMS, false, 125, .01);
        assertEquals(2, advice.missing);
        assertEquals(1, advice.ranked.size());
        // Somebody who owns a tier of the family is shown its upgrade, never a second accessory to buy.
        advice = AccessoryFixture.advice(book(List.of(owned(12, TAL, Rarity.COMMON)), dye(11, RING)), prices, ITEMS, false, 125, .01);
        assertTrue(advice.ranked.stream().noneMatch(AccessoryAdvice.Candidate::needsSlot));
    }

    @Test void aFullBagStillTakesUpgrades() {
        prices.lowestBin("A", 1).lowestBin("RECOMBOBULATOR_3000", 6e6);
        var advice = AccessoryFixture.advice(book(List.of(owned(11, "EPIC", Rarity.EPIC)), dye(10, "A")), prices, ITEMS, true, 125, .01);
        var plan = advice.plan(10_000_000, 0).orElseThrow();
        assertEquals(List.of(AccessoryAdvice.Kind.RECOMB), plan.steps().stream().map(AccessoryAdvice.Candidate::kind).toList());
        assertEquals(4, plan.mp());
        assertTrue(advice.plan(0, 5).isEmpty(), "an empty purse buys nothing");
    }

    @Test void anUnknownAccessoryIsOnlyAHint() {
        prices.lowestBin("A", 1);
        var unknown = new Missing(10, "Rift Prism", "", "", "Found in The Rift.");
        var advice = AccessoryFixture.advice(book(List.of(), unknown), prices, ITEMS, true, 125, .01);
        assertEquals(1, advice.missing);
        assertTrue(advice.ranked.isEmpty());
        var shown = advice.details.get(new AccessoryAdvice.Position(1, 10));
        assertEquals(List.of(AccessoryAdvice.Kind.HINT_ONLY), shown.stream().map(AccessoryAdvice.Candidate::kind).toList());
        assertEquals("Found in The Rift.", shown.getFirst().hint());
    }
}
