package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Locale;

final class SpadeCheck {
    private SpadeCheck() {}

    static boolean spade(SkyblockItem item) {
        String id = item.id().toUpperCase(Locale.ROOT);
        if (!id.endsWith("_SPADE")) return false;
        if (id.equals("ANCESTRAL_SPADE") || id.equals("ARCHAIC_SPADE") || id.equals("DEIFIC_SPADE")) return true;
        String name = item.name().toLowerCase(Locale.ROOT);
        return name.contains("spade") && (name.contains("ancestral") || name.contains("archaic")
                || name.contains("deific"));
    }
}
