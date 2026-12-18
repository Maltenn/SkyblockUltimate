package io.github.maltenn.skyblockultimate.features.fishing;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Fixed window from the first signal, allowing roughly a second for Flash. */
final class CatchJoin {
    static final Duration WINDOW = Duration.ofSeconds(1);
    enum Kind { TREASURE, JUNK, SEA_CREATURE, TROPHY, PLAIN }
    record Catch(Kind kind, TreasureGrade grade, boolean musical) {}

    private Instant opened;
    private Catch pending;

    Optional<Catch> treasure(TreasureGrade grade, Instant now) {
        return signal(new Catch(Kind.TREASURE, grade, false), now);
    }

    Optional<Catch> junk(String grade, Instant now) {
        boolean musical = grade.equals("MUSICAL");
        return signal(new Catch(Kind.JUNK, musical ? null : TreasureGrade.of(grade.split(" ")[0]), musical), now);
    }

    Optional<Catch> seaCreature(Instant now) {
        return signal(new Catch(Kind.SEA_CREATURE, null, false), now);
    }

    Optional<Catch> trophy(Instant now) {
        return signal(new Catch(Kind.TROPHY, null, false), now);
    }

    Optional<Catch> loot(Instant now) {
        return signal(new Catch(Kind.PLAIN, null, false), now);
    }

    Optional<Catch> reel(Instant now, boolean bit, boolean markerSeen) {
        // Count uncertain reels as catches so a missing marker cannot inflate a record.
        return bit || !markerSeen ? loot(now) : poll(now);
    }

    private Optional<Catch> signal(Catch incoming, Instant now) {
        var finished = poll(now);
        if (pending == null) opened = now;
        // Kind is ordered by priority. A Precursor Drone can yield both creature and treasure.
        if (pending == null || incoming.kind().compareTo(pending.kind()) < 0) pending = incoming;
        return finished;
    }

    Optional<Catch> poll(Instant now) {
        if (pending == null || !now.isAfter(opened.plus(WINDOW))) return Optional.empty();
        Catch result = pending;
        reset();
        return Optional.of(result);
    }

    void reset() {
        opened = null;
        pending = null;
    }
}
