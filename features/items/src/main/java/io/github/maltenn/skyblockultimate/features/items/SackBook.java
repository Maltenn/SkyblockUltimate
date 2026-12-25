package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Function;

final class SackBook {
    /** Whether Sack contents is on and saves every count. */
    static final Setting<Boolean> SAVED = Setting.toggle("items.sack_contents.enabled", true);

    enum Certainty { EXACT, TRACKED, LOWER_BOUND, DOUBT }
    record Sack(String name, long readMillis) {
        static final long UNREAD = -1;

        boolean read() {
            return readMillis != UNREAD;
        }
    }
    record Entry(String key, String name, Optional<String> id, String slug, long amount, OptionalLong capacity,
                 boolean approx, Certainty certainty, long changedMillis) {
        double fill() {
            return capacity.isPresent() ? (double) amount / capacity.getAsLong() : -1;
        }
    }
    /** {@code before} holds the count a summary started from where that is not the last count shown. */
    record Changes(Set<String> changed, Set<String> crossed, Map<String, Long> before) {
        Changes() {
            this(new LinkedHashSet<>(), new LinkedHashSet<>(), new HashMap<>());
        }
    }
    /** A menu reading that differed from what was known, until the next summary explains it. */
    private record Read(long millis, long from, long to, boolean known) {}
    record Totals(long count, long kinds, double value, long unpriced, long full, long nearFull, double fill) {}
    record Group(String slug, Sack sack, Totals totals, long ageMillis) {}

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Map<String, String> names = new HashMap<>();
    private final Map<String, Sack> sacks = new LinkedHashMap<>();
    private final Map<String, String> aliases = new HashMap<>();
    private final Map<String, List<Read>> reads = new HashMap<>();
    private final Map<String, Map<Integer, Set<String>>> pages = new HashMap<>();
    long lastUnaccountedMillis;
    long unaccounted;

    Map<String, Sack> index() {
        return Map.copyOf(sacks);
    }

    Map<String, List<Entry>> bySack() {
        Map<String, List<Entry>> grouped = new HashMap<>();
        for (Entry e : entries.values()) grouped.computeIfAbsent(e.slug, ignored -> new ArrayList<>()).add(e);
        return grouped;
    }

    Optional<Entry> find(String id) {
        return Optional.ofNullable(entries.get(id));
    }

    Optional<Entry> findName(String name) {
        return find(names.get(name.toLowerCase(Locale.ROOT)));
    }

    String slugFor(String name) {
        String base = SackReading.slug(SackReading.unsized(name));
        if (sacks.containsKey(base)) return base;
        String slug = SackReading.slug(name);
        return sacks.containsKey(slug) ? slug : aliases.getOrDefault(base, slug);
    }

    private void register(String slug, Sack sack) {
        sacks.put(slug, sack);
        aliases.put(SackReading.slug(SackReading.unsized(sack.name())), slug);
    }

    void restore(String slug, Sack sack, List<Entry> saved) {
        register(slug, sack);
        saved.forEach(this::put);
    }

    private void put(Entry entry) {
        Entry old = entries.put(entry.key, entry);
        if (old != null) names.remove(old.name.toLowerCase(Locale.ROOT), old.key);
        names.put(entry.name.toLowerCase(Locale.ROOT), entry.key);
    }

    private void update(Entry previous, Entry next, Changes changes) {
        if (previous != null && !previous.key.equals(next.key)) {
            entries.remove(previous.key);
            changes.changed.add(previous.key);
        }
        put(next);
        if (!next.equals(previous)) changes.changed.add(next.key);
        if (full(next) && (previous == null || !full(previous))) changes.crossed.add(next.key);
    }

    private void read(Entry old, Entry next, boolean doubted, Changes changes) {
        boolean known = old != null && !doubted
                && (old.certainty == Certainty.EXACT || old.certainty == Certainty.TRACKED);
        long from = old == null ? 0 : old.amount;
        if (!known || from != next.amount) {
            reads.computeIfAbsent(next.key, ignored -> new ArrayList<>())
                    .add(new Read(next.changedMillis, from, next.amount, known));
        }
        update(old, next, changes);
    }

