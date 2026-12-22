package io.github.maltenn.skyblockultimate.features.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Visit-local timing and attempt state. Only prompts advance the index. */
final class DanceSequence {
    enum End { RUNNING, STOPPED, FINISHED }
    record Advance(boolean restarted, boolean changed) {}

    private final List<DanceStep> learned;
    private final ArrayDeque<Long> gaps = new ArrayDeque<>();
    private int index, attempts, best, lastLength;
    private long started, last;
    private boolean running;
    private DanceStep current;

    DanceSequence(List<DanceStep> saved, int best) {
        learned = new ArrayList<>(saved);
        this.best = best;
    }

    void onStart(long at) {
        running = true;
        attempts++;
        started = last = at;
        index = 0;
        current = null;
    }

    Advance onStep(DanceStep step, long at) {
        boolean restart = running && index > 0 && step.equals(learned.getFirst()) && !step.equals(current)
                && (index >= learned.size() || !step.equals(learned.get(index)));
        if (restart) fail();
        if (!running) onStart(at);
        if (index > 0 && at > last) {
            if (gaps.size() == 8) gaps.removeFirst();
            gaps.addLast(at - last);
        }
        last = at;
        current = step;
        boolean changed = index < learned.size() && !step.equals(learned.get(index));
        if (changed) {
            learned.subList(index, learned.size()).clear();
            lastLength = 0;
        }
        if (index == learned.size() && index < DanceMemory.LIMIT) learned.add(step);
        best = Math.max(best, ++index);
        return new Advance(restart, changed);
    }

    void fail() {
        running = false;
        lastLength = 0;
    }

    End timeout(long at) {
        if (!running) return End.STOPPED;
        if (at - last <= 3 * beatMillis()) return End.RUNNING;
        running = false;
        boolean complete = index > 0 && index == learned.size();
        boolean stable = complete && lastLength == index;
        lastLength = complete ? index : 0;
        return stable ? End.FINISHED : End.STOPPED;
    }

    long beatMillis() {
        if (gaps.size() < 3) return 1000;
        var sorted = gaps.stream().sorted().toList();
        int mid = sorted.size() / 2;
        return (sorted.get(mid) + sorted.get((sorted.size() - 1) / 2)) / 2;
    }

    long nextBeatAt() { return last + beatMillis(); }
    long duration() { return last - started; }
    int size() { return learned.size(); }
    int index() { return index; }
    int attempts() { return attempts; }
    int best() { return best; }
    boolean running() { return running; }
    DanceStep current() { return current; }
    List<DanceStep> learned() { return List.copyOf(learned); }
    List<DanceStep> ahead(int count) {
        if (index >= learned.size()) return List.of();
        return List.copyOf(learned.subList(index, Math.min(index + count, learned.size())));
    }
}
