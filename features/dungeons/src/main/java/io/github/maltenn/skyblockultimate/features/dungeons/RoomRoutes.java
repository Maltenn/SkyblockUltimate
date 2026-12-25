package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The best ways known in each room: from every door and every secret to the next, put together from many visits, and
 * {@code /sbu room route}.
 */
final class RoomRoutes {
    static final List<String> WORDS = List.of("route", "route copy", "route copy all", "route import", "route import confirm",
            "route import cancel", "route remove", "route remove all");
    private static final String PREFIX = "SBU-RT1:";
    private static final int PER_SECRET = 4, PER_ROOM = 24;
    private final SortedMap<String, List<RoomRoute>> routes = new TreeMap<>();
    private final ClipboardText clipboard;
    private final InstantSource time;
    private final Supplier<RoomInfo> room;
    private final Runnable changed;
    private SortedMap<String, List<RoomRoute>> preview;
    private long expires, repeatUntil;

    RoomRoutes(ClipboardText clipboard, InstantSource time, Supplier<RoomInfo> room, Runnable changed) {
        this.clipboard = clipboard;
        this.time = time;
        this.room = room;
        this.changed = changed;
    }

    List<RoomRoute> in(String room) { return routes.getOrDefault(room, List.of()); }

    long secrets(String room) { return best(in(room)).size(); }

    /** @param whole it begins at a door or at a secret. Any other only fills a gap */
    boolean offer(RoomRoute found, boolean whole) {
        var ways = new ArrayList<>(in(found.room()));
        if (!whole && ways.stream().anyMatch(w -> RoomRoute.same(w.to(), found.to()))) return false;
        if (!add(ways, found)) return false;
        routes.put(found.room(), List.copyOf(ways));
        return true;
    }

    private static boolean add(List<RoomRoute> ways, RoomRoute found) {
        for (int i = 0; i < ways.size(); i++) {
            if (!ways.get(i).joins(found)) continue;
            if (!found.beats(ways.get(i))) return false;
            ways.set(i, found);
            return true;
        }
        ways.add(found);
        var rivals = ways.stream().filter(w -> RoomRoute.same(w.to(), found.to())).toList();
        if (rivals.size() <= PER_SECRET && ways.size() <= PER_ROOM) return true;
        // The longest way to a secret that has others goes first. The last way to one never goes.
        var spare = (rivals.size() > PER_SECRET ? rivals : ways).stream()
                .filter(w -> ways.stream().filter(o -> RoomRoute.same(o.to(), w.to())).count() > 1)
                .max(Comparator.comparingDouble(RoomRoute::cost)).orElse(found);
        ways.remove(spare);
        return spare != found;
    }

    /** The shortest way to each secret. */
    private static List<RoomRoute> best(List<RoomRoute> ways) {
        var out = new ArrayList<RoomRoute>();
        for (var way : ways.stream().sorted(Comparator.comparingDouble(RoomRoute::cost)).toList())
            if (out.stream().noneMatch(o -> RoomRoute.same(o.to(), way.to()))) out.add(way);
        return out;
    }

    void load(String text) {
        routes.clear();
        routes.putAll(read(text.split(";")));
    }

    String save() { return rows(routes.values()).collect(Collectors.joining(";")); }

    private static Stream<String> rows(Collection<List<RoomRoute>> chosen) {
        return chosen.stream().flatMap(List::stream).map(RoomRoute::write);
    }

    /** Damaged rows are left out. */
    private static SortedMap<String, List<RoomRoute>> read(String[] rows) {
        var out = new TreeMap<String, List<RoomRoute>>();
        for (String row : rows) {
            try {
                for (var way : RoomRoute.read(row).split()) add(out.computeIfAbsent(way.room(), _ -> new ArrayList<>()), way);
            } catch (IllegalArgumentException damaged) {
                // The others stay.
            }
        }
        out.replaceAll((_, ways) -> List.copyOf(ways));
        return out;
    }

    String run(String input) {
        if (!input.isEmpty() && !WORDS.contains("route " + input))
            throw new IllegalArgumentException("Use route, route copy, route import or route remove");
        switch (input) {
            case "" -> {
                var ways = best(here());
                boolean imported = ways.stream().allMatch(RoomRoute::imported);
                return ways.getFirst().room() + ": " + (imported ? "imported" : "your") + " route, " + ways.size()
                        + " secrets, " + Math.round(ways.stream().mapToDouble(RoomRoute::cost).sum()) + " blocks";
            }
            case "copy" -> { return copy(List.of(here())); }
            case "copy all" -> { return copy(routes.values()); }
            case "remove" -> {
                String name = here().getFirst().room();
                routes.remove(name);
                changed.run();
                return "Removed the route of " + name;
            }
            case "remove all" -> {
                if (time.millis() >= repeatUntil) {
                    repeatUntil = time.millis() + 10_000;
                    return "Repeat /sbu room route remove all within 10 seconds";
                }
                repeatUntil = 0;
                int count = routes.size();
                routes.clear();
                changed.run();
                return "Removed " + count + " routes";
            }
            case "import" -> { return look(); }
            default -> { }
        }
        var pending = preview;
        preview = null;
        if (pending == null || time.millis() >= expires) throw new IllegalArgumentException("No active import preview");
        if (input.endsWith("cancel")) return "Import cancelled";
        routes.putAll(pending);
        changed.run();
        return "Imported " + pending.size() + " routes";
    }

    private List<RoomRoute> here() {
        var now = room.get();
        if (now == null) throw new IllegalArgumentException("Room not known yet");
        var ways = in(now.name());
        if (ways.isEmpty()) throw new IllegalArgumentException("No route for " + now.name() + " yet. Take a secret here");
        return ways;
    }

    private String copy(Collection<List<RoomRoute>> chosen) {
        if (chosen.isEmpty()) throw new IllegalArgumentException("No routes yet");
        String rows = rows(chosen).collect(Collectors.joining("\n"));
        if (!clipboard.write(RoomMarkCode.pack(PREFIX, rows))) throw new IllegalArgumentException("Clipboard unavailable");
        return "Copied " + chosen.size() + " routes";
    }

    /** Another player's code is only shown until it is confirmed. */
    private String look() {
        preview = null;
        String code = clipboard.read().orElseThrow(() -> new IllegalArgumentException("Clipboard unavailable or too large")).strip();
        if (!code.startsWith(PREFIX)) throw new IllegalArgumentException("Not a route code");
        int most = RoomMarkBook.ROOMS.size() * PER_ROOM;
        String[] rows = RoomMarkCode.unpack(PREFIX, code).split("\n", most + 1);
        if (rows.length > most) throw new IllegalArgumentException("More than " + most + " routes");
        var read = read(rows);
        read.replaceAll((_, ways) -> ways.stream().map(r -> new RoomRoute(r.room(), true, r.steps())).toList());
        if (read.isEmpty()) throw new IllegalArgumentException("No routes in this code");
        preview = read;
        expires = time.millis() + 60_000;
        long replaced = read.keySet().stream().filter(routes::containsKey).count();
        return read.size() + " routes, " + replaced + " replace yours. /sbu room route import confirm";
    }
}
