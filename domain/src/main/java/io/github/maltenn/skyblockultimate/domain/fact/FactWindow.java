package io.github.maltenn.skyblockultimate.domain.fact;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The last minute of facts, kept in memory so that a note ({@code /sbu note}) can be saved with a
 * recording of what led up to it, without {@code /sbu record} running. {@link #snapshot()} replays
 * like any recording: it starts with the state from before the window (server, island, sidebar, tab
 * list, open menu), then the facts of the window in order. Facts are immutable, so keeping them
 * costs references only. Client thread only.
 */
public final class FactWindow {
    private final int ticks;
    private final int limit;
    private final ArrayDeque<TimedFact> recent = new ArrayDeque<>();
    /** The newest fact of each kind that still holds and already left the window. */
    private final Map<Class<? extends Fact>, TimedFact> before = new LinkedHashMap<>();

    /**
     * @param ticks how far back the window reaches
     * @param limit most facts kept, whatever their age
     */
    public FactWindow(int ticks, int limit) {
        this.ticks = ticks;
        this.limit = limit;
    }

    public void add(long tick, Fact fact) {
        recent.addLast(new TimedFact(tick, fact));
        while (recent.size() > limit || recent.getFirst().tick() < tick - ticks) {
            settle(recent.removeFirst());
        }
    }

    /** Folds a fact that leaves the window into the state before it. Passing events are dropped. */
    private void settle(TimedFact old) {
        switch (old.fact()) {
            case Facts.Connection ignored -> {
                before.clear();
                before.put(Facts.Connection.class, old);
            }
            case Facts.MenuClosed ignored -> {
                before.remove(Facts.MenuOpened.class);
                before.remove(Facts.MenuContents.class);
            }
            case Facts.MenuOpened ignored -> {
                before.remove(Facts.MenuContents.class);
                keep(old);
            }
            case Facts.HypixelHello ignored -> keep(old);
            case Facts.Location ignored -> keep(old);
            case Facts.PartyInfo ignored -> keep(old);
            case Facts.Scoreboard ignored -> keep(old);
            case Facts.TabList ignored -> keep(old);
            case Facts.MenuContents ignored -> keep(old);
            default -> { }
        }
    }

    private void keep(TimedFact fact) {
        before.remove(fact.fact().getClass()); // so the order stays the order they arrived in
        before.put(fact.fact().getClass(), fact);
    }

    public List<TimedFact> snapshot() {
        List<TimedFact> out = new ArrayList<>(before.size() + recent.size());
        out.addAll(before.values());
        out.addAll(recent);
        return out;
    }
}
