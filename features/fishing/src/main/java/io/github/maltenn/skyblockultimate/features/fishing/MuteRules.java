package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.world.Sounds.Exact;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Feesh WorldUtils zones, fishing exclusions, volume and pitch, with vanilla 26.4 sound ids. */
final class MuteRules {
    static final String DEFAULT_ZONES = "Dragon's Lair,Murkwater Depths";
    // The islands dataset lists Golemforge as mining_1 (gold_mine).
    private static final Set<String> EXCLUDED = Set.of("the_rift", "garden", "kuudras_hollow",
            "dungeon", "dungeon_hub", "the_end", "glacite_mineshafts", "safari", "gold_mine", "golemforge");

    static final Set<String> JADE = Set.of("minecraft:entity.ender_dragon.ambient",
            "minecraft:entity.ender_dragon.growl", "minecraft:entity.ender_dragon.flap",
            "minecraft:entity.ender_dragon.hurt", "minecraft:entity.ender_dragon.death",
            "minecraft:entity.ender_dragon.shoot");
    static final Set<String> GIFTS = Set.of("minecraft:item.totem.use");
    static final Set<String> DOLPHIN = Set.of("minecraft:entity.parrot.ambient");

    /** What to quiet for a chosen mode, nothing for "keep". */
    private static int gap(String mode, int seconds) {
        return "thin".equals(mode) ? seconds * 1000 : 0;
    }

    /** Dolphin stuns come from every pet around you, so a cast is enough reason to quiet them. */
    static Set<Exact> rules(String mode, String area, boolean stuns, String zones,
                            String jade, String gifts, String dolphin, int seconds) {
        String island = Islands.id(mode);
        if (island.isEmpty() || EXCLUDED.contains(island)) return Set.of();
        Set<Exact> rules = new HashSet<>();
        if (!"keep".equals(jade) && island.equals("galatea") && !area.isBlank()
                && Arrays.stream(zones.split(",")).map(String::strip).anyMatch(area.strip()::equalsIgnoreCase)) {
            rules.add(Exact.any(JADE, gap(jade, seconds)));
        }
        if (!"keep".equals(gifts) && island.equals("jerrys_workshop")) {
            // Feesh MuteReindrakeGifts.kt: a gift pickup plays at half volume.
            rules.add(new Exact(GIFTS, 0.5f, 0.5f, 0, Float.MAX_VALUE, gap(gifts, seconds)));
        }
        if (!"keep".equals(dolphin) && stuns) {
            // Feesh MuteDolphinStunnedSound.kt: vanilla parrots stay below this pitch.
            rules.add(new Exact(DOLPHIN, 0, Float.MAX_VALUE, 1.5f, 2, gap(dolphin, seconds)));
        }
        return Set.copyOf(rules);
    }

    static boolean dolphin(String pet) {
        return pet.toLowerCase(Locale.ROOT).contains("dolphin");
    }

    private MuteRules() {}
}
