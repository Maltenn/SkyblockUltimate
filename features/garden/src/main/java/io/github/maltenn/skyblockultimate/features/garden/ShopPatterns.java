package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ShopPatterns {
    private ShopPatterns() {}

    private static final String KEY = "menu.garden.shop_";
    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)";
    private static final String SPACE = " +(?:\\p{Co} +)?";
    private static final String UNIT = "(?<amount>" + NUMBER + ")" + SPACE;
    private static final String MEDALS = "(?i:(?<tier>Gold|Silver|Bronze) +medals?)(?: +x(?<amount>" + NUMBER + "))?";

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni AnitaMedalProfit.kt; VERIFIED */
    static final TextPattern ANITA = TextPattern.of(KEY + "anita", "Anita", "Anita");
    /** Source: SkyHanni SkyMartBrassPrice.kt; OBSERVED for the prefix. The page names are SkyMart items in our recording, not titles we saw. */
    static final TextPattern SKY = TextPattern.of(KEY + "skymart", "(?:\\((?<number>\\d+)/\\d+\\) +)?SkyMart +(?<page>\\S.*)",
            "SkyMart Farming Essentials", "SkyMart Pests", "(1/2) SkyMart Farming Essentials");
    /** Source: SkyHanni PesthunterProfit.kt; OBSERVED (our recording has it only as an item name) */
    static final TextPattern PHILLIP = TextPattern.of(KEY + "pesthunter", "Pesthunter's Wares", "Pesthunter's Wares");
    /** Source: SkyHanni LoreCostUtils.kt trade.click; OBSERVED. "Click to trade!" is also in our recording. */
    static final TextPattern CLICK = TextPattern.of(KEY + "click",
            "You can't afford this upgrade!|(?:Left )?Click to (?:buy|trade|donate|bake|level up|unlock)!",
            "Click to trade!", "Click to buy!", "Click to unlock!", "Left Click to unlock!",
            "You can't afford this upgrade!", "Click to bake!", "Click to level up!", "Click to donate!");
    /** Source: SkyHanni SkyblockCurrency.kt utils.currency.amount; OBSERVED. Copper is the old name of Brass. */
    static final TextPattern BRASS = TextPattern.of(KEY + "brass", UNIT + "(?:Brass|Copper)",
            "250 Copper", "250 Brass", "1,500 Brass");
    /** Source: SkyHanni SkyblockCurrency.kt utils.currency.amount; OBSERVED */
    static final TextPattern PESTS = TextPattern.of(KEY + "pests", UNIT + "Pests?", "40 Pests", "1 Pest", "1,500 Pests");
    /** Source: SkyHanni SkyblockCurrency.kt utils.currency.amount, the Kernel examples are built from it; UNVERIFIED */
    static final TextPattern KERNELS = TextPattern.of(KEY + "kernels", UNIT + "Kernels?", "25 Kernels", "1 Kernel", "1,000 Kernels");
    /** Source: SkyHanni CurrencyApi.kt kernel.amount; OBSERVED */
    static final TextPattern OWN_KERNELS = TextPattern.anchored(KEY + "own_kernels", "Your Kernels: ",
            "Your Kernels: (?<amount>" + NUMBER + ")", "Your Kernels: 12", "Your Kernels: 1,204");
    /** Source: SkyHanni CurrencyApi.kt kernel.gain; OBSERVED */
    static final TextPattern KERNEL_GAIN = TextPattern.of("chat.garden.kernel_gain",
            "\\[NPC] [\\w ]+: Thanks for the donation! I've added a Kernel to your purse\\.",
            "[NPC] Feast Chef Ted: Thanks for the donation! I've added a Kernel to your purse.");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni SkyblockCurrency.kt; VERIFIED */
    static final TextPattern MEDAL = TextPattern.of(KEY + "medal", MEDALS, "Silver medal x2", "Gold medal", "Gold medal x2");
    /** Source: SkyHanni SkyblockCurrency.kt utils.currency.amount; OBSERVED */
    static final TextPattern COINS = TextPattern.of(KEY + "coins", "(?<amount>" + NUMBER + "(?:\\.\\d+)?)" + SPACE + "Coins?",
            "1,940,000 Coins", "29.1 Coins", "1 Coin");
    /** Source: SkyHanni UtilsPatterns.kt item.amount.front and item.amount.behind, ItemUtilsTest.kt; OBSERVED. The ™ is in item names of our recording. */
    static final TextPattern ITEM = TextPattern.of(KEY + "item",
            "(?!(?i:gold|silver|bronze) +(?i:medals?)(?: +x[\\d,]+)?$)(?![\\d,]+x .* x[\\d,]+$)"
                    + "(?:(?<before>" + NUMBER + ")x +)?(?<name>\\p{Lu}[\\p{L}'’™\\-]*(?: +[\\p{L}'’™\\-]+)*)"
                    + "(?: +x(?<after>" + NUMBER + "))?",
            "Jacob's Ticket x32", "Hoe of Greatest Tilling", "Delicate V", "1x Enchanted Sugar Cane", "8x Enchanted Pork",
            "InfiniDirt™ Wand");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni CurrencyApi.kt medal.amount; VERIFIED */
    static final TextPattern TOTAL = TextPattern.of("sidebar.garden.medals",
            "(?<tier>GOLD|SILVER|BRONZE) +medals: +(?<amount>" + NUMBER + ")",
            "GOLD medals: 174", "SILVER medals: 16", "BRONZE medals: 6", "SILVER medals: 1,154");

    static final List<TextPattern> ALL = List.of(ANITA, SKY, PHILLIP, CLICK, BRASS, PESTS, KERNELS, OWN_KERNELS, KERNEL_GAIN, MEDAL, COINS, ITEM, TOTAL);
}