    Changes apply(SackReading.Reading reading, long now) {
        String slug = reading.slug();
        // Registering the sack marks it as read just now, which would hide the doubt.
        Set<String> doubted = new HashSet<>();
        for (Entry e : entries.values()) if (inDoubt(e)) doubted.add(e.key);
        register(slug, new Sack(reading.sack(), now));
        Changes changes = new Changes();
        var seen = pages.computeIfAbsent(slug, ignored -> new HashMap<>());
        if (reading.page() == 1) seen.clear();
        Set<String> current = new HashSet<>();
        seen.put(reading.page(), current);
        for (var line : reading.lines()) {
            Entry old = find(line.key()).or(() -> findName(line.name())
                    .filter(e -> e.id.isEmpty() || line.id().isEmpty())).orElse(null);
            var id = line.id().or(() -> old == null ? Optional.empty() : old.id);
            String key = SackReading.key(line.name(), id);
            current.add(key);
            read(old, new Entry(key, line.name(), id, slug, line.amount(), line.capacity(), line.approx(),
                    Certainty.EXACT, now), old != null && doubted.contains(old.key), changes);
        }
        if (reading.page() == reading.pages()) {
            Set<String> present = new HashSet<>();
            seen.values().forEach(present::addAll);
            for (Entry old : entries.values()) {
                if (old.slug.equals(slug) && !present.contains(old.key)) {
                    read(old, new Entry(old.key, old.name, old.id, slug, 0, old.capacity, old.approx,
                            Certainty.EXACT, now), doubted.contains(old.key), changes);
                }
            }
        }
        Set<String> occupied = new HashSet<>();
        for (Entry e : entries.values()) occupied.add(e.slug);
        sacks.entrySet().removeIf(s -> !s.getValue().read() && !occupied.contains(s.getKey()));
        aliases.values().removeIf(alias -> !sacks.containsKey(alias));
        return changes;
    }

    Changes apply(SackMessage message, long now) {
        Changes changes = new Changes();
        Set<String> settled = new HashSet<>();
        for (var row : message.rows()) {
            var id = Optional.of(row.id()).filter(s -> !s.isEmpty());
            Entry old = find(row.id()).or(() -> findName(row.name())
                    .filter(e -> id.isEmpty() || e.id.isEmpty())).orElse(null);
            if (old == null) {
                String name = row.sacks().split(",", 2)[0].strip();
                String slug = name.isEmpty() ? "unknown" : slugFor(name);
                if (!sacks.containsKey(slug)) register(slug, new Sack(name.isEmpty() ? "Unknown" : name, Sack.UNREAD));
                old = new Entry(SackReading.key(row.name(), id), row.name(), id, slug, 0, OptionalLong.empty(),
                        false, Certainty.LOWER_BOUND, now);
            }
            if (settled.contains(old.key)) continue;
            var read = firstRead(old, message, now);
            if (read.isPresent()) {
                Entry next = settle(old, read.get(), row, message, now, changes);
                settled.add(next.key);
                update(old, next, changes);
                continue;
            }
            long amount = old.amount + row.delta();
            Certainty certainty = switch (old.certainty) {
                case EXACT, TRACKED -> Certainty.TRACKED;
                default -> old.certainty;
            };
            if (amount < 0) certainty = Certainty.DOUBT;
            var resolved = id.isPresent() ? id : old.id;
            update(old, new Entry(SackReading.key(old.name, resolved), old.name, resolved, old.slug,
                    Math.max(0, amount), old.capacity, old.approx, certainty, now), changes);
        }
        long missing = message.rows().isEmpty() ? message.added() + message.removed()
                : message.moreAdded() + message.moreRemoved();
        if (missing > 0) {
            unaccounted += missing;
            lastUnaccountedMillis = now;
        }
        reads.clear();
        return changes;
    }

    /**
     * The summary reaches the client later than its seconds say. VERIFIED (live recording 2026-12-17): a stack
     * taken out of the open Foraging Sack was on the menu 118 ticks before "[Sacks] -64 items. (Last 5s.)".
     */
    static final long LATE_MILLIS = 2_000;

    /** The first menu reading inside the seconds this summary reports: it can hold part of them. */
    private Optional<Read> firstRead(Entry entry, SackMessage message, long now) {
        return reads.getOrDefault(entry.key, List.of()).stream()
                .filter(r -> r.millis >= now - (message.seconds() > 0 ? message.seconds() * 1000 + LATE_MILLIS : 0))
                .findFirst();
    }

