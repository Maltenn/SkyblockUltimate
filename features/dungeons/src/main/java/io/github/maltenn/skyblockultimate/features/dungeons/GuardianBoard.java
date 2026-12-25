package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.GuardianPatterns.*;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** One fight. Apply a complete source frame before deciding balance or opening a window. */
final class GuardianBoard {
    private static final long PACE_MILLIS = 5_000;
    record Tag(long hp, long max, Vec3 position, double distance) {}
    record Side(Long hp, long at) {}
    record Reading(long hp, long max, long at, boolean sidebar) {
        double percent() {
            return max == 0 ? 0 : Math.round(1000.0 * hp / max) / 10.0;
        }
    }

    final EnumMap<GuardianKind, Reading> rows = new EnumMap<>(GuardianKind.class);
    final EnumMap<GuardianKind, Long> down = new EnumMap<>(GuardianKind.class);
    final EnumMap<GuardianKind, Tag> tags = new EnumMap<>(GuardianKind.class);
    private Map<GuardianKind, Side> side = Map.of();
    final Set<GuardianKind> fell = EnumSet.noneOf(GuardianKind.class);
    final List<GuardianKind> returned = new ArrayList<>();
    final Set<GuardianKind> ahead = EnumSet.noneOf(GuardianKind.class);
    private final Set<GuardianKind> warned = EnumSet.noneOf(GuardianKind.class);
    final long start;
    long revives, revivedUntil;
    GuardianKind revived, low, high;
    Reading total, professor;
    Long windowStart, allDown, tenths;
    boolean ready, late;
    private boolean notified;
    private record Mark(long at, double percent, long max) {}
    /** What each one had left over the last seconds, oldest first. */
    private final EnumMap<GuardianKind, ArrayDeque<Mark>> marks = new EnumMap<>(GuardianKind.class);
    /** The one losing health fastest and how much, in percent a second. */
    GuardianKind falling;
    double pace;

    GuardianBoard(long now) {
        start = now;
    }

    static Map<GuardianKind, Side> lines(List<String> lines, long now) {
        var result = new EnumMap<GuardianKind, Side>(GuardianKind.class);
        for (String line : lines) {
            var match = SIDEBAR.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            String hp = match.group("health");
            result.put(GuardianKind.of(match.group("kind")), new Side(hp == null ? null : health(hp), now));
        }
        return result;
    }

    private void beginFrame() {
        fell.clear();
        returned.clear();
    }

    void sidebar(Map<GuardianKind, Side> next, long now) {
        beginFrame();
        for (var kind : GuardianKind.values()) {
            if (tags.containsKey(kind)) continue;
            var line = next.get(kind);
            if (line != null && line.hp != null) read(kind, line.hp, 0, now, true);
            else if (line == null && numbered(kind) && !next.isEmpty()) read(kind, 0, 0, now, true);
        }
        side = next;
    }

    private boolean numbered(GuardianKind kind) {
        return side.containsKey(kind) && side.get(kind).hp != null;
    }

    void entities(List<NameTag> names, Vec3 player, long now) {
        beginFrame();
        var next = new EnumMap<GuardianKind, Tag>(GuardianKind.class);
        for (var name : names) {
            var match = TAG.compiled().matcher(name.text().strip());
            if (!match.matches()) continue;
            var kind = GuardianKind.of(match.group("kind"));
            double distance = player == null ? Double.POSITIVE_INFINITY : name.position().distanceTo(player);
            if (next.containsKey(kind) && next.get(kind).distance <= distance) continue;
            String max = match.group("max");
            next.put(kind, new Tag(health(match.group("health")), max == null ? 0 : health(max),
                    name.position(), distance));
        }
        for (var kind : GuardianKind.values()) {
            var previous = tags.get(kind);
            var tag = next.get(kind);
            if (tag != null) read(kind, tag.hp, tag.max, now, false);
            else if (previous != null) {
                if (numbered(kind)) {
                    var line = side.get(kind);
                    // A cached pre-death number isn't a new observation of a revival.
                    if (!down.containsKey(kind) || line.at > rows.get(kind).at)
                        read(kind, line.hp, 0, line.at, true);
                } else if (previous.distance <= 40) read(kind, 0, 0, now, false);
            }
        }
        tags.clear();
        tags.putAll(next);
    }

