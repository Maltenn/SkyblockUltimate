package io.github.maltenn.skyblockultimate.features.mining;

import java.util.BitSet;
import java.util.List;
import java.util.Map;

record HollowsSearch(Crystal crystal, int percent) {
    String zone() { return crystal.region; }

    static HollowsSearch next(String missing, Map<HollowsPlace, HollowsBook.Spot> spots,
                              List<HollowsZone> zones, BitSet walked) {
        if (missing == null || missing.isEmpty()) return null;
        Crystal best = null;
        int numerator = 0, denominator = 1;
        for (Crystal gem : Crystal.values()) {
            if (!missing.contains(gem.display) || spots.containsKey(HollowsPlace.byName(gem.structure).orElseThrow())) continue;
            int seen = 0, total = 0;
            for (int i = 0; i < zones.size(); i++) {
                if (gem != Crystal.TOPAZ && !zones.get(i).label.equals(gem.region)) continue;
                total++;
                if (walked.get(i)) seen++;
            }
            // Compare fractions before truncating the displayed percentage.
            if (total > 0 && (best == null || seen * denominator < numerator * total)) {
                best = gem;
                numerator = seen;
                denominator = total;
            }
        }
        return best == null ? null : new HollowsSearch(best, numerator * 100 / denominator);
    }
}
