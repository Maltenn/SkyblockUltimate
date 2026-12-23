package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** Page snapshots in the active profile's tracker. Page zero holds only provisional completions. */
final class CroesusPages {
    static final int LIMIT = 60;
    private static final long LIFETIME = 72 * 3600;
    private final Tracker tracker;

    CroesusPages(Tracker tracker) {
        this.tracker = tracker;
    }

    private record Entry(String key, long expires, boolean unopened) {}

    private List<Entry> read(int page, long now) {
        List<Entry> entries = new ArrayList<>();
        String snapshot = tracker.label("page_" + page).orElse("");
        if (snapshot.isEmpty()) return entries;
        // First field is the page observation time, then one record per recognised icon.
        String[] fields = snapshot.split(";");
        for (int i = 1; i < fields.length; i++) {
            String[] parts = fields[i].split(":");
            if (parts.length != 3) continue;
            try {
                long expiry = Long.parseLong(parts[1]);
                if (expiry > now) entries.add(new Entry(parts[0], expiry, parts[2].equals("1")));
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
        tracker.setLabel("page_" + page, entries.isEmpty() ? "" : snapshot.toString());
    }

    void finished(long now) {
        List<Entry> estimates = read(0, now);
        if (estimates.size() == LIMIT) estimates.removeFirst();
        estimates.add(new Entry("run", now + LIFETIME, true));
        save(0, now, estimates);
    }

    void observe(Menu menu, long now, Map<Integer, CroesusLore.Run> runs) {
        String page = menu.titleDetail().orElse("1/1");
        if (!CluePatterns.PAGE.compiled().matcher(page).matches()) return;
        int current = page.charAt(0) - '0';
        int last = page.charAt(2) - '0';
        if (current > last) return;
        List<Entry> previous = read(current, now);
        List<Entry> entries = new ArrayList<>();
        for (MenuItem item : menu.items()) {
            int slot = item.slot();
            if (slot < 10 || slot > 43 || slot % 9 == 0 || slot % 9 == 8) continue;
            CroesusLore.run(item.name(), item.lore()).ifPresent(run -> {
                if (menu.type().equals("croesus") && CroesusLore.CATACOMBS.compiled().matcher(item.name()).matches()) {
                    runs.put(slot, run);
                }
                // No stable run id. Keep a matching slot's deadline through redraws and claims.
                String key = slot + run.label();
                long expires = run.seconds() >= 0 ? now + run.seconds()
                        : previous.stream().filter(e -> e.key.equals(key)).mapToLong(Entry::expires)
                                .findFirst().orElse(now + LIFETIME);
                entries.add(new Entry(key, expires, run.status() == CroesusLore.Status.UNOPENED));
            });
        }
        if (entries.isEmpty() && menu.item("No Treasures!").isEmpty()) return;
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
