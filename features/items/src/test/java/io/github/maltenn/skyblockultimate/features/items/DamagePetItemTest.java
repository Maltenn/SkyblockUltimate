package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.features.items.DamagePets.Pet;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DamagePetItemTest {
    @Test
    void everyItemWithAndWithoutStats() {
        var base = Map.of("crit_damage", 50.0, "crit_chance", 10.0, "health", 100.0, "defense", 20.0,
                "strength", 40.0, "intelligence", 100.0, "attack_speed", 5.0);
        assertEquals(19, DamagePetItem.ITEMS.size());
        for (var item : DamagePetItem.ITEMS.values()) {
            for (var initial : java.util.List.of(base, Map.<String, Double>of())) {
                var actual = new HashMap<>(initial);
                item.apply(actual);
                var expected = new HashMap<>(initial);
                switch (item.id()) {
                    case "PET_ITEM_IRON_CLAWS_COMMON", "GOLD_CLAWS" -> {
                        double factor = item.id().equals("GOLD_CLAWS") ? 1.5 : 1.4;
                        expected.computeIfPresent("crit_chance", (k, v) -> v * factor);
                        expected.computeIfPresent("crit_damage", (k, v) -> v * factor);
                    }
                    case "PET_ITEM_SHARPENED_CLAWS_UNCOMMON" -> expected.merge("crit_damage", 15.0, Double::sum);
                    case "SERRATED_CLAWS" -> expected.merge("crit_damage", 25.0, Double::sum);
                    case "PET_ITEM_BIG_TEETH_COMMON" -> expected.merge("crit_chance", 5.0, Double::sum);
                    case "BIGGER_TEETH" -> expected.merge("crit_chance", 10.0, Double::sum);
                    case "PET_ITEM_HARDENED_SCALES_UNCOMMON" -> expected.merge("defense", 25.0, Double::sum);
                    case "REINFORCED_SCALES" -> expected.merge("defense", 40.0, Double::sum);
                    case "PET_ITEM_SPOOKY_CUPCAKE" -> expected.merge("strength", 30.0, Double::sum);
                    case "ANTIQUE_REMEDIES" -> expected.computeIfPresent("strength", (k, v) -> v * 1.8);
                    case "HEPHAESTUS_REMEDIES" -> expected.computeIfPresent("strength", (k, v) -> v * 2);
                    case "CROCHET_TIGER_PLUSHIE" -> expected.merge("attack_speed", 35.0, Double::sum);
                    case "HEPHAESTUS_PLUSHIE" -> expected.merge("attack_speed", 50.0, Double::sum);
                    case "MINOS_RELIC" -> expected.replaceAll((k, v) -> v * 1.333);
                    case "HEPHAESTUS_RELIC" -> expected.replaceAll((k, v) -> v * 1.5);
                    case "PET_ITEM_TEXTBOOK" -> expected.computeIfPresent("intelligence", (k, v) -> v * 2);
                    case "PET_ITEM_TIER_BOOST", "DWARF_TURTLE_SHELMET", "HEPHAESTUS_SHELMET" -> { }
                    default -> throw new AssertionError(item.id());
                }
                assertEquals(expected, actual, item.id());
            }
        }
    }

    @Test
    void statScalesBeforeTheItemAndPerksStaySeparate() {
        var lion = new Pet("LION", Rarity.EPIC, 1, "ANTIQUE_REMEDIES");
        assertEquals(.9, DamagePets.stats(lion).get("strength"), 1e-8);
        assertEquals(90, DamagePets.stats(lion.top()).get("strength"), 1e-8);
        assertEquals(15, DamagePets.perks(lion.top(), null).get("strength"));
        assertEquals(30.5, DamagePets.stats(lion.holding("PET_ITEM_SPOOKY_CUPCAKE")).get("strength"));
        var dragon = new Pet("GOLDEN_DRAGON", Rarity.LEGENDARY, 100, "HEPHAESTUS_RELIC");
        assertEquals(0, DamagePets.stats(dragon).get("strength"));
        assertEquals(75, DamagePets.stats(dragon.top()).get("strength"));
        assertEquals(Rarity.LEGENDARY, dragon.holding(DamagePetItem.BOOST).effective());
        var raised = lion.holding(DamagePetItem.BOOST);
        assertEquals(Rarity.LEGENDARY, raised.effective());
        assertEquals(20, DamagePets.perks(raised.top(), null).get("strength"));
        assertEquals(Rarity.EPIC, raised.holding("").effective());
    }

    @Test
    void oldUnknownBareAndBrokenReadings() {
        var old = Pet.decode("LION;RARE;1").orElseThrow();
        assertEquals(Pet.UNKNOWN, old.item());
        for (var pet : java.util.List.of(old, old.holding(""), old.holding("MINOS_RELIC"), Pet.NONE)) {
            assertEquals(pet, Pet.decode(pet.encode()).orElseThrow());
            var body = new DamageStats.Body(Map.of("strength", 130.0), 1, pet.encode());
            assertEquals(body, DamageStats.Body.decode(body.encode()).orElseThrow());
        }
        assertTrue(Pet.decode("LION;RARE;1;").isEmpty());
        assertTrue(Pet.decode("LION;RARE;200;MINOS_RELIC").isEmpty());
        assertTrue(Pet.decode("LION;RARE;1;?;x").isEmpty());
        assertEquals(130, DamageStats.Body.decode("1|1|bad|strength=130,").orElseThrow().stats().get("strength"));
    }
}
