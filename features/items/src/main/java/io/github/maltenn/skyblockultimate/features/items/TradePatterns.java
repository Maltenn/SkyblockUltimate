package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class TradePatterns {
    private TradePatterns() {}

    private static final String PLAYER = "(?:\\[[A-Za-z0-9+ -]+] +)?(?<partner>\\w{1,16})";
    private static final String NUMBER = "(?<amount>\\d{1,3}(?:,\\d{3})+|\\d+)";
    static final TextPattern PARTNER = TextPattern.of("menu.trade.partner", "You {2,}" + PLAYER,
            "You       Player", "You          [MVP+] Player_2");
    static final TextPattern COINS = TextPattern.of("menu.trade.coins",
            "(?i)" + NUMBER + "(?<fraction>\\.\\d+)?(?<unit>[kmb]?) +coins",
            "1.5M coins", "250,000 coins", "12k Coins");
    static final TextPattern EXACT = TextPattern.of("menu.trade.coins_exact",
            "(?=\\(?" + NUMBER + "\\)?$)(?:[0-9,]+|\\([0-9,]+\\))", "1,500,000", "(250,000)");
    static final TextPattern COMPLETED = TextPattern.anchored("chat.trade.completed", "Trade completed",
            "Trade completed with " + PLAYER + "!?", "Trade completed with Player!", "Trade completed with [VIP+] Player_2!");
    static final TextPattern CANCELLED = TextPattern.anchored("chat.trade.cancelled", "cancelled the trade",
            PLAYER + " cancelled the trade!?", "You cancelled the trade!", "Player cancelled the trade!");
    static final List<TextPattern> ALL = List.of(PARTNER, COINS, EXACT, COMPLETED, CANCELLED);
}
