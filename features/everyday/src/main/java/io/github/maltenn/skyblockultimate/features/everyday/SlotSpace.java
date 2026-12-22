package io.github.maltenn.skyblockultimate.features.everyday;

/** One pending crossing at a time. The caller supplies both the readings and the clock. */
final class SlotSpace {
    enum Alert { NONE, LOW, FULL }
    record Config(int threshold, int rearm, long settleMillis, long cooldownMillis, boolean fullAlert) {}

    private Config config;
    private int empty = -1;
    private boolean lowArmed = true, fullArmed = true;
    private boolean warned, cleared, muted;
    private Long pendingSince, lastLow, lastFull;

    SlotSpace(Config config) {
        this.config = config;
    }

    int empty() { return empty; }
    boolean low() { return empty >= 0 && empty <= config.threshold(); }
    boolean full() { return empty == 0; }
    Long pendingSince() { return pendingSince; }
    boolean cleared() { return cleared; }

    void reset() {
        empty = -1;
        lowArmed = fullArmed = true;
        warned = cleared = muted = false;
        pendingSince = lastLow = lastFull = null;
    }

    /** Hypixel reconnects on a warp: the count is unknown again, the armed state stays. */
    void reconnect() {
        if (pendingSince != null && muted) {
            lowArmed = false;
            if (full()) fullArmed = false;
        }
        empty = -1;
        cleared = false;
        cancel();
    }

    void configure(Config next, long nowMillis) {
        boolean wasLow = low();
        config = next;
        if (wasLow != low()) cancel();
        update(nowMillis);
    }

    Alert observe(int count, long nowMillis) {
        return observe(count, nowMillis, false);
    }

    Alert observe(int count, long nowMillis, boolean skipped) {
        empty = count;
        update(nowMillis);
        if (skipped) mutePending();
        return settle(nowMillis);
    }

    private void update(long nowMillis) {
        cleared = false;
        if (empty >= config.rearm()) fullArmed = true;
        if (empty >= config.threshold() + config.rearm()) {
            lowArmed = true;
            cleared = warned;
            warned = false;
        }
        if (!low() || !(lowArmed || (full() && config.fullAlert() && fullArmed))) {
            cancel();
        } else if (pendingSince == null) {
            pendingSince = nowMillis;
        }
    }

    // A crossing on a skipped island stays silent even if the player warps before it settles.
    void mutePending() {
        if (pendingSince != null) muted = true;
    }

    private void cancel() {
        pendingSince = null;
        muted = false;
    }

    Alert settle(long nowMillis) {
        if (pendingSince == null || nowMillis - pendingSince < config.settleMillis()) return Alert.NONE;
        boolean strong = full() && config.fullAlert() && fullArmed;
        Long previous = strong ? lastFull : lastLow;
        boolean silent = muted || (previous != null && nowMillis - previous < config.cooldownMillis());
        cancel();
        lowArmed = false;
        if (strong) fullArmed = false;
        if (silent) return Alert.NONE;
        warned = true;
        if (strong) lastFull = nowMillis;
        else lastLow = nowMillis;
        return strong ? Alert.FULL : Alert.LOW;
    }
}
