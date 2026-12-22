package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Feesh WorldUtils zones and fishing exclusions, with vanilla 26.4 sound ids. */
final class MuteRules {
    static final String DEFAULT_ZONES = "Dragon's Lair,Murkwater Depths";
    // The islands dataset lists Golemforge as mining_1 (gold_mine).
    private static final Set<String> EXCLUDED = Set.of("the_rift", "garden", "kuudras_hollow",
            "dungeon", "dungeon_hub", "the_end", "glacite_mineshafts", "safari", "gold_mine", "golemforge");

    enum Group {
        JADE("minecraft:entity.ender_dragon.ambient", "minecraft:entity.ender_dragon.growl",
                "minecraft:entity.ender_dragon.flap", "minecraft:entity.ender_dragon.hurt",
                "minecraft:entity.ender_dragon.death", "minecraft:entity.ender_dragon.shoot"),
        GIFTS("minecraft:item.totem.use"),
        DOLPHIN("minecraft:entity.parrot.ambient");

        final Set<String> ids;

        Group(String... ids) {
            this.ids = Set.of(ids);
        }

        void add(Map<String, Integer> gaps, String mode, int seconds) {
            if ("keep".equals(mode)) return;
            int gap = "thin".equals(mode) ? seconds * 1000 : 0;
            ids.forEach(id -> gaps.put(id, gap));
        }
    }

    static Map<String, Integer> rules(String mode, String area, String pet, String zones,
                                      String jade, String gifts, String dolphin, int seconds) {
        String island = Islands.id(mode);
        if (island.isEmpty() || EXCLUDED.contains(island)) return Map.of();
        Map<String, Integer> gaps = new HashMap<>();
        if (island.equals("galatea") && !area.isBlank()
                && Arrays.stream(zones.split(",")).map(String::strip).anyMatch(area.strip()::equalsIgnoreCase)) {
            Group.JADE.add(gaps, jade, seconds);
        }
        if (island.equals("jerrys_workshop")) Group.GIFTS.add(gaps, gifts, seconds);
        if (pet.toLowerCase(Locale.ROOT).contains("dolphin")) Group.DOLPHIN.add(gaps, dolphin, seconds);
        return Map.copyOf(gaps);
    }

    private MuteRules() {}
}
