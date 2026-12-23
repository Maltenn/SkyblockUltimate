package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

final class MinibossClock {
    static final int MAX_SERVERS = 8;
    static final int ALIVE_GRACE_SECONDS = 20;
    static final int SIGHT_BLOCKS = 32;
    static final int SPAWN_SECONDS = 60;

    enum State { UNKNOWN, WAITING, DUE, SPAWNING, ALIVE }
    enum Source { KILL_LINE, DEATH_SEEN, FOUND_EMPTY, WARNING, SIGHTED }
    enum Edge { SOON, SPAWNING, SPAWNED, KILLED }
    record Change(CrimsonBoss boss, Edge edge, long seconds) {}
    record Reading(State state, Instant since, Instant earliest, Instant latest, Source source) {
        static final Reading UNKNOWN = new Reading(State.UNKNOWN, null, null, null, null);

        Reading at(Instant now) {
            return state == State.WAITING && !now.isBefore(latest)
                    ? new Reading(State.DUE, since, earliest, latest, source) : this;
        }
    }

    private static final class Server {
        final EnumMap<CrimsonBoss, Reading> readings = new EnumMap<>(CrimsonBoss.class);
        final EnumMap<CrimsonBoss, Instant> seen = new EnumMap<>(CrimsonBoss.class);
        final EnumMap<CrimsonBoss, Instant> kills = new EnumMap<>(CrimsonBoss.class);
        final Set<CrimsonBoss> reminded = EnumSet.noneOf(CrimsonBoss.class);
        Instant visited;
    }

    private static final class Absence {
        Instant first;
        int reads;
    }

    private final LinkedHashMap<String, Server> servers = new LinkedHashMap<>();
    private final EnumMap<CrimsonBoss, Absence> missing = new EnumMap<>(CrimsonBoss.class);
    private final RespawnBook book;
    private Server current = new Server();
    private long forgetMinutes = 15;
    private Set<CrimsonBoss> enabled = EnumSet.allOf(CrimsonBoss.class);

    MinibossClock(RespawnBook book) {
        this.book = book;
    }

    void configure(long minutes, Set<CrimsonBoss> visible, Instant now) {
        forgetMinutes = minutes;
        enabled = Set.copyOf(visible);
        forget(now);
    }

    private void forget(Instant now) {
        current.visited = now;
        servers.values().removeIf(s -> !now.isBefore(s.visited.plusSeconds(forgetMinutes * 60)));
    }

    void server(String id, Instant now) {
        forget(now);
        missing.clear();
        // Until the sidebar identifies the instance, keep observations local to this visit.
        var previous = servers.remove(id);
        current = previous == null ? new Server() : previous;
        current.visited = now;
        if (!id.isBlank()) servers.put(id, current);
        if (servers.size() > MAX_SERVERS) servers.pollFirstEntry();
        current.readings.replaceAll((boss, reading) -> reading.at(now));
    }

    Reading reading(CrimsonBoss boss, Instant now) {
        return current.readings.getOrDefault(boss, Reading.UNKNOWN).at(now);
    }

    private void waitFor(CrimsonBoss boss, Source source, Instant now) {
        current.reminded.remove(boss);
        current.readings.put(boss, window(boss, source, now));
    }

    private Reading window(CrimsonBoss boss, Source source, Instant start) {
        return new Reading(State.WAITING, start,
                source == Source.FOUND_EMPTY ? start : start.plusSeconds(book.min(boss)),
                start.plusSeconds(book.max(boss)), source);
    }

    // Changes to the fallback or learning switch apply to pending windows too.
    void recalculate(Instant now) {
        for (var server : servers.values()) recalculate(server, now);
        if (!servers.containsValue(current)) recalculate(current, now);
    }

    private void recalculate(Server server, Instant now) {
        server.readings.replaceAll((boss, r) -> r.at(now).state == State.WAITING
                ? window(boss, r.source, r.since).at(now) : r.at(now));
    }

    Change kill(CrimsonBoss boss, Source source, Instant now) {
        Instant last = current.kills.get(boss);
        if (last != null && !now.isAfter(last.plusSeconds(10))) return null;
        var before = reading(boss, now);
        long alive = switch (before.state) {
            case ALIVE, SPAWNING -> Duration.between(before.since, now).toSeconds();
            default -> 0;
        };
        current.kills.put(boss, now);
        missing.remove(boss);
        waitFor(boss, source, now);
        return new Change(boss, Edge.KILLED, alive);
    }

    Change warning(CrimsonBoss boss, Instant now) {
        var before = reading(boss, now);
        if (before.state == State.SPAWNING) return null;
        if (before.source == Source.KILL_LINE || before.source == Source.DEATH_SEEN) {
            if (book.record(boss, Duration.between(before.since, now).toSeconds())) recalculate(now);
        }
        Instant start = before.state == State.ALIVE ? before.since : now;
        current.readings.put(boss, new Reading(State.SPAWNING, start, null, null, Source.WARNING));
        return new Change(boss, Edge.SPAWNING, 0);
    }

