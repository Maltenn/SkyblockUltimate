package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ContestRewardPatterns {
    private ContestRewardPatterns() {}

    private static final String NUMBER = "(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)";
    private static final String AMOUNT_FORM = "(?<amount>" + NUMBER + ")";
    private static final String BRACKET_FORM = "(?<bracket>BRONZE|SILVER|GOLD|PLATINUM|DIAMOND)";
    private static final String CROP_FORM = "(?<crop>[\\w'-]+(?: +[\\w'-]+)*)";
    private static final String DATE_FORM = "(?<season>[A-Za-z]+(?: +[A-Za-z]+)?) +(?<day>[0-9]+)"
            + "(?:st|nd|rd|th), +Year +(?<year>" + NUMBER + ")";

    /** Source: SkyHanni FarmingContestApi.kt; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.garden.contests_title",
            "(?:\\((?<page>\\d+)/(?<pages>\\d+)\\) +)?Your +Contests",
            "Your Contests",
            "(1/2) Your Contests",
            "(2/2) Your Contests");

    /** Source: SkyHanni FarmingContestApi.kt; OBSERVED */
    static final TextPattern DATE = TextPattern.of("menu.garden.contest_date",
            DATE_FORM,
            "Spring 31st, Year 494",
            "Early Spring 17th, Year 473",
            "Autumn 31st, Year 472");

    /** Source: SkyHanni FarmingContestApi.kt; OBSERVED */
    static final TextPattern CROP = TextPattern.of("menu.garden.contest_crop",
            CROP_FORM + " +Contest",
            "Carrot Contest",
            "Melon Slice Contest",
            "Sunflower Contest");

    /**
     * Source: no reference; UNVERIFIED. SkyHanni JacobFarmingContestsInventory.kt checks only the prefix.
     * Example constructed from the reference's shape, no reference example.
     */
    static final TextPattern SCORE = TextPattern.of("menu.garden.contest_score",
            "Your +score: +" + AMOUNT_FORM,
            "Your score: 1,240,000");

    /** Source: SkyHanni JacobFarmingContestsInventory.kt and Skyblocker JacobMedalBackground.java; OBSERVED */
    static final TextPattern PLACED = TextPattern.of("menu.garden.contest_placed",
            "You +placed +in +the +" + BRACKET_FORM + " +bracket!",
            "You placed in the BRONZE bracket!",
            "You placed in the SILVER bracket!",
            "You placed in the GOLD bracket!",
            "You placed in the PLATINUM bracket!",
            "You placed in the DIAMOND bracket!");

    /** Source: SkyHanni ContestBracket.kt; OBSERVED. The example is built from its pattern. */
    static final TextPattern THRESHOLD = TextPattern.of("menu.garden.contest_threshold",
            BRACKET_FORM + " +\\(Top +(?<percent>[0-9]{1,2})%\\): +" + AMOUNT_FORM,
            "GOLD (Top 5%): 123,000");

    /** Source: SkyHanni JacobFarmingContestsInventory.kt; OBSERVED */
    static final TextPattern CLAIM = TextPattern.of("menu.garden.contest_claim",
            "Click +to +claim +reward!",
            "Click to claim reward!");

    /** Source: SkyHanni JacobFarmingContestsInventory.kt; OBSERVED */
    static final TextPattern BOOSTED = TextPattern.of("menu.garden.contest_boosted",
            "Contest +boosted +by +Finnegan!",
            "Contest boosted by Finnegan!");

    static final TextPattern CLAIM_OPEN = PayoutPatterns.CLAIM_OPEN;
    static final TextPattern CLAIM_CONTEST = PayoutPatterns.CLAIM_CONTEST;
    static final TextPattern CLAIM_REWARDS = PayoutPatterns.CLAIM_REWARDS;
    static final TextPattern CLAIM_TICKET = PayoutPatterns.CLAIM_TICKET;
    static final TextPattern CLAIM_BOOK = PayoutPatterns.CLAIM_BOOK;
    static final TextPattern CLAIM_MEDAL = PayoutPatterns.CLAIM_MEDAL;
    static final TextPattern CLAIM_BITS = PayoutPatterns.CLAIM_BITS;
    static final TextPattern CLAIM_OVERCLOCKER = PayoutPatterns.CLAIM_OVERCLOCKER;

    /** Source: SkyHanni FarmingPersonalBestGain.kt; OBSERVED */
    static final TextPattern BEST_NEW = TextPattern.of("chat.garden.contest_best_new",
            "\\[NPC] Jacob: You collected " + AMOUNT_FORM + " items! PERSONAL BEST!",
            "[NPC] Jacob: You collected 1,400,694 items! PERSONAL BEST!");

    /** Source: SkyHanni FarmingPersonalBestGain.kt; OBSERVED */
    static final TextPattern BEST_OLD = TextPattern.of("chat.garden.contest_best_old",
            "\\[NPC] Jacob: Your previous Personal Best was " + AMOUNT_FORM + "\\.",
            "[NPC] Jacob: Your previous Personal Best was 1,176,372.");

    /** Source: SkyHanni FarmingPersonalBestGain.kt; OBSERVED */
    static final TextPattern BEST_FORTUNE = TextPattern.of("chat.garden.contest_best_fortune",
            "\\[NPC] Jacob: Your Personal Bests perk is now granting you \\+(?<fortune>[0-9]+(?:\\.[0-9]+)?)(?: *[☘♣\\p{Co}])? +" + CROP_FORM + " Fortune!",
            "[NPC] Jacob: Your Personal Bests perk is now granting you +46.69 Potato Fortune!",
            "[NPC] Jacob: Your Personal Bests perk is now granting you +46.69\uE051 Potato Fortune!");

    static final List<TextPattern> CHAT = List.of(CLAIM_OPEN, CLAIM_CONTEST, CLAIM_REWARDS, CLAIM_TICKET, CLAIM_BOOK,
            CLAIM_MEDAL, CLAIM_BITS, CLAIM_OVERCLOCKER, BEST_NEW, BEST_OLD, BEST_FORTUNE);
    static final List<TextPattern> ALL = List.of(TITLE, DATE, CROP, SCORE, PLACED, THRESHOLD, CLAIM, BOOSTED,
            CLAIM_OPEN, CLAIM_CONTEST, CLAIM_REWARDS, CLAIM_TICKET, CLAIM_BOOK,
            CLAIM_MEDAL, CLAIM_BITS, CLAIM_OVERCLOCKER, BEST_NEW, BEST_OLD, BEST_FORTUNE);
}
