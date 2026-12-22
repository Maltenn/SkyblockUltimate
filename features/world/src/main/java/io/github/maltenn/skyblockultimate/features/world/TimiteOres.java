package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class TimiteOres {
    record Mark(Vec3 position, Ore ore, long at) {
        double distance(Vec3 feet) {
            double x = position.x() + .5 - feet.x(), y = position.y() + .5 - feet.y();
            double z = position.z() + .5 - feet.z();
            return x * x + y * y + z * z;
        }
    }
    record Warning(Vec3 position, Ore ore, long seconds) {}

    private final List<Mark> marks = new ArrayList<>();

    void clear() { marks.clear(); }
    int size() { return marks.size(); }

    long change(BlockChanged event, Vec3 feet, long range) {
        Ore from = ore(event.from()), to = ore(event.to());
        for (int i = 0; i < marks.size(); i++) {
            Mark old = marks.get(i);
            if (!old.position.equals(event.position())) continue;
            marks.remove(i);
            if (to == Ore.YOUNGITE && old.ore == from) return event.atMillis() - old.at;
            break;
        }
        if (feet != null && evolves(from, to)) {
            Mark mark = new Mark(event.position(), to, event.atMillis());
            if (mark.distance(feet) <= range * range) {
                marks.add(mark);
                if (marks.size() > 32)
                    marks.remove(marks.stream().max(Comparator.comparingDouble(m -> m.distance(feet))).orElseThrow());
            }
        }
        return 0;
    }

    List<Warning> warnings(long now, int expiry, long warn, Vec3 feet, long range, boolean obsolite) {
        List<Warning> result = null;
        for (int i = marks.size() - 1; i >= 0; i--) {
            Mark mark = marks.get(i);
            long age = now - mark.at;
            // Keep overdue marks for a possible late expiry observation.
            if (age > 60000 || feet == null || mark.distance(feet) > range * range) {
                marks.remove(i);
                continue;
            }
            long left = expiry - age;
            if (left <= 0 || left > warn * 1000 || !obsolite && mark.ore == Ore.OBSOLITE) continue;
            if (result == null) result = new ArrayList<>();
            result.add(new Warning(mark.position, mark.ore, (left + 999) / 1000));
        }
        return result == null ? List.of() : result;
    }
}