    private void read(GuardianKind kind, long hp, long max, long now, boolean sidebar) {
        var old = rows.get(kind);
        long peak = Math.max(Math.max(hp, max), old == null ? 0 : old.max);
        rows.put(kind, new Reading(hp, peak, now, sidebar));
        if (hp == 0) {
            if (down.putIfAbsent(kind, now) == null) fell.add(kind);
        } else if (down.remove(kind) != null) {
            revives++;
            returned.add(kind);
            revived = kind;
            revivedUntil = now + 3000;
            warned.clear();
            notified = false;
            windowStart = null;
            allDown = null;
        }
    }

    long alive() {
        return rows.size() - down.size();
    }

    void update(long now, double seconds, long threshold, long gap) {
        long hp = 0, max = 0;
        low = high = null;
        for (var entry : rows.entrySet()) {
            var row = entry.getValue();
            hp += row.hp;
            max += row.max;
            if (row.hp == 0) continue;
            if (low == null || row.percent() < rows.get(low).percent()) low = entry.getKey();
            if (high == null || row.percent() > rows.get(high).percent()) high = entry.getKey();
        }
        total = new Reading(hp, max, now, false);
        pace(now);
        ready = high != null && rows.size() == 4 && rows.get(high).percent() <= threshold;
        ahead.clear();
        for (var kind : rows.keySet()) {
            double percent = rows.get(kind).percent();
            if (!down.containsKey(kind) && percent <= threshold && rows.get(high).percent() - percent > gap)
                ahead.add(kind);
        }
        if (down.size() == 4) {
            if (allDown == null) allDown = now;
            windowStart = null;
        } else if (high != null && !fell.isEmpty() && windowStart == null && returned.isEmpty()) windowStart = now;
        long left = windowStart == null ? 0 : windowStart + Math.round(seconds * 1000) - now;
        late = windowStart != null && left <= 0;
        tenths = left > 0 ? (left + 99) / 100 : null;
        if (now >= revivedUntil) revived = null;
    }

    private void pace(long now) {
        falling = null;
        pace = 0;
        rows.forEach((kind, row) -> {
            var list = marks.computeIfAbsent(kind, ignored -> new ArrayDeque<>());
            double percent = row.percent();
            // Back at more health is a revival, and a new maximum moves the percentage without a hit.
            if (!list.isEmpty() && (percent > list.getLast().percent || row.max != list.getLast().max)) list.clear();
            if (list.isEmpty() || list.getLast().percent != percent) list.add(new Mark(now, percent, row.max));
            while (list.size() > 2 && now - list.getFirst().at > PACE_MILLIS) list.removeFirst();
            // One hit is no pace, and an old one is over.
            if (row.hp == 0 || list.size() < 3 || now - list.getLast().at > PACE_MILLIS) return;
            double rate = (list.getFirst().percent - percent) * 1000 / Math.max(1000, now - list.getFirst().at);
            if (rate <= pace) return;
            falling = kind;
            pace = rate;
        });
    }

    boolean announceReady() {
        if (!ready || notified) return false;
        notified = true;
        return true;
    }

    boolean announceAhead(GuardianKind kind) {
        return ahead.contains(kind) && warned.add(kind);
    }

    double spread() {
        return high == null ? 0 : Math.round((rows.get(high).percent() - rows.get(low).percent()) * 10) / 10.0;
    }

    boolean done(long now) {
        return allDown != null && now - allDown >= 3000;
    }

    void professor(List<NameTag> names, long now) {
        for (var name : names) {
            var match = PROFESSOR.compiled().matcher(name.text().strip());
            if (!match.matches()) continue;
            long hp = health(match.group("health"));
            long max = match.group("max") == null ? hp : health(match.group("max"));
            professor = new Reading(hp, Math.max(Math.max(max, hp), professor == null ? 0 : professor.max), now, false);
            break;
        }
    }
}
