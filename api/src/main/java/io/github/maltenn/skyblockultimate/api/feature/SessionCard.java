package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Set;

/**
 * Keeps the notices of a login quiet while one card tells them all ({@code everyday.waiting}). That card says which
 * kinds of news it carries; the features with the news ask before their own notice. Their triggers and values go on as
 * before. With the card off, hidden or not due, every notice comes as always. All calls are on the client thread.
 */
@Experimental
public final class SessionCard {
    public static final String AUCTIONS = "auctions";
    public static final String BAZAAR = "bazaar";
    public static final String FORGE = "forge";
    public static final String KAT = "kat";
    public static final String SHOP_UPGRADES = "shop_upgrades";
    public static final String BOSS_REWARDS = "boss_rewards";
    public static final String CLOCK = "clock";

    /** Ticks a notice waits when the card is about to decide: both learn of the profile in the same moment. */
    private static final int WAIT = 10;
    /** 20 seconds: a card that broke while deciding must not swallow a notice. */
    private static final int TRIES = 40;
    /** 20 minutes: the same for a card that broke while it waited for its moment. */
    private static final int PENDING_TRIES = 2_400;

    private static final class State {
        private boolean deciding, pending;
        private Set<String> kinds = Set.of();
    }

    private static final AcrossWarps<State> STATE = new AcrossWarps<>(State::new);

    private final State state;

    private SessionCard(State state) {
        this.state = state;
    }

    /** Call on activation. */
    public static SessionCard of(FeatureContext context) {
        return new SessionCard(STATE.of(context.service(Values.class)));
    }

    /** For the card: it will know in a moment whether it comes. */
    public void deciding() {
        state.deciding = true;
    }

    /** For the card: the kinds of news it carries from now on. None ends it. */
    public void carries(Set<String> kinds) {
        state.deciding = state.pending = false;
        state.kinds = Set.copyOf(kinds);
    }

    /** For the card: it will probably come and tell these. If it does not in the end, the notices still come. */
    public void withholds(Set<String> kinds) {
        carries(kinds);
        state.pending = true;
    }

    /** Whether the card tells this kind of news now, or will in a moment. */
    public boolean carries(String kind) {
        return state.kinds.contains(kind);
    }

    /** Shows a notice of this kind, unless the card tells it. */
    public void unlessCarried(Scheduler scheduler, String kind, Runnable notice) {
        ask(scheduler, kind, notice, TRIES, PENDING_TRIES);
    }

    private void ask(Scheduler scheduler, String kind, Runnable notice, int tries, int pending) {
        // While it decides, its kinds can still be those of the profile the player just left.
        if (state.deciding && tries > 0) scheduler.after(WAIT, () -> ask(scheduler, kind, notice, tries - 1, pending));
        else if (state.pending && pending > 0 && carries(kind)) {
            scheduler.after(WAIT, () -> ask(scheduler, kind, notice, tries, pending - 1));
        } else if (!carries(kind)) notice.run();
    }
}
