package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ScrapPatterns {
    /** Source: SkyHanni MiningNotifications.kt (mining.notifications.scrapdrop); OBSERVED */
    static final TextPattern FOUND = TextPattern.anchored("chat.mining.scrap_found", "You found a Suspicious Scrap",
            "\\s*EXCAVATOR! You found a Suspicious Scrap!\\s*", "EXCAVATOR! You found a Suspicious Scrap!");

    /** Source: SkyHanni HotmApi.kt (MayhemPerk.SCRAP_CHANCE); OBSERVED */
    static final TextPattern MAYHEM = TextPattern.anchored("chat.mining.mayhem_scrap", "Suspicious Scrap chance was buffed",
            "\\s*Your Suspicious Scrap chance was buffed by your Mineshaft Mayhem perk!\\s*",
            "Your Suspicious Scrap chance was buffed by your Mineshaft Mayhem perk!");

    static final List<TextPattern> ALL = List.of(FOUND, MAYHEM);

    private ScrapPatterns() {}
}
