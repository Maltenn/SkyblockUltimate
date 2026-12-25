package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** What commissions and Abiphone calls say. Plain text. */
final class CallPatterns {
    private CallPatterns() {}

    /**
     * No colon in the name: a player who types this line has "Name: " or "Party > Name: " before it.
     * Source: SkyHanni MiningCommissionsBlocksColor.kt mining.commissions.complete, Skyblocker CallMismyla.java; OBSERVED
     */
    static final TextPattern COMPLETE = TextPattern.anchored("chat.mining.commission_complete", "Commission Complete!",
            "(?<name>[^:]+) Commission Complete! Visit the King to claim your rewards!\\s*",
            "CITRINE GEMSTONE COLLECTOR Commission Complete! Visit the King to claim your rewards!");

    /**
     * Skyblocker takes any "[NPC] Fred: ✆ " line with a scrambled part (§k) for a bad signal. Plain text has lost that
     * mark, so the four sentences are matched. They only stand in Skyblocker RedialOnBadSignalTest.java, taken from the
     * wiki, and whether the scrambled letters are the real ones is not known; UNVERIFIED. Playtest: mining.commission_calls
     */
    static final TextPattern BAD_SIGNAL = TextPattern.anchored("chat.mining.bad_signal", "[NPC] Fred: ✆",
            "\\[NPC] Fred: ✆ (?:I'm not interested in extending my anvil warranty\\."
                    + "|All I hear is crackling, the signal is really bad down here\\."
                    + "|What are you saying, the forge is in the omelette\\?\\?\\?"
                    + "|You're breaking up, I CAN'T HEAR YOU!)\\s*",
            "[NPC] Fred: ✆ I'm not interested in extending my anvil warranty.",
            "[NPC] Fred: ✆ All I hear is crackling, the signal is really bad down here.",
            "[NPC] Fred: ✆ What are you saying, the forge is in the omelette???",
            "[NPC] Fred: ✆ You're breaking up, I CAN'T HEAR YOU!");

    /** An own contact in the Abiphone. Source: live recording 2026-12-17 (Abiphone XIII Jade); VERIFIED */
    static final TextPattern CALLABLE = TextPattern.of("menu.contacts.callable", "Left-click to call!",
            "Left-click to call!");

    /** Source: Skyblocker CommissionHighlight.java (COMPLETED), SkyOcean CommissionHighlighter.kt (last line); OBSERVED */
    static final TextPattern CLAIM = TextPattern.of("menu.mining.commission_claim",
            "\\s*(?:.*\\bCOMPLETED\\b.*|Click to claim rewards!)\\s*", "COMPLETED", "Click to claim rewards!");

    /** The last lore line of an open commission. Source: SkyOcean CommissionHighlighter.kt ("0%"); OBSERVED */
    static final TextPattern PERCENT = TextPattern.of("menu.mining.commission_percent",
            "(?:.*\\s)?(?<pct>\\d{1,3})(?:\\.\\d+)?%\\s*", "0%");

    /** Source: SkyHanni DiscordLocationKey.kt; OBSERVED */
    static final TextPattern FORGE = TextPattern.of("area.mining.forge", "The Forge|Forge Basin",
            "The Forge", "Forge Basin");
}
