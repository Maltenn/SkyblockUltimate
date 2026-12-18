package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.TreeMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;

/** Times are supplied by the feature's InstantSource in milliseconds. */
final class ProfileBook {
    private record Seen(ProfileMode mode, long seenAt) {}

    private final LongSupplier minutes;
    private final Map<String, ProfileMode> lobby = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final LinkedHashMap<String, Seen> remembered = new LinkedHashMap<>();

    ProfileBook(LongSupplier minutes) {
        this.minutes = minutes;
    }

    void update(List<String> players, long now) {
        lobby.clear();
        for (String player : players) {
            var match = ProfileIconPatterns.PLAYER.compiled().matcher(player);
            if (!match.matches()) continue;
            String name = match.group("name");
            String key = name.toLowerCase(Locale.ROOT);
            String icon = match.group("icon");
            if (icon == null) {
                remembered.remove(key);
                continue;
            }
            for (var mode : ProfileMode.values()) {
                if (mode.icon.equals(icon)) {
                    lobby.put(name, mode);
                    remembered.putLast(key, new Seen(mode, now));
                    if (remembered.size() > 1000) remembered.pollFirstEntry();
                }
            }
        }
    }

    Map<String, ProfileMode> lobby() {
        return Map.copyOf(lobby);
    }

    long count(ProfileMode mode) {
        return lobby.values().stream().filter(mode::equals).count();
    }

    ProfileMode mode(String name, long now) {
        var current = lobby.get(name);
        if (current != null) return current;
        var seen = remembered.get(name.toLowerCase(Locale.ROOT));
        if (seen == null) return null;
        long ttl = minutes.getAsLong() * 60_000;
        return ttl > 0 && now - seen.seenAt() < ttl ? seen.mode() : null;
    }

    void clear() {
        lobby.clear();
        remembered.clear();
    }
}
