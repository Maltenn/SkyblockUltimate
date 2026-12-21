package io.github.maltenn.skyblockultimate.features.world;

import java.util.*;
import java.util.function.Function;

/** One lobby. Keep first sightings even after a departure so a return cannot start another burst. */
final class DianaLobbyWatch {
    static final int LIMIT = 200;
    record Rules(long threshold, long window, long cooldown) {}
    record Snapshot(int players, int party, int strangers, List<String> recent, long seconds, boolean fire) {}

    private static final class Player {
        final String name;
        final long first;
        String uuid;
        boolean eligible;
        boolean counted;

        Player(String name, long first, boolean eligible) {
            this.name = name;
            this.first = first;
            this.eligible = eligible;
        }
    }

    private final Map<String, Player> seen = new LinkedHashMap<>();
    private Set<String> here = Set.of();
    private boolean confirmDrop;
    private long baselineUntil;
    private long latest = Long.MIN_VALUE;
    private long lastAlert = Long.MIN_VALUE;
    private boolean quiet = true;
    private long next = Long.MAX_VALUE;

    boolean due(long now) {
        return confirmDrop || now >= next;
    }

    // A null read means only time, settings or the roster changed.
    Snapshot update(long now, Collection<String> read, String self, Set<String> party,
                    Function<String, Optional<String>> lookup, Rules rules) {
        boolean backward = now < latest;
        latest = Math.max(latest, now);
        now = latest;
        if (read != null) accept(read, now);
        next = Long.MAX_VALUE;
        int members = 0;
        int strangers = 0;
        int previous = 0;
        long oldest = 0;
        long newest = 0;
        var recent = new ArrayList<String>();
        for (var entry : seen.entrySet()) {
            Player p = entry.getValue();
            boolean present = here.contains(entry.getKey());
            long expiry = p.first + rules.window * 1000 + 1;
            boolean inWindow = p.eligible && now < expiry;
            if (!present && !inWindow) continue;
            boolean me = p.name.equalsIgnoreCase(self);
            if (!me && party != null && p.uuid == null) p.uuid = lookup.apply(p.name).orElse(null);
            boolean member = party != null && p.uuid != null && party.contains(p.uuid);
            if (me || member) {
                p.eligible = false;
                if (present && party != null && !party.isEmpty()) members++;
                continue;
            }
            if (inWindow && party != null && p.uuid == null && now < p.first + 3000) {
                next = now; // Retry even when the tab instance has not changed.
                continue;
            }
            if (present) strangers++;
            if (!inWindow) continue;
            if (p.counted) previous++;
            p.counted = true;
            if (recent.isEmpty()) oldest = p.first;
            newest = p.first;
            recent.add(p.name);
            next = Math.min(next, expiry);
        }
        // Account for expirations before adding this read's arrivals.
        if (previous * 2 < rules.threshold) quiet = true;
        boolean fire = !backward && recent.size() > previous && recent.size() >= rules.threshold
                && quiet && (lastAlert == Long.MIN_VALUE || now - lastAlert >= rules.cooldown * 1000);
        if (fire) {
            lastAlert = now;
            quiet = false;
        }
        return new Snapshot(here.size(), members, strangers, List.copyOf(recent.reversed()),
                (newest - oldest) / 1000, fire);
    }

    private void accept(Collection<String> read, long now) {
        var names = new LinkedHashMap<String, String>();
        for (String name : read) {
            names.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
            if (names.size() == LIMIT) break;
        }
        if (names.isEmpty()) return;
        if (!confirmDrop && names.size() * 2 < here.size()) {
            confirmDrop = true;
            return;
        }
        confirmDrop = false;
        if (seen.isEmpty()) baselineUntil = now + 5000;
        var current = new HashSet<String>();
        for (var entry : names.entrySet()) {
            String key = entry.getKey();
            if (!seen.containsKey(key)) {
                if (seen.size() == LIMIT) continue;
                seen.put(key, new Player(entry.getValue(), now, now >= baselineUntil));
            }
            current.add(key);
        }
        here = current;
    }
}
