package io.github.maltenn.skyblockultimate.features.foraging;

record RefillLearn(long low, long high) {
    static final RefillLearn EMPTY = new RefillLearn(0, 0);

    RefillLearn observe(long elapsed, int percent, boolean looted) {
        if (elapsed <= 0 || (looted && elapsed < 60_000)) return this;
        long base = Math.round(elapsed / (1 - percent / 100.0));
        if (!looted) return new RefillLearn(Math.max(low, base), high);
        return new RefillLearn(low, high == 0 ? base : Math.min(high, base));
    }

    long base(long configured) {
        if (low > 0 && low < high) return configured > low && configured < high ? configured : high;
        if (low == 0 && high > 0) return Math.min(configured, high);
        if (high == 0 && low > configured) return low + 60_000;
        return configured;
    }

    String encode() { return low + "," + high; }

    static RefillLearn decode(String data) {
        String[] fields = data.split(",", -1);
        if (fields.length != 2) return EMPTY;
        try {
            long low = Long.parseLong(fields[0]);
            long high = Long.parseLong(fields[1]);
            if (low < 0 || high < 0 || low > Long.MAX_VALUE - 60_000) return EMPTY;
            return new RefillLearn(low, high);
        } catch (NumberFormatException ignored) {
            return EMPTY;
        }
    }
}
