package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

import static io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.Page.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.api.item.*;

class ProfilePagesTest {
    static ProfileSheet sample(String key) {
        var capture = new ProfileCapture(ProfileSheet.empty(key, key), new FixedPrices());
        capture.value("skyblock.level", 20L, 1);
        capture.value("skyblock.bits", 0L, 1);
        capture.value("items.equipment_belt", "Black Belt", 1);
        capture.value("wardrobe.sets", 1L, 1);
        capture.skill(SkillReaders.tab("Mining 45: 23.1%").orElseThrow(), "Tab skills", 1);
        return capture.build(ProfileSheet.empty(key, key), 2);
    }

    @Test void quietAndSummarized() {
        var sheet = sample("Apple");
        assertFalse(sheet.rows().containsKey("skyblock.bits"));
        assertEquals(Set.of(OVERVIEW, GEAR, SKILLS), ProfilePages.known(sheet.summary()));
        assertTrue(ProfilePages.render(sheet, List.of(sheet), OVERVIEW, 100).stream()
                .noneMatch(i -> i.name().startsWith("Known items")));
        var capture = new ProfileCapture(sheet, new FixedPrices());
        capture.value("wardrobe.value", 10L, 20);
        assertTrue(ProfilePages.render(capture.build(sheet, 20), List.of(sheet), OVERVIEW, 100).stream()
                .anyMatch(i -> i.name().contains("10 coins")));
        assertTrue(ProfilePages.known(ProfileSheet.empty("a", "a")).isEmpty());
    }

    @Test void inventoryLayoutAndNoDoubleCounting() {
        var item = new SkyblockItem("TEST", Optional.empty(), "Sword", List.of("Sharp"), 2,
                Optional.empty(), "DUNGEON SWORD", false, Optional.empty(), 0, 0, false,
                Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        var capture = new ProfileCapture(sample("Apple"), new FixedPrices().lowestBin("TEST", 10));
        capture.inventory(new InventorySnapshot(Map.of(0, item, 35, item)), 1);
        capture.value("skyblock.held_item", item, 1);
        capture.value("skyblock.armor_helmet", item, 1);
        capture.value("wardrobe.value", 100L, 1);
        var sheet = capture.build(sample("Apple"), 1);
        assertEquals(140, sheet.worth());
        assertEquals(sheet, ProfileSheetCodec.load(ProfileSheetCodec.save(sheet)));
        var slots = ProfilePages.render(sheet, List.of(sheet), INVENTORY, 180001).stream()
                .filter(i -> i.name().equals("Sword")).toList();
        assertEquals(36, slots.getFirst().slot());
        assertEquals(35, slots.getLast().slot());
        assertEquals("minecraft:iron_sword", slots.getFirst().itemId());
        assertEquals(Optional.of("TEST"), slots.getFirst().skyblockId(), "drawn as the item it is");
        assertTrue(slots.getFirst().lore().contains("Seen 3m ago · Inventory"));
        assertFalse(ProfilePages.known(sheet.summary()).contains(INVENTORY));
    }

    @Test void everyNetWorthCategoryHasAPicture() {
        for (var category : NetWorth.Category.values()) {
            assertNotEquals("minecraft:paper", ProfileIcons.id(category.name()), category.name());
        }
    }

    @Test void pictures() {
        var capture = new ProfileCapture(sample("Apple"), new FixedPrices());
        capture.value("pet.name", "Golden Dragon", 1);
        capture.value("slayer.level.wolf", 7, 1);
        var sheet = capture.build(sample("Apple"), 1);
        var pet = ProfilePages.render(sheet, List.of(sheet), GEAR, 1).stream()
                .filter(i -> i.name().equals("Golden Dragon")).findFirst().orElseThrow();
        assertEquals(Optional.of("PET:GOLDEN_DRAGON"), pet.skyblockId());
        assertEquals("minecraft:player_head", pet.itemId());
        assertTrue(ProfilePages.render(sheet, List.of(sheet), COMBAT, 1).stream()
                .anyMatch(i -> i.name().startsWith("Wolf Slayer") && i.itemId().equals("minecraft:mutton") && i.skyblockId().isEmpty()));
        assertEquals("minecraft:iron_sword", ProfileIcons.id("sword"), "sheets saved before the pictures");
        assertEquals(Optional.empty(), ProfileIcons.skyblock("DUNGEON SWORD"));
        assertEquals(io.github.maltenn.skyblockultimate.api.item.ClientMenus.OWN_HEAD, ProfileIcons.id("head"));
    }

    @Test void topSacksKeepTotalBeyondFirstPage() {
        var capture = new ProfileCapture(sample("Apple"), new FixedPrices().lowestBin("TEST", 10));
        var entries = new ArrayList<SackStock.Entry>();
        for (int i = 1; i <= 30; i++) entries.add(new SackStock.Entry(
                "Item" + i, Optional.of("TEST"), i, true, 5));
        capture.value("items.sack_stock", new SackStock(entries), 20);
        var sheet = capture.build(sample("Apple"), 20);
        assertEquals(4650, sheet.worth());
        assertEquals(27, sheet.rows().values().stream().filter(r -> r.page() == SACKS).count());
        assertTrue(sheet.rows().get("sack100").name().startsWith("Item30"));
        assertFalse(ProfilePages.known(sheet.summary()).contains(SACKS));
    }
}
