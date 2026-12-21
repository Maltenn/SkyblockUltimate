package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class CapsuleRun {
    enum Outcome { CAUGHT, ESCAPED, LOST }
    record Attempt(String critter, long startedAt, Optional<Vec3> position, int number) {}
    record Result(String critter, Outcome outcome, long millis, int number) {}

    private final Map<String, Integer> escapes = new HashMap<>();
    final List<Attempt> open = new ArrayList<>();

    Optional<Result> start(String name, long now, Optional<Vec3> position) {
        var lost = open.size() == 8 ? Optional.of(finish(open.removeFirst(), Outcome.LOST, now))
                : Optional.<Result>empty();
        open.add(new Attempt(name, now, position, 1 + escapes.getOrDefault(name, 0)));
        return lost;
    }

    Optional<Result> close(String name, Outcome outcome, long now) {
        for (int i = 0; i < open.size(); i++) {
            if (open.get(i).critter.equalsIgnoreCase(name)) {
                return Optional.of(finish(open.remove(i), outcome, now));
            }
        }
        return Optional.empty();
    }

    Optional<Result> expire(long now, long timeout) {
        if (open.isEmpty() || now - open.getFirst().startedAt < timeout) return Optional.empty();
        return Optional.of(finish(open.removeFirst(), Outcome.LOST, now));
    }

    private Result finish(Attempt attempt, Outcome outcome, long now) {
        if (outcome == Outcome.CAUGHT) escapes.remove(attempt.critter);
        if (outcome == Outcome.ESCAPED) escapes.merge(attempt.critter, 1, Integer::sum);
        return new Result(attempt.critter, outcome, Math.max(0, now - attempt.startedAt), attempt.number);
    }
}
