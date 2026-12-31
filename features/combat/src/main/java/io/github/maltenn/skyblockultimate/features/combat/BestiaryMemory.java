package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.OptionalLong;

final class BestiaryMemory {
    private final Tracker tracker;
    /** How much older than the last look the saved time may be. It only tells after how many days a count is old. */
    static final long SAVED_WITHIN = 3_600_000;

    private final Map<String, Family> entries = new LinkedHashMap<>();
    private final Map<String, Family> saved = new HashMap<>();
    private OptionalInt milestone;
    private OptionalInt tiers;

    BestiaryMemory(Tracker tracker) {
        this.tracker = tracker;
        reload();
    }

    void reload() {
        entries.clear();
        saved.clear();
        milestone = BestiaryNumber.tier(tracker.label("milestone").orElse(""));
        tiers = BestiaryNumber.tier(tracker.label("tiers").orElse(""));
        for (String key : tracker.label("index").orElse("").split(";")) {
            if (!key.matches("[a-z0-9_]+")) continue;
            tracker.label("family." + key).ifPresent(label -> {
                try {
                    Family family = decode(key, label);
                    entries.put(key, family);
                    saved.put(key, family);
                } catch (IllegalArgumentException ignored) {
                    tracker.removeLabel("family." + key);
                }
            });
        }
    }

    OptionalInt milestone() {
        return milestone;
    }

    void milestone(int value) {
        milestone = OptionalInt.of(value);
        tracker.setLabel("milestone", Integer.toString(value));
    }

    /** All tiers unlocked, as the menu last said it. */
    OptionalInt tiers() {
        return tiers;
    }

    void tiers(int value) {
        tiers = OptionalInt.of(value);
        tracker.setLabel("tiers", Integer.toString(value));
    }

    Collection<Family> all() {
        return entries.values();
    }

    Family get(String key) {
        return entries.get(key);
    }

    Family tab(BestiaryTab.TabFamily line, long now) {
        return merge(new Family(line.key(), line.name(), "", OptionalInt.of(line.tier()), line.kills(),
                line.exact(), line.next(), OptionalLong.empty(), OptionalInt.empty(), OptionalLong.empty(),
                line.complete(), false, now), false);
    }

    Family merge(Family f, boolean menu) {
        Family old = get(f.key());
        if (old != null) {
            boolean correction = menu && f.exact() && f.kills() >= 0;
            if (old.readAt() > f.readAt() || !correction && (f.tier().orElse(old.tier().orElse(0))
                    < old.tier().orElse(0) || f.kills() >= 0 && f.kills() < old.kills()
                    || old.complete() && !f.complete() || f.locked() && !old.locked())) return old;
            boolean same = old.tier().equals(f.tier());
            long kills = f.kills() < 0 ? old.kills() : f.kills();
            var max = f.maxAt().isPresent() ? f.maxAt() : old.maxAt();
            var next = f.nextAt().isEmpty() && same ? old.nextAt() : f.nextAt();
            boolean inherited = f.kills() < 0 || max.isPresent() && f.maxAt().isEmpty()
                    || next.isPresent() && f.nextAt().isEmpty();
            f = new Family(f.key(), f.name(), f.area().isEmpty() ? old.area() : f.area(),
                    f.tier().isEmpty() ? old.tier() : f.tier(), kills, f.exact() && (!inherited || old.exact()),
                    next, max, f.cap().isPresent() ? f.cap() : old.cap(),
                    f.magicFind().isPresent() ? f.magicFind() : same ? old.magicFind() : OptionalLong.empty(),
                    f.complete() || max.isPresent() && kills >= max.getAsLong(), f.locked(), f.readAt());
        }
        if (!f.equals(old)) {
            entries.put(f.key(), f);
            save(f);
            if (old == null) tracker.setLabel("index", String.join(";", entries.keySet()));
        }
        return f;
    }

    /** Every look at a page reads all its mobs again. Writes one down only when more than the time changed. */
    private void save(Family f) {
        Family before = saved.get(f.key());
        if (before != null && f.readAt() >= before.readAt() && f.readAt() - before.readAt() < SAVED_WITHIN
                && before.kills() == f.kills() && before.readAt(f.readAt()).equals(f)) return;
        saved.put(f.key(), f);
        tracker.setLabel("family." + f.key(), encode(f));
    }

    static String encode(Family f) {
        return "1;" + f.readAt() + ";" + f.tier().orElse(-1) + ";" + f.kills() + ";" + f.exact()
                + ";" + f.nextAt().orElse(-1) + ";" + f.maxAt().orElse(-1) + ";" + f.cap().orElse(-1)
                + ";" + f.magicFind().orElse(-1) + ";" + f.complete() + ";" + f.locked()
                + ";" + f.area().replace(';', ' ') + ";" + f.name();
    }

    static Family decode(String key, String label) {
        String[] a = label.split(";", 13);
        if (a.length != 13 || !a[0].equals("1") || !Family.key(a[12]).equals(key)
                // Goals of the SkyBlock Guide, taken for families until 2026-12-30.
                || a[12].startsWith("✖") || a[12].startsWith("✔")
                || label.lines().count() != 1) throw new IllegalArgumentException();
        for (int i : new int[]{4, 9, 10}) {
            if (!a[i].equals("true") && !a[i].equals("false")) throw new IllegalArgumentException();
        }
        return new Family(key, a[12], a[11], tier(a[2]), amount(a[3]).orElse(-1), Boolean.parseBoolean(a[4]),
                amount(a[5]), amount(a[6]), tier(a[7]), amount(a[8]), Boolean.parseBoolean(a[9]),
                Boolean.parseBoolean(a[10]), Long.parseLong(a[1]));
    }

    private static OptionalLong amount(String s) {
        if (s.equals("-1")) return OptionalLong.empty();
        long n = Long.parseLong(s);
        if (n < 0) throw new IllegalArgumentException();
        return OptionalLong.of(n);
    }

    private static OptionalInt tier(String s) {
        if (s.equals("-1")) return OptionalInt.empty();
        return OptionalInt.of(BestiaryNumber.tier(s).orElseThrow(IllegalArgumentException::new));
    }
}
