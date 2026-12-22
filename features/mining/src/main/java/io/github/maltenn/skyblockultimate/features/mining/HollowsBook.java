package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Client-thread memory shared across feature activations, never retaining the session services. */
final class HollowsBook {
    enum Evidence { AREA_ENTRY, COMPASS, CHAT_SHARE, NPC, MANUAL }
    record Spot(Vec3 pos, Evidence evidence, String sender) {}
    private record Lobby(long firstSeen, EnumMap<HollowsPlace, Spot> spots, HollowsGrid explored) {}
    private static final Map<Values, HollowsBook> BOOKS = new WeakHashMap<>();
    private final LinkedHashMap<String, Lobby> lobbies = new LinkedHashMap<>();
    private long version, exploredVersion;

    long exploredVersion() { return exploredVersion; }

    HollowsGrid explored(String server) {
        Lobby lobby = lobbies.get(server);
        return lobby == null || server.isBlank() ? new HollowsGrid() : lobby.explored;
    }
    // The wider reader owns shared inputs while active, regardless of event subscription order.
    boolean locationsActive;

    static HollowsBook of(Values values) {
        return BOOKS.computeIfAbsent(values, ignored -> new HollowsBook());
    }

    long version() { return version; }

    void arrive(String server, long now) {
        Lobby old = lobbies.get(server);
        if (old != null && now - old.firstSeen <= 520 * 60_000L) return;
        lobbies.remove(server);
        lobbies.put(server, new Lobby(now, new EnumMap<>(HollowsPlace.class),
                new HollowsGrid(() -> exploredVersion++)));
        // A transient blank scoreboard between two real servers must not evict a remembered lobby.
        if (lobbies.size() > 8 && !server.isEmpty()) {
            lobbies.remove("");
            if (lobbies.size() > 8) lobbies.pollFirstEntry();
        }
        version++;
    }

    Map<HollowsPlace, Spot> spots(String server) {
        Lobby lobby = lobbies.get(server);
        return lobby == null ? Map.of() : lobby.spots;
    }

    void forget(String server) {
        if (lobbies.remove(server) != null) version++;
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
