package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Plain text after legacy colours have been removed. */
@Experimental
public final class StarlynPatterns {
    private StarlynPatterns() {}

    /** The brackets from the lowest up. Source of the rewards: Feesh StarlynContests.kt (Apache-2.0). */
    public static final List<String> BRACKETS = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC",
            "DIVINE", "SPECIAL");

    /** Coupons a bracket pays, the same with both sisters. 0 for an unknown bracket. */
    public static int coupons(String bracket) {
        int rank = BRACKETS.indexOf(bracket);
        return rank < 0 ? 0 : 10 + rank * 5;
    }

    /** Forest Essence a bracket pays. 0 for an unknown bracket. */
    public static int forestEssence(String sister, String bracket) {
        int rank = BRACKETS.indexOf(bracket);
        return rank < 0 ? 0 : 10 + rank * 10 + (sister.equals("Miria") ? 10 : 0);
    }

    private static final String NPC = "^\\[NPC] (?<sister>Agatha|Miria): ";
    // The reference includes a placeholder NPC on these two lines. The block still checks the sender.
    private static final String FOLLOW_UP = "^\\[NPC] (?<sister>[A-Za-z ]+): ";
    private static final String A = "[NPC] Agatha: ";
    private static final String N = "(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?[kKmM]?";
    private static final String EARN = NPC + "You earned a total of (?<points>" + N + ") points?!";
    private static final String CHAT = "chat.foraging.contest_";

    /** Source: SkyHanni CompactStarlynSisters.kt and Feesh FishingProfitTracker.kt; OBSERVED */
    public static final TextPattern BRACKET = TextPattern.of(CHAT + "bracket",
            NPC + "You reached the (?<bracket>COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL) Bracket in my contest!$",
            A + "You reached the COMMON Bracket in my contest!", A + "You reached the UNCOMMON Bracket in my contest!",
            A + "You reached the RARE Bracket in my contest!", A + "You reached the EPIC Bracket in my contest!",
            A + "You reached the LEGENDARY Bracket in my contest!", A + "You reached the SPECIAL Bracket in my contest!",
            "[NPC] Miria: You reached the LEGENDARY Bracket in my contest!");
    /** Source: SkyHanni CompactStarlynSisters.kt; OBSERVED */
    public static final TextPattern POINTS = TextPattern.of(CHAT + "points", EARN + "$",
            A + "You earned a total of 230 points!", A + "You earned a total of 2,506 points!");
    /** Source: SkyHanni CompactStarlynSisters.kt; OBSERVED */
    public static final TextPattern BEST = TextPattern.of(CHAT + "best", EARN + " That's a new PERSONAL BEST!$",
            A + "You earned a total of 700 points! That's a new PERSONAL BEST!",
            A + "You earned a total of 123,700 points! That's a new PERSONAL BEST!");
    /** Source: SkyHanni CompactStarlynSisters.kt; OBSERVED */
    public static final TextPattern PREVIOUS = TextPattern.of(CHAT + "previous",
            FOLLOW_UP + "Your previous Personal Best was (?<previous>" + N + ")\\.$",
            A + "Your previous Personal Best was 687.", A + "Your previous Personal Best was 6,487.",
            "[NPC] Placeholder Name: Your previous Personal Best was 6,487.");
    /** Source: SkyHanni CompactStarlynSisters.kt; OBSERVED */
    public static final TextPattern CLAIM = TextPattern.of(CHAT + "place",
            FOLLOW_UP + "Come see me at (?<place>[^\\r\\n]+) to claim your rewards!$",
            A + "Come see me at Murkwater Loch to claim your rewards!",
            "[NPC] Placeholder Name: Come see me at Murkwater Loch to claim your rewards!");
    /** Source: SkyHanni CompactStarlynSisters.kt; OBSERVED */
    public static final TextPattern COLLECTION = TextPattern.of(CHAT + "collection",
            "^PERSONAL BEST: You increased your (?<wood>[A-Za-z ]+) Collection by (?<logs>" + N
                    + ") during the contest! That's (?<delta>" + N + ") more than your previous best!$",
            "PERSONAL BEST: You increased your Fig Collection by 5,129 during the contest! That's 5,129 more than your previous best!",
            "PERSONAL BEST: You increased your Fig Collection by 129 during the contest! That's 0 more than your previous best!",
            "PERSONAL BEST: You increased your Fig Collection by 434,325,129 during the contest! That's 234,455,129 more than your previous best!");
    /** Source: SkyHanni CompactStarlynSisters.kt; OBSERVED */
    public static final TextPattern SWEEP = TextPattern.of(CHAT + "sweep",
            "^Your total (?:∮|\\p{Co}) ?Sweep is now increased by (?<percent>[0-9]+(?:\\.[0-9]+)?%)!$",
            "Your total ∮ Sweep is now increased by 1.28%!", "Your total ∮ Sweep is now increased by 10%!",
            "Your total \uE023 Sweep is now increased by 10%!");
    /** Source: SkyHanni CompactStarlynSisters.kt; OBSERVED */
    public static final TextPattern RECORD = TextPattern.of(CHAT + "record",
            NPC + "PERSONAL BEST! You've surpassed your previous record of (?<logs>" + N
                    + ") (?<wood>.+) logs? collected in my Contest!$",
            A + "PERSONAL BEST! You've surpassed your previous record of 5129 Fig logs collected in my Contest!",
            A + "PERSONAL BEST! You've surpassed your previous record of 5,129 Fig logs collected in my Contest!",
            A + "PERSONAL BEST! You've surpassed your previous record of 1,235,129 Fig logs collected in my Contest!",
            A + "PERSONAL BEST! You've surpassed your previous record of 129 Fig logs collected in my Contest!",
            A + "PERSONAL BEST! You've surpassed your previous record of 2,678 Mangrove logs collected in my Contest!",
            A + "PERSONAL BEST! You've surpassed your previous record of 22,989 Fig logs collected in my Contest!");
    /** Source: SkyHanni CompactStarlynSisters.kt; OBSERVED */
    public static final TextPattern KEEP = TextPattern.of(CHAT + "keep", NPC + "Keep it up!$", A + "Keep it up!");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED */
    public static final TextPattern TIMER = TextPattern.of("sidebar.foraging.contest",
            "^(?<sister>Agatha|Miria)'s Contest (?<minutes>[0-9]{1,2})m(?<seconds>[0-5]?[0-9])s$",
            "Agatha's Contest 5m28s", "Miria's Contest 0m35s");
    /** Source: SkyHanni TabWidget.kt; OBSERVED */
    public static final TextPattern WIDGET = TextPattern.of("tab.foraging.contest",
            "^(?<sister>Agatha|Miria)'s Contest:.*$", "Agatha's Contest:", "Miria's Contest:");
}
