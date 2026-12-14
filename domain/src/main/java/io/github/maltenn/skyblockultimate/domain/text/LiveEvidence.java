package io.github.maltenn.skyblockultimate.domain.text;

import java.util.Set;

/**
 * The patterns that our own live recordings contain (testkit {@code recordings/live/}), so their
 * confidence is {@link Confidence#VERIFIED}. {@code LiveRecordingsTest} fails if a key here has no
 * live recording behind it, and its coverage report lists the keys that can be added.
 */
public final class LiveEvidence {
    /** Where the evidence comes from, shown as the pattern's source. */
    public static final String SOURCE = "live recording 2026-12-14 (testkit recordings/live)";

    private static final Set<String> VERIFIED = Set.of(
            "sidebar.server", "sidebar.date", "sidebar.time", "sidebar.area_after_time", "sidebar.purse", "sidebar.bits",
            "sidebar.footer",
            "tab.players_header", "tab.info_header", "tab.known_widget", "tab.area", "tab.profile",
            "tab.skyblock_level", "tab.gems", "tab.fairy_souls", "tab.bank",
            "menu.skyblock_menu", "menu.your_skills", "menu.skill", "menu.collections", "menu.collection_category",
            "menu.collection", "menu.bestiary", "menu.bazaar_category", "menu.bazaar_item", "menu.bank",
            "menu.bank_deposit", "menu.bank_withdrawal", "menu.booster_cookie", "menu.calendar", "menu.fast_travel",
            "menu.profile_management", "menu.skyblock_leveling", "menu.fairy_souls", "menu.garden_upgrades",
            "chat.profile.joined", "chat.profile.id");

    private LiveEvidence() {
    }

    /** {@link Confidence#VERIFIED} if a live recording contains the key, else {@code otherwise}. */
    public static Confidence confidence(String key, Confidence otherwise) {
        return VERIFIED.contains(key) ? Confidence.VERIFIED : otherwise;
    }

    /** The live recording for a verified key, else {@code otherwise}. */
    public static String source(String key, String otherwise) {
        return VERIFIED.contains(key) ? SOURCE : otherwise;
    }
}
