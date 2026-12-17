package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Pos;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Soul;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Source;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Shared places, with one profile's checklist and Guide snapshots at a time. */
final class SoulBook {
    static final int TOTAL = 52;
    static final int MATCH_BLOCKS = 8;
    static final int SAME_SOUL_BLOCKS = 3;
    record Find(Optional<Soul> soul, boolean fresh, boolean learned) {}
    record Progress(int done, int total) {
        Progress {
            if (done < 0 || total < 1 || done > total) throw new IllegalArgumentException("Invalid progress");
        }
        String encode() { return done + "/" + total; }
        static Progress parse(String text) {
            String[] parts = SoulCatalog.split(text, "/", 2);
            return new Progress(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        }
    }

    private final List<Soul> entries = new ArrayList<>();
    private final Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final Set<Pos> positions = new LinkedHashSet<>();
    private final Map<String, Progress> zones = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    // Keep the previous page separate from chat guesses so only real Guide transitions bind.
    private final Map<String, Map<String, Boolean>> pages = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Set<Pos> pending = new LinkedHashSet<>();
    private Progress chat = new Progress(0, TOTAL);

    int found() { return Math.min(total(), Math.max(names.size(), chat.done)); }
    int total() { return chat.total; }
    int missing() { return total() - found(); }
    long known() { return entries.stream().filter(s -> s.pos().isPresent()).count(); }
    boolean synced() { return !zones.isEmpty(); }
    Optional<Progress> zone(String area) { return Optional.ofNullable(zones.get(area)); }
    Optional<Soul> named(String name) {
        return entries.stream().filter(s -> s.name().equalsIgnoreCase(name)).findFirst();
    }

    void count(long found, long total) {
        if (found >= 0 && total >= found && total > 0 && total <= Integer.MAX_VALUE)
            chat = new Progress((int) found, (int) total);
    }

    boolean done(Soul soul) {
        return names.contains(soul.name()) || soul.pos().filter(positions::contains).isPresent();
    }

    void merge(List<Soul> souls) { souls.forEach(this::merge); }

    private Soul merge(Soul next) {
        if (!next.name().isEmpty()) {
            var existing = named(next.name());
            if (existing.isPresent()) {
                Soul old = existing.get();
                entries.remove(old);
                next = combine(old, next);
            }
        }
        if (next.pos().isPresent()) {
            for (Soul old : List.copyOf(entries)) {
                if (old.pos().isEmpty() || old.distance(next.pos().get().center()) > SAME_SOUL_BLOCKS) continue;
                entries.remove(old);
                next = combine(old, next);
            }
        }
        entries.add(next);
        if (!next.name().isEmpty() && next.pos().filter(positions::remove).isPresent()) {
            names.add(next.name());
            pending.remove(next.pos().get());
        }
        return next;
    }

    private static Soul combine(Soul old, Soul next) {
        boolean keep = old.pos().isPresent() && (next.pos().isEmpty() || old.source().compareTo(next.source()) > 0);
        Soul best = keep ? old : next;
        Soul other = keep ? next : old;
        return new Soul(best.zone().isEmpty() ? other.zone() : best.zone(),
                best.name().isEmpty() ? other.name() : best.name(), best.pos(), best.source());
    }

    Find find(Optional<Vec3> feet, String area, boolean already) {
        int before = found();
        Optional<Soul> hit = feet.flatMap(p -> nearestMissing(p, 1, Optional.empty(), MATCH_BLOCKS).stream().findFirst());
        boolean learned = false;
        if (hit.isEmpty() && feet.isPresent()) {
            try {
                Pos pos = Pos.block(feet.get());
                if (entries.stream().anyMatch(s -> s.pos().isPresent() && s.distance(pos.center()) <= SAME_SOUL_BLOCKS))
                    return new Find(Optional.empty(), false, false);
                hit = Optional.of(merge(new Soul(area, "", Optional.of(pos), Source.LEARNED)));
                learned = true;
            } catch (IllegalArgumentException outside) {
                // Still count a grant without usable coordinates.
            }
        }
        hit.ifPresent(s -> {
            if (s.name().isEmpty()) {
                Pos pos = s.pos().orElseThrow();
                positions.add(pos);
                pending.add(pos);
            } else names.add(s.name());
        });
        // The following count line replaces this estimate, including on a fresh installation.
        if (!already && before < total() && found() == before) count(before + 1, total());
        return new Find(hit, !already, learned);
    }

