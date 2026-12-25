package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class FamePatterns {
    private static final String NAME = "(?<rank>\\p{L}+(?: \\p{L}+)*)";

    /** The button in the Booster Cookie menu. Source: SBU 2026-12-14-menus; VERIFIED */
    static final TextPattern BUTTON = TextPattern.of("menu.items.fame_button", "Fame Rank", "Fame Rank");
    /** The button in the Booster Cookie menu. Source: SBU 2026-12-14-menus; VERIFIED */
    static final TextPattern BITS = TextPattern.of("menu.items.bits_button", "Bits", "Bits");

    /** Source: SkyHanni BitsApi.kt data.bits.gui.sbmenufamerank, also read by everyday bits.rank;
     * OBSERVED and VERIFIED in SBU 2026-12-14-menus. */
    static final TextPattern RANK = TextPattern.of("menu.items.fame_rank", "Your rank: " + NAME,
            "Your rank: Councilor", "Your rank: Attaché", "Your rank: Famous Player");
    /** Source: SkyHanni BitsApi.kt communityshopfamerank, also read by everyday bits.rank; OBSERVED */
    static final TextPattern SHOP = TextPattern.of("menu.items.fame_shop_rank", "Fame Rank: " + NAME,
            "Fame Rank: Attaché", "Fame Rank: Citizen");
    /** Source: SBU 2026-12-14-menus; VERIFIED */
    static final TextPattern TOTAL = TextPattern.of("menu.items.fame_total", "Your total: (?<fame>[\\d,]+) Fame",
            "Your total: 86,820,000 Fame", "Your total: 0 Fame");
    /** Source: SBU 2026-12-14-menus; VERIFIED */
    static final TextPattern NEXT = TextPattern.of("menu.items.fame_next", "Next rank: " + NAME,
            "Next rank: Minister", "Next rank: Famous Player");
    /** Source: SBU 2026-12-14-menus; VERIFIED for M. UNVERIFIED k, decimals and B (no reference). */
    static final TextPattern BAR = TextPattern.of("menu.items.fame_progress",
            "(?<have>[\\d,]+)/(?<need>\\d+(?:\\.\\d+)?[kMB]?)",
            "86,820,000/100M", "12,000/20k", "900,000/1.5M", "450,000,000/500M");
    /** Source: SBU 2026-12-14-menus; VERIFIED */
    static final TextPattern MULT = TextPattern.of("menu.items.fame_multiplier",
            "Bits Multiplier: (?<mult>\\d+(?:\\.\\d+)?)x", "Bits Multiplier: 2.592x", "Bits Multiplier: 1x");
    /** Source: SBU 2026-12-14-menus; VERIFIED */
    static final TextPattern VOTES = TextPattern.of("menu.items.fame_votes", "Election Votes: (?<votes>\\d+)",
            "Election Votes: 100", "Election Votes: 1");
    /** Source: SBU 2026-12-14-menus; VERIFIED */
    static final TextPattern COOKIE = TextPattern.of("menu.items.fame_per_cookie",
            "Per Cookie: \\+(?<bits>[\\d,]+) bits available", "Per Cookie: +12,442 bits available");
    /** Source: SkyHanni BitsApi.kt data.bits.chat.rankup.rank, also read by everyday bits.rank_up; OBSERVED */
    static final TextPattern UP = TextPattern.anchored("chat.items.fame_rank_up", "FAME RANK UP",
            "\\s*FAME RANK UP +" + NAME + "\\s*", "  FAME RANK UP Statesperson", "  FAME RANK UP Famous Player");
    /** Source: Skyblocker BitsHelper.java TITLE_PATTERN; VERIFIED Community Shop in
     * 2026-12-14_09-51-05.jsonl, UNVERIFIED Bits Shop (no reference example). */
    static final TextPattern TITLE = TextPattern.of("menu.items.bits_shop_title",
            ".*(?:Community Shop|Bits Shop).*", "Community Shop", "Bits Shop");

    static final List<TextPattern> ALL = List.of(BUTTON, BITS, RANK, SHOP, TOTAL, NEXT, BAR, MULT, VOTES, COOKIE, UP, TITLE);
}
