package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Optional;

final class BreakerReading {
    private BreakerReading() {}

    record Charges(long charges, long max) {}

    static Optional<Charges> read(SkyblockItem item) {
        if (!item.id().equals("DUNGEONBREAKER")) return Optional.empty();
        for (String line : item.lore()) {
            if (line.length() >= 100) continue;
            var match = BreakerPatterns.CHARGES.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            try {
                long count = Long.parseLong(match.group("charges"));
                long max = Long.parseLong(match.group("max"));
                if (max > 0 && count <= max) return Optional.of(new Charges(count, max));
            } catch (NumberFormatException ignored) {
                // Out of range.
            }
            break;
        }
        return Optional.empty();
    }
}
