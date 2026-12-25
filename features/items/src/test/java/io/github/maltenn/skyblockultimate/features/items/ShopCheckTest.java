package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ShopCheckTest {
    private static final List<String> TEXTS = List.of("Stone", "Cost", "1,000 Coins", " Sell Item ", "Click to buyback!",
            "them to this Shop!", "Buy back later", "Accept Offer", "Refuse Offer ", "");

    /** Repaints that change some icons, new menus and closed ones: always what a fresh read says. */
    @Test
    void aRepaintAnswersAsAFreshReadDoes() {
        var random = new Random(7);
        var check = new ShopCheck();
        List<MenuItem> icons = new ArrayList<>();
        int shops = 0;
        for (int round = 0; round < 5000; round++) {
            if (round % 25 == 0) {
                icons.clear();
                for (int i = random.nextInt(8); i >= 0; i--) icons.add(icon(random, i));
            } else if (random.nextInt(9) == 0) {
                check.clear();
            } else if (random.nextBoolean()) {
                int slot = random.nextInt(icons.size());
                icons.set(slot, icon(random, slot));
            }
            var menu = new Menu(Menu.UNKNOWN, "Shop", Optional.empty(), 54, icons);
            assertEquals(MenuItemPatterns.shop(menu), check.test(menu));
            if (check.test(menu)) shops++;
        }
        assertTrue(shops > 500 && shops < 4500);
    }

    private static MenuItem icon(Random random, int slot) {
        String name = TEXTS.get(random.nextInt(4) == 0 ? random.nextInt(TEXTS.size()) : 0);
        List<String> lore = random.nextInt(5) == 0
                ? List.of("Lore", TEXTS.get(random.nextInt(TEXTS.size()))) : List.of("Lore");
        return new MenuItem(slot, "minecraft:stone", Optional.empty(), 1, name, lore);
    }
}
