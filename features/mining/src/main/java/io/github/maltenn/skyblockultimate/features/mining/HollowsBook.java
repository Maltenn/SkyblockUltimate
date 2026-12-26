package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Base64;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

/** Client-thread memory shared across feature activations, never retaining the session services. */
final class HollowsBook {
    enum Evidence { AREA_ENTRY, COMPASS, CHAT_SHARE, NPC, MANUAL }
    record Spot(Vec3 pos, Evidence evidence, String sender) {}
    private record Lobby(long firstSeen, EnumMap<HollowsPlace, Spot> spots, HollowsGrid explored, HollowsTerrain terrain,
                         NucleusBring.HandIns handIns) {}
    private static final Pattern SERVER = Pattern.compile("[A-Za-z0-9_-]{1,24}");
    private static final Map<Values, HollowsBook> BOOKS = new WeakHashMap<>();
    private final LinkedHashMap<String, Lobby> lobbies = new LinkedHashMap<>();
    private long version, exploredVersion;
    /** Lobbies outlive the game's own restart. Kept with the borders: neither belongs to one profile. */
    static final Setting<String> SAVED = Setting.text("mining.hollows_map.lobbies", "");
    /** A lobby closes for all on its day 35, a day is 20 minutes (docs/game/guides/crystal-hollows.md). */
    static final long LIFETIME = 35 * 20 * 60_000L;
    private static final long SAVE_EVERY = 10_000, SAVE_TERRAIN = 60_000;
    private boolean loaded;
    private long savedVersion, savedExplored, nextSave, savedTerrain, nextTerrain;

    long exploredVersion() { return exploredVersion; }

    HollowsGrid explored(String server) {
        Lobby lobby = lobbies.get(server);
        return lobby == null || server.isBlank() ? new HollowsGrid() : lobby.explored;
    }

    HollowsTerrain terrain(String server) {
        Lobby lobby = lobbies.get(server);
        return lobby == null || server.isBlank() ? new HollowsTerrain() : lobby.terrain;
    }

    private long terrainVersion() {
        long sum = 0;
        for (var lobby : lobbies.values()) sum += lobby.terrain.version();
        return sum;
    }

    // The wider reader owns shared inputs while active, regardless of event subscription order.
    boolean locationsActive;

    static HollowsBook of(Values values) {
        return BOOKS.computeIfAbsent(values, ignored -> new HollowsBook());
    }

    /** The book with what an earlier run of the game saved. */
    static HollowsBook of(Values values, Settings settings, long now) {
        var book = of(values);
        if (!book.loaded) {
            book.loaded = true;
            book.load(settings.get(SAVED), now);
        }
        return book;
    }

    /** Writes at most every ten seconds, and only after a change. The caves alone wait a minute. */
    void keep(Settings settings, long now) {
        if (now >= nextSave && (savedVersion != version || savedExplored != exploredVersion || now >= nextTerrain)) flush(settings, now);
    }

    void flush(Settings settings, long now) {
        long terrain = terrainVersion();
        if (!loaded || savedVersion == version && savedExplored == exploredVersion && savedTerrain == terrain) return;
        savedTerrain = terrain;
        nextTerrain = now + SAVE_TERRAIN;
        savedVersion = version;
        savedExplored = exploredVersion;
        nextSave = now + SAVE_EVERY;
        String text = save(now);
        if (!text.equals(settings.get(SAVED))) settings.set(SAVED, text);
    }

    /** One lobby per part: server, first seen, walked cells, the caves after a ~ and the places. Names of players stay out. */
    String save(long now) {
        var text = new StringJoiner(";");
        lobbies.forEach((server, lobby) -> {
            if (!SERVER.matcher(server).matches() || now - lobby.firstSeen > LIFETIME
                    || lobby.spots.isEmpty() && lobby.explored.count() == 0) return;
            var part = new StringJoiner("|").add(server).add(Long.toString(lobby.firstSeen))
                    .add(Base64.getEncoder().withoutPadding().encodeToString(lobby.explored.snapshot().toByteArray()));
            String caves = lobby.terrain.write();
            // An older version reads this as a damaged place and goes on.
            if (!caves.isEmpty()) part.add("~" + caves);
            lobby.spots.forEach((place, spot) -> part.add(place.name() + "," + Math.round(spot.pos.x()) + ","
                    + Math.round(spot.pos.y()) + "," + Math.round(spot.pos.z()) + "," + spot.evidence.name()));
            text.add(part.toString());
        });
        return text.toString();
    }

