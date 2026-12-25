package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import java.time.InstantSource;
import java.util.Collection;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** The best way known for each room, and {@code /sbu room route}. */
final class RoomRoutes {
    static final List<String> WORDS = List.of("route", "route copy", "route copy all", "route import", "route import confirm",
            "route import cancel", "route remove", "route remove all");
    private static final String PREFIX = "SBU-RT1:";
    private final SortedMap<String, RoomRoute> routes = new TreeMap<>();
    private final ClipboardText clipboard;
    private final InstantSource time;
    private final Supplier<RoomInfo> room;
    private final Runnable changed;
    private List<RoomRoute> preview;
    private long expires, repeatUntil;

    RoomRoutes(ClipboardText clipboard, InstantSource time, Supplier<RoomInfo> room, Runnable changed) {
        this.clipboard = clipboard;
        this.time = time;
        this.room = room;
        this.changed = changed;
    }

    RoomRoute get(String room) { return routes.get(room); }

    boolean offer(RoomRoute found) {
        if (!found.beats(routes.get(found.room()))) return false;
        routes.put(found.room(), found);
        return true;
    }

    void load(String text) {
        routes.clear();
        for (var route : read(text.split(";"))) routes.put(route.room(), route);
    }

    String save() { return routes.values().stream().map(RoomRoute::write).collect(Collectors.joining(";")); }

    /** Damaged rows are left out. */
    private static Collection<RoomRoute> read(String[] rows) {
        var out = new TreeMap<String, RoomRoute>();
        for (String row : rows) {
            try {
                var route = RoomRoute.read(row);
                out.putIfAbsent(route.room(), route);
            } catch (IllegalArgumentException damaged) {
                // The others stay.
            }
        }
        return out.values();
    }

    String run(String input) {
        if (!input.isEmpty() && !WORDS.contains("route " + input))
            throw new IllegalArgumentException("Use route, route copy, route import or route remove");
        switch (input) {
            case "" -> {
                var route = here();
                return route.room() + ": " + (route.imported() ? "imported" : "your") + " route, " + route.secrets()
                        + " secrets, " + Math.round(route.cost()) + " blocks";
            }
            case "copy" -> { return copy(List.of(here())); }
            case "copy all" -> { return copy(routes.values()); }
            case "remove" -> {
                String name = here().room();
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
        for (var route : pending) routes.put(route.room(), route);
        changed.run();
        return "Imported " + pending.size() + " routes";
    }

    private RoomRoute here() {
        var now = room.get();
        if (now == null) throw new IllegalArgumentException("Room not known yet");
        var route = routes.get(now.name());
        if (route == null) throw new IllegalArgumentException("No route for " + now.name() + " yet. Take a secret here");
        return route;
    }

    private String copy(Collection<RoomRoute> chosen) {
        if (chosen.isEmpty()) throw new IllegalArgumentException("No routes yet");
        String rows = chosen.stream().map(RoomRoute::write).collect(Collectors.joining("\n"));
        if (!clipboard.write(RoomMarkCode.pack(PREFIX, rows))) throw new IllegalArgumentException("Clipboard unavailable");
        return "Copied " + chosen.size() + " routes";
    }

    /** Another player's code is only shown until it is confirmed. */
    private String look() {
        preview = null;
        String code = clipboard.read().orElseThrow(() -> new IllegalArgumentException("Clipboard unavailable or too large")).strip();
        if (!code.startsWith(PREFIX)) throw new IllegalArgumentException("Not a route code");
        String[] rows = RoomMarkCode.unpack(PREFIX, code).split("\n", RoomMarkBook.ROOMS.size() + 1);
        if (rows.length > RoomMarkBook.ROOMS.size()) throw new IllegalArgumentException("More routes than rooms");
        var read = read(rows).stream()
                .map(r -> new RoomRoute(r.room(), true, r.steps())).toList();
        if (read.isEmpty()) throw new IllegalArgumentException("No routes in this code");
        preview = read;
        expires = time.millis() + 60_000;
        long replaced = read.stream().filter(r -> routes.containsKey(r.room())).count();
        return read.size() + " routes, " + replaced + " replace yours. /sbu room route import confirm";
    }
}