    /**
     * Counts from before the first reading, not from the last one. When that count is unknown, the
     * reading is the fact and the rest of the summary only says how far it can be off.
     */
    private Entry settle(Entry old, Read first, SackMessage.Row row, SackMessage message, long now, Changes changes) {
        long plus = 0;
        long minus = 0;
        for (var other : message.rows()) {
            if (!other.name().equalsIgnoreCase(row.name())) continue;
            if (other.delta() > 0) plus += other.delta();
            else minus -= other.delta();
        }
        long start = first.known ? first.from : first.to;
        long seen = old.amount - start;
        boolean plausible = seen >= -minus && seen <= plus && start + plus - minus >= 0;
        boolean settled = plausible && (first.known || seen == plus - minus);
        long amount = settled ? start + plus - minus : old.amount;
        var id = Optional.of(row.id()).filter(s -> !s.isEmpty()).or(() -> old.id);
        String key = SackReading.key(old.name, id);
        changes.before.put(key, amount - (plus - minus));
        return new Entry(key, old.name, id, old.slug, amount, old.capacity, old.approx,
                settled ? Certainty.TRACKED : minus > 0 ? Certainty.DOUBT : Certainty.LOWER_BOUND, now);
    }

    boolean inDoubt(Entry entry) {
        return entry.certainty == Certainty.DOUBT
                || (lastUnaccountedMillis > 0 && sacks.get(entry.slug).readMillis < lastUnaccountedMillis);
    }

    long ageMillis(String slug, long now) {
        Sack sack = sacks.get(slug);
        return sack.read() ? Math.max(0, now - sack.readMillis) : 0;
    }

    static boolean full(Entry entry) {
        return entry.capacity.isPresent() && entry.amount >= entry.capacity.getAsLong();
    }

    /** Price once per held kind, shared between the views and the rule values. */
    Map<String, Double> prices(Function<String, OptionalDouble> price) {
        Map<String, Double> result = new HashMap<>();
        for (Entry e : entries.values()) {
            if (e.id.isPresent()) price.apply(e.id.get()).ifPresent(coins -> result.put(e.key, e.amount * coins));
        }
        return result;
    }

    List<Entry> entries(String filter, String sort, Map<String, Double> price) {
        SackFilter query = new SackFilter(filter);
        Comparator<Entry> name = Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER);
        Comparator<Entry> order = switch (sort) {
            case "name" -> name;
            case "amount" -> Comparator.comparingLong(Entry::amount).reversed();
            case "fill" -> Comparator.comparingDouble(Entry::fill).reversed();
            default -> Comparator.<Entry>comparingDouble(e -> price.getOrDefault(e.key, -1.0)).reversed();
        };
        return entries.values().stream().filter(e -> query.matches(e, price.getOrDefault(e.key, Double.NaN)))
                .sorted(order.thenComparing(name)).toList();
    }

    Totals totals(Map<String, Double> price, long near) {
        return totals(entries.values(), price, near);
    }

    static Totals totals(Collection<Entry> items, Map<String, Double> price, long near) {
        long count = 0, kinds = 0, unpriced = 0, full = 0, close = 0;
        double value = 0, stored = 0, capacity = 0;
        for (Entry e : items) {
            if (e.capacity.isPresent()) {
                stored += e.amount;
                capacity += e.capacity.getAsLong();
                if (full(e)) full++;
                else if (e.fill() * 100 >= near) close++;
            }
            if (e.amount == 0) continue;
            count += e.amount;
            kinds++;
            if (price.containsKey(e.key)) value += price.get(e.key);
            else unpriced++;
        }
        return new Totals(count, kinds, value, unpriced, full, close, capacity == 0 ? -1 : stored / capacity);
    }

    List<Group> sacks(Map<String, Double> price, long near, long now) {
        var grouped = bySack();
        return sacks.entrySet().stream().map(s -> new Group(s.getKey(), s.getValue(),
                        totals(grouped.getOrDefault(s.getKey(), List.of()), price, near), ageMillis(s.getKey(), now)))
                .sorted(Comparator.<Group>comparingDouble(g -> g.totals.value).reversed()
                        .thenComparing(Group::slug)).toList();
    }
}
