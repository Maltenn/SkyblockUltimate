package io.github.maltenn.skyblockultimate.features.garden;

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

    /**
     * Source: no reference; UNVERIFIED. Shape from SkyHanni ContestBracket.kt.
     * Example constructed from the reference's shape, no reference example.
     */
    static final TextPattern THRESHOLD = TextPattern.of("menu.garden.contest_threshold",
            BRACKET_FORM + " +\\(Top +(?<percent>[0-9]{1,2})%\\): +" + AMOUNT_FORM,
            "GOLD (Top 5%): 123,000");

    /** Source: SkyHanni JacobFarmingContestsInventory.kt; OBSERVED */
    static final TextPattern CLAIM = TextPattern.of("menu.garden.contest_claim",
            "Click +to +claim +reward!",
            "Click to claim reward!");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    static final TextPattern CLAIM_OPEN = TextPattern.of("chat.garden.contest_claim_open",
            "\\s*FARMING CONTEST REWARDS CLAIMED\\s*",
            "  FARMING CONTEST REWARDS CLAIMED");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    static final TextPattern CLAIM_CONTEST = TextPattern.of("chat.garden.contest_claim_contest",
            "\\s*» " + CROP_FORM + " Contest on " + DATE_FORM + "\\s*",
            "   » Sunflower Contest on Autumn 31st, Year 472",
            "   » Melon Slice Contest on Early Spring 17th, Year 473");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    static final TextPattern CLAIM_REWARDS = TextPattern.of("chat.garden.contest_claim_rewards",
            "\\s*REWARDS\\s*",
            "  REWARDS");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    static final TextPattern CLAIM_TICKET = TextPattern.of("chat.garden.contest_claim_ticket",
            "\\s*(?<type>Jacob's|Carnival) Ticket(?: x" + AMOUNT_FORM + ")?\\s*",
            "    Jacob's Ticket x271",
            "    Carnival Ticket x21",
            "    Carnival Ticket");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    static final TextPattern CLAIM_BOOK = TextPattern.of("chat.garden.contest_claim_book",
            "\\s*" + AMOUNT_FORM + "x Turbo-(?<crop>\\S+) I Book\\s*",
            "    1x Turbo-Cacti I Book",
            "    1x Turbo-Pumpkin I Book",
            "    4x Turbo-Wheat I Book",
            "    6x Turbo-Mushrooms I Book",
            "    1x Turbo-Warts I Book",
            "    1x Turbo-Sunflower I Book");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    static final TextPattern CLAIM_MEDAL = TextPattern.of("chat.garden.contest_claim_medal",
            "\\s*\\+" + AMOUNT_FORM + " (?<tier>gold|silver|bronze) medals?\\s*",
            "    +8 gold medals",
            "    +7 silver medals",
            "    +5 bronze medals",
            "    +1 gold medal");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    static final TextPattern CLAIM_BITS = TextPattern.of("chat.garden.contest_claim_bits",
            "\\s*\\+" + AMOUNT_FORM + " Bits\\s*",
            "    +2,293 Bits");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    static final TextPattern CLAIM_OVERCLOCKER = TextPattern.of("chat.garden.contest_claim_overclocker",
            "\\s*Overclocker 3000(?: x" + AMOUNT_FORM + ")?\\s*",
            "    Overclocker 3000",
            "    Overclocker 3000 x4");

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
    static final List<TextPattern> ALL = List.of(TITLE, DATE, CROP, SCORE, PLACED, THRESHOLD, CLAIM,
            CLAIM_OPEN, CLAIM_CONTEST, CLAIM_REWARDS, CLAIM_TICKET, CLAIM_BOOK,
            CLAIM_MEDAL, CLAIM_BITS, CLAIM_OVERCLOCKER, BEST_NEW, BEST_OLD, BEST_FORTUNE);
}
