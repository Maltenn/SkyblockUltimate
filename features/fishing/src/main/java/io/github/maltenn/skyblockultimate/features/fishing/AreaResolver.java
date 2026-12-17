package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.AreaCatalog.Area;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

record AreaResolver(long hotspotMinutes) {
    Optional<Area> resolve(String island, String lastLiquid, Instant lastHotspotCatch, Instant now) {
        if (island == null) return Optional.empty();
        boolean unknown = !"water".equals(lastLiquid) && !"lava".equals(lastLiquid);
        String liquid = unknown ? "water" : lastLiquid;
        boolean recent = lastHotspotCatch != null && now != null && !now.isBefore(lastHotspotCatch)
                && Duration.between(lastHotspotCatch, now).toMinutes() < hotspotMinutes;
        Area fallback = null;
        for (Area area : AreaCatalog.ALL) {
            if (!area.islands().contains(island)) continue;
            if (area.hotspot()) {
                if (recent && liquid.equals("water")) return Optional.of(area);
            } else if (area.liquid().equals(liquid)) {
                if (fallback == null || unknown && fallback.liquid().equals("any")) fallback = area;
            } else if (fallback == null && area.liquid().equals("any")) {
                fallback = area;
            }
        }
        return Optional.ofNullable(fallback);
    }
}
