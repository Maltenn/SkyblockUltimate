package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Optional;

record RaffleRead(Kind kind) {
    enum Kind { TASKS, PREVIOUS }
    enum State { TASK_DONE, TASK_OPEN, PRIZE_CLAIMED, PRIZE_WAITING }
    record Slot(int slot, String name, State state) {}

    static Optional<Kind> kind(String title) {
        if (RafflePatterns.TASKS_TITLE.compiled().matcher(title).matches()) return Optional.of(Kind.TASKS);
        if (RafflePatterns.PREVIOUS_TITLE.compiled().matcher(title).matches()) return Optional.of(Kind.PREVIOUS);
        return Optional.empty();
    }

    Optional<Slot> slot(MenuItem item) {
        for (String line : item.lore().reversed()) {
            if (line.isBlank()) continue;
            State state = read(line);
            if (state != null) return Optional.of(new Slot(item.slot(), item.name(), state));
        }
        return Optional.empty();
    }

    private State read(String line) {
        if (kind == Kind.TASKS) {
            var match = RafflePatterns.TASK_STATE.compiled().matcher(line);
            if (!match.matches()) return null;
            return match.group("state").equals("COMPLETE") ? State.TASK_DONE : State.TASK_OPEN;
        }
        if (RafflePatterns.PRIZE_WAITING.compiled().matcher(line).matches()) return State.PRIZE_WAITING;
        if (RafflePatterns.PRIZE_CLAIMED.compiled().matcher(line).matches()) return State.PRIZE_CLAIMED;
        return null;
    }
}
