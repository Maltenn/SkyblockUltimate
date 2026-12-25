package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class NpcShopPatterns {
    private NpcShopPatterns() {}

    private static final String NUMBER = "(?:[0-9]{1,3}(?:,[0-9]{3})*|[0-9]+)";

    /** Source: SkyHanni LoreCostUtils.kt (utils.lore.trade.click); OBSERVED */
    static final TextPattern CLICK = TextPattern.of("menu.npc_trade.click",
            "(?:Left )?Click to (?:trade|buy)!", "Click to trade!", "Click to buy!");

    /** Instead of the click line while the player cannot pay. Source: SkyHanni LoreCostUtils.kt (utils.lore.trade.click); OBSERVED */
    static final TextPattern SHORT = TextPattern.of("menu.npc_trade.short",
            "You can't afford this upgrade!", "You can't afford this upgrade!");

    /** Source: SkyHanni SkyblockCurrency.kt (utils.currency.amount); OBSERVED */
    static final TextPattern COST_COINS = TextPattern.of("menu.npc_trade.cost_coins",
            "(?<coins>" + NUMBER + "(?:\\.[0-9]+)?) Coins?",
            "1,940,000 Coins", "29.1 Coins", "250,000 Coins");

    /** Source: SkyHanni SkyblockCurrency.kt (utils.currency.amount), LoreCostUtils.kt (cost.amount-first); OBSERVED */
    static final TextPattern COST_CURRENCY = TextPattern.of("menu.npc_trade.cost_currency",
            "(?<amount>" + NUMBER + ") (?<name>[A-Za-z][A-Za-z' ]{0,39})",
            "250 Copper", "40 Pests", "75 Pelts", "400 Gems", "46,559,892,200 Chocolate");

    /** Source: SkyHanni LoreCostUtils.kt (Gold medal x2), UtilsPatterns.kt (item.amount.front, item.amount.behind); OBSERVED */
    static final TextPattern COST_ITEM = TextPattern.of("menu.npc_trade.cost_item",
            "(?:(?<before>" + NUMBER + ")x )?(?<name>[^0-9\\s][^:]{0,79}?)(?: x(?<after>" + NUMBER + "))?",
            "Gold medal x2", "8x Enchanted Pork", "Enchanted Pork", "10x Glacite Jewel");

    /**
     * What a shop's own icons say you hold of a currency that is no item. Source: SkyHanni CurrencyApi.kt
     * (medal.amount, pelts, tokens, kernels, safariticket.item); OBSERVED. "GOLD medals: 4" also stands
     * in the lore of "Claim your rewards!" in our live recording of 2026-12-14 (menu Jacob's Farming Contests).
     */
    static final TextPattern BALANCE = TextPattern.of("menu.npc_trade.balance",
            "(?<what>(?:Basic|Economy|Premium|First-Class) Safari Tickets|(?:GOLD|SILVER|BRONZE) medals|Pelts"
                    + "|Your Tokens|Your Kernels): (?<amount>" + NUMBER + ")",
            "Premium Safari Tickets: 0", "First-Class Safari Tickets: 1,024", "GOLD medals: 4", "Pelts: 815",
            "Your Tokens: 2,136", "Your Kernels: 12");

    /** Source: SkyHanni CurrencyApi.kt (safariticket.sign); OBSERVED */
    static final TextPattern TICKET_SIGN = TextPattern.of("menu.npc_trade.ticket_sign",
            "- (?<what>Basic|Economy|Premium|First-Class): (?<amount>" + NUMBER + ")", "- Basic: 1", "- First-Class: 0");

    static final List<TextPattern> ALL = List.of(CLICK, SHORT, COST_COINS, COST_CURRENCY, COST_ITEM, BALANCE, TICKET_SIGN);
}
