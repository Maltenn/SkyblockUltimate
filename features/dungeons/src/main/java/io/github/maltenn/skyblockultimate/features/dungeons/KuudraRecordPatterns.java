package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class KuudraRecordPatterns {
    private KuudraRecordPatterns() {}

    /** Source: SkyHanni KuudraApi.kt kuudrachest, Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern CHEST = TextPattern.of("menu.dungeon.kuudra_chest",
            "^(?<kind>Paid|Free) Chest(?: Chest)?$",
            "Paid Chest", "Paid Chest Chest", "Free Chest", "Free Chest Chest");
}
