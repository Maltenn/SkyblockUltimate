package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** What an hour of each crop earns, from the player's own last pace and what came along with it. */
final class CropCoins {
    private CropCoins() {}

    record Row(String crop, long perHour, boolean estimated) {}

    /**
     * @param income the tracker with the last split per crop, whose crop part is priced again
     * @param includeEstimated also crops this player has not farmed yet, at a guessed pace
     * @param pace that guess
     */
    static List<Row> rank(Map<String, Long> rates, Tracker income, Prices prices, String source,
                          boolean includeEstimated, CropPace pace) {
        List<Row> rows = new ArrayList<>();
        for (var entry : MilestoneTable.CROPS.entrySet()) {
            String crop = entry.getKey();
            long rate = rates.getOrDefault(crop, 0L);
            boolean estimated = rate <= 0;
            if (estimated && !includeEstimated) continue;
            var price = FarmingRate.price(prices, FarmTime.itemId(crop), source);
            if (price.isEmpty() || price.getAsDouble() <= 0) continue;
            double coins = (estimated ? pace.guess(crop) : rate) * price.getAsDouble();
            if (!estimated) {
                var split = IncomeReadings.last(income, crop, source).orElse(null);
                if (split == null) estimated = true;
                else {
                    coins += split.total() - split.crop().coins();
                    // Wheat is replanted with seeds, whose part is saved without them.
                    if (!crop.equals("Wheat")) coins -= split.replanting();
                }
            }
            rows.add(new Row(crop, Math.max(0, Math.round(coins)), estimated));
        }
        rows.sort(Comparator.comparingLong(Row::perHour).reversed().thenComparing(Row::crop));
        return List.copyOf(rows);
    }
}
