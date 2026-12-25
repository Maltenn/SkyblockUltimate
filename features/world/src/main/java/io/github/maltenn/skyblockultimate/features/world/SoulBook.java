package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Pos;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Soul;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Source;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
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
    /** Found souls by {@link Soul#key()}: two zones can have a soul of the same name. */
    private final Set<String> names = new TreeSet<>();
    /** Souls the Rift Guide has shown on this profile. For the others we only know what we saw ourselves. */
    private final Set<String> checked = new HashSet<>();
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
    /** Without a zone on one side the name has to be the only one of its kind. */
    Optional<Soul> named(String zone, String name) {
        String key = Soul.key(zone, name);
        for (Soul soul : entries) if (soul.key().equals(key)) return Optional.of(soul);
        var same = namesakes(name).stream().filter(s -> zone.isEmpty() || s.zone().isEmpty()).toList();
        return same.size() == 1 ? Optional.of(same.getFirst()) : Optional.empty();
    }

    private List<Soul> namesakes(String name) {
        String end = Soul.key("", name);
        return entries.stream().filter(s -> !s.name().isEmpty() && s.key().endsWith(end)).toList();
    }

    void count(long found, long total) {
        if (found >= 0 && total >= found && total > 0 && total <= Integer.MAX_VALUE)
            chat = new Progress((int) found, (int) total);
    }

    boolean done(Soul soul) {
        return names.contains(soul.key()) || soul.pos().filter(positions::contains).isPresent();
    }

    /** The furthest part of the Rift with a soul of ours, see {@link SoulReach#stage}. */
    int furthest() {
        int stage = 0;
        for (Soul soul : entries) if (done(soul)) stage = Math.max(stage, SoulReach.stage(soul.zone()));
        return stage;
    }

    boolean checked(Soul soul) { return checked.contains(soul.key()); }

    /**
     * Whether we may point at a soul as one to get. A place from the bundled list alone is not enough: the Guide has
     * to show it, or the player finds souls and the game counts no more of them than we saw.
     */
    boolean wanted(Soul soul) {
        return !done(soul) && (checked(soul) || soul.source() != Source.BUNDLED
                || found() >= 2 && found() <= names.size() + positions.size());
    }

    boolean hasWanted() { return missing() > 0 && entries.stream().anyMatch(s -> s.pos().isPresent() && wanted(s)); }

    void merge(List<Soul> souls) { souls.forEach(this::merge); }

    private Soul merge(Soul next) {
        boolean found = false, seen = false;
        if (!next.name().isEmpty()) {
            var existing = named(next.zone(), next.name());
            if (existing.isPresent()) {
                Soul old = existing.get();
                entries.remove(old);
                found = names.remove(old.key());
                seen = checked.remove(old.key());
                next = combine(old, next);
            }
        }
        if (next.pos().isPresent()) {
            for (Soul old : List.copyOf(entries)) {
                if (old.pos().isEmpty() || old.distance(next.pos().get().center()) > SAME_SOUL_BLOCKS) continue;
                entries.remove(old);
                found |= names.remove(old.key());
                seen |= checked.remove(old.key());
                next = combine(old, next);
            }
        }
        entries.add(next);
        if (found) names.add(next.key());
        if (seen) checked.add(next.key());
        if (!next.name().isEmpty() && next.pos().filter(positions::remove).isPresent()) {
            names.add(next.key());
            pending.remove(next.pos().get());
        }
        return next;
    }

    private static Soul combine(Soul old, Soul next) {
        boolean keep = old.pos().isPresent() && (next.pos().isEmpty() || old.source().compareTo(next.source()) > 0);
        Soul best = keep ? old : next;
        Soul other = keep ? next : old;
        if (!best.zone().isEmpty() && !best.name().isEmpty()) return best;
        return new Soul(best.zone().isEmpty() ? other.zone() : best.zone(),
                best.name().isEmpty() ? other.name() : best.name(), best.pos(), best.source());
    }

    Find find(Optional<Vec3> feet, String area, boolean already) {
        int before = found();
        Optional<Soul> hit = feet.flatMap(p -> entries.stream()
                // A second click means the closest soul, also when we have it. A new one is never one we have.
                .filter(s -> s.pos().isPresent() && s.distance(p) <= MATCH_BLOCKS && (already || !done(s)))
                .min(Comparator.comparingDouble(s -> s.distance(p))));
        if (already && hit.filter(this::done).isPresent()) return new Find(Optional.empty(), false, false);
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
            } else names.add(s.key());
        });
        // The following count line replaces this estimate, including on a fresh installation.
        if (!already && before < total() && found() == before) count(before + 1, total());
        return new Find(hit, !already, learned);
    }

    /** Which of two souls of one name it is, nobody can say without the zone. */
    private boolean ambiguous(String zone, String name) {
        return zone.isEmpty() && named(zone, name).isEmpty() && namesakes(name).size() > 1;
    }

    void page(String zone, Map<String, Boolean> read) {
        Map<String, Boolean> statuses = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        read.forEach((name, done) -> { if (!ambiguous(zone, name)) statuses.put(name, done); });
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
        pages.put(zone, statuses);
        int done = 0;
        for (var entry : statuses.entrySet()) {
            String name = entry.getKey();
            Soul soul = merge(new Soul(zone, name, Optional.empty(), Source.BUNDLED));
            soul.pos().ifPresent(positions::remove);
            checked.add(soul.key());
            if (entry.getValue()) {
                names.add(soul.key());
                done++;
            } else names.remove(soul.key());
        }
        zones.put(zone, new Progress(done, statuses.size()));
    }

    List<Soul> nearestMissing(Vec3 feet, int limit, Optional<String> zoneOnly, double range) {
        if (missing() == 0) return List.of();
        return entries.stream().filter(s -> s.pos().isPresent() && wanted(s))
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

    /** Our list as an empty book takes it: every island change starts from there. */
    private static final class Bundled {
        static final List<Soul> MERGED = merged();

        private static List<Soul> merged() {
            SoulBook book = new SoulBook();
            book.merge(SoulCatalog.BUNDLED.souls());
            return List.copyOf(book.entries);
        }
    }

    static SoulBook restore(List<Soul> bundled, String global, Map<String, String> labels) {
        SoulBook book = new SoulBook();
        if (bundled == SoulCatalog.BUNDLED.souls()) book.entries.addAll(Bundled.MERGED);
        else book.merge(bundled);
        try {
            List<Soul> saved = new ArrayList<>();
            for (String line : global.lines().toList()) {
                String[] row = SoulCatalog.split(line, "\\|", 4);
                Source source = Source.valueOf(row[3]);
                if (source == Source.BUNDLED) throw new IllegalArgumentException();
                Soul soul = new Soul(row[0], row[1], Optional.of(Pos.parse(row[2])), source);
                // Where a player stood is no second place beside the soul itself, now that we have a list.
                if (!soul.name().isEmpty() || book.beside(soul.pos().get()).isEmpty()) saved.add(soul);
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
                if (book.ambiguous(soul.zone(), soul.name())) continue;
                book.checked.add(book.merge(soul).key());
                book.pages.computeIfAbsent(soul.zone(), k -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER))
                        .put(soul.name(), row[2].equals("1"));
            }
            for (String line : labels.getOrDefault("found", "").lines().toList()) {
                String[] row = line.split("\\|", -1);
                if (row.length > 2 || row[row.length - 1].isBlank()) throw new IllegalArgumentException();
                if (row.length == 2) book.names.add(Soul.key(row[0], row[1]));
                else book.foundByName(SoulCatalog.clean(line));
            }
            decode(labels.getOrDefault("pending", ""), book.pending);
            decode(labels.getOrDefault("found_at", ""), book.positions);
            for (Pos stood : List.copyOf(book.positions)) {
                if (book.entries.stream().anyMatch(s -> s.pos().filter(stood::equals).isPresent())) continue;
                book.beside(stood).ifPresent(soul -> {
                    book.names.add(soul.key());
                    book.positions.remove(stood);
                    book.pending.remove(stood);
                });
            }
            // A different profile may have supplied the name since this profile last played.
            for (Soul soul : book.entries) {
                if (!soul.name().isEmpty() && soul.pos().filter(book.positions::remove).isPresent()) {
                    book.names.add(soul.key());
                    book.pending.remove(soul.pos().get());
                }
            }
            return book;
        } catch (IllegalArgumentException ignored) {
            return restore(bundled, global, Map.of());
        }
    }

    /** The soul found from a place no list had then: the closest named one in reach, first one not found yet. */
    private Optional<Soul> beside(Pos stood) {
        return entries.stream().filter(s -> !s.name().isEmpty() && s.pos().isPresent()
                        && s.distance(stood.center()) <= MATCH_BLOCKS)
                .min(Comparator.comparing(this::done).thenComparingDouble(s -> s.distance(stood.center())));
    }

    /** Saves from before December 2026 have the name alone. The saved Guide pages say which one it was. */
    private void foundByName(String name) {
        List<Soul> same = namesakes(name);
        for (Soul soul : same) {
            if (same.size() == 1 || pages.getOrDefault(soul.zone(), Map.of()).getOrDefault(soul.name(), false))
                names.add(soul.key());
        }
    }

    private static void decode(String text, Set<Pos> target) {
        if (!text.isEmpty()) for (String pos : text.split(";", -1)) target.add(Pos.parse(pos));
    }
}
