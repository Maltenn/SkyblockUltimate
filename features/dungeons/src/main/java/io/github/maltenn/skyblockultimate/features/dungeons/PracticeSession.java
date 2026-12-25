package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.random.RandomGenerator;

final class PracticeSession {
    record Run(String id, String label, long ms, int clicks, int optimal, int misses, int ping) {}

    private final LongSupplier clock;
    private final RandomGenerator random;
    private final int speed;
    private final int ping;
    private final PracticePing queue;
    private final Consumer<Run> finish;
    private final Consumer<TermReaction> feedback;
    private final Deque<PracticeKind> remaining = new ArrayDeque<>();
    private PracticeBoard board;
    private boolean section;
    private int clicks, optimal, misses;
    private boolean ready;
    private boolean timing;
    private long start;
    private long version;

    PracticeSession(LongSupplier clock, RandomGenerator random, int speed, int ping, int jitter,
                    Consumer<Run> finish, Consumer<TermReaction> feedback) {
        this.feedback = feedback;
        this.clock = clock;
        this.random = random;
        this.speed = speed;
        this.ping = ping;
        this.queue = new PracticePing(ping, jitter, random);
        this.finish = finish;
    }

    PracticeBoard board() { return board; }
    long version() { return version; }
    long now() { return clock.getAsLong(); }

    void start(String request) {
        if (request.isEmpty()) return;
        section = request.equals("section");
        if (section || request.equals("random")) {
            var kinds = Arrays.asList(PracticeKind.values());
            Collections.shuffle(kinds, random);
            remaining.addAll(kinds.subList(0, section ? 4 : 1));
        } else {
            remaining.add(PracticeKind.valueOf(request.toUpperCase(Locale.ROOT)));
        }
        clicks = optimal = misses = 0;
        next();
        timing = false;
    }

    private void next() {
        board = PracticeBoards.create(remaining.removeFirst(), random, speed);
        // Discard input from the transition tick before it can enter the simulated ping queue.
        ready = false;
        version++;
    }

    /** False when the board takes no click there. */
    boolean click(int slot, int button) {
        if (!ready || board == null || !board.accepts(slot, button)) return false;
        if (!timing) {
            start = now();
            timing = true;
        }
        queue.submit(() -> {
            var result = board.click(slot, button);
            if (result == PracticeBoard.Result.IGNORED) return;
            version++;
            if (result == PracticeBoard.Result.HIT) {
                if (board.solved()) feedback.accept(TermReaction.DONE);
                else if (board.kind() != PracticeKind.MELODY) feedback.accept(TermReaction.CLICK);
            }
            if (!board.solved()) return;
            queue.clear();
            clicks += board.clicks();
            optimal += board.bestClicks();
            misses += board.misses();
            if (!remaining.isEmpty()) {
                next();
                return;
            }
            var kind = board.kind();
            board = null;
            finish.accept(new Run(section ? "section" : kind.id(), section ? "Section" : kind.label(),
                    Math.max(1, now() - start), clicks, optimal, misses, ping));
        });
        return true;
    }

    void tick() {
        if (board != null && board.tick()) version++;
        ready = true;
        queue.tick();
    }

    void close() {
        queue.clear();
        remaining.clear();
        board = null;
    }
}
