package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;

import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import java.util.OptionalDouble;

record TimiteBook(long youngite, long timite, long obsolite, double motes) {
    static TimiteBook session(Tracker tracker) {
        return new TimiteBook((long) tracker.session("youngite"), (long) tracker.session("timite"),
                (long) tracker.session("obsolite"), tracker.session("motes"));
    }

    static boolean accepts(BlockBroken broken, ItemGained gain, long now) {
        return broken != null && ore(broken.block()) != null && now >= broken.atMillis()
                && now - broken.atMillis() <= 2000 && gain.count() > 0 && ORES.containsKey(gain.id());
    }

    static double value(int count, OptionalDouble price, double bonus) {
        return count * price.orElse(0) * (1 + bonus / 100);
    }

    long highlite() {
        return Math.min(Math.min(youngite / YOUNG_COST, timite / TIMITE_COST), obsolite / OBSOLITE_COST);
    }
}
