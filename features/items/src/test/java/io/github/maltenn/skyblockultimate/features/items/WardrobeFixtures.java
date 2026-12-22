package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;

final class WardrobeFixtures {
    static final List<String> LORE = List.of("Health: +320 (+40) (+7) (+1,141.56)",
            "Mining Speed: +290 (+60) (+150)", "Crit Chance: +15% (+15%) (+22.95%)",
            "Sea Creature Chance: +2.5%", "Gear Score: 850 (2882)");

    static Menu page(int page, int equipped) {
        return page(page, equipped, false);
    }

    static Menu page(int page, int equipped, boolean gaps) {
        List<MenuItem> items = new ArrayList<>();
        for (int slot = 0; slot < 54; slot++) {
            int n = 9 * (page - 1) + slot % 9 + 1;
            String type = "black_stained_glass_pane", name = "";
            String id = null;
            List<String> lore = List.of();
            if (slot < 36 && !(gaps && n < 3)) {
                id = "GEAR_" + n + "_" + slot / 9;
                type = "player_head";
                name = "Gear " + n + " / " + slot / 9;
                lore = LORE;
            } else if (slot >= 36 && slot <= 44) {
                type = gaps && n == 2 ? "red_dye" : n == equipped ? "lime_dye" : "gray_dye";
                name = "Slot " + n + (n == equipped ? ": Equipped" : gaps && n == 2 ? ": Unavailable" : ": Ready");
                lore = n == equipped ? List.of("This slot contains your current set.", "", "Click to unequip!")
                        : List.of("This slot is ready to be equipped.", "", "Click to equip!");
            } else if (slot == 49) {
                name = "Close";
                type = "barrier";
            } else if (slot == 53 && page < 3 || slot == 45 && page > 1) {
                name = slot == 53 ? "Next Page" : "Previous Page";
                type = "arrow";
                lore = List.of("Page " + (page + (slot == 53 ? 1 : -1)));
            }
            items.add(new MenuItem(slot, "minecraft:" + type, Optional.ofNullable(id), 1, name, lore));
        }
        return SetBookTest.menu("wardrobe", page, items.toArray(MenuItem[]::new));
    }

    static SkyblockItem item(MenuItem slot, boolean uuid) {
        String id = slot.skyblockId().orElseThrow();
        return new SkyblockItem(id, uuid ? Optional.of("uuid;" + id) : Optional.empty(), slot.name(), slot.lore(),
                1, Optional.of(Rarity.RARE), "", false, Optional.empty(), 0, 0, false,
                Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    static MenuContents contents(Menu menu) {
        return new MenuContents(Optional.of(menu), menu.items().stream().filter(i -> i.skyblockId().isPresent())
                .map(i -> item(i, true)).toList());
    }

    static void read(WardrobeBook book, Menu menu) {
        book.read(SetBook.Kind.ARMOR, menu, contents(menu), SetBook.page(menu), ignored -> OptionalDouble.of(100));
    }
}
