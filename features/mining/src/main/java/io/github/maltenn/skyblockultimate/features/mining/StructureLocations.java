package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.EnumMap;
import java.util.Map;

final class StructureLocations {
    enum Source { AREA_ENTRY, COMPASS, CHAT_SHARE, NPC }
    record Spot(Vec3 pos, Source source) {}
    final HollowsBook book;

    StructureLocations() { this(new HollowsBook()); }

    StructureLocations(HollowsBook book) { this.book = book; }

    Map<Crystal, Spot> spots(String server) {
        Map<Crystal, Spot> result = new EnumMap<>(Crystal.class);
        book.spots(server).forEach((place, spot) -> place.crystal().ifPresent(c ->
                result.put(c, new Spot(spot.pos(), spot.evidence() == HollowsBook.Evidence.MANUAL
                        ? Source.NPC : Source.valueOf(spot.evidence().name())))));
        return result;
    }

    void forget(String server) {
        for (Crystal c : Crystal.values()) book.forget(server, HollowsPlace.byName(c.structure).orElseThrow());
    }

    static boolean inside(Vec3 p) {
        return p.x() >= 202 && p.x() <= 823 && p.z() >= 202 && p.z() <= 823
                && p.y() >= 31 && p.y() <= 188;
    }

    boolean learn(String server, Crystal c, Vec3 p, Source source) {
        return learn(server, c, p, source, 0, "");
    }

    boolean learn(String server, Crystal c, Vec3 p, Source source, long now, String sender) {
        return book.learn(server, HollowsPlace.byName(c.structure).orElseThrow(), p,
                HollowsBook.Evidence.valueOf(source.name()), now, sender);
    }

    record Visit(Crystal crystal, Vec3 entry, long start) {
        boolean deeper(Vec3 p, Vec3 previous) {
            return crystal == Crystal.TOPAZ ? p.y() < previous.y()
                    : p.distanceTo(entry) > previous.distanceTo(entry);
        }
    }
}