    Change sighted(CrimsonBoss boss, Instant now) {
        missing.remove(boss);
        current.seen.put(boss, now);
        var before = reading(boss, now);
        if (before.state == State.ALIVE) return null;
        boolean announced = before.state == State.SPAWNING;
        current.readings.put(boss, new Reading(State.ALIVE, announced ? before.since : now,
                null, null, Source.SIGHTED));
        return announced ? null : new Change(boss, Edge.SPAWNED, 0);
    }

    boolean absent(CrimsonBoss boss, boolean near, Instant now) {
        var state = reading(boss, now).state;
        if (!near || (state != State.UNKNOWN && state != State.ALIVE)) {
            missing.remove(boss);
            return false;
        }
        var gap = missing.computeIfAbsent(boss, ignored -> new Absence());
        if (gap.reads++ == 0) gap.first = now;
        if (gap.reads < 3 || now.isBefore(gap.first.plusSeconds(3))) return false;
        if (state == State.ALIVE && now.isBefore(current.seen.get(boss).plusSeconds(ALIVE_GRACE_SECONDS))) {
            return false;
        }
        waitFor(boss, Source.FOUND_EMPTY, now);
        missing.remove(boss);
        return true;
    }

    List<Change> tick(Instant now, long remind) {
        forget(now);
        var changes = new ArrayList<Change>();
        current.readings.replaceAll((boss, reading) -> {
            if (reading.state == State.WAITING && reading.source != Source.FOUND_EMPTY
                    && !now.isAfter(reading.latest) && !now.plusSeconds(remind).isBefore(reading.earliest)
                    && current.reminded.add(boss)) {
                changes.add(new Change(boss, Edge.SOON, Math.max(0, Duration.between(now, reading.earliest).toSeconds())));
            }
            return reading.at(now);
        });
        return changes;
    }

    CrimsonBoss next(Instant now) {
        CrimsonBoss best = null;
        Instant first = Instant.MAX;
        for (var boss : CrimsonBoss.values()) {
            if (!enabled.contains(boss)) continue;
            var r = reading(boss, now);
            // A boss announced and then left behind stays "spawning" until it is seen or killed. It is no longer next.
            if (r.state == State.SPAWNING && now.isBefore(r.since.plusSeconds(SPAWN_SECONDS))) return boss;
            if (r.state == State.WAITING && r.earliest.isBefore(first)) {
                best = boss;
                first = r.earliest;
            }
        }
        return best;
    }

    // The island gate destroys the feature on a Hub trip. Save only bounded, expiring
    // observations. Never carry consecutive empty reads across a world change.
    String save(Instant now) {
        forget(now);
        var out = new StringBuilder();
        servers.forEach((id, server) -> server.readings.forEach((boss, r) -> {
            out.append(id).append(',').append(server.visited.toEpochMilli()).append(',')
                    .append(boss).append(',').append(r.source).append(',').append(r.since.toEpochMilli())
                    .append(',').append(server.seen.getOrDefault(boss, r.since).toEpochMilli())
                    .append(',').append(server.reminded.contains(boss)).append(',')
                    .append(r.at(now).state == State.DUE).append('\n');
        }));
        return out.toString();
    }

    void restore(String text, Instant now) {
        for (String line : text.lines().limit(MAX_SERVERS * 5L).toList()) {
            String[] f = line.split(",");
            if (f.length != 8 || f[0].isBlank()) continue;
            try {
                Instant visited = Instant.ofEpochMilli(Long.parseLong(f[1]));
                var boss = CrimsonBoss.valueOf(f[2]);
                var source = Source.valueOf(f[3]);
                Instant since = Instant.ofEpochMilli(Long.parseLong(f[4]));
                Instant seen = Instant.ofEpochMilli(Long.parseLong(f[5]));
                if (visited.isAfter(now) || since.isAfter(visited) || seen.isAfter(visited)
                        || !now.isBefore(visited.plusSeconds(forgetMinutes * 60))) continue;
                var server = servers.computeIfAbsent(f[0], ignored -> new Server());
                server.visited = visited;
                Reading restored = switch (source) {
                    case WARNING -> new Reading(State.SPAWNING, since, null, null, source);
                    case SIGHTED -> {
                        server.seen.put(boss, seen);
                        yield new Reading(State.ALIVE, since, null, null, source);
                    }
                    case KILL_LINE, DEATH_SEEN, FOUND_EMPTY -> {
                        if (source != Source.FOUND_EMPTY) server.kills.put(boss, since);
                        var r = window(boss, source, since);
                        yield r.at(Boolean.parseBoolean(f[7]) ? r.latest : now);
                    }
                };
                server.readings.put(boss, restored);
                if (Boolean.parseBoolean(f[6])) server.reminded.add(boss);
                if (servers.size() > MAX_SERVERS) servers.pollFirstEntry();
            } catch (IllegalArgumentException ignored) {
                // Ignore a malformed or obsolete tracker row.
            }
        }
    }
}
