package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class TemplePress {
    static final long DOUBLE_MS = 250;
    record Result(String expected, String pressed, boolean wrong, boolean done) {}

    private final TempleFloor floor;
    private final Set<String> pressed = new HashSet<>();
    private final Map<String, Long> last = new HashMap<>();
    private Long started;

    TemplePress(TempleFloor floor) {
        this.floor = floor;
    }

    int count() { return pressed.size(); }
    boolean pressed(String colour) { return pressed.contains(colour); }
    Long started() { return started; }

    // A tie taken out of ring order can leave an earlier number outstanding.
    String next() {
        for (String colour : floor.order()) if (!pressed(colour)) return colour;
        return null;
    }

    Optional<Result> use(Vec3 corner, long at) {
        String expected = next();
        if (expected == null) return Optional.empty();
        for (String colour : floor.order()) {
            if (!TempleSpots.BUTTONS.get(colour).equals(corner)) continue;
            Long before = last.get(colour);
            if (before != null && at - before <= DOUBLE_MS) return Optional.empty();
            last.put(colour, at);
            if (pressed(colour) || !floor.counts().get(expected).equals(floor.counts().get(colour))) {
                pressed.clear();
                started = null;
                return Optional.of(new Result(expected, colour, true, false));
            }
            if (pressed.isEmpty()) started = at;
            pressed.add(colour);
            return Optional.of(new Result(expected, colour, false, next() == null));
        }
        return Optional.empty();
    }
}
