package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightTable.*;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightMath.*;
import java.math.BigDecimal;

class FarmWeightMathTest {
    private final FarmWeightInputs inputs = new FarmWeightInputs();

    private void set(String id, long amount) {
        inputs.put(id, new FarmWeightInputs.Reading(amount, FarmWeightInputs.State.KNOWN, 1, 0));
    }

    private void hundred() {
        set("CACTUS", 17873065);
        set("CARROT_ITEM", 30000000);
        set("INK_SACK:3", 27673375);
        set("MELON", 48843588);
        set("MUSHROOM_COLLECTION", 9094427);
        set("NETHER_STALK", 24860681);
        set("POTATO_ITEM", 29832817);
        set("PUMPKIN", 9923612);
        set("SUGAR_CANE", 19888545);
        set("WHEAT", 10000000);
        set("DOUBLE_PLANT", 20000000);
        set("MOONFLOWER", 20000000);
        set("WILD_ROSE", 20000000);
    }

    private void check(double exact, String display) {
        var score = score(inputs, DEFAULT, false, true);
        assertEquals(exact, score.total().doubleValue(), 1e-9);
        assertEquals(display, round(score.total()).toPlainString());
    }

    @Test void mushroomAndFullProfile() {
        check(0, "0.00");
        set("MUSHROOM_COLLECTION", 9094427);
        check(100, "100.00");
        set("CACTUS", 17873065);
        check(175, "175.00");
        hundred();
        check(16800.0 / 13, "1292.31");
        set("farming_level", 54);
        set("anita_tier", 3);
        set("minion.Wheat", 1);
        set("minion.Cactus", 1);
        medals(3, 5, 10);
        check(16800.0 / 13 + 123.25, "1415.56");
    }

    @Test void liveRepricesMushrooms() {
        hundred();
        inputs.gain("WHEAT", 10000);
        check(1300.1 - 10000 / 1300.1, "1292.41");
        hundred();
        inputs.gain("MUSHROOM_COLLECTION", 909443);
        double m = 10003870 / 90944.27;
        check(1200 + m * (1 - 100 / (1200 + m)), "1301.60");
    }

    @Test void factorsAndOverrides() {
        set("WHEAT", 1);
        check(.00001, "0.00");
        assertEquals(.5, score(inputs, DEFAULT.override("WHEAT=2"), false, true).total().doubleValue());
        assertTrue(assertThrows(IllegalArgumentException.class, () -> DEFAULT.override("WHEAT=1\nMELON=0"))
                .getMessage().contains("line 2"));
        set("WHEAT", 0);
        set("MELON", 1000000);
        check(1000000 / 488435.88, "2.05");
    }

    @Test void pestBands() {
        int[] kills = {50, 51, 86, 100, 300, 1000, 2000};
        int[] expected = {0, 854, 30742, 42697, 328350, 1959911, 5002075};
        for (int i = 0; i < kills.length; i++)
            assertEquals(BigDecimal.valueOf(expected[i]), drops("Beetle", kills[i], DEFAULT));
        assertEquals(2375996, drops("Mite", 2000, DEFAULT).intValueExact());
        assertEquals(14068, drops("Slug", 120, DEFAULT).intValueExact());
        set("NETHER_STALK", 24860681);
        set("pest.Beetle", 1000);
        check((24860681 - 1959911) / 248606.81, "92.12");
        assertEquals(100, score(inputs, DEFAULT, false, false).total().doubleValue());
        set("pest.Beetle", 86);
        double net = 24829939 / 248606.81;
        check(net, "99.88");
        hundred();
        check(1200 + net - 10000 / (1200 + net), "1292.18");
    }

    @Test void slugAffectsOnlyDenominatorAndZeroStaysFinite() {
        set("pest.Slug", 120);
        set("MUSHROOM_COLLECTION", 1000);
        check(0, "0.00");
        set("CACTUS", 17873065);
        check(100 + 500 / 90944.27, "100.01");
        set("MUSHROOM_COLLECTION", 9094427);
        double denominator = 100 + (9094427 - 14068) / 90944.27;
        check(200 - 5000 / denominator, "174.98");
    }

    @Test void levelsAndMinions() {
        set("farming_level", 49);
        check(0, "0.00");
        set("farming_level", 50);
        check(100, "100.00");
        set("farming_level", 59);
        check(100, "100.00");
        set("farming_level", 60);
        check(250, "250.00");
        set("farming_level", 0);
        MINIONS.forEach(n -> set("minion." + n, 1));
        check(60, "60.00");
    }

    private void medals(int d, int p, int g) {
        set("medals_diamond", d);
        set("medals_platinum", p);
        set("medals_gold", g);
    }

    @Test void bestThousand() {
        medals(3, 5, 10);
        check(7.25, "7.25");
        medals(900, 200, 500);
        check(725, "725.00");
        medals(1200, 0, 0);
        check(750, "750.00");
    }

    @Test void aHarvestGivesTheSameScoreAsAFullOne() {
        for (boolean profile : List.of(false, true)) {
            for (boolean pests : List.of(false, true)) {
                hundred();
                for (String id : DEFAULT.crops().keySet()) set("profile." + id, 3_000_000);
                set("pest.Cricket", 90_000);
                set("pest.Fly", 400_000);
                set("anita_tier", 3);
                var live = score(inputs, DEFAULT, profile, pests);
                for (String id : DEFAULT.crops().keySet()) {
                    inputs.gain(id, 123_457);
                    live = live.gained(id, inputs, DEFAULT, profile, pests);
                    assertEquals(score(inputs, DEFAULT, profile, pests), live, id);
                }
            }
        }
    }

    @Test void aFirstHarvestOfAnUnknownCropCounts() {
        set("WHEAT", 10_000_000);
        var before = score(inputs, DEFAULT, false, true);
        inputs.gain("CACTUS", 500_000);
        assertEquals(score(inputs, DEFAULT, false, true), before.gained("CACTUS", inputs, DEFAULT, false, true));
    }

    @Test void theCardHasACommaBetweenThousands() {
        assertEquals("0.00", FarmWeightCard.format(BigDecimal.ZERO));
        assertEquals("999.99", FarmWeightCard.format(new BigDecimal("999.99")));
        assertEquals("1,000.00", FarmWeightCard.format(new BigDecimal("999.995")));
        assertEquals("-999.00", FarmWeightCard.format(new BigDecimal("-999")));
        assertEquals("1,234,567.80", FarmWeightCard.format(new BigDecimal("1234567.8")));
        hundred();
        var card = FarmWeightCard.build(score(inputs, DEFAULT, false, true), new FarmWeightHistory.Gains(0, 0, 0),
                List.of(), 0, "");
        assertTrue(card.score().endsWith("1,292.31"), card.score());
    }

    @Test void aCardIsNewOnlyWhenItReadsDifferently() {
        set("WHEAT", 10_000_000);
        var score = score(inputs, DEFAULT, false, true);
        var gains = new FarmWeightHistory.Gains(1, 1, 1);
        var card = FarmWeightCard.build(score, gains, List.of("day"), 30_001, "");
        assertEquals(card, FarmWeightCard.build(score, gains, List.of("day"), 60_000, ""));
        var older = FarmWeightCard.build(score, gains, List.of("day"), 60_001, "");
        assertNotEquals(card, older);
        assertNotEquals(card.details(), older.details());
        assertNotEquals(card, FarmWeightCard.build(score, gains, List.of("other"), 30_001, ""));
        inputs.gain("WHEAT", 1);
        assertNotEquals(card, FarmWeightCard.build(score(inputs, DEFAULT, false, true), gains, List.of("day"), 30_001, ""));
    }
}
