package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.AccessoryBag.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class AccessoryBagReadTest {
    static SkyblockItem stack(String id, Rarity rarity, boolean recomb, String... lines) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(lines), 1, Optional.of(rarity), "ACCESSORY",
                recomb, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    static MenuItem dye(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:gray_dye", Optional.empty(), 1, name, List.of(lore));
    }

    @Test void singlePageAndMilestone() {
        var stack = stack("MOONLIGHT", Rarity.EPIC, false, "Accessory Power: +19",
                " ".repeat(34), "No-hints-here!", "Right-click to configure!");
        var slot = new MenuItem(9, "paper", Optional.of(stack.id()), 1, stack.name(),
                stack.lore().stream().map(String::stripTrailing).toList());
        var menu = new Menu("accessory_bag", "Accessory Bag", Optional.empty(), 54, List.of(slot));
        var page = read(menu, new MenuContents(Optional.of(menu), List.of(stack)), new FixedPrices());
        assertEquals(1, page.pages());
        assertEquals(1, page.page());
        assertEquals(19, page.owned().getFirst().mp());
        assertEquals("No-hints-here!", page.owned().getFirst().hint());
    }

    @Test void oddTitleDetailIsOnePage() {
        for (String detail : List.of("Accessories", "3/", "/4", "1/2/3")) {
            var menu = new Menu("accessory_bag", "Accessory Bag", Optional.of(detail), 54, List.of());
            var page = read(menu, new MenuContents(Optional.of(menu), List.of()), new FixedPrices());
            assertEquals(1, page.page(), detail);
            assertEquals(1, page.pages(), detail);
        }
    }

    @Test void rawAndCleaned() {
        for (String glyph : List.of("\uE067", "")) {
            String spacer = " ".repeat(34);
            var items = List.of(
                    stack("FARMING_TALISMAN", Rarity.UNCOMMON, false, "Starter Game Stage", "", "Accessory Power: +5",
                            "Farming Fortune: +3", "", "UNCOMMON ACCESSORY", "", "Left-click to remove!"),
                    stack("SCAVENGER_TALISMAN", Rarity.COMMON, false, "Accessory Power: +3", "COMMON ACCESSORY",
                            spacer, "Upgraded using items purchased", "from Liz at the " + glyph + " Trade Center!",
                            "Left-click to remove!", "Right-click to view recipes!"),
                    stack("CHEETAH_TALISMAN", Rarity.LEGENDARY, true, "Accessory Power: +16",
                            "This has been " + glyph + " Enriched and will", "grant an additional Tuning Point.",
                            "* Soulbound *", "a LEGENDARY ACCESSORY a"),
                    stack("BEASTMASTER_CREST", Rarity.RARE, false, "Kills to next upgrade: 1,512/2,500",
                            spacer, "Upgraded using items obtained during Mythological Rituals.", "Left-click to remove!"),
                    stack("PULSE_RING", Rarity.RARE, false, "", "Reach 1M Charge total for the next", "rarity upgrade!"),
                    stack("FARMING_TALISMAN", Rarity.RARE, true, "Accessory Power: +8"));
            var slots = new ArrayList<>(List.of(dye(4, "Accessory Bag", "Accessory Power: 1,290"),
                    dye(10, "Autostep Talisman", "Starter Game Stage", "", "Recipe unlocked from Copper Ingot", "Collection IV.")));
            for (var item : items) {
                slots.add(new MenuItem(9 + slots.size(), "paper", Optional.of(item.id()), 1, item.name(),
                        item.lore().stream().map(AccessoryBag::clean).toList()));
            }
            slots.add(dye(22, "Wither Artifact", "Master Game Stage", "", "Purchased at the " + glyph + " Dark Auction."));
            slots.add(dye(23, "Rift Prism", "Found in " + glyph + " The Rift."));
            slots.add(dye(47, "Need more room?", "Current Accessory Bag Slots: 129/142"));
            slots.add(dye(51, "Sort", "  Rarity", "▶ Game Stage"));
            var menu = new Menu("accessory_bag", "(1/6) Accessory Bag", Optional.of("1/6"), 54, slots);
            var page = read(menu, new MenuContents(Optional.of(menu), items), new FixedPrices().name("RIFT_PRISM", "Rift Prism"));
            assertEquals(1, page.page());
            assertEquals(6, page.pages());
            assertEquals("Game Stage", page.sort());
            assertEquals(new Slots(129, 142), page.slots().orElseThrow());
            assertEquals(items.stream().map(SkyblockItem::id).toList(), page.owned().stream().map(Owned::id).toList());
            assertEquals(List.of(5, 3, 16, 8, 8, 8), page.owned().stream().map(Owned::mp).toList());
            assertTrue(page.owned().get(2).recomb());
            assertEquals("Upgraded using items purchased from Liz at the Trade Center!", page.owned().get(1).hint());
            assertEquals("Upgraded using items obtained during Mythological Rituals.", page.owned().get(3).hint());
            assertTrue(page.owned().get(4).estimated());
            assertTrue(page.owned().get(4).hint().isEmpty());
            assertEquals(List.of(new Missing(10, "Autostep Talisman", "", "Starter", "Recipe unlocked from Copper Ingot Collection IV."),
                    new Missing(22, "Wither Artifact", "", "Master", "Purchased at the Dark Auction."),
                    new Missing(23, "Rift Prism", "RIFT_PRISM", "", "Found in The Rift.")), page.missing());
        }
    }
}
