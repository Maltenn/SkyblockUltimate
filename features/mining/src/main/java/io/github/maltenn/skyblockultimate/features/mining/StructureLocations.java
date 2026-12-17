package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

final class StructureLocations {
    enum Source { AREA_ENTRY, COMPASS, CHAT_SHARE, NPC }
    record Spot(Vec3 pos, Source source) {}
    private final LinkedHashMap<String, Map<Crystal, Spot>> lobbies = new LinkedHashMap<>();

    Map<Crystal, Spot> spots(String server) {
        return lobbies.getOrDefault(server, Map.of());
    }

    void forget(String server) {
        lobbies.remove(server);
    }

    static boolean inside(Vec3 p) {
        return p.x() >= 202 && p.x() <= 823 && p.z() >= 202 && p.z() <= 823
                && p.y() >= 31 && p.y() <= 188;
    }

    boolean learn(String server, Crystal c, Vec3 p, Source source) {
        if (!inside(p)) return false;
        Spot old = spots(server).get(c);
        if (old != null && (old.source().compareTo(source) > 0
                || old.source() == source && source != Source.AREA_ENTRY)) return false;
        lobbies.computeIfAbsent(server, ignored -> new EnumMap<>(Crystal.class)).put(c, new Spot(p, source));
        if (lobbies.size() > 8) lobbies.pollFirstEntry();
        return true;
    }

    record Visit(Crystal crystal, Vec3 entry, long start) {
        boolean deeper(Vec3 p, Vec3 previous) {
            return crystal == Crystal.TOPAZ ? p.y() < previous.y()
                    : p.distanceTo(entry) > previous.distanceTo(entry);
        }
    }
}
