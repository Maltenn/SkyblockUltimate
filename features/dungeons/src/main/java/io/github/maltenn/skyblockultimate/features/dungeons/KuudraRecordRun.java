package io.github.maltenn.skyblockultimate.features.dungeons;

/** Times in milliseconds, -1 for missing measurements. A chest can have negative value. */
record KuudraRecordRun(long end, int tier, long millis, long lag, Long coins) {
    KuudraRecordRun {
        if (end < 0 || tier < 1 || tier > 5 || millis < -1 || lag < -1)
            throw new IllegalArgumentException("Invalid Kuudra run");
    }

    KuudraRecordRun offered(long value) {
        return new KuudraRecordRun(end, tier, millis, lag, value);
    }
}
