package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

/** What the Cake Counters on the island show, by the place of the text, so two counters are never compared. */
final class CakeTally {
    private static final int MOST = 64;

    /** @param at the epoch second of the reading */
    private record Count(long number, long at) {}

    /** @param seconds how long ago the older reading was */
    record Gain(long cakes, long souls, long seconds) {}

    private final TreeMap<String, Count> counts = new TreeMap<>();

    static CakeTally load(String text) {
        var tally = new CakeTally();
        for (String entry : text.split(";")) {
            String[] parts = entry.split(" ");
            if (parts.length != 3 || tally.counts.size() >= MOST) continue;
            var number = SavedNumbers.whole(parts[1]);
            var at = SavedNumbers.whole(parts[2]);
            if (number.isPresent() && at.isPresent()) tally.counts.put(parts[0], new Count(number.get(), at.get()));
        }
        return tally;
    }

    String save() {
        var text = new StringBuilder();
        counts.forEach((place, count) -> text.append(text.isEmpty() ? "" : ";").append(place).append(' ')
                .append(count.number).append(' ').append(count.at));
        return text.toString();
    }

    boolean isEmpty() {
        return counts.isEmpty();
    }

    void read(List<NameTag> tags, long now) {
        for (var tag : tags) {
            // A word first: this reads every name in sight.
            if (!tag.text().contains("Cakes") && !tag.text().contains("Souls")) continue;
            read(tag, "cakes", CakeCounterPatterns.EATEN, now);
            read(tag, "souls", CakeCounterPatterns.SOULS, now);
        }
    }

    private void read(NameTag tag, String kind, TextPattern pattern, long now) {
        var line = pattern.compiled().matcher(tag.text().strip());
        if (!line.matches()) return;
        var at = tag.position();
        String place = kind + "," + (long) Math.floor(at.x()) + "," + (long) Math.floor(at.y()) + ","
                + (long) Math.floor(at.z());
        SavedNumbers.whole(line.group("count").replace(",", "")).ifPresent(n -> counts.put(place, new Count(n, now)));
    }

    /**
     * What came in since the older tally. Counters with the same number show one total, so they count once.
     * Empty when nothing did.
     */
    Optional<Gain> since(CakeTally before) {
        long cakes = 0;
        long souls = 0;
        long seconds = 0;
        var seen = new HashSet<String>();
        for (var entry : counts.entrySet()) {
            var old = before.counts.get(entry.getKey());
            var now = entry.getValue();
            boolean soul = entry.getKey().startsWith("souls");
            if (old == null || now.number <= old.number || !seen.add(soul + " " + now.number)) continue;
            if (soul) souls += now.number - old.number;
            else cakes += now.number - old.number;
            seconds = Math.max(seconds, now.at - old.at);
        }
        return cakes + souls == 0 ? Optional.empty() : Optional.of(new Gain(cakes, souls, seconds));
    }

    /** Takes over the newer readings, keeping counters that were out of sight. */
    void take(CakeTally newer) {
        newer.counts.forEach((place, count) -> {
            if (counts.containsKey(place) || counts.size() < MOST) counts.put(place, count);
        });
    }
}
