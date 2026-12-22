package io.github.maltenn.skyblockultimate.features.world;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class VerminBook {
    enum Kind {
        SILVERFISH("Silverfish", "Silverfishes", "vacuumed_silverfish"),
        SPIDER("Spider", "Spiders", "vacuumed_spider"),
        FLY("Fly", "Flies", "vacuumed_mosquito");

        final String display;
        final String plural;
        final String field;

        Kind(String display, String plural, String field) {
            this.display = display;
            this.plural = plural;
            this.field = field;
        }

        String label() {
            return "lifetime." + name().toLowerCase(Locale.ROOT);
        }

        static Optional<Kind> parse(String word) {
            for (Kind kind : values())
                if (kind.display.equalsIgnoreCase(word) || kind.plural.equalsIgnoreCase(word))
                    return Optional.of(kind);
            return Optional.empty();
        }
    }

    private static final class Counts {
        long lifetime;
        long session;
        long sinceSnapshot;
        long pending = -1;
        long bin;
    }

    private final EnumMap<Kind, Counts> counts = new EnumMap<>(Kind.class);
    private final ArrayDeque<Long> times = new ArrayDeque<>();
    private long unknownKinds;
    private boolean binRead;
    private long goal;

    VerminBook() {
        for (Kind kind : Kind.values()) counts.put(kind, new Counts());
    }

    void restore(Kind kind, String label) {
        try {
            long value = Long.parseLong(label);
            if (value >= 0 && value <= Integer.MAX_VALUE) counts.get(kind).lifetime = value;
        } catch (NumberFormatException ignored) {
            // Keep the other kinds even if a label is damaged.
        }
    }

    void forget() {
        counts.values().forEach(c -> c.session = c.bin = 0);
        times.clear();
        binRead = false;
        unknownKinds = 0;
    }

    void kill(Kind kind, long now) {
        Counts c = counts.get(kind);
        c.lifetime++;
        c.session++;
        c.sinceSnapshot++;
        prune(now);
        times.addLast(now);
    }

    void snapshot(Kind kind, long value) {
        if (value < 0 || value > Integer.MAX_VALUE) return;
        Counts c = counts.get(kind);
        if (value < c.lifetime - c.sinceSnapshot && value != c.pending) {
            c.pending = value;
            return;
        }
        c.lifetime = value;
        c.sinceSnapshot = 0;
        c.pending = -1;
    }

    void bin(Map<String, Long> lines, boolean populated) {
        if (!populated && lines.isEmpty()) return;
        binRead = true;
        counts.values().forEach(c -> c.bin = 0);
        lines.forEach((word, value) -> Kind.parse(word).ifPresentOrElse(
                kind -> counts.get(kind).bin = value, () -> unknownKinds++));
    }

    boolean binRead() { return binRead; }
    long unknownKinds() { return unknownKinds; }
    long lifetime(Kind kind) { return counts.get(kind).lifetime; }
    long session(Kind kind) { return counts.get(kind).session; }
    long inBin(Kind kind) { return counts.get(kind).bin; }
    long total() { return counts.values().stream().mapToLong(c -> c.lifetime).sum(); }
    long session() { return counts.values().stream().mapToLong(c -> c.session).sum(); }
    long binTotal() { return counts.values().stream().mapToLong(c -> c.bin).sum(); }
    void goal(long target) { goal = target; }
    long goal() { return goal; }
    long left(Kind kind) { return Math.max(0, goal - lifetime(kind)); }
    long leftTotal() { return Math.max(0, goal - total()); }

    private void prune(long now) {
        while (!times.isEmpty() && times.getFirst() <= now - 3_600_000) times.removeFirst();
    }

    record Recent(long kills, long perHour, long nextExpiry) {
        long etaSeconds(long left) {
            return left == 0 ? 0 : perHour == 0 ? -1 : (long) Math.ceil(left * 3600.0 / perHour);
        }
    }

    Recent recent(long now, long minutes) {
        prune(now);
        long first = 0;
        long n = 0;
        for (long time : times) {
            if (time <= now - minutes * 60_000) continue;
            if (n++ == 0) first = time;
        }
        // Measure completed intervals from the first kill, including subsequent idle time.
        long rate = n < 3 || first >= now ? 0 : Math.round((n - 1) * 3_600_000.0 / (now - first));
        return new Recent(n, rate, first + minutes * 60_000);
    }
}
