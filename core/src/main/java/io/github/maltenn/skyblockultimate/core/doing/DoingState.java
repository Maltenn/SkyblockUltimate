package io.github.maltenn.skyblockultimate.core.doing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.CallbackGuard;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Weighs what the player does. Each activity has a score that every sign of it raises and time halves; the highest one
 * leads, unless what it would replace is only interrupted. It outlives a warp, which restarts every feature.
 */
public final class DoingState implements Doing {
    static final double HALF_LIFE_MS = 45_000;
    /** A fight on the way ends nothing. */
    static final long FIGHT_MS = 2 * 60_000;
    /** From one soul to the next it is far, with mobs all along. */
    static final long SOUL_FIGHT_MS = 10 * 60_000;
    /** Mining is how most commissions are done, and without their list in the tab list only a finished one is heard of. */
    static final long ORE_MS = 6 * 60_000;
    /** The player picked one thing and does another for this long. */
    static final long OVER_MS = 2 * 60_000;
    /** A pick without any sign of it. */
    static final long PICK_MS = 45 * 60_000;

    private final ClientThread thread;
    private final CallbackGuard guard;
    private final Scheduler scheduler;
    private final InstantSource clock;
    private final ValuePublisher<String> now;
    private final ValuePublisher<Boolean> byHand;
    private final double[] score = new double[Activity.values().length];
    private final long[] last = new long[Activity.values().length];
    private final List<Consumer<? super Void>> listeners = new ArrayList<>();
    private long scored;
    private Activity seen, picked;
    /** Whether a clear sign ever said so. One soul on the way is none. */
    private boolean firm;
    /** Since when {@link #seen} is what it is. */
    private long since;
    private long pickedAt;
    private Follow follow;
    private String island = "";
    private Activity told;
    private boolean toldPicked;
    private Runnable applied = () -> { };

    public DoingState(ClientThread thread, CallbackGuard guard, Scheduler scheduler, InstantSource clock, Values values) {
        this.thread = thread;
        this.guard = guard;
        this.clock = clock;
        now = values.publish(NOW);
        byHand = values.publish(PICKED);
        this.scheduler = scheduler;
    }

    /** Called when {@link #wants} may answer otherwise. */
    public void setApplied(Runnable action) {
        applied = Objects.requireNonNull(action);
    }

    @Override
    public boolean begun(Activity activity) {
        return follow == null || !follow.rest || current() == activity;
    }

    /** Whether the marks and lines of this feature have a place in what the player does now. */
    public boolean wants(Id feature) {
        return follow == null || !follow.rest || ActivityTable.shows(feature, current());
    }

    private Activity current() {
        return follow == null ? null : picked != null ? picked : follow.detect ? seen : null;
    }

    @Override
    public Optional<Activity> now() {
        thread.check("Doing.now");
        return Optional.ofNullable(current());
    }

    @Override
    public Optional<Activity> picked() {
        thread.check("Doing.picked");
        return follow == null ? Optional.empty() : Optional.ofNullable(picked);
    }

    /** What the actions alone say, for the menu's Auto. */
    public Optional<Activity> seen() {
        return follow == null || !follow.detect ? Optional.empty() : Optional.ofNullable(seen);
    }

    @Override
    public void did(Activity activity, double proof) {
        thread.check("Doing.did");
        if (!(proof > 0)) return;
        long time = clock.millis();
        fade(time);
        int i = activity.ordinal();
        score[i] = Math.min(SURE, score[i] + proof);
        boolean takes = activity != seen && score[i] >= LIKELY && takesOver(activity, proof >= SURE, time);
        last[i] = time;
        if (takes) {
            seen = activity;
            since = time;
            firm = false;
        }
        if (activity == seen && proof >= SURE) firm = true;
        tell();
    }

    private boolean takesOver(Activity next, boolean sure, long time) {
        if (seen == null || time - last[seen.ordinal()] > seen.minutes() * 60_000L) return true;
        long quiet = time - last[seen.ordinal()];
        if (next == Activity.COMBAT) return quiet > (seen == Activity.SOULS && firm ? SOUL_FIGHT_MS : FIGHT_MS);
        if (next == Activity.MINING && seen == Activity.COMMISSIONS) return quiet > ORE_MS;
        // Mining is how most commissions are done, so progress on one says more than any amount of ore.
        if (next == Activity.COMMISSIONS && seen == Activity.MINING) return true;
        return sure || score[next.ordinal()] > score[seen.ordinal()];
    }

    private void fade(long time) {
        double by = Math.pow(.5, Math.max(0, time - scored) / HALF_LIFE_MS);
        for (int i = 0; i < score.length; i++) score[i] *= by;
        scored = time;
    }

    private void check() {
        long time = clock.millis();
        if (seen != null && time - last[seen.ordinal()] > seen.minutes() * 60_000L) seen = null;
        if (picked != null) {
            long sign = Math.max(pickedAt, last[picked.ordinal()]);
            if (time - sign > PICK_MS || seen != null && seen != picked && !onTheWay() && time - sign > OVER_MS
                    && time - since > OVER_MS) picked = null;
        }
        tell();
    }

    /** What happens along with nearly everything says nothing against what the player picked. */
    private boolean onTheWay() {
        return seen == Activity.COMBAT || seen == Activity.COMMISSIONS && picked == Activity.MINING
                || seen == Activity.MINING && picked == Activity.COMMISSIONS;
    }

    @Override
    public void pick(Optional<Activity> activity) {
        thread.check("Doing.pick");
        picked = activity.orElse(null);
        pickedAt = clock.millis();
        tell();
    }

    private void tell() {
        Activity next = current();
        boolean hand = follow != null && picked != null;
        if (next == told && hand == toldPicked) return;
        told = next;
        toldPicked = hand;
        if (next == null) now.clear();
        else now.set(next.id());
        byHand.set(hand);
        applied.run();
        for (var listener : List.copyOf(listeners)) if (listeners.contains(listener)) listener.accept(null);
    }

    @Override
    public Subscription onChange(Runnable listener) {
        thread.check("Doing.onChange");
        Consumer<? super Void> entry = guard.guard("activity", ignored -> listener.run());
        listeners.add(entry);
        return () -> listeners.remove(entry);
    }

    @Override
    public Handle follow() {
        thread.check("Doing.follow");
        if (follow != null) follow.beat.close();
        follow = new Follow();
        applied.run();
        tell();
        return follow;
    }

    private final class Follow implements Handle {
        private final Subscription beat = scheduler.every(20, DoingState.this::check);
        private boolean detect = true, rest = true;

        @Override
        public void set(boolean detect, boolean rest) {
            thread.check("Doing.set");
            if (this.detect == detect && this.rest == rest) return;
            this.detect = detect;
            this.rest = rest;
            if (follow != this) return;
            tell();
            applied.run();
        }

        @Override
        public void arrived(String next) {
            thread.check("Doing.arrived");
            // Between two islands there is none for a moment, and another lobby of the same one changes nothing.
            if (next.isEmpty() || next.equals(island)) return;
            boolean first = island.isEmpty();
            island = next;
            if (first) return;
            // A hunt for souls and a round of commissions go over several islands. The rest begins anew there.
            if (seen != Activity.SOULS && seen != Activity.COMMISSIONS) {
                seen = null;
                Arrays.fill(score, 0);
            }
            tell();
        }

        @Override
        public void close() {
            thread.check("Doing.close");
            if (follow != this) return;
            beat.close();
            follow = null;
            tell();
            applied.run();
        }
    }
}
