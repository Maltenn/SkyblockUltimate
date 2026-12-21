package io.github.maltenn.skyblockultimate.features.world;

import java.util.HashMap;
import java.util.Map;

/** Skysoft's 30-second safety window, refreshed by each new option too. Server limit unknown. */
final class SphinxRound {
    enum Phase { IDLE, HEADER, OPEN }
    record Answer(String letter, String text) {
        String display() { return letter + ") " + text; }
    }

    private Phase phase = Phase.IDLE;
    private long deadline;
    private SphinxPatterns.Entry entry;
    private String question;
    private final Map<String, String> options = new HashMap<>();
    private Answer answer;

    Phase phase() { return phase; }
    SphinxPatterns.Entry entry() { return entry; }
    String slug() { return entry == null ? "unknown" : entry.slug(); }
    String question() { return question; }
    Answer answer() { return answer; }
    boolean mismatch() { return entry != null && options.size() == 3 && answer == null; }

    void reset() {
        phase = Phase.IDLE;
        entry = null;
        question = null;
        options.clear();
        answer = null;
    }

    boolean expire(long now) {
        if (phase == Phase.IDLE || now < deadline) return false;
        reset();
        return true;
    }

    void header(long now) {
        reset();
        phase = Phase.HEADER;
        deadline = now + 30_000;
    }

    boolean open(String line, SphinxPatterns.Entry match, long now) {
        if (expire(now) || phase != Phase.HEADER || line.isBlank()) return false;
        question = line.strip();
        entry = match;
        phase = Phase.OPEN;
        deadline = now + 30_000;
        return true;
    }

    /** True only for the first occurrence of a letter. */
    boolean option(String letter, String text, boolean matches, long now) {
        if (expire(now) || phase != Phase.OPEN || text.isBlank()
                || options.putIfAbsent(letter, text) != null) return false;
        deadline = now + 30_000;
        if (entry != null && matches && answer == null) answer = new Answer(letter, text);
        return true;
    }
}
