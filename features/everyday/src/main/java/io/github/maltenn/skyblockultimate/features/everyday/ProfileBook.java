package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import java.util.TreeMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;

/** Times are supplied by the feature's InstantSource in milliseconds. */
final class ProfileBook {
    private record Seen(ProfileMode mode, long seenAt) {}

    private record Player(String name, String key, ProfileMode mode) {}

    private final TextMemo<Player> names = new TextMemo<>(ProfileBook::parse);
    private final LongSupplier minutes;
    private final Map<String, ProfileMode> lobby = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final LinkedHashMap<String, Seen> remembered = new LinkedHashMap<>();

    ProfileBook(LongSupplier minutes) {
        this.minutes = minutes;
    }

    private static Player parse(String player) {
        var match = ProfileIconPatterns.PLAYER.compiled().matcher(player);
        if (!match.matches()) return null;
        String name = match.group("name");
        String key = name.toLowerCase(Locale.ROOT);
        String icon = match.group("icon");
        if (icon == null) return new Player(name, key, null);
        for (var mode : ProfileMode.values()) {
            if (mode.icon.equals(icon)) return new Player(name, key, mode);
        }
        return null;
    }

    void update(List<String> players, long now) {
        lobby.clear();
        names.begin(ProfileIconPatterns.PLAYER.compiled());
        for (String line : players) {
            var player = names.get(line);
            if (player == null) continue;
            if (player.mode == null) {
                remembered.remove(player.key);
                continue;
            }
            // Even a repeated row refreshes the last-seen time.
            lobby.put(player.name, player.mode);
            remembered.putLast(player.key, new Seen(player.mode, now));
            if (remembered.size() > 1000) remembered.pollFirstEntry();
        }
    }

    Map<String, ProfileMode> lobby() {
        return Map.copyOf(lobby);
    }

    long count(ProfileMode mode) {
        long total = 0;
        for (var value : lobby.values()) if (mode == value) total++;
        return total;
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
        names.clear();
    }
}
