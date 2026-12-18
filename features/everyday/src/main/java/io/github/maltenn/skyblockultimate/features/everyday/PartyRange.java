package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class PartyRange {
    enum Mark { IN, EDGE, OUT, UNSEEN, AWAY }

    record Reading(Mark mark, long distance) {
        boolean inside() { return mark == Mark.IN || mark == Mark.EDGE; }
    }

    private final Map<String, Reading> last = new HashMap<>();

    Reading previous(String key) { return last.get(key); }
    void reset() { last.clear(); }
    void retain(Set<String> keys) { last.keySet().retainAll(keys); }

    Reading update(String key, Optional<Vec3> self, Optional<Vec3> member, boolean lobby, double radius) {
        var previous = last.get(key);
        Reading next;
        if (!lobby || self.isEmpty() || member.isEmpty()) {
            next = new Reading(lobby ? Mark.UNSEEN : Mark.AWAY, 0);
        } else {
            double distance = self.get().distanceTo(member.get());
            double limit = previous != null && previous.inside() ? radius + 1 : radius;
            Mark mark = distance > limit ? Mark.OUT : distance >= radius - 3 ? Mark.EDGE : Mark.IN;
            next = new Reading(mark, (long) distance);
        }
        last.put(key, next);
        return next;
    }
}
