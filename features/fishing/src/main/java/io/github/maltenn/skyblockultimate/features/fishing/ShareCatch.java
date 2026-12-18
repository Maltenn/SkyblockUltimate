package io.github.maltenn.skyblockultimate.features.fishing;

import java.util.Locale;
import java.util.Map;

record ShareCatch(String kind, String name, String rarity, String category, boolean doubled,
                  String grade, String tier, long count, long atMillis) {
    String ago(long now) {
        long seconds = (now - atMillis) / 1000;
        return seconds < 60 ? seconds + "s" : seconds / 60 + "m";
    }

    Map<String, Object> fields(long now) {
        return Map.of("kind", kind, "creature", count > 1 ? count + "x " + name : name,
                "rarity", rarity.toLowerCase(Locale.ROOT), "category", category,
                "double", doubled ? "Double Hook " : "", "grade", grade, "tier", tier,
                "count", count, "ago", ago(now));
    }
}
