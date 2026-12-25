package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.features.foraging.SafariCritter.Biome;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * One visit to the Safari.
 *
 * @param end when the player was last seen there
 * @param coins what the shards were worth when they came, -1 while no price was known
 * @param own kinds you caught yourself
 * @param shared kinds a catch of somebody else gave you a shard of
 */
record SafariVisit(long start, long end, long coins, Set<String> own, Set<String> shared) {
    static SafariVisit begin(long now) {
        return new SafariVisit(now, now, -1, Set.of(), Set.of());
    }

    SafariVisit seen(long now) {
        return new SafariVisit(start, Math.max(end, now), coins, own, shared);
    }

    SafariVisit caught(String name, boolean mine, long value) {
        long sum = value < 0 ? coins : Math.max(0, coins) + value;
        return new SafariVisit(start, end, sum, mine ? with(own, name) : own, mine ? shared : with(shared, name));
    }

    private static Set<String> with(Set<String> names, String name) {
        var next = new TreeSet<>(names);
        next.add(name.strip());
        return next;
    }

    /** Every kind the group caught: each counts once for everybody. */
    Set<String> kinds() {
        var all = new TreeSet<>(own);
        all.addAll(shared);
        return all;
    }

    long in(Biome biome) {
        return kinds().stream().filter(name -> SafariCritter.of(name).filter(c -> c.biome() == biome).isPresent()).count();
    }

    long seconds() {
        return Math.max(0, end - start) / 1000;
    }

    String time() {
        long seconds = seconds();
        return (seconds >= 60 ? seconds / 60 + "m " : "") + seconds % 60 + "s";
    }

    String encode() {
        return start + "|" + end + "|" + coins + "|" + String.join(",", own) + "|" + String.join(",", shared);
    }

    static Optional<SafariVisit> decode(String text) {
        String[] parts = text.split("\\|", -1);
        if (parts.length != 5) return Optional.empty();
        var numbers = List.of(parts[0], parts[1], parts[2]).stream().map(SavedNumbers::whole).flatMap(Optional::stream).toList();
        if (numbers.size() != 3 || numbers.get(0) < 0 || numbers.get(1) < numbers.get(0)) return Optional.empty();
        return Optional.of(new SafariVisit(numbers.get(0), numbers.get(1), Math.max(-1, numbers.get(2)),
                names(parts[3]), names(parts[4])));
    }

    private static Set<String> names(String text) {
        return List.of(text.split(",")).stream().filter(name -> !name.isBlank()).collect(Collectors.toCollection(TreeSet::new));
    }
}
