package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.core.CallbackGuard;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class GuideLineOrder implements GuideLines {
    /** A jump or a step beside known ground is no end of the way. */
    static final int PATIENCE_TICKS = 40;

    private final ClientThread thread;
    private final CallbackGuard guard;
    private final Scheduler scheduler;
    /** By rank, then by who came first. */
    private final List<Entry> entries = new ArrayList<>();
    /** Owners in the middle of a call of theirs. They go on by themselves and are not called back. */
    private final Set<Id> busy = new HashSet<>();
    private Entry leader;
    private Subscription patience;
    private Predicate<Id> shown = owner -> true;

    public GuideLineOrder(ClientThread thread, CallbackGuard guard, Scheduler scheduler) {
        this.thread = thread;
        this.guard = guard;
        this.scheduler = scheduler;
    }

    @Override
    public Line join(Id owner, Rank rank, Runnable changed) {
        thread.check("GuideLines.join");
        Objects.requireNonNull(changed);
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(rank),
                guard.guard("guide line", ignored -> changed.run()));
        int at = entries.size();
        while (at > 0 && entries.get(at - 1).rank.compareTo(rank) > 0) at--;
        entries.add(at, entry);
        entry.told = entry.waits();
        return entry;
    }

    @Override
    public boolean outranked(Rank rank) {
        thread.check("GuideLines.outranked");
        return leader != null && leader.rank.compareTo(rank) < 0;
    }

    /** From which rank on a guide rests with its feature. Above are dangers, and what the player asked for just now. */
    private static final Rank RESTS = Rank.STARTED;

    /**
     * Which features may lead while the player is busy with something. Those that may not wait, as they do for another
     * guide. Call again whenever the answer may have changed.
     */
    public void setShown(Predicate<Id> next) {
        thread.check("GuideLines.setShown");
        shown = Objects.requireNonNull(next);
        if (leader != null && leader.rests()) leader(null);
        else tell();
    }

    /** The feature whose line it is now, for live captures. */
    public Optional<Id> leading() {
        return leader == null ? Optional.empty() : Optional.of(leader.owner);
    }

    private void leader(Entry next) {
        if (patience != null) patience.close();
        patience = null;
        if (leader == next) return;
        leader = next;
        tell();
    }

    private void tell() {
        // Whoever is called may take the line itself, so each is looked at anew.
        for (Entry entry : List.copyOf(entries)) {
            boolean waits = entry.waits();
            if (entry.closed || waits == entry.told) continue;
            entry.told = waits;
            if (!busy.contains(entry.owner)) entry.changed.accept(null);
        }
    }

    private final class Entry implements Line {
        final Id owner;
        final Rank rank;
        final Consumer<? super Void> changed;
        /** What {@link #waits} was when the guide last heard of it. */
        boolean told;
        boolean closed;

        Entry(Id owner, Rank rank, Consumer<? super Void> changed) {
            this.owner = owner;
            this.rank = rank;
            this.changed = changed;
        }

        @Override
        public boolean waits() {
            thread.check("GuideLines.waits");
            return rests() || leader != null && !leader.owner.equals(owner) && leader.rank.compareTo(rank) <= 0;
        }

        boolean rests() {
            return rank.compareTo(RESTS) >= 0 && !shown.test(owner);
        }

        @Override
        public boolean lead(boolean found) {
            thread.check("GuideLines.lead");
            if (closed || waits()) return false;
            if (found) change(this);
            else if (leader == this && patience == null) patience = scheduler.after(PATIENCE_TICKS, () -> leader(null));
            return leader == this;
        }

        @Override
        public boolean leads() {
            thread.check("GuideLines.leads");
            return leader == this;
        }

        @Override
        public void rest() {
            thread.check("GuideLines.rest");
            if (leader == this) change(null);
        }

        @Override
        public void close() {
            thread.check("GuideLines.close");
            if (closed) return;
            closed = true;
            entries.remove(this);
            rest();
        }

        private void change(Entry next) {
            boolean outer = busy.add(owner);
            try {
                leader(next);
            } finally {
                if (outer) busy.remove(owner);
            }
        }
    }
}
