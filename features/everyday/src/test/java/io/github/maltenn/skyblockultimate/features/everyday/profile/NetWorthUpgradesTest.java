package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.Category.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class NetWorthUpgradesTest {
    private final FixedPrices prices = new FixedPrices().lowestBin("A", 100).npc("A", 10)
            .bazaar("HOT_POTATO_BOOK", 100, 50);
    private final NetWorthPrices pricer = new NetWorthPrices(prices);
    private NetWorthBook book = new NetWorthBook(prices);

    static SkyblockItem gear(String uuid, int books, int count, boolean bound, String type) {
        return new SkyblockItem("A", Optional.of(uuid), "A", bound ? List.of("* Soulbound *") : List.of(), count,
                Optional.empty(), type, false, Optional.empty(), 0, books, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
    }

    private NetWorth.Sheet sheet(String choice, String profile) {
        pricer.reset(choice, profile);
        return NetWorth.compute(book.holdings(), pricer, false, true, 5);
    }

    @Test void perCopySharesAndBarePricesSurviveReload() {
        var bound = gear("private", 2, 1, true, "SWORD");
        assertTrue(ItemEstimate.of(bound, prices, null).isEmpty());
        var one = gear("one", 1, 2, false, "SWORD");
        assertEquals(160, ItemEstimate.of(one, prices, null).orElseThrow().total());
        book.inventory(new InventorySnapshot(Map.of(0, bound, 1, one, 2, gear("bare", 0, 1, false, "SWORD"))), 1);
        String saved = book.save(sheet("auto", ""));
        assertFalse(saved.contains("private"));
        book = NetWorthBook.load(prices, saved);
        for (String mode : List.of("auto", "instant_sell", "sell_order", "lowest_bin")) {
            var result = sheet(mode, "");
            assertEquals(640, result.total());
            assertEquals(220, result.soulbound());
            assertEquals(420, result.sellable());
            assertEquals(240, result.parts().getFirst().upgrades());
            for (String profile : List.of("Ironman", "Stranded", "Bingo")) assertEquals(40, sheet(mode, profile).total());
        }
        assertEquals(40, sheet("npc", "").total());
        pricer.includeUpgrades(false);
        assertEquals(400, sheet("auto", "").total());
    }

    @Test void legacyReadAndMissingPart() {
        book = NetWorthBook.load(prices, """
                {"readings":[{"page":{"category":"INVENTORY","index":0},"data":{"seen":1,
                  "items":[{"key":"A","count":1,"soulbound":false}]}}]}""");
        assertEquals(100, sheet("auto", "").total());
        book.inventory(new InventorySnapshot(Map.of(0, gear("one", 11, 1, false, "SWORD"))), 2);
        assertTrue(book.healed());
        assertFalse(book.healed());
        var part = sheet("auto", "").parts().getFirst();
        assertEquals(700, part.value());
        assertEquals(1, part.missingParts());
        assertEquals(0, part.unpriced());
        prices.bazaar("FUMING_POTATO_BOOK", 200, 10);
        assertTrue(book.reprice());
        assertEquals(820, sheet("auto", "").total());
    }

    private void menu(String type, String title, SkyblockItem item) {
        var icon = new MenuItem(10, "", Optional.of("A"), 1, "A", List.of());
        var menu = new Menu(type, title, Optional.of("1/1"), 54, List.of(icon));
        book.menu(new MenuContents(Optional.of(menu), List.of(item)), 2);
    }

    @Test void wornSetAndDuplicateCopies() {
        var helmet = gear("worn", 1, 1, false, "HELMET");
        book.value("skyblock.armor_helmet", helmet, 1);
        menu("wardrobe", "Armor Sets", helmet);
        book.value("wardrobe.slot", 2L, 2);
        assertEquals(160, sheet("auto", "").total());
        book.value("wardrobe.value", 900L, 2);
        assertEquals(160, sheet("auto", "").total());
        menu("accessory_bag", "Accessory Bag", helmet);
        menu("equipment_and_stats", "Equipment and Stats", gear("belt", 2, 1, false, "BELT"));
        book.value("items.equipment_belt", "A", 3);
        assertEquals(380, sheet("auto", "").total());
        assertEquals(0, sheet("auto", "").parts().stream().filter(p -> p.category() == ACCESSORIES).findFirst().orElseThrow().value());
        pricer.includeUpgrades(false);
        assertEquals(200, sheet("auto", "").total());
    }

    @Test void noStoragePublisherAndNoCosmeticPremium() {
        menu("ender_chest", "Ender Chest (1/9)", gear("first", 1, 1, false, "SWORD"));
        menu("backpack", "Small Backpack (Slot #4)", gear("second", 2, 1, true, "SWORD"));
        menu("", "Personal Vault", gear("third", 3, 1, false, "SWORD"));
        prices.lowestBin("DYE_RED", 10000);
        book.inventory(new InventorySnapshot(Map.of(0, NetWorthTest.item("A", "hat", List.of(), Map.of("dye_item", "DYE_RED")))), 3);
        book = NetWorthBook.load(prices, book.save(sheet("auto", "")));
        assertEquals(760, sheet("auto", "").total());
        assertEquals(220, sheet("auto", "").soulbound());
    }
}