    void load(String text, long now) {
        for (String part : text.split(";")) {
            String[] fields = part.split("[|]", -1);
            try {
                long first = Long.parseLong(fields[1]);
                if (!SERVER.matcher(fields[0]).matches() || first > now || now - first > LIFETIME
                        || !lobbies.containsKey(fields[0]) && lobbies.size() >= 8) continue;
                byte[] cells = Base64.getDecoder().decode(fields[2]);
                if (cells.length > HollowsGrid.TOTAL / 8) continue;
                Lobby here = lobbies.get(fields[0]);
                var lobby = new Lobby(first, new EnumMap<>(HollowsPlace.class), new HollowsGrid(() -> exploredVersion++),
                        new HollowsTerrain(), here == null ? new NucleusBring.HandIns() : here.handIns);
                BitSet.valueOf(cells).stream().forEach(lobby.explored::mark);
                for (int i = 3; i < fields.length; i++) {
                    if (fields[i].startsWith("~")) caves(fields[i].substring(1), lobby.terrain);
                    else spot(fields[i], lobby.spots);
                }
                // Another feature may have arrived there first. What it saw since is newer.
                lobbies.put(fields[0], lobby);
                if (here != null) {
                    lobby.spots.putAll(here.spots);
                    here.explored.snapshot().stream().forEach(lobby.explored::mark);
                    lobby.terrain.add(here.terrain);
                }
                version++;
            } catch (IllegalArgumentException | IndexOutOfBoundsException damaged) {
                // The other lobbies are still good.
            }
        }
        savedVersion = version;
        savedExplored = exploredVersion;
        savedTerrain = terrainVersion();
    }

    private static void caves(String text, HollowsTerrain into) {
        try {
            into.add(HollowsTerrain.read(text));
        } catch (IllegalArgumentException damaged) {
            // The walked cells and places are still good.
        }
    }

    private static void spot(String text, Map<HollowsPlace, Spot> into) {
        String[] fields = text.split(",", -1);
        try {
            var pos = new Vec3(Integer.parseInt(fields[1]), Integer.parseInt(fields[2]), Integer.parseInt(fields[3]));
            if (StructureLocations.inside(pos)) {
                into.put(HollowsPlace.valueOf(fields[0]), new Spot(pos, Evidence.valueOf(fields[4]), ""));
            }
        } catch (IllegalArgumentException | IndexOutOfBoundsException damaged) {
            // One place less.
        }
    }

    long version() { return version; }

    void arrive(String server, long now) {
        Lobby old = lobbies.get(server);
        if (old != null && now - old.firstSeen <= LIFETIME) return;
        lobbies.remove(server);
        lobbies.put(server, new Lobby(now, new EnumMap<>(HollowsPlace.class),
                new HollowsGrid(() -> exploredVersion++), new HollowsTerrain(), new NucleusBring.HandIns()));
        // A transient blank scoreboard between two real servers must not evict a remembered lobby.
        if (lobbies.size() > 8 && !server.isEmpty()) {
            lobbies.remove("");
            if (lobbies.size() > 8) lobbies.pollFirstEntry();
        }
        version++;
    }

    NucleusBring.HandIns handIns(String server) {
        return lobbies.get(server).handIns;
    }

    void clearHandIns() {
        lobbies.values().forEach(lobby -> lobby.handIns.clear());
    }

    Map<HollowsPlace, Spot> spots(String server) {
        Lobby lobby = lobbies.get(server);
        return lobby == null ? Map.of() : lobby.spots;
    }

    /** Forgets the places and the walked map. What was handed in there stays handed in. */
    void forget(String server) {
        Lobby old = lobbies.remove(server);
        if (old == null) return;
        if (!server.isEmpty()) {
            lobbies.put(server, new Lobby(old.firstSeen, new EnumMap<>(HollowsPlace.class),
                    new HollowsGrid(() -> exploredVersion++), new HollowsTerrain(), old.handIns));
        }
        version++;
    }

    void forget(String server, HollowsPlace place) {
        Lobby lobby = lobbies.get(server);
        if (lobby != null && lobby.spots.remove(place) != null) version++;
    }

    boolean learn(String server, HollowsPlace place, Vec3 pos, Evidence evidence, long now) {
        return learn(server, place, pos, evidence, now, "");
    }

    boolean learn(String server, HollowsPlace place, Vec3 pos, Evidence evidence, long now, String sender) {
        if (!StructureLocations.inside(pos)) return false;
        arrive(server, now);
        var spots = lobbies.get(server).spots;
        Spot old = spots.get(place);
        if (old != null) {
            if (old.evidence.compareTo(evidence) > 0) return false;
            if (old.evidence == evidence && evidence != Evidence.MANUAL && evidence != Evidence.AREA_ENTRY
                    && !(evidence == Evidence.NPC && place == HollowsPlace.CORLEONE
                    && pos.distanceTo(old.pos) > 8)) return false;
            if (old.evidence == evidence && old.pos.equals(pos)) return false;
        }
        spots.put(place, new Spot(pos, evidence, sender));
        version++;
        return true;
    }
}
