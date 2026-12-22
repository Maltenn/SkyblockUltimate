package io.github.maltenn.skyblockultimate.features.foraging;

record HiveTimer(long base, int percent) {
    long refillMillis(boolean fast) {
        return fast ? Math.round(base * (1 - percent / 100.0)) : base;
    }

    long remaining(HiveBook.Hive hive, long now) {
        if (hive.full() || hive.lastLoot() < 0) return 0;
        return Math.max(0, refillMillis(hive.fastAtLoot()) - (now - hive.lastLoot()));
    }
}
