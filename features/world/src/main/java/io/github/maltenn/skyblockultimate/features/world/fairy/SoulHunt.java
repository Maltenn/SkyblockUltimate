package io.github.maltenn.skyblockultimate.features.world.fairy;

import java.time.Duration;

/**
 * Whether this player is looking for souls right now. Opening the guide or finding a second soul says so. One find
 * may be chance, on the first walk through the Hub: it shows the card and draws nothing.
 */
final class SoulHunt {
    static final long LASTS = Duration.ofMinutes(30).toMillis();
    private boolean started, sure;
    private long last;

    void note(long now, boolean guide) {
        sure = guide || active(now);
        started = true;
        last = now;
    }

    boolean active(long now) { return started && now - last < LASTS; }
    boolean draws(long now) { return sure && active(now); }
}
