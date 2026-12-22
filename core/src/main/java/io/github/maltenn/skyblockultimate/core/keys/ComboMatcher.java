package io.github.maltenn.skyblockultimate.core.keys;

import io.github.maltenn.skyblockultimate.core.keys.KeyCombo.Step;
import java.util.List;
import java.util.Map;

/**
 * Turns single key presses into at most one command key number each. The combination with the most
 * modifiers wins, then the lowest number. Nothing ever completes by waiting: a combination that is the
 * start of a longer one takes the press at once.
 */
public final class ComboMatcher {
    private Map<Integer, KeyCombo> combos = Map.of();
    private List<Integer> started = List.of();
    private int done;
    private long last;

    /** Replaces the combinations and forgets a half typed one. */
    public void set(Map<Integer, KeyCombo> next) {
        combos = Map.copyOf(next);
        reset();
    }

    public void reset() {
        started = List.of();
        done = 0;
    }

    public boolean isEmpty() {
        return combos.isEmpty();
    }

    /** Whether a first press waits for the next one. */
    public boolean waiting() {
        return !started.isEmpty();
    }

    /** The key number this press completes, or 0. {@code window} is the longest pause between two presses. */
    public int press(Step pressed, long now, long window) {
        if (combos.isEmpty() || KeyCombo.modifier(pressed.key())) return 0;
        if (!started.isEmpty() && now >= last && now - last <= window) {
            int found = advance(started, done, pressed, now);
            if (found > 0 || !started.isEmpty()) return found;
        }
        reset();
        return advance(combos.keySet().stream().sorted().toList(), 0, pressed, now);
    }

    private int advance(List<Integer> from, int at, Step pressed, long now) {
        int most = -1;
        for (int n : from) {
            Step step = combos.get(n).steps().get(at);
            if (step.matches(pressed)) most = Math.max(most, step.modifiers());
        }
        int best = most;
        List<Integer> matching = from.stream().filter(n -> {
            Step step = combos.get(n).steps().get(at);
            return step.matches(pressed) && step.modifiers() == best;
        }).toList();
        for (int n : matching) {
            if (combos.get(n).steps().size() == at + 1) {
                reset();
                return n;
            }
        }
        started = matching;
        done = at + 1;
        last = now;
        return 0;
    }
}
