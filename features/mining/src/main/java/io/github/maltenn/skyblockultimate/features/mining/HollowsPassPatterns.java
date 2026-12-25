package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class HollowsPassPatterns {
    /** Source: SkyHanni JoinCrystalHollows.kt (nopass); OBSERVED */
    static final TextPattern NONE = TextPattern.anchored("chat.mining.hollows_no_pass", "Crystal Hollows pass",
            "\\s*You do not have an active Crystal Hollows pass!\\s*",
            "You do not have an active Crystal Hollows pass!");

    /**
     * Gwendolyn right after a purchase. With a pass she wishes good luck instead.
     * Source: SkyHanni JoinCrystalHollows.kt (nowpass); OBSERVED
     */
    static final TextPattern BOUGHT = TextPattern.anchored("chat.mining.hollows_pass_bought", "Gwendolyn",
            "\\[NPC] Gwendolyn: Great! Now hop on into the Minecart and I'll get you on your way!\\s*",
            "[NPC] Gwendolyn: Great! Now hop on into the Minecart and I'll get you on your way!");

    /** Source: Coleweight autorenew.js, for Minecraft 1.8.9, so its wording today is a guess; UNVERIFIED */
    static final TextPattern ENDING = TextPattern.anchored("chat.mining.hollows_pass_ending", "Crystal Hollows",
            "\\s*Your pass to the Crystal Hollows will expire in 1 minute\\b.*",
            "Your pass to the Crystal Hollows will expire in 1 minute");

    /** The lore of a warp in the Fast Travel menu, its lines joined. Source: our live recording 2026-12-14; OBSERVED */
    static final TextPattern FREE = TextPattern.anchored("menu.mining.hollows_free_pass", "free pass to the Crystal",
            ".*\\bYou have a free pass to the Crystal Hollows for helping Dulin!.*",
            "You have a free pass to the Crystal Hollows for helping Dulin!");

    static final List<TextPattern> ALL = List.of(NONE, BOUGHT, ENDING, FREE);

    private HollowsPassPatterns() {}
}
