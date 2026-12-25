package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class NpcHistoryPatterns {
    private NpcHistoryPatterns() {}

    private static final String NUMBER = "[1-9][0-9,]{0,11}";

    /** Source: SkyHanni NpcTradeApi.kt and HoppityEggsManager.kt (a price in the line), Feesh InventoryItemPickupPublisher.kt; OBSERVED */
    static final TextPattern BOUGHT = TextPattern.anchored("chat.npc.bought", "You bought ",
            "You bought (?!back )(?<item>.+?)(?: x(?<amount>" + NUMBER + "))?(?: for (?<coins>" + NUMBER + ") Coins)?!",
            "You bought Mechamind Chip!",
            "You bought Supreme Chocolate Bar x5!",
            "You bought Treasure Bait x16!",
            "You bought Casanova for 970,000 Coins!");
}
