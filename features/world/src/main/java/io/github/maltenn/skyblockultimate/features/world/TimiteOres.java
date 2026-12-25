package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class TimiteOres {
    /** Far enough to come back to an ore before it turns back. */
    private static final int KEEP = 48, MOST = 64;

    /** @param exact whether we saw it age. Otherwise it was there already at that time and turns back sooner. */
    record Mark(Vec3 position, Ore ore, long at, boolean exact) {
        double distance(Vec3 feet) {
            double x = position.x() + .5 - feet.x(), y = position.y() + .5 - feet.y();
            double z = position.z() + .5 - feet.z();
            return x * x + y * y + z * z;
        }
    }
    record Warning(Vec3 position, Ore ore, long seconds, boolean exact) {
        String text() { return (exact ? "" : "<") + seconds + "s"; }
    }

    private final List<Mark> marks = new ArrayList<>();

    void clear() { marks.clear(); }
    int size() { return marks.size(); }

    long change(BlockChanged event, Vec3 feet) {
        Ore from = ore(event.from()), to = ore(event.to());
        for (int i = 0; i < marks.size(); i++) {
            Mark old = marks.get(i);
            if (!old.position.equals(event.position())) continue;
            marks.remove(i);
            if (to == Ore.YOUNGITE && old.ore == from) return old.exact ? event.atMillis() - old.at : 0;
            break;
        }
        if (feet != null && evolves(from, to)) {
            Mark mark = new Mark(event.position(), to, event.atMillis(), true);
            if (mark.distance(feet) <= KEEP * KEEP) {
                marks.add(mark);
                if (marks.size() > MOST)
                    marks.remove(marks.stream().max(Comparator.comparingDouble(m -> m.distance(feet))).orElseThrow());
            }
        }
        return 0;
    }

    /** Marks what stands there without a time of its own. */
    void seen(List<VisibleBlock> blocks, long now) {
        for (int i = 0; i < blocks.size() && marks.size() < MOST; i++) {
            VisibleBlock block = blocks.get(i);
            boolean known = false;
            for (int j = 0; j < marks.size() && !known; j++) known = marks.get(j).position.equals(block.position());
            if (!known) marks.add(new Mark(block.position(), ore(block.block()), now, false));
        }
    }

    List<Warning> warnings(long now, int expiry, long warn, Vec3 feet, long range, boolean obsolite) {
        List<Warning> result = null;
        for (int i = marks.size() - 1; i >= 0; i--) {
            Mark mark = marks.get(i);
            long age = now - mark.at;
            // An overdue mark stays until the block changes. Dropping it would start its time anew.
            if (feet == null || mark.distance(feet) > KEEP * KEEP) {
                marks.remove(i);
                continue;
            }
            if (mark.distance(feet) > range * range) continue;
            long left = expiry - age;
            if (left <= 0 || left > warn * 1000 || !obsolite && mark.ore == Ore.OBSOLITE) continue;
            if (result == null) result = new ArrayList<>();
            result.add(new Warning(mark.position, mark.ore, (left + 999) / 1000, mark.exact));
        }
        return result == null ? List.of() : result;
    }
}
