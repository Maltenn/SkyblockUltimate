package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The last sounds that played near the player, one entry per id. */
final class HeardSounds {
    static final int MOST = 40;
    static final int PITCHES = 4;
    /** Older than this is no longer "just heard". */
    static final long FORGET = 600_000;

    /** @param pitches the last different ones, newest first */
    record Heard(String id, int count, List<Double> pitches, String island, long at) {}

    private static final class Entry {
        private final Deque<Float> pitches = new ArrayDeque<>();
        private int count;
        private String island = "";
        private long at;
    }

    // Least recently heard first.
    private final Map<String, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);

    /** Runs for every sound of the game. */
    void hear(SoundHeard sound, String island) {
        Entry entry = entries.get(sound.id());
        if (entry == null || sound.atMillis() - entry.at > FORGET) {
            entry = new Entry();
            entries.put(sound.id(), entry);
            if (entries.size() > MOST) entries.remove(entries.keySet().iterator().next());
        }
        entry.count++;
        entry.at = sound.atMillis();
        entry.island = island;
        Float pitch = sound.pitch();
        if (pitch.equals(entry.pitches.peekFirst())) return;
        entry.pitches.remove(pitch);
        entry.pitches.addFirst(pitch);
        if (entry.pitches.size() > PITCHES) entry.pitches.removeLast();
    }

    /** Newest first. */
    List<Heard> recent(long now) {
        var list = new ArrayList<Heard>();
        entries.forEach((id, e) -> {
            if (now - e.at <= FORGET) {
                list.addFirst(new Heard(id, e.count, e.pitches.stream().map(Float::doubleValue).toList(), e.island, e.at));
            }
        });
        return list;
    }
}
