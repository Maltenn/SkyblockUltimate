package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightTable.*;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightInputs.State.*;
import static java.math.MathContext.DECIMAL64;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

record FarmWeightMath(BigDecimal total, BigDecimal crops, BigDecimal bonus,
                      Map<String, BigDecimal> weights, Map<String, BigDecimal> bonuses,
                      Map<String, BigDecimal> uncounted, List<String> missing, boolean complete,
                      Map<String, FarmWeightInputs.Reading> readings) {
    private static final String MUSHROOM = "MUSHROOM_COLLECTION";
    private static final int[] BRACKETS = {50, 100, 250, 500, 750, 1000};
    // Elite's walk uses the previous band size, not the difference between labels.
    private static final long[] WIDTH = {50, 200, 300, 450, 550, Long.MAX_VALUE};

    static BigDecimal drops(String pest, long kills, FarmWeightTable table) {
        long left = kills - 50;
        var sum = BigDecimal.ZERO;
        for (int i = 0; i < WIDTH.length && left > 0; i++) {
            long band = Math.min(left, WIDTH[i]);
            var rate = table.costs().get(pest + "@" + BRACKETS[i]);
            sum = sum.add(rate.multiply(BigDecimal.valueOf(band)).setScale(0, RoundingMode.CEILING));
            left -= band;
        }
        return sum;
    }

    static BigDecimal round(BigDecimal n) { return n.setScale(2, RoundingMode.HALF_UP); }

    static FarmWeightMath score(FarmWeightInputs inputs, FarmWeightTable table, boolean profile, boolean pests) {
        var readings = new LinkedHashMap<String, FarmWeightInputs.Reading>();
        var hints = new LinkedHashSet<String>();
        var weights = new LinkedHashMap<String, BigDecimal>();
        var excluded = new LinkedHashMap<String, BigDecimal>();
        var rates = table.costs();
        String prefix = profile ? "profile." : "";
        for (String id : table.crops().keySet()) {
            var crop = inputs.get(prefix + id);
            readings.put(id, crop);
            if (crop.state() == MISSING) {
                hints.add("Open Collections › Farming Collections");
                if (crop.seenAt() > 0) hints.add("Your share of the co-op total is not known");
            }
            String pest = table.pests().get(id);
            var deduction = BigDecimal.ZERO;
            if (pests && pest != null) {
                var kills = inputs.get("pest." + pest);
                readings.put("pest." + pest, kills);
                if (!kills.present()) hints.add("Open Bestiary › Garden (weight may be slightly high)");
                deduction = drops(pest, kills.value(), table);
                excluded.put(id, deduction);
            }
            if (crop.present()) {
                var net = BigDecimal.valueOf(crop.value()).subtract(deduction).max(BigDecimal.ZERO);
                weights.put(id, net.divide(rates.get(id), DECIMAL64));
            }
        }
        mushrooms(weights, readings, rates);

        var bonuses = new LinkedHashMap<String, BigDecimal>();
        var level = inputs.get("farming_level");
        readings.put("farming_level", level);
        if (!level.present()) hints.add("Open Your Skills");
        else bonuses.put("Farming", level.value() >= 60 ? rates.get("level60")
                : level.value() >= 50 ? rates.get("level50") : BigDecimal.ZERO);
        var anita = inputs.get("anita_tier");
        readings.put("anita_tier", anita);
        if (!anita.present()) hints.add("Open Anita's shop");
        else bonuses.put("Anita", rates.get("anita").multiply(BigDecimal.valueOf(anita.value())));
        long left = 1000;
        for (String medal : MEDALS) {
            var count = inputs.get("medals_" + medal);
            readings.put("medals_" + medal, count);
            if (!count.present()) hints.add("Open Jacob › Your Contests (every page)");
            else {
                long used = Math.min(left, count.value());
                bonuses.put(medal, rates.get(medal).multiply(BigDecimal.valueOf(used)));
                left -= used;
            }
        }
        for (String name : MINIONS) {
            var minion = inputs.get("minion." + name);
            readings.put("minion." + name, minion);
            if (minion.state() != KNOWN) hints.add("Open Crafted Minions (every page)");
            if (minion.present()) bonuses.merge("Minions XII", minion.value() > 0
                    ? rates.get("minion") : BigDecimal.ZERO, BigDecimal::add);
        }
        var crops = sum(weights);
        var bonus = sum(bonuses);
        return new FarmWeightMath(crops.add(bonus), crops, bonus, weights, bonuses, excluded, List.copyOf(hints),
                readings.values().stream().allMatch(r -> r.state() == KNOWN), readings);
    }

    /** Mushrooms last: their weight depends on all the others. */
    private static void mushrooms(Map<String, BigDecimal> weights, Map<String, FarmWeightInputs.Reading> readings,
                                  Map<String, BigDecimal> rates) {
        var sum = sum(weights);
        if (!weights.containsKey(MUSHROOM) || sum.signum() <= 0) return;
        var doubles = weights.getOrDefault("CACTUS", BigDecimal.ZERO)
                .add(weights.getOrDefault("SUGAR_CANE", BigDecimal.ZERO));
        // Slugs affect the denominator only. The replacement uses the raw collection.
        var raw = BigDecimal.valueOf(readings.get(MUSHROOM).value()).divide(rates.get(MUSHROOM), DECIMAL64);
        weights.put(MUSHROOM, raw.multiply(BigDecimal.ONE.subtract(
                doubles.divide(sum.multiply(BigDecimal.TWO), DECIMAL64))));
    }

    /**
     * The score after a {@link FarmWeightInputs#gain} of {@code id} and nothing else, which is what a harvest is.
     * Bonuses, pests and hints stay as they are. The same result as {@link #score} with the same table and choices.
     */
    FarmWeightMath gained(String id, FarmWeightInputs inputs, FarmWeightTable table, boolean profile, boolean pests) {
        if (!weights.containsKey(id)) return score(inputs, table, profile, pests);
        var read = new LinkedHashMap<>(readings);
        read.put(id, inputs.get(profile ? "profile." + id : id));
        var next = new LinkedHashMap<>(weights);
        next.put(id, net(id, read, table));
        if (next.containsKey(MUSHROOM)) next.put(MUSHROOM, net(MUSHROOM, read, table));
        mushrooms(next, read, table.costs());
        var sum = sum(next);
        return new FarmWeightMath(sum.add(bonus), sum, bonus, next, bonuses, uncounted, missing, complete, read);
    }

    private BigDecimal net(String id, Map<String, FarmWeightInputs.Reading> read, FarmWeightTable table) {
        return BigDecimal.valueOf(read.get(id).value()).subtract(uncounted.getOrDefault(id, BigDecimal.ZERO))
                .max(BigDecimal.ZERO).divide(table.costs().get(id), DECIMAL64);
    }

    boolean bonusSeen() { return !bonuses.isEmpty(); }

    private static BigDecimal sum(Map<String, BigDecimal> values) {
        var sum = BigDecimal.ZERO;
        for (var value : values.values()) sum = sum.add(value);
        return sum;
    }
}
