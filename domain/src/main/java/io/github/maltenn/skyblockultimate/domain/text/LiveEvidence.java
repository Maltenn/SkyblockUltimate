package io.github.maltenn.skyblockultimate.domain.text;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The patterns that our own live recordings contain (testkit {@code recordings/live/}), so their
 * confidence is {@link Confidence#VERIFIED}. {@code LiveRecordingsTest} fails if a key here has no
 * live recording behind it, and its coverage report lists the keys that can be added.
 */
public final class LiveEvidence {
    /** Where the evidence comes from, shown as the pattern's source. */
    public static final String SOURCE = "live recordings 2026-12-14 (menus, guide-1 and guide-2 in testkit recordings/live)";

    private static final Set<String> VERIFIED = Set.of(
            "sidebar.server", "sidebar.date", "sidebar.time", "sidebar.area_after_time", "sidebar.purse", "sidebar.bits",
            "sidebar.footer",
            "sidebar.profile_mode", "sidebar.copper", "sidebar.sowdust", "sidebar.motes",
            "sidebar.north_stars", "sidebar.objective", "menu.crafted_minions",
            "menu.minion", "menu.auction_house", "menu.auctions_browser",
            "menu.community_shop", "menu.hub_selector", "menu.slayer_rng",
            "menu.slayer", "menu.pets", "menu.wardrobe",
            "menu.accessory_bag", "menu.equipment_and_stats", "menu.museum",
            "menu.enchant_item", "menu.anvil", "menu.croesus",
            "menu.party_finder", "menu.contacts", "menu.composter", "menu.composter_upgrades",
            "menu.heart_of_the_forest", "menu.melody", "menu.harp",
            "menu.loadouts", "menu.confirm",
            "tab.players_header", "tab.info_header", "tab.known_widget", "tab.area", "tab.profile",
            "tab.skyblock_level", "tab.gems", "tab.fairy_souls", "tab.bank",
            "menu.skyblock_menu", "menu.your_skills", "menu.skill", "menu.collections", "menu.collection_category",
            "menu.collection", "menu.bestiary", "menu.bazaar_category", "menu.bazaar_item", "menu.bank",
            "menu.bank_deposit", "menu.bank_withdrawal", "menu.bank_upgrades", "menu.booster_cookie", "menu.calendar", "menu.fast_travel",
            "menu.profile_management", "menu.skyblock_leveling", "menu.fairy_souls", "menu.garden_upgrades",
            "chat.profile.joined", "chat.profile.id",
            // Audit 2026-12-21: the coverage report found these in the same recordings.
            "chat.fold.separators", "chat.fold.travel", "chat.fold.presence", "chat.fold.lobby", "chat.fold.ads",
            "chat.fold.sky_mall", "actionbar.skyblock_xp", "tab.pet.header");

    private LiveEvidence() {
    }

    /**
     * The keys that Marc's own recordings contain ({@code proven.tsv}). Those recordings stay on that PC, so no test can play
     * them and the keys keep their confidence; the recording guide only stops asking for them.
     */
    public static Set<String> recorded() {
        try (InputStream in = LiveEvidence.class.getResourceAsStream("/skyblockultimate/proven.tsv")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(line -> !line.startsWith("#"))
                    .map(line -> line.substring(0, line.indexOf('\t'))).collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
