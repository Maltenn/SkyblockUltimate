package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashSet;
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
    public static final String MOB_TYPES = "mob_types";
    public static final String CLOCK = "clock";
    public static final String MAYOR = "mayor";

    /** Ticks a notice waits when the card is about to decide: both learn of the profile in the same moment. */
    private static final int WAIT = 10;
    /** 20 seconds: a card that broke while deciding must not swallow a notice. */
    private static final int TRIES = 40;
    /** 20 minutes: the same for a card that broke while it waited for its moment. */
    private static final int PENDING_TRIES = 2_400;

    private static final class State {
        private boolean deciding, pending;
        private Set<String> kinds = Set.of();
        private String profile;
        // Only kinds survive a warp. A notice itself owns services of the feature that stopped.
        private final Set<String> waiting = new HashSet<>();
        private final Set<String> dropped = new HashSet<>();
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

    /** On identifying the profile after a warp, the previous schedulers can no longer deliver their notices. */
    public void resume(String profile) {
        if (profile.equals(state.profile)) state.dropped.addAll(state.waiting);
        else state.dropped.clear();
        state.waiting.clear();
        state.profile = profile;
    }

    /** For the card: the kinds actually told. */
    public void carries(Set<String> kinds) {
        state.deciding = state.pending = false;
        state.kinds = Set.copyOf(kinds);
        if (!state.waiting.isEmpty()) state.waiting.removeAll(kinds);
        if (!state.dropped.isEmpty()) state.dropped.removeAll(kinds);
    }

    /** Release live notices and return the kinds only the card can still tell. */
    public Set<String> finish() {
        carries(Set.of());
        Set<String> missed = Set.copyOf(state.dropped);
        state.dropped.clear();
        state.waiting.clear();
        return missed;
    }

    /** For the card: it will probably come and tell these. If it does not in the end, the notices still come. */
    public void withholds(Set<String> kinds) {
        state.deciding = false;
        state.kinds = Set.copyOf(kinds);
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
            // A repeat after a warp is covered by the same current row, even if the card never returns.
            if (state.dropped.contains(kind)) return;
            state.waiting.add(kind);
            scheduler.after(WAIT, () -> ask(scheduler, kind, notice, tries, pending - 1));
        } else if (!carries(kind)) {
            state.waiting.remove(kind);
            state.dropped.remove(kind);
            notice.run();
        }
    }
}
