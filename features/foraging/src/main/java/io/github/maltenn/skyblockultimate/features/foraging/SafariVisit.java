package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.features.foraging.SafariCritter.Biome;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * One visit to the Safari.
 *
 * @param end when the player was last seen there
 * @param coins what the shards were worth when they came, -1 while no price was known
 * @param own kinds you caught yourself
 * @param shared kinds a catch of somebody else gave you a shard of
 * @param by the same kinds by who caught them, as far as the game's lines name the player
 */
record SafariVisit(long start, long end, long coins, Set<String> own, Set<String> shared, Map<String, Set<String>> by) {
    /** More players than a group has. */
    private static final int PLAYERS = 12;

    SafariVisit(long start, long end, long coins, Set<String> own, Set<String> shared) {
        this(start, end, coins, own, shared, Map.of());
    }

    static SafariVisit begin(long now) {
        return new SafariVisit(now, now, -1, Set.of(), Set.of());
    }

    SafariVisit seen(long now) {
        return new SafariVisit(start, Math.max(end, now), coins, own, shared, by);
    }

    /** @param player who caught it, empty for you and for a line without a name */
    SafariVisit caught(String name, boolean mine, long value, String player) {
        long sum = value < 0 ? coins : Math.max(0, coins) + value;
        return new SafariVisit(start, end, sum, mine ? with(own, name) : own, mine ? shared : with(shared, name),
                mine || player.isEmpty() ? by : named(player, name));
    }

    private Map<String, Set<String>> named(String player, String kind) {
        if (!by.containsKey(player) && by.size() >= PLAYERS) return by;
        var next = new TreeMap<>(by);
        next.put(player, with(by.getOrDefault(player, Set.of()), kind));
        return next;
    }

    /** Who else caught something, most kinds first. */
    List<Map.Entry<String, Set<String>>> players() {
        return by.entrySet().stream().sorted(Comparator.comparingInt(
                (Map.Entry<String, Set<String>> player) -> player.getValue().size()).reversed()
                .thenComparing(Map.Entry::getKey)).toList();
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
        return SkyblockCalendar.countdown(seconds());
    }

    String encode() {
        return start + "|" + end + "|" + coins + "|" + String.join(",", own) + "|" + String.join(",", shared)
                + (by.isEmpty() ? "" : "|" + by.entrySet().stream().map(e -> e.getKey() + ":" + String.join(",", e.getValue()))
                        .collect(Collectors.joining(";")));
    }

    static Optional<SafariVisit> decode(String text) {
        String[] parts = text.split("\\|", -1);
        if (parts.length != 5 && parts.length != 6) return Optional.empty();
        var numbers = List.of(parts[0], parts[1], parts[2]).stream().map(SavedNumbers::whole).flatMap(Optional::stream).toList();
        if (numbers.size() != 3 || numbers.get(0) < 0 || numbers.get(1) < numbers.get(0)) return Optional.empty();
        return Optional.of(new SafariVisit(numbers.get(0), numbers.get(1), Math.max(-1, numbers.get(2)),
                names(parts[3]), names(parts[4]), parts.length == 6 ? players(parts[5]) : Map.of()));
    }

    private static Map<String, Set<String>> players(String text) {
        var players = new TreeMap<String, Set<String>>();
        for (String part : text.split(";")) {
            int colon = part.indexOf(':');
            if (colon > 0 && players.size() < PLAYERS) players.put(part.substring(0, colon), names(part.substring(colon + 1)));
        }
        return players;
    }

    private static Set<String> names(String text) {
        return List.of(text.split(",")).stream().filter(name -> !name.isBlank()).collect(Collectors.toCollection(TreeSet::new));
    }
}
