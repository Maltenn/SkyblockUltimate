package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Captured strings from the reference mods (colour codes stripped as the readers do). */
class AuctionTradeAuditTest {
    private static String plain(String raw) {
        return raw.replaceAll("§.", "").strip();
    }

    private static void all(TextPattern pattern, String... raw) {
        for (String line : raw) assertTrue(pattern.compiled().matcher(plain(line)).matches(), line);
    }

    @Test
    void auctionLore() {
        // SkyHanni AuctionsHighlighter.kt, AuctionHouseCopyUnderbidPrice.kt
        all(AuctionComparePatterns.BIN, "§7Buy it now: §62,599,999,999 coins", "§7Buy it now: §61,000,000,000 coins");
        all(AuctionComparePatterns.BID, "§7Starting bid: §6985,000,000 coins", "§7Starting bid: §6200,000,000 coins",
                "§7Top bid: §667 coins", "§7Top bid: §6220,000 coins");
        var top = AuctionComparePatterns.BID.compiled().matcher("Top bid: 220,000 coins");
        assertTrue(top.matches());
        assertEquals("Top bid", top.group("kind"));
        assertEquals("220,000", top.group("coins"));
    }

    @Test
    void auctionTitles() {
        // SkyHanni MagicalPowerDisplay.kt, AuctionHouseOpenPriceWebsite.kt, AuctionHouseCopyUnderbidPrice.kt
        all(AuctionComparePatterns.SEARCH_TITLE, "Auctions: \"ligma\"", "Auctions: \"\"sugoma\"\"",
                "Auctions: \"hyperion\"", "Auctions: \"aaa\"");
        var term = AuctionComparePatterns.SEARCH_TITLE.compiled().matcher("Auctions: \"hyperion\"");
        assertTrue(term.matches());
        assertEquals("hyperion", term.group("term"));
        assertFalse(AuctionComparePatterns.SEARCH_TITLE.compiled().matcher("Auctions Browser").matches());
        // SkyHanni OwnInventoryData.kt compares the exact title.
        all(AuctionComparePatterns.CONFIRM_TITLE, "Confirm Purchase");
    }

    @Test
    void searchSign() {
        // Skyblocker LocalPlayerMixin.java: the fourth line of the AH search sign.
        all(SearchPatterns.PROMPT, "Enter query");
        // Bazaar amount signs (SkyHanni SignUtils.kt) are not search signs.
        for (String line : List.of("Enter amount", "to order", "to sell", "of crafts")) {
            assertFalse(SearchPatterns.PROMPT.compiled().matcher(line).matches(), line);
        }
        all(SearchPatterns.MARKS, "^^^^^^^^^^^^^^^", "^^^^^^");
        // Skyblocker's Bazaar flip marker is not an input marker line for the query.
        assertFalse(SearchPatterns.MARKS.compiled().matcher("^^Flipping^^").matches());
    }

    @Test
    void trade() {
        // SkyHanni TradeValue.kt: menu title and the lump-sum line (" §71", " §8(1,000)").
        all(TradePatterns.PARTNER, "You     1");
        all(TradePatterns.EXACT, " §71", " §8(1,000)");
        // SkyHanni CarryTracker.kt, Feesh InventoryItemPickupPublisher.kt
        var done = TradePatterns.COMPLETED.compiled().matcher(
                plain("§6Trade completed with §r§b[MVP§r§c+§r§b] ClachersHD§r§f§r§6!"));
        assertTrue(done.matches());
        assertEquals("ClachersHD", done.group("partner"));
        all(TradePatterns.CANCELLED, "You cancelled the trade!", "[MVP+] Player cancelled the trade!");
        var them = TradePatterns.CANCELLED.compiled().matcher("[MVP+] Player cancelled the trade!");
        assertTrue(them.matches());
        assertEquals("Player", them.group("partner"));
    }

    @Test
    void npcShopCosts() {
        // SkyHanni LoreCostUtils.kt (utils.lore.trade.click), only the shop forms.
        all(NpcShopPatterns.CLICK, "Click to trade!", "Click to buy!");
        assertFalse(NpcShopPatterns.CLICK.compiled().matcher("Right Click to preview!").matches());
        // SkyHanni SkyblockCurrency.kt (utils.currency.amount)
        all(NpcShopPatterns.COST_COINS, "1,940,000 Coins", "29.1 Coins");
        all(NpcShopPatterns.COST_CURRENCY, "40 Pests", "250 Copper", "46,559,892,200 Chocolate", "400 Gems",
                "75 Pelts", "50 Safari Essence", "50,000 Undead Essence");
        // SkyHanni UtilsPatterns.kt (item.amount.front) and LoreCostUtils.kt
        all(NpcShopPatterns.COST_ITEM, "8x Enchanted Pork", "  §810x §r§bGlacite Jewel", "Gold medal x2");
        var medal = NpcShopPatterns.COST_ITEM.compiled().matcher("Gold medal x2");
        assertTrue(medal.matches());
        assertEquals("Gold medal", medal.group("name"));
        assertEquals("2", medal.group("after"));
    }

    @Test
    void georgeAndPets() {
        // SkyHanni GeorgeHelper.kt
        all(GeorgePatterns.TITLE, "Offer Pets");
        // SkyHanni PetXpEstimateApi.kt, Feesh PetLevelUpPublisher.kt
        all(PetLevelingPatterns.UP, "Your Squid leveled up to level 19!",
                "§aYour §5Ender Dragon §aleveled up to level §981§a!", "Your Rose Dragon leveled up to level 100!");
        var up = PetLevelingPatterns.UP.compiled().matcher(plain("§aYour §5Ender Dragon §aleveled up to level §981§a!"));
        assertTrue(up.matches());
        assertEquals("Ender Dragon", up.group("pet"));
        assertEquals("81", up.group("level"));
    }
}
