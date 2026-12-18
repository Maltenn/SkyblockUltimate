package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BroodStage.*;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.StringJoiner;

final class BroodCycle {
    enum Source { TAB, SIDEBAR, RESTORED, MOB }
    record Reading(BroodStage stage, Instant since, boolean exact, Source source) {
        long age(Instant now) { return Math.max(0, Duration.between(since, now).getSeconds()); }
    }
    record Change(BroodStage from, BroodStage to, boolean exact, Source source) {}
    record Window(long earliest, long latest, boolean precise) {}
    private record Visit(Reading reading, Instant seen, boolean warned) {}

    private final LinkedHashMap<String, Visit> visits = new LinkedHashMap<>();
    private final BroodTimes times;
    private long lifetime = 900;
    private String server = "";
    private Reading current;
    private Instant start;
    private Instant seen;
    private boolean warned;

    BroodCycle(BroodTimes times) { this.times = times; }

    Reading reading() { return current; }
    boolean warned() { return warned; }
    void warn() { warned = true; }

    // A nearby death can end a body-only fight without a new stage word.
    void endFight() {
        if (current != null && current.stage == ALIVE) {
            current = null;
            visits.remove(server);
        }
    }

    void forgetMinutes(long minutes) { lifetime = minutes * 60; }

    private void remember(Instant now) {
        if (!server.isBlank() && current != null) {
            visits.remove(server);
            visits.put(server, new Visit(current, seen, warned));
        }
        visits.values().removeIf(v -> v.seen.isAfter(now) || now.getEpochSecond() - v.seen.getEpochSecond() > lifetime);
        while (visits.size() > 8) visits.pollFirstEntry();
    }

    void server(String id, Instant now) {
        remember(now);
        server = id;
        start = null;
        Visit visit = visits.get(id);
        warned = visit != null && visit.warned;
        if (visit == null) current = null;
        else {
            var r = visit.reading;
            seen = visit.seen;
            current = new Reading(r.stage, r.since, r.exact, Source.RESTORED);
        }
    }

    Change stage(BroodStage stage, Source source, Instant now) {
        if (stage == null) return null;
        BroodStage old = current == null ? null : current.stage;
        if (old == ALIVE && stage == IMMINENT && current.age(now) <= 10) return null;
        seen = now;
        if (old == stage) {
            if (source != Source.MOB || current.source == Source.RESTORED) {
                current = new Reading(stage, current.since, current.exact, source);
            }
            return null;
        }
        boolean exact = old != null && old.next() == stage && source != Source.MOB;
        if (exact && current.exact && old != ALIVE) times.record(old, current.age(now));
        if (!exact) start = null;
        if (stage == SLAIN && exact) start = now;
        if (stage == ALIVE && start != null) {
            times.recordCycle(Duration.between(start, now).getSeconds());
            start = null;
        }
        if (stage == ALIVE || stage == SLAIN) warned = false;
        current = new Reading(stage, now, exact, source);
        return new Change(old, stage, exact, source);
    }

    Optional<Window> window(Instant now) {
        if (current == null || current.stage == ALIVE) return Optional.empty();
        long age = current.age(now);
        long low = 0;
        long high = 0;
        for (var stage = current.stage; stage != ALIVE; stage = stage.next()) {
            var bounds = times.bounds(stage);
            if (bounds.isEmpty()) {
                var fallback = BossClock.WINDOWS.get(current.stage.id());
                return Optional.of(new Window(Math.max(0, fallback.earliest() - age),
                        Math.max(0, fallback.latest() - age), false));
            }
            if (current.exact || stage != current.stage) low += bounds.get().min();
            high += bounds.get().max();
        }
        long elapsed = current.exact ? age : 0;
        return Optional.of(new Window(Math.max(0, low - elapsed), Math.max(0, high - elapsed), current.exact));
    }

    String save(Instant now) {
        remember(now);
        var result = new StringJoiner(";");
        visits.forEach((id, visit) -> {
            var r = visit.reading;
            result.add(id + "," + r.stage + "," + r.since.toEpochMilli() + "," + r.exact
                    + "," + visit.seen.toEpochMilli() + "," + visit.warned);
        });
        return result.toString();
    }

    void restore(String text, Instant now) {
        visits.clear();
        for (String item : text.split(";")) {
            String[] fields = item.split(",");
            if (fields.length != 6 || fields[0].isBlank()) continue;
            try {
                var reading = new Reading(BroodStage.valueOf(fields[1]), Instant.ofEpochMilli(Long.parseLong(fields[2])),
                        Boolean.parseBoolean(fields[3]), Source.RESTORED);
                Instant last = Instant.ofEpochMilli(Long.parseLong(fields[4]));
                if (!reading.since.isAfter(last)) visits.put(fields[0], new Visit(reading, last, Boolean.parseBoolean(fields[5])));
            } catch (IllegalArgumentException invalid) {
                // Ignore only this server.
            }
        }
        remember(now);
    }
}
