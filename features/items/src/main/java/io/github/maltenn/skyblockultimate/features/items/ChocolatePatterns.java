package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ChocolatePatterns {
    private ChocolatePatterns() {}

    private static final String NUMBER = "(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)";
    private static final String AMOUNT = "(?<amount>" + NUMBER + ") +(?:\\p{Co} *)?Chocolate";

    /** Source: SkyHanni CFShopPrice.kt (shop.title); OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.chocolate_shop.title", "Chocolate Shop", "Chocolate Shop");
    /** Source: SkyHanni UtilsPatterns.kt (inventory.shopoptions); OBSERVED */
    static final TextPattern OPTIONS = TextPattern.of("menu.chocolate_shop.options",
            "Shop Trading Options", "Shop Trading Options");
    /** Source: SkyHanni CFShopPrice.kt (back button); OBSERVED */
    static final TextPattern BACK = TextPattern.of("menu.chocolate_shop.back", "To Chocolate Shop", "To Chocolate Shop");
    /** Source: SkyHanni HoppityApi.kt (hoppity.inventory); OBSERVED */
    static final TextPattern HOPPITY = TextPattern.of("menu.hoppity_shop.title", "Hoppity", "Hoppity");
    /** Source: SkyHanni SkyblockCurrency.kt (utils.currency.amount), Skyblocker ChocolateFactorySolver.java; OBSERVED */
    static final TextPattern COST = TextPattern.of("menu.chocolate_shop.cost", AMOUNT,
            "46,559,892,200 Chocolate", "250,000,000 Chocolate");
    /** Source: SkyHanni CFShopPrice.kt (shop.spent); OBSERVED */
    static final TextPattern SPENT = TextPattern.of("menu.chocolate_shop.spent",
            "Chocolate Spent: (?<amount>" + NUMBER + ")", "Chocolate Spent: 0", "Chocolate Spent: 1,250,000,000");
    /** Source: recording 2026-12-14_09-51-05 slot 13, Skyblocker ChocolateFactorySolver.java; VERIFIED */
    static final TextPattern BALANCE = TextPattern.of("menu.chocolate_factory.balance", AMOUNT, "55,517,206,796 Chocolate");
    /** Source: recording 2026-12-14_09-51-05 slot 13, SkyHanni CFDataLoader.kt (chocolate.persecond); VERIFIED */
    static final TextPattern RATE = TextPattern.of("menu.chocolate_factory.rate",
            "(?<rate>" + NUMBER + "(?:\\.[0-9]+)?) +per second", "31,737.78 per second", "74.15 per second");
    /** Source: SkyHanni CFShopPrice.kt (shop.bought); OBSERVED */
    static final TextPattern BOUGHT = TextPattern.anchored("chat.chocolate_shop.bought", "You bought ",
            "You bought (?<item>.+?)(?: x(?<amount>" + NUMBER + "))?!",
            "You bought Supreme Chocolate Bar!", "You bought Supreme Chocolate Bar x5!");

    static final List<TextPattern> ALL = List.of(TITLE, OPTIONS, BACK, HOPPITY, COST, SPENT, BALANCE, RATE, BOUGHT);
}
