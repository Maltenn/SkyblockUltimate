package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Optional;

/** Level and XP into the level, as the held tool's own data has them. {@code uuid} is empty for a tool without one. */
record ToolReading(String id, String uuid, String name, int level, double xp) {
    static Optional<ToolReading> of(SkyblockItem item) {
        var level = item.number("levelable_lvl");
        var xp = item.number("levelable_exp");
        if (level.isEmpty() || xp.isEmpty()) return Optional.empty();
        double into = xp.get().doubleValue();
        if (level.get().intValue() < 1 || !Double.isFinite(into) || into < 0) return Optional.empty();
        return Optional.of(new ToolReading(item.id(), item.uuid().orElse(""), item.name(), level.get().intValue(), into));
    }

    /** The same tool, also after an upgrade that changed its id. */
    boolean same(ToolReading other) {
        return other != null && uuid.equals(other.uuid) && (!uuid.isEmpty() || id.equals(other.id));
    }
}