    void page(String zone, Map<String, Boolean> statuses) {
        if (statuses.isEmpty()) return;
        Map<String, Boolean> previous = pages.get(zone);
        List<String> changed = statuses.entrySet().stream().filter(e -> e.getValue() && previous != null
                && Boolean.FALSE.equals(previous.get(e.getKey()))).map(Map.Entry::getKey).toList();
        List<Soul> candidates = entries.stream().filter(s -> s.name().isEmpty() && pending.contains(s.pos().orElseThrow())
                && (zone.isEmpty() || zone.equalsIgnoreCase(s.zone()))).toList();
        if (changed.size() == 1 && candidates.size() == 1) {
            merge(new Soul(zone, changed.getFirst(), candidates.getFirst().pos(), Source.LEARNED));
        }
        candidates.forEach(s -> pending.remove(s.pos().orElseThrow()));
        Map<String, Boolean> snapshot = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        snapshot.putAll(statuses);
        pages.put(zone, snapshot);
        int done = 0;
        for (var entry : snapshot.entrySet()) {
            String name = entry.getKey();
            Soul soul = merge(new Soul(zone, name, Optional.empty(), Source.BUNDLED));
            soul.pos().ifPresent(positions::remove);
            if (entry.getValue()) {
                names.add(name);
                done++;
            } else names.remove(name);
        }
        zones.put(zone, new Progress(done, snapshot.size()));
    }

    List<Soul> nearestMissing(Vec3 feet, int limit, Optional<String> zoneOnly, double range) {
        if (missing() == 0) return List.of();
        return entries.stream().filter(s -> s.pos().isPresent() && !done(s))
                .filter(s -> zoneOnly.isEmpty() || s.zone().equalsIgnoreCase(zoneOnly.get()))
                .filter(s -> range <= 0 || s.distance(feet) <= range)
                .sorted(Comparator.comparingDouble(s -> s.distance(feet))).limit(limit).toList();
    }

    List<Soul> nearbyFound(Vec3 feet) {
        return entries.stream().filter(s -> s.pos().isPresent() && done(s) && s.distance(feet) <= 30).toList();
    }

    String learned() {
        return entries.stream().filter(s -> s.source() != Source.BUNDLED && s.pos().isPresent())
                .map(s -> s.zone() + "|" + s.name() + "|" + s.pos().get().encode() + "|" + s.source())
                .sorted().collect(Collectors.joining("\n"));
    }

    private static String encode(Set<Pos> points) {
        return points.stream().map(Pos::encode).collect(Collectors.joining(";"));
    }

    Map<String, String> labels() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("found", String.join("\n", names));
        result.put("found_at", encode(positions));
        result.put("pending", encode(pending));
        result.put("count", chat.encode());
        result.put("zones", zones.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue().encode())
                .collect(Collectors.joining("\n")));
        List<String> lines = new ArrayList<>();
        pages.forEach((zone, page) -> page.forEach((name, done) -> lines.add(zone + "|" + name + "|" + (done ? 1 : 0))));
        result.put("guide", String.join("\n", lines));
        return result;
    }

    static SoulBook restore(List<Soul> bundled, String global, Map<String, String> labels) {
        SoulBook book = new SoulBook();
        book.merge(bundled);
        try {
            List<Soul> saved = new ArrayList<>();
            for (String line : global.lines().toList()) {
                String[] row = SoulCatalog.split(line, "\\|", 4);
                Source source = Source.valueOf(row[3]);
                if (source == Source.BUNDLED) throw new IllegalArgumentException();
                saved.add(new Soul(row[0], row[1], Optional.of(Pos.parse(row[2])), source));
            }
            book.merge(saved);
        } catch (IllegalArgumentException ignored) {
            // A broken global setting must not erase the profile.
        }
        try {
            book.chat = Progress.parse(labels.getOrDefault("count", "0/" + TOTAL));
            for (String line : labels.getOrDefault("zones", "").lines().toList()) {
                String[] row = SoulCatalog.split(line, "=", 2);
                book.zones.put(SoulCatalog.clean(row[0]), Progress.parse(row[1]));
            }
            for (String line : labels.getOrDefault("guide", "").lines().toList()) {
                String[] row = SoulCatalog.split(line, "\\|", 3);
                Soul soul = new Soul(row[0], row[1], Optional.empty(), Source.BUNDLED);
                if (!Set.of("0", "1").contains(row[2])) throw new IllegalArgumentException();
                book.merge(soul);
                book.pages.computeIfAbsent(soul.zone(), k -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER))
                        .put(soul.name(), row[2].equals("1"));
            }
            for (String line : labels.getOrDefault("found", "").lines().toList()) {
                String name = SoulCatalog.clean(line);
                if (name.isEmpty()) throw new IllegalArgumentException();
                book.names.add(name);
            }
            decode(labels.getOrDefault("pending", ""), book.pending);
            decode(labels.getOrDefault("found_at", ""), book.positions);
            // A different profile may have supplied the name since this profile last played.
            for (Soul soul : book.entries) {
                if (!soul.name().isEmpty() && soul.pos().filter(book.positions::remove).isPresent()) {
                    book.names.add(soul.name());
                    book.pending.remove(soul.pos().get());
                }
            }
            return book;
        } catch (IllegalArgumentException ignored) {
            return restore(bundled, global, Map.of());
        }
    }

    private static void decode(String text, Set<Pos> target) {
        if (!text.isEmpty()) for (String pos : text.split(";", -1)) target.add(Pos.parse(pos));
    }
}
