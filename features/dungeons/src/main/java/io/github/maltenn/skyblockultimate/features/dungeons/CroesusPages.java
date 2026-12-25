package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.regex.Pattern;

/** Page snapshots in the active profile's tracker. Page zero holds only provisional completions. */
final class CroesusPages {
    static final int LIMIT = 60;
    private static final long LIFETIME = 72 * 3600;
    private final Tracker tracker;

    /** A slot's icon as last read. The page comes back whole for every repaint. */
    private record Icon(String name, List<String> lore, Optional<CroesusLore.Run> run) {}
    private final Map<Integer, Icon> icons = new HashMap<>();
    private List<Pattern> basis = List.of();

    /** A saved page and what it says. Nobody changes the list. */
    private record Saved(String snapshot, List<Entry> entries) {}
    private final Map<Integer, Saved> saved = new HashMap<>();

    CroesusPages(Tracker tracker) {
        this.tracker = tracker;
    }

    private record Entry(String key, long expires, boolean unopened) {}

    private List<Entry> read(int page, long now) {
        String snapshot = tracker.label("page_" + page).orElse("");
        Saved known = saved.get(page);
        if (known == null || !known.snapshot.equals(snapshot)) {
            known = new Saved(snapshot, parse(snapshot));
            saved.put(page, known);
        }
        List<Entry> entries = new ArrayList<>(known.entries.size());
        for (Entry entry : known.entries) {
            if (entry.expires > now) entries.add(entry);
        }
        return entries;
    }

    private static List<Entry> parse(String snapshot) {
        List<Entry> entries = new ArrayList<>();
        if (snapshot.isEmpty()) return entries;
        // First field is the page observation time, then one record per recognised icon.
        String[] fields = snapshot.split(";");
        for (int i = 1; i < fields.length; i++) {
            String[] parts = fields[i].split(":");
            if (parts.length != 3) continue;
            try {
                entries.add(new Entry(parts[0], Long.parseLong(parts[1]), parts[2].equals("1")));
            } catch (NumberFormatException ignored) {
                // A damaged entry must not hide the other runs.
            }
        }
        return entries;
    }

    private void save(int page, long now, List<Entry> entries) {
        StringJoiner snapshot = new StringJoiner(";");
        snapshot.add(Long.toString(now));
        for (Entry entry : entries) {
            snapshot.add(entry.key + ":" + entry.expires + ":" + (entry.unopened ? 1 : 0));
        }
        String text = entries.isEmpty() ? "" : snapshot.toString();
        tracker.setLabel("page_" + page, text);
        // Reading it back would give the same entries.
        saved.put(page, new Saved(text, List.copyOf(entries)));
    }

    void finished(long now) {
        List<Entry> estimates = read(0, now);
        if (estimates.size() == LIMIT) estimates.removeFirst();
        estimates.add(new Entry("run", now + LIFETIME, true));
        save(0, now, estimates);
    }

    private Optional<CroesusLore.Run> icon(MenuItem item, CroesusLore.Reader reader) {
        Icon known = icons.get(item.slot());
        if (known == null || !known.name.equals(item.name()) || !known.lore.equals(item.lore())) {
            known = new Icon(item.name(), item.lore(), reader.run(item.name(), item.lore()));
            icons.put(item.slot(), known);
        }
        return known.run;
    }

    private static long deadline(List<Entry> previous, String key, long fallback) {
        for (Entry entry : previous) {
            if (entry.key.equals(key)) return entry.expires;
        }
        return fallback;
    }

    void observe(Menu menu, long now, Map<Integer, CroesusLore.Run> runs) {
        String page = menu.titleDetail().orElse("1/1");
        if (!CluePatterns.PAGE.compiled().matcher(page).matches()) return;
        int current = page.charAt(0) - '0';
        int last = page.charAt(2) - '0';
        if (current > last) return;
        List<Entry> previous = read(current, now);
        List<Entry> entries = new ArrayList<>();
        var live = CroesusLore.expressions();
        if (!live.equals(basis)) icons.clear();
        basis = live;
        var reader = new CroesusLore.Reader();
        for (MenuItem item : menu.items()) {
            int slot = item.slot();
            if (slot < 10 || slot > 43 || slot % 9 == 0 || slot % 9 == 8) continue;
            icon(item, reader).ifPresent(run -> {
                if (menu.type().equals("croesus") && CroesusLore.CATACOMBS.compiled().matcher(item.name()).matches()) {
                    runs.put(slot, run);
                }
                // No stable run id. Keep a matching slot's deadline through redraws and claims.
                String key = slot + run.label();
                long expires = run.seconds() >= 0 ? now + run.seconds() : deadline(previous, key, now + LIFETIME);
                entries.add(new Entry(key, expires, run.status() == CroesusLore.Status.UNOPENED));
            });
        }
        if (entries.isEmpty() && menu.items().stream().noneMatch(item -> CroesusLore.EMPTY.compiled().matcher(item.name()).matches())) return;
        save(0, now, List.of());
        save(current, now, entries);
        for (int i = last + 1; i <= 3; i++) save(i, now, List.of());
    }

    record Counts(long stored, long unclaimed, long next, long refreshAt) {}

    Counts counts(long now) {
        long stored = 0;
        long unclaimed = 0;
        long next = Long.MAX_VALUE;
        long refreshAt = Long.MAX_VALUE;
        for (int i = 0; i <= 3; i++) {
            for (Entry entry : read(i, now)) {
                stored++;
                refreshAt = Math.min(refreshAt, entry.expires);
                if (entry.unopened) {
                    unclaimed++;
                    next = Math.min(next, entry.expires);
                }
            }
        }
        return new Counts(Math.min(LIMIT, stored), Math.min(LIMIT, unclaimed), next, refreshAt);
    }

    /**
     * Unopened runs that are lost within this time. The next call waits until the runs of the last one are gone or
     * opened, or an evening of runs would bring a line at every visit.
     */
    long expiring(Counts counts, long now, long seconds) {
        if (counts.unclaimed == 0 || counts.next - now > seconds) return 0;
        long told = tracker.label("warned_expiry").map(CroesusPages::parseLong).orElse(0L);
        if (counts.next - told < 3600) return 0;
        long count = 0;
        long last = 0;
        for (int i = 0; i <= 3; i++) {
            for (Entry entry : read(i, now)) {
                if (!entry.unopened || entry.expires - now > seconds) continue;
                count++;
                last = Math.max(last, entry.expires);
            }
        }
        tracker.setLabel("warned_expiry", Long.toString(last));
        return count;
    }

    private static long parseLong(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException damaged) {
            return 0;
        }
    }

    boolean warn(long stored, long threshold, boolean checkpoint) {
        if (stored < threshold) {
            tracker.setLabel("warned", "0");
        } else if (checkpoint && !tracker.label("warned").orElse("").equals("1")) {
            tracker.setLabel("warned", "1");
            return true;
        }
        return false;
    }
}
