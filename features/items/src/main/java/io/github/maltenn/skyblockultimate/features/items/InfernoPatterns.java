package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class InfernoPatterns {
    private InfernoPatterns() {}

    /** Source: SkyHanni MinionFeatures.kt; OBSERVED */
    static final TextPattern EMPTY = TextPattern.of("chat.items.eyedrops_empty",
            "You applied the eyedrops on the minion and ran out!",
            "You applied the eyedrops on the minion and ran out!");
    /** The line every minion fuel starts with. Source: recording 2026-12-14_09-51-05 (Enchanted Coal, Catalyst, Plasma Bucket, Foul Flesh); VERIFIED */
    static final TextPattern ANY_FUEL = TextPattern.of("lore.items.minion_fuel", "Minion Fuel", "Minion Fuel");
    /** The name all fifteen fuels share. Source: Skysoft items.json; OBSERVED */
    static final TextPattern FUEL = TextPattern.of("menu.minion.inferno_fuel",
            "Inferno Minion Fuel", "Inferno Minion Fuel");
    /** Source: Skysoft items.json; OBSERVED */
    static final TextPattern SPEED = TextPattern.of("menu.minion.fuel_speed",
            "Speed multiplier: (?<speed>10|15|20)x",
            "Speed multiplier: 10x", "Speed multiplier: 15x", "Speed multiplier: 20x");
    /** Source: Skysoft items.json; OBSERVED */
    static final TextPattern SPECIALTY = TextPattern.of("menu.minion.fuel_specialty",
            "Specialty: (?<name>Blaze Rod|Crude Gabagool|Glowstone Dust|Magma Cream|Nether Wart)",
            "Specialty: Blaze Rod", "Specialty: Crude Gabagool", "Specialty: Glowstone Dust",
            "Specialty: Magma Cream", "Specialty: Nether Wart");
}
