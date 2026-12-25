package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Tells coins that were found (mobs, burrows, bounties) from coins that a sale paid. What the purse gains while a menu
 * is open, or a moment after it closed, is a sale, and so are the coins of an auction that was just collected.
 */
@Experimental
public final class FoundCoins {
    /** A sale can reach the sidebar after its menu closed. */
    private static final long AFTER_MENU_MS = 3000;
    /** How long a collected auction waits for the purse to show it. */
    private static final long CLAIM_MS = 5000;

    private record Claim(long coins, long at) {}

    private final InstantSource clock;
    private final ArrayDeque<Claim> claims = new ArrayDeque<>();
    private boolean open;
    private long sellingUntil = Long.MIN_VALUE;

    private FoundCoins(FeatureContext context) {
        clock = context.service(InstantSource.class);
        open = !context.service(Values.class).get(SkyblockValues.MENU).orElse("").isEmpty();
        context.on(MenuChanged.class, e -> {
            boolean now = e.menu().isPresent();
            if (open && !now) sellingUntil = clock.millis() + AFTER_MENU_MS;
            open = now;
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), AuctionPatterns.COLLECTED, m ->
                claims.add(new Claim(m.number("coins"), clock.millis()))));
    }

    /** Create it once, when the feature starts: it listens for as long as the feature runs. */
    public static FoundCoins of(FeatureContext context) {
        return new FoundCoins(context);
    }

    /** How much of this change was found; 0 for a sale or a payment. */
    public long in(PurseChanged change) {
        long now = clock.millis();
        long rise = change.difference();
        claims.removeIf(claim -> now - claim.at() > CLAIM_MS);
        for (Iterator<Claim> all = claims.iterator(); all.hasNext(); ) {
            long coins = all.next().coins();
            if (coins <= rise) {
                rise -= coins;
                all.remove();
            }
        }
        return open || now < sellingUntil ? 0 : Math.max(0, rise);
    }
}
