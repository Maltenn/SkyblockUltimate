package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CompactorPatterns {
    private CompactorPatterns() {}

    /** Source: Skyblocker CompactorDeletorPreview.java and SkyHanni PersonalCompactorOverlay.kt; OBSERVED */
    static final TextPattern ID = TextPattern.of("item.compactor.id",
            "PERSONAL_(?<type>COMPACTOR|DELETOR)_(?<tier>[0-9]+)",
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

    static final List<TextPattern> ALL = List.of(ID, SLOT_FIELD, ACTIVE_FIELD);
}
