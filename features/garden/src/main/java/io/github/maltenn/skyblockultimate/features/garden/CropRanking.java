package io.github.maltenn.skyblockultimate.features.garden;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class CropRanking {
    private CropRanking() {}

    record Pick(String crop, int tier, int target, long remaining, long seconds, long gardenXp,
                long xpPerHour, boolean estimated) {}

    // Community estimate, unverified until a live recording confirms milestone rewards.
    static long gardenXp(int tier) {
        return 10L * Math.min(tier, 30);
    }

    static List<Pick> rank(Map<String, Long> counts, Map<String, Long> rates, String mode, int lookahead) {
        return rank(counts, rates, mode, lookahead, true);
    }

    static List<Pick> rank(Map<String, Long> counts, Map<String, Long> rates, String mode, int lookahead,
                           boolean includeEstimated) {
        return rank(counts, rates, mode, lookahead, includeEstimated, CropPace.FLAT);
    }

    /** @param pace how fast a crop is that has no rate yet */
    static List<Pick> rank(Map<String, Long> counts, Map<String, Long> rates, String mode, int lookahead,
                           boolean includeEstimated, CropPace pace) {
        List<Pick> picks = new ArrayList<>();
        for (var entry : MilestoneTable.CROPS.entrySet()) {
            String crop = entry.getKey();
            long count = counts.getOrDefault(crop, -1L);
            MilestoneTable table = entry.getValue();
            if (count < 0 || count >= table.total(MilestoneTable.MAX)) {
                continue;
            }
            long rate = rates.getOrDefault(crop, 0L);
            boolean estimated = rate <= 0;
            if (estimated && !includeEstimated) {
                continue;
            }
            if (estimated) {
                rate = pace.guess(crop);
            }
            int tier = table.progress(count).tier();
            int target = Math.min(MilestoneTable.MAX, tier + lookahead);
            long remaining = table.total(target) - count;
            long xp = 0;
            for (int i = tier + 1; i <= target; i++) {
                xp += gardenXp(i);
            }
            long seconds = (long) Math.ceil(remaining * 3600.0 / rate);
            picks.add(new Pick(crop, tier, target, remaining, seconds, xp,
                    Math.round((double) xp * rate / remaining), estimated));
        }
        Comparator<Pick> order = mode.equals("garden_xp")
                ? Comparator.comparingLong(Pick::xpPerHour).reversed() : Comparator.comparingLong(Pick::seconds);
        picks.sort(order.thenComparing(Pick::crop));
        return List.copyOf(picks);
    }

    static long defaultRate(MilestoneTable table) {
        // 20 base drops/s for wheat, scaled by the crop's first-tier requirement.
        return 2400 * table.total(1);
    }
}
