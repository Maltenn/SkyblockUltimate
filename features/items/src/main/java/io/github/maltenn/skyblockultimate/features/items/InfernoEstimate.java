package io.github.maltenn.skyblockultimate.features.items;

import java.util.function.ToDoubleFunction;

record InfernoEstimate(double harvests, double specialtyLow, double specialtyHigh, double regular,
                       double low, double high, Rare rare) {
    record Rare(double chili, double vertex, double reaperLow, double reaperHigh,
                double apexLow, double apexHigh, int ceramics) {}

    static InfernoEstimate daily(InfernoFuel fuel, int tier, double seconds, boolean turbo,
                                 double yield, double cost, ToDoubleFunction<String> worth) {
        int base = InfernoTable.seconds(tier);
        if (turbo || base == 0 || seconds <= 0 || cost <= 0) return null;
        double specialPrice = worth.applyAsDouble(fuel.specialty());
        double regularPrice = worth.applyAsDouble("CRUDE_GABAGOOL");
        if (specialPrice <= 0 || regularPrice <= 0) return null;
        // Heuristic between Rising Celsius's 2.8x cap and the slowest fuel's 10x (Skysoft items.json).
        if (base / seconds < 6) seconds /= fuel.speed();
        // Skysoft fuel lore: 24 hours, 4/5 replaced. economy-minions.md: two actions per set.
        double harvests = 86400 / (2 * seconds);
        double special = harvests * 4 / 5;
        double regular = harvests / 5 * yield;
        double low = special * fuel.low();
        double high = special * fuel.high();
        double net = regular * regularPrice - cost;
        Rare rare = null;
        if (fuel.grade().equals("Hypergolic")) {
            // Independent wiki rates (TSV). Apex Minion doubles the drop from X (Skysoft item lore).
            double apex = (tier >= 10 ? 2.0 : 1.0) / InfernoTable.rate("apex");
            int reaper = InfernoTable.rate("reaper");
            rare = new Rare(harvests / InfernoTable.rate("chili"), harvests / InfernoTable.rate("vertex"),
                    (regular + low) / reaper, (regular + high) / reaper,
                    (regular + low) * apex, (regular + high) * apex, InfernoTable.rate("ceramics"));
        }
        return new InfernoEstimate(harvests, low, high, regular, low * specialPrice + net,
                high * specialPrice + net, rare);
    }
}
