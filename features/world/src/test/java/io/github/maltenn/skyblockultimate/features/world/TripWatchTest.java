package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TripWatchTest {
    private final TripWatch watch = new TripWatch();
    private final Vec3 origin = new Vec3(0, 70, 0);
    private final List<HubLandings.Landing> lands = HubLandings.usable("castle", new LandingBook());

    @Test void firstArrivalAndShortTrip() {
        watch.start(origin, 0);
        watch.sample(new Vec3(35, 70, 0), 1200, lands);
        watch.sample(new Vec3(40, 70, 0), 1400, lands);
        var trip = watch.finish(new Vec3(40, 70, 0), 1800);
        assertEquals(1.2, trip.seconds());
        assertNull(trip.warpId());
        watch.start(origin, 0);
        watch.sample(new Vec3(39, 70, 0), 1300, lands);
        assertNull(watch.finish(new Vec3(39, 70, 0), 1500));
    }

    @Test void castleAndInterruptions() {
        Vec3 castle = lands.getFirst().point();
        watch.start(origin, 0);
        watch.sample(castle, 900, lands);
        assertEquals("castle", watch.finish(castle, 1200).warpId());
        watch.start(origin, 0);
        watch.sample(castle, 900, lands);
        assertNull(watch.finish(castle, 20001));
        watch.start(origin, 0);
        watch.sample(castle, 900, lands);
        watch.abort();
        assertNull(watch.finish(castle, 1000));
    }
}
