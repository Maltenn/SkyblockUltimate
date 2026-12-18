package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.*;
import static io.github.maltenn.skyblockultimate.features.everyday.ServerAge.Reading;

final class ServerBook {
    record Key(String island, String id) {}
    record Entry(long left, long stay, long visits, Reading reading) {
        long away(long now) {
            return Math.max(0, now - left);
        }

        Entry count(long count) {
            return new Entry(left, stay, count, reading);
        }

        Entry merge(Entry other) {
            return (left >= other.left ? this : other).count(Math.max(visits, other.visits));
        }
    }

    private final Map<Key, Entry> entries = new LinkedHashMap<>();

    Entry get(Key key) {
        return entries.get(key);
    }

    void put(Key key, Entry entry) {
        entries.remove(key);
        entries.put(key, entry);
        if (entries.size() > 200) entries.remove(recent().getLast().getKey());
    }

    List<Map.Entry<Key, Entry>> recent() {
        return entries.entrySet().stream()
                .sorted(Map.Entry.<Key, Entry>comparingByValue(Comparator.comparingLong(Entry::left)).reversed())
                .toList();
    }

    void prune(long now) {
        entries.values().removeIf(e -> e.away(now) > 86_400_000 || e.left > now + 60_000);
    }

    void merge(ServerBook other) {
        other.entries.forEach((key, entry) -> put(key, entries.containsKey(key)
                ? get(key).merge(entry) : entry));
    }

    String save() {
        var out = new StringBuilder();
        entries.forEach((key, e) -> {
            out.append(key.island).append(',').append(key.id).append(',').append(e.left)
                    .append(',').append(e.stay).append(',').append(e.visits);
            if (e.reading != null) out.append(',').append(e.reading.ticks()).append(',').append(e.reading.millis());
            out.append('\n');
        });
        return out.toString();
    }

    static ServerBook load(String label, long now) {
        var book = new ServerBook();
        for (String line : label.split("\n")) {
            String[] parts = line.split(",", -1);
            if (parts.length != 5 && parts.length != 7) continue;
            if (ServerPlaces.skip(parts[0]) || parts[1].isBlank()) continue;
            try {
                long left = Long.parseLong(parts[2]);
                long stay = Long.parseLong(parts[3]);
                long count = Long.parseLong(parts[4]);
                if (left < 0 || left > now + 60_000 || now - left > 86_400_000
                        || stay < 0 || count < 1 || count == Long.MAX_VALUE) continue;
                Reading reading = null;
                if (parts.length == 7) {
                    reading = new Reading(Long.parseLong(parts[5]), Long.parseLong(parts[6]));
                    if (reading.ticks() < 0 || reading.millis() < 0 || reading.millis() > now + 60_000) continue;
                }
                book.put(new Key(parts[0], parts[1]), new Entry(left, stay, count, reading));
            } catch (NumberFormatException ignored) {
                // Keep the remaining rows if one was damaged.
            }
        }
        return book;
    }
}
