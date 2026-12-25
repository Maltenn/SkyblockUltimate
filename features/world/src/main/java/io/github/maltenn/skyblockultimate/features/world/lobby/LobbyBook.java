package io.github.maltenn.skyblockultimate.features.world.lobby;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.lobby.LobbyPlaces.Place;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** One account's presents of one winter: which places it ticked off, and finds where our list has none. */
final class LobbyBook {
    /** So many more finds beside our places than at them, and the list is not for this map. */
    private static final int WRONG = 3;

    /** A lobby with presents left. */
    record Next(String lobby, int left) {}

    private static final class Seen {
        final TreeSet<Integer> ticked = new TreeSet<>();
        final List<Vec3> elsewhere = new ArrayList<>();
    }

    private final LobbyPlaces places;
    private final Map<String, Seen> lobbies = new TreeMap<>();
    private boolean all;

    LobbyBook(LobbyPlaces places) { this.places = places; }

    /** The place that was ticked now, or none: ticked before, or not on our list. Never its neighbour. */
    Optional<Place> tick(String lobby, Optional<Vec3> feet) {
        if (feet.isEmpty()) return Optional.empty();
        Vec3 at = feet.get();
        Seen seen = lobbies.computeIfAbsent(lobby, ignored -> new Seen());
        var place = places.near(lobby, at);
        if (place.isPresent()) return place.filter(p -> seen.ticked.add(p.index()));
        if (seen.elsewhere.size() < 40 && seen.elsewhere.stream().noneMatch(e -> e.distanceTo(at) <= LobbyPlaces.MATCH_BLOCKS))
            seen.elsewhere.add(new Vec3(Math.floor(at.x()), Math.floor(at.y()), Math.floor(at.z())));
        return Optional.empty();
    }

    void all() { all = true; }

    /** Nothing where the player's own finds say that our list is wrong. */
    List<Place> missing(String lobby) {
        if (all) return List.of();
        Seen seen = lobbies.get(lobby);
        if (seen == null) return places.in(lobby);
        if (seen.elsewhere.size() >= seen.ticked.size() + WRONG) return List.of();
        return places.in(lobby).stream().filter(p -> !seen.ticked.contains(p.index())).toList();
    }

    /** Where most are left, apart from this lobby. */
    Optional<Next> next(String lobby) {
        return places.lobbies().keySet().stream().filter(l -> !l.equals(lobby))
                .map(l -> new Next(l, missing(l).size())).filter(n -> n.left() > 0)
                .max(Comparator.comparingInt(Next::left).thenComparing(Next::lobby, Comparator.reverseOrder()));
    }

    boolean done() { return all || places.lobbies().keySet().stream().allMatch(l -> missing(l).isEmpty()); }

    /** {@code 2026;lobby:1,2:-5/64/3|swlobby:4:}, with {@code all} for the lobbies when the game said so. */
    String save() {
        return places.year() + ";" + (all ? "all" : lobbies.entrySet().stream().map(e -> e.getKey() + ":"
                + e.getValue().ticked.stream().map(String::valueOf).collect(Collectors.joining(",")) + ":"
                + e.getValue().elsewhere.stream().map(v -> (int) v.x() + "/" + (int) v.y() + "/" + (int) v.z())
                        .collect(Collectors.joining(","))).collect(Collectors.joining("|")));
    }

    /** Empty for another winter's finds and for a damaged save. */
    static LobbyBook restore(LobbyPlaces places, String saved) {
        var book = new LobbyBook(places);
        String head = places.year() + ";";
        if (!saved.startsWith(head)) return book;
        String body = saved.substring(head.length());
        if (body.equals("all")) book.all = true;
        if (body.isEmpty() || book.all) return book;
        var read = new HashMap<String, Seen>();
        try {
            for (String lobby : body.split("\\|")) {
                String[] parts = lobby.split(":", -1);
                if (parts.length != 3) return book;
                var seen = new Seen();
                if (!parts[1].isEmpty()) for (String index : parts[1].split(",")) seen.ticked.add(Integer.parseInt(index));
                if (!seen.ticked.isEmpty()
                        && (seen.ticked.first() < 1 || seen.ticked.last() > places.in(parts[0]).size())) return book;
                if (!parts[2].isEmpty()) for (String place : parts[2].split(",")) {
                    String[] at = place.split("/");
                    seen.elsewhere.add(new Vec3(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2])));
                }
                read.put(parts[0], seen);
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException damaged) {
            return book;
        }
        book.lobbies.putAll(read);
        return book;
    }
}
