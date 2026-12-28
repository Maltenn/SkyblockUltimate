package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.EnumMap;
import java.util.stream.Collectors;

final class RespawnBook {
    static final int MAX_SAMPLES = 10;
    static final int MIN_SAMPLES = 3;
    private final EnumMap<CrimsonBoss, ArrayDeque<Long>> samples = new EnumMap<>(CrimsonBoss.class);
    private final EnumMap<CrimsonBoss, Long> starts = new EnumMap<>(CrimsonBoss.class);
    private long fallback;
    private boolean learn;

    RespawnBook(long fallback) {
        configure(fallback, true);
        for (var boss : CrimsonBoss.values()) samples.put(boss, new ArrayDeque<>());
    }

    void configure(long seconds, boolean enabled) {
        fallback = seconds;
        learn = enabled;
    }

    boolean record(CrimsonBoss boss, long seconds) {
        if (!learn || seconds < 30 || seconds > 900) return false;
        var history = samples.get(boss);
        if (history.size() == MAX_SAMPLES) history.removeFirst();
        history.addLast(seconds);
        return true;
    }

    /** A boss that is known to take another time than the rest, until it is learned. Zero takes that away. */
    void start(CrimsonBoss boss, long seconds) {
        if (seconds > 0) starts.put(boss, seconds);
        else starts.remove(boss);
    }

    private long guess(CrimsonBoss boss) { return starts.getOrDefault(boss, fallback); }

    boolean learned(CrimsonBoss boss) {
        return learn && samples.get(boss).size() >= MIN_SAMPLES;
    }

    long min(CrimsonBoss boss) {
        return learned(boss) ? Collections.min(samples.get(boss)) - 5 : guess(boss);
    }

    long max(CrimsonBoss boss) {
        return learned(boss) ? Collections.max(samples.get(boss)) + 5 : guess(boss);
    }

    String encode(CrimsonBoss boss) {
        return samples.get(boss).stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    void decode(CrimsonBoss boss, String text) {
        var history = samples.get(boss);
        history.clear();
        if (!text.matches("[0-9]{2,3}(,[0-9]{2,3}){0,9}")) return;
        for (String token : text.split(",")) {
            long seconds = Long.parseLong(token);
            if (seconds < 30 || seconds > 900) {
                history.clear();
                return;
            }
            history.addLast(seconds);
        }
    }
}
