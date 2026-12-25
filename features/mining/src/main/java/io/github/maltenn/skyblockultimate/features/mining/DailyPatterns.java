package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class DailyPatterns {
    /** Source: SkyHanni KingTalismanHelper.kt; OBSERVED */
    static final TextPattern TALISMAN = TextPattern.anchored("chat.mining.king_talisman", "King Talisman",
            "You have received a King Talisman!", "You have received a King Talisman!");

    /** Source: SkyHanni KingTalismanHelper.kt; OBSERVED */
    static final TextPattern COMMISSIONS = TextPattern.of("menu.mining.commissions", "Commissions", "Commissions");

    /** Source: SkyHanni DiscordLocationKey.kt; OBSERVED */
    static final TextPattern PALACE = TextPattern.of("area.mining.royal_palace", "Royal Palace", "Royal Palace");

    // Accepting either apostrophe in both contractions is our extension.
    /** Source: SkyHanni StarCultAchievement.kt; OBSERVED */
    static final TextPattern ATTENDED = TextPattern.anchored("chat.mining.cult_attended",
            "meetings of the Cult of the Fallen Star",
            "\\[NPC] Dalir: You[’']ve now attended (?<count>[\\d,]+) meetings of the Cult of the Fallen Star!"
                    + " As a reward, here[’']s some Starfall!",
            "[NPC] Dalir: You’ve now attended 8 meetings of the Cult of the Fallen Star! As a reward, here's some Starfall!",
            "[NPC] Dalir: You’ve now attended 4 meetings of the Cult of the Fallen Star! As a reward, here's some Starfall!");

    /** Source: SkyHanni DonExpressoFeedingReminder.kt; OBSERVED */
    static final TextPattern DON_FULL = TextPattern.anchored("chat.mining.don_full", "[NPC] Don Expresso: ",
            "\\[NPC] Don Expresso: I DON'T FEEL SO GOOD\\.\\.\\.", "[NPC] Don Expresso: I DON'T FEEL SO GOOD...");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED */
    static final TextPattern REMAINING = TextPattern.of("sidebar.mining.gourmand_remaining",
            "Remaining: (?:(?<left>[\\d,]+) Tasty Mithril|(?<full>FULL))",
            "Remaining: 80 Tasty Mithril", "Remaining: FULL");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED. The example without a tail is ours. */
    static final TextPattern YOURS = TextPattern.of("sidebar.mining.gourmand_yours",
            "Your Tasty Mithril: (?<yours>[\\d,]+)(?: .*)?", "Your Tasty Mithril: 70 (+70)", "Your Tasty Mithril: 70");

    /**
     * Tickets handed in, with their share of the pool. The form without the share is ours.
     * Source: SkyHanni 9.8.0 ScoreboardPattern.kt, Custom Scoreboard MiningEvent.kt; OBSERVED
     */
    static final TextPattern TICKETS = TextPattern.anchored("sidebar.mining.raffle_tickets", "Tickets: ",
            "Tickets: (?<tickets>[\\d,]+)(?: \\([\\d.,]+%\\))?", "Tickets: 8 (17.4%)", "Tickets: 12 (100%)", "Tickets: 0");

    static final List<TextPattern> ALL = List.of(TALISMAN, COMMISSIONS, PALACE, ATTENDED, DON_FULL, REMAINING, YOURS,
            TICKETS);

    private DailyPatterns() {}
}
