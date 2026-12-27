package io.github.maltenn.skyblockultimate.api.track;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;

/**
 * Keeps two money counters from counting the same find. A counter that belongs to one activity, such as fishing, calls
 * {@link #claim} when it counts something that a general counter sees as well. The general one asks {@link #unclaimed}
 * a tick later, as the order in which two features see one chat line is not fixed, and counts only the rest.
 */
@Experimental
public final class CountedOnce {
    /** A claim is for the line of this moment, not for the next find. */
    private static final long MOMENT = 1_000;

    private record Claim(long count, long at) {}

    private static final AcrossWarps<Map<String, Claim>> CLAIMS = new AcrossWarps<>(HashMap::new);

    private final Map<String, Claim> claims;
    private final InstantSource clock;

    private CountedOnce(Map<String, Claim> claims, InstantSource clock) {
        this.claims = claims;
        this.clock = clock;
    }

    /** Call on activation. */
    public static CountedOnce of(FeatureContext context) {
        return new CountedOnce(CLAIMS.of(context.service(Values.class)), context.service(InstantSource.class));
    }

    /** This feature counts so many of an item, by its price key. */
    public void claim(String key, long count) {
        long now = clock.millis();
        claims.values().removeIf(claim -> old(claim, now));
        claims.merge(key, new Claim(count, now), (before, next) -> new Claim(before.count + next.count, now));
    }

    /** How many of these nobody else counts. The claims are used up by it. */
    public long unclaimed(String key, long count) {
        Claim claim = claims.remove(key);
        if (claim == null || old(claim, clock.millis())) return count;
        if (claim.count > count) claims.put(key, new Claim(claim.count - count, claim.at));
        return Math.max(0, count - claim.count);
    }

    private static boolean old(Claim claim, long now) {
        return Math.abs(now - claim.at) > MOMENT;
    }
}
