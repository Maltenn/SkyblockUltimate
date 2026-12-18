package io.github.maltenn.skyblockultimate.features.everyday;

record Bonus(DistanceEnchant kind) {
    double percent(int levels, int counted) {
        return Math.round(levels * kind.rate() * Math.min(counted, kind.cap()) * 100) / 100.0;
    }

    double max(int levels) {
        return percent(levels, kind.cap());
    }

    int needed(int counted) {
        return Math.max(0, kind.cap() - counted);
    }
}
