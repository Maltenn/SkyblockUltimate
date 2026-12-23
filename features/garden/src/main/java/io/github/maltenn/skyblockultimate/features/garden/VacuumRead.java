package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.OptionalLong;

final class VacuumRead {
    private VacuumRead() {}

    static boolean vacuum(SkyblockItem item) {
        return item.id().contains("VACUUM") || item.id().equals("HOOVERIUS") || item.type().equals("VACUUM");
    }

    static OptionalLong pests(SkyblockItem item) {
        if (!vacuum(item)) return OptionalLong.empty();
        var bag = new LineMatcher(VacuumPatterns.BAG);
        for (String line : item.lore()) {
            var match = bag.of(line.strip());
            if (match == null) continue;
            try {
                return OptionalLong.of(Long.parseLong(match.group("pests").replace(",", "")));
            } catch (NumberFormatException overflow) {
                return OptionalLong.empty();
            }
        }
        return OptionalLong.empty();
    }
}
