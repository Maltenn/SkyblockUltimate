package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.HashMap;
import java.util.Map;

final class CarpetPlan {
    private CarpetPlan() {}

    static Map<String, String> looks(String island, String color, boolean gray, boolean lightBlue, boolean lightGray) {
        if (!"dwarven_mines".equals(Islands.id(island))) return Map.of();
        String target = "minecraft:" + color + "_carpet";
        var rules = new HashMap<String, String>();
        if (gray) rules.put("minecraft:gray_carpet", target);
        if (lightBlue) rules.put("minecraft:light_blue_carpet", target);
        if (lightGray) rules.put("minecraft:light_gray_carpet", target);
        rules.remove(target);
        return Map.copyOf(rules);
    }
}
