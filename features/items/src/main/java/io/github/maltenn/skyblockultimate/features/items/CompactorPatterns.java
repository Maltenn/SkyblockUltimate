package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CompactorPatterns {
    private CompactorPatterns() {}

    /** Source: Skyblocker CompactorDeletorPreview.java and SkyHanni PersonalCompactorOverlay.kt. The compactor
     * of a skill is in Hypixel's item list and in our recordings of an Accessory Bag (2026-12-17); OBSERVED */
    static final TextPattern ID = TextPattern.of("item.compactor.id",
            "PERSONAL_(?<type>COMPACTOR|DELETOR)_(?:(?<skill>[A-Z]+)_)?(?<tier>[0-9]+)",
            "PERSONAL_COMPACTOR_FARMING_4000", "PERSONAL_COMPACTOR_HUSBANDRY_4000",
            "PERSONAL_COMPACTOR_4000", "PERSONAL_COMPACTOR_7000", "PERSONAL_DELETOR_5000",
            "PERSONAL_DELETOR_6000", "PERSONAL_DELETOR_7000");

    /** Source: Skyblocker CompactorDeletorPreview.java and SkyHanni PersonalCompactorOverlay.kt; OBSERVED */
    static final TextPattern SLOT_FIELD = TextPattern.of("item.compactor.slot_field",
            "personal_(?<kind>compact|deletor)_(?<slot>[0-9]+)",
            "personal_compact_0", "personal_compact_11", "personal_deletor_3");

    /** Source: SkyHanni SkyBlockItemModifierUtils.kt (getPersonalCompactorActive) and Skyblocker
     * CompactorDeletorPreview.java read PERSONAL_DELETOR_ACTIVE on both kinds (OBSERVED); CompactorReading falls back
     * to it. PERSONAL_COMPACTOR_ACTIVE: no reference; UNVERIFIED */
    static final TextPattern ACTIVE_FIELD = TextPattern.of("item.compactor.active_field",
            "PERSONAL_(?<kind>DELETOR|COMPACTOR)_ACTIVE",
            "PERSONAL_DELETOR_ACTIVE", "PERSONAL_COMPACTOR_ACTIVE");

    /** Source: SkyHanni pull request 6633 (PersonalCompactorOverlay.kt), no other mod reads this menu; OBSERVED */
    static final TextPattern SKILL_TITLE = TextPattern.of("menu.items.skill_compactor",
            "(?:\\((?<page>[0-9]+)/(?<pages>[0-9]+)\\) )?Personal (?<skill>[A-Za-z]+) Compactor",
            "(1/2) Personal Farming Compactor", "Personal Mining Compactor");

    /** Source: SkyHanni pull request 6633 (PersonalCompactorOverlay.kt), no other mod reads this menu; OBSERVED */
    static final TextPattern SKILL_ENABLED = TextPattern.of("lore.items.skill_compactor_enabled", "ENABLED", "ENABLED");

    static final List<TextPattern> ALL = List.of(ID, SLOT_FIELD, ACTIVE_FIELD, SKILL_TITLE, SKILL_ENABLED);
}
