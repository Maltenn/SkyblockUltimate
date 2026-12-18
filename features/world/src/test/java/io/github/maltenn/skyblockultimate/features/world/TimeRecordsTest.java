package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.TimeRecords.Status.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Owner;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TimeRecordsTest {
    private TimerBook.Ended kill(long ms, boolean full, boolean hit, Owner owner, RareKind kind) {
        return new TimerBook.Ended(kind, owner, ms, ms, full, hit, TimerBook.Finish.KILLED, -1);
    }

    @Test
    void histories(@TempDir Path dir) {
        var game = ReplayHarness.withServices(dir, Instant::now, new GeneratedModule().modules().getFirst());
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("diana_times"));
        var r = new TimeRecords(tracker);
        var k = RareKind.KING;
        long now = 1750000000000L;
        assertEquals(FIRST, r.record(kill(3000, true, false, Owner.OWN, k), now).status());
        var faster = r.record(kill(1000, true, false, Owner.OWN, k), now);
        assertEquals(RECORD, faster.status());
        assertEquals(3000, faster.previous());
        long later = now + 31536000000L;
        assertEquals(SLOWER, r.record(kill(2000, true, false, Owner.OWN, k), later).status());
        assertEquals(2000, r.best(k, StreakBook.term(later)));
        assertEquals(1000, r.best(k, ""));
        assertEquals(COUNTED, r.record(kill(1, true, true, Owner.OWN, k), now).status());
        r.record(kill(1, false, false, Owner.OWN, k), now);
        r.record(kill(1, true, false, Owner.MAYBE, k), now);
        r.record(kill(1, true, false, Owner.OTHER, k), now);
        assertEquals(6, r.kills(k, "", false));
        assertEquals(1, r.kills(k, "", true));
        assertEquals(2000, r.average(k, ""));
        tracker.setLabel("best_king_minos", "30;bad");
        assertEquals(-1, r.best(k, ""));
        r.record(kill(10, true, false, Owner.OWN, RareKind.OTHER_RARE), now);
        assertEquals(-1, r.best(RareKind.OTHER_RARE, ""));
        assertEquals(-1, r.average(RareKind.OTHER_RARE, ""));
    }
}
