package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.List;

final class MuseumTooltip {
    static boolean donated(SkyblockItem item) {
        Object flag = item.attribute("donated_museum").orElse(null);
        return Boolean.TRUE.equals(flag) || flag instanceof Number number && number.intValue() == 1
                || "true".equals(flag) || "1".equals(flag);
    }

    static List<TooltipLine> lines(MuseumChains.Entry entry, boolean missing, boolean special) {
        if (entry.special() && special) return List.of(new TooltipLine("Museum: Special", TooltipLine.GRAY));
        if (entry.special() || !missing) return List.of();
        return List.of(new TooltipLine("Museum: not donated · +" + entry.xp() + " XP", TooltipLine.YELLOW));
    }
}
