package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

import java.util.Map;

final class HubLandings {
    record Landing(String id, Vec3 point, int extra) {}

    // Source: SBO WarpPoint.kt (Apache-2.0), game coordinates
    private static final Map<String, Vec3> FALLBACK = Map.of(
            "hub", new Vec3(.5, 77, -.5),
            "castle", new Vec3(-250, 130, 45),
            "wizard_tower", new Vec3(44.5, 119, 93.5),
            "da", new Vec3(91.5, 75, 173.5),
            "stonks", new Vec3(-36.5, 70, -81.5),
            "taylor", new Vec3(29.5, 73, -41.5),
            "museum", new Vec3(29.5, 72, 1.5),
            "crypt", new Vec3(-160.5, 62, -106.5));

    private HubLandings() {}

    static List<Landing> usable(String allowed, LandingBook book) {
        var result = new ArrayList<Landing>();
        for (String name : allowed.split(",")) {
            var warp = WarpList.BUNDLED.resolve(name).orElse(null);
            if (warp == null || !warp.island().equals("hub")) continue;
            if (book.access(warp.id()) == LandingBook.Access.LOCKED) continue;
            add(result, warp.id(), book);
        }
        return List.copyOf(result);
    }

    /** Every Hub warp we can recognise, also those the route may not suggest. */
    static List<Landing> all(LandingBook book) {
        var result = new ArrayList<Landing>();
        for (var warp : WarpList.BUNDLED.on("hub")) add(result, warp.id(), book);
        return List.copyOf(result);
    }

    private static void add(List<Landing> result, String id, LandingBook book) {
        var known = book.landing(id);
        Vec3 point = known == null ? FALLBACK.get(id) : known.center();
        if (point != null) result.add(new Landing(id, point, id.equals("crypt") ? 10 : 0));
    }
}
