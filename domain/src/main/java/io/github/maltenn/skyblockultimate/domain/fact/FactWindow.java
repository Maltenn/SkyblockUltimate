package io.github.maltenn.skyblockultimate.domain.fact;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The last minute of facts, kept in memory so that a note ({@code /sbu note}) can be saved with a
 * recording of what led up to it, without {@code /sbu record} running. {@link #snapshot()} replays
 * like any recording: it starts with the state from before the window (server, island, sidebar, tab
 * list, open menu), then the facts of the window in order. Facts are immutable, so keeping them
 * costs references only. The mobs around the player come five times a second and most of them stand still, so
 * only what changed about them is kept. Client thread only.
 */
public final class FactWindow {
    private final int ticks;
    private final int limit;
    private final ArrayDeque<Kept> recent = new ArrayDeque<>();
    private Crowd crowd;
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
        if (fact instanceof Facts.Entities mobs) {
            crowd = Crowd.of(mobs, crowd);
            recent.addLast(new Kept(tick, null, crowd));
        } else {
            recent.addLast(new Kept(tick, fact, null));
        }
        while (recent.size() > limit || recent.getFirst().tick < tick - ticks) {
            Kept old = recent.removeFirst();
            if (old.crowd == null) {
                settle(old.timed());
            }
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
        recent.forEach(kept -> out.add(kept.timed()));
        return out;
    }

    /** A fact, or the mobs of one. */
    private record Kept(long tick, Fact fact, Crowd crowd) {
        TimedFact timed() {
            return new TimedFact(tick, fact == null ? crowd.unpack() : fact);
        }
    }

    /**
     * The rows of an {@link Facts.Entities}. A row that says the same as in the crowd before is that crowd's object;
     * {@code older} is how much its age grew since.
     */
    private record Crowd(String self, double x, double y, double z, Facts.SeenEntity[] rows, int[] older) {
        /** Mobs keep their order, and few leave at a time: a row stands at most this far behind where it was. */
        private static final int AHEAD = 16;

        static Crowd of(Facts.Entities mobs, Crowd before) {
            List<Facts.SeenEntity> seen = mobs.entities();
            var rows = seen.toArray(Facts.SeenEntity[]::new);
            var older = new int[rows.length];
            int from = 0;
            for (int i = 0; before != null && i < rows.length; i++) {
                int end = Math.min(before.rows.length, from + AHEAD);
                for (int at = from; at < end; at++) {
                    Facts.SeenEntity was = before.rows[at];
                    if (was.id() == rows[i].id() && was.kind().equals(rows[i].kind())) {
                        if (same(was, rows[i])) {
                            older[i] = was.age() == null ? 0 : (int) (rows[i].age() - was.age());
                            rows[i] = was;
                        }
                        from = at + 1;
                        break;
                    }
                }
            }
            return new Crowd(mobs.self(), mobs.x(), mobs.y(), mobs.z(), rows, older);
        }

        /** Whether two rows differ in nothing but an age that an {@code int} can tell apart. */
        private static boolean same(Facts.SeenEntity a, Facts.SeenEntity b) {
            if (a.age() == null ? b.age() != null : b.age() == null || (int) (b.age() - a.age()) != b.age() - a.age()) {
                return false;
            }
            return Double.compare(a.x(), b.x()) == 0 && Double.compare(a.y(), b.y()) == 0
                    && Double.compare(a.z(), b.z()) == 0 && Double.compare(a.width(), b.width()) == 0
                    && Double.compare(a.height(), b.height()) == 0 && Objects.equals(a.name(), b.name())
                    && Objects.equals(a.texture(), b.texture()) && Objects.equals(a.health(), b.health())
                    && Objects.equals(a.maxHealth(), b.maxHealth());
        }

        Facts.Entities unpack() {
            List<Facts.SeenEntity> out = new ArrayList<>(rows.length);
            for (int i = 0; i < rows.length; i++) {
                Facts.SeenEntity row = rows[i];
                out.add(older[i] == 0 ? row : new Facts.SeenEntity(row.id(), row.kind(), row.name(), row.x(), row.y(),
                        row.z(), row.width(), row.height(), row.texture(), row.age() + older[i], row.health(),
                        row.maxHealth()));
            }
            return new Facts.Entities(self, x, y, z, out);
        }
    }
}
