package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.Locale;
import java.util.Map;

final class ShardIds {
    private ShardIds() {}

    // Bazaar products checked against the shard menu. Leave ambiguous names on the ordinary rule.
    private static final Map<String, String> EXCEPTIONS = Map.of(
            "cinderbat", "CINDER_BAT",
            "abyssal lanternfish", "ABYSSAL_LANTERN",
            "end stone protector", "ENDSTONE_PROTECTOR",
            "flipflopper", "FLIP_FLOPPER",
            "lotusfish", "LOTUS_FISH",
            "seashine", "SEA_SHINE",
            "stridersurfer", "STRIDER_SURFER",
            "wither spectre", "WITHER_SPECTER",
            "zealot bruiser", "BRUISER",
            "loch emperor", "SEA_EMPEROR");

    static String productId(String name) {
        String key = name.toLowerCase(Locale.ROOT).replaceAll("['’-]", "").strip().replaceAll(" +", " ");
        return "SHARD_" + EXCEPTIONS.getOrDefault(key, key.toUpperCase(Locale.ROOT).replace(' ', '_'));
    }
}
