package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.HashMap;
import java.util.Map;

/**
 * How fast the player would farm a crop they never farmed: 20 blocks a second at their Farming Fortune for it, times the
 * share of that pace they reach with the crops they do farm. Always a guess, and shown as one.
 *
 * @param fortune by crop, without those nobody has read
 * @param share 1 while no farmed crop has both a pace and a fortune
 */
record CropPace(Map<String, Double> fortune, double share) {
    /** Knows nothing about the player. */
    static final CropPace FLAT = new CropPace(Map.of(), 1);

    static CropPace of(ValueReader values, Map<String, Long> rates) {
        var fortune = new HashMap<String, Double>();
        var universal = values.get(Fortune.UNIVERSAL);
        for (String crop : MilestoneTable.CROPS.keySet()) {
            // Without its own line a crop still has what counts for all of them.
            values.get(Fortune.CROPS.get(FortuneRead.canonical(crop))).or(() -> universal)
                    .ifPresent(value -> fortune.put(crop, value));
        }
        return of(fortune, rates);
    }

    static CropPace of(Map<String, Double> fortune, Map<String, Long> rates) {
        // Breaks missed, slow walking and turns are the same for the next crop. The middle one, so that one odd run is no rule.
        // Above 1 the tool in the hand has changed since that pace was measured.
        double[] shares = rates.entrySet().stream().filter(rate -> rate.getValue() > 0 && fortune.containsKey(rate.getKey())
                        && MilestoneTable.CROPS.containsKey(rate.getKey()))
                .mapToDouble(rate -> Math.min(1, rate.getValue() / most(rate.getKey(), fortune.get(rate.getKey())))).sorted().toArray();
        return new CropPace(Map.copyOf(fortune), shares.length == 0 ? 1 : shares[(shares.length - 1) / 2]);
    }

    /** Drops grow with 100 plus the fortune (docs/game/farming-garden.md). */
    private static double most(String crop, double fortune) {
        return CropRanking.defaultRate(MilestoneTable.CROPS.get(crop)) * (100 + Math.max(0, fortune)) / 100;
    }

    /** Crops an hour. */
    long guess(String crop) { return Math.max(1, Math.round(most(crop, fortune.getOrDefault(crop, 0.0)) * share)); }
}
