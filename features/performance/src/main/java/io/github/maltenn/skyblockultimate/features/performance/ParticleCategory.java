package io.github.maltenn.skyblockultimate.features.performance;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Visual families from the 26.4 particle registry, independent of server abilities. */
enum ParticleCategory {
    EXPLOSIONS("explosion", "explosion_emitter", "flash"),
    SMOKE_FIRE("smoke", "large_smoke", "white_smoke", "campfire_cosy_smoke", "campfire_signal_smoke",
            "flame", "small_flame", "soul_fire_flame", "copper_fire_flame", "lava", "ash", "white_ash"),
    HITS("crit", "enchanted_hit", "damage_indicator", "sweep_attack"),
    SPELLS("witch", "effect", "entity_effect", "instant_effect", "enchant", "portal", "reverse_portal",
            "end_rod", "dragon_breath"),
    DUST("dust", "dust_color_transition", "dust_plume"),
    PUFFS("poof", "cloud"),
    HEARTS_NOTES("heart", "note", "happy_villager", "angry_villager"),
    AMBIENT("dripping_lava", "dripping_water", "dripping_honey", "dripping_dripstone_lava",
            "dripping_dripstone_water", "dripping_obsidian_tear", "warped_spore", "crimson_spore",
            "spore_blossom_air", "falling_spore_blossom", "cherry_leaves", "pale_oak_leaves",
            "red_poplar_leaves", "orange_poplar_leaves", "yellow_poplar_leaves", "tinted_leaves",
            "firefly", "rain", "snowflake", "mycelium"),
    BLOCKS("block", "block_crumble", "dust_pillar", "falling_dust", "item");

    final String suffix = name().toLowerCase(Locale.ROOT);
    final Set<String> ids;

    ParticleCategory(String... names) {
        ids = Arrays.stream(names).map(name -> "minecraft:" + name).collect(Collectors.toUnmodifiableSet());
    }
}
