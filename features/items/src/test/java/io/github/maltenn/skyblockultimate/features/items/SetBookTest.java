package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import static io.github.maltenn.skyblockultimate.features.items.SetBook.State.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class SetBookTest {
    private final SetBook book = new SetBook();

    static MenuItem item(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:stone", Optional.empty(), 1, name, List.of(lore));
    }

    static Menu menu(String type, int page, MenuItem... items) {
        String detail = page + "/3";
        String title = switch (type) {
            case "wardrobe" -> "Armor Sets";
            case "equipment_and_stats" -> "Equipment Sets";
            default -> "Loadouts";
        };
        return new Menu(type, "(" + detail + ") " + title, Optional.of(detail), 54, List.of(items));
    }

    // 2026-12-14-menus.jsonl.gz, tick 12363. Only icon slots and lore lines used by the reader.
    static Menu recorded() {
        return menu("loadouts", 1,
                new MenuItem(14, "minecraft:player_head", Optional.of("HELIX_ARMOR_HELMET"), 1, "Loadout 1",
                        List.of("Helmet: Groovy Helix Helmet ✦", "Pet: [Lvl 200] [132✦] Jade Dragon",
                                "Left-click to equip!", "Right-click to edit")),
                new MenuItem(15, "minecraft:player_head", Optional.of("DIVAN_HELMET"), 1, "Loadout 2",
                        List.of("Helmet: Jaded Helmet of Divan", "Pet: [Lvl 100] Scatha ✦",
                                "Left-click to equip!", "Right-click to edit")),
                new MenuItem(16, "minecraft:player_head", Optional.of("BURNING_CRIMSON_HELMET"), 1, "Loadout 3",
                        List.of("Helmet: Ancient Burning Crimson Helmet ✪✪✪✪✪", "Pet: [Lvl 137] Golden Dragon",
                                "Left-click to equip!", "Right-click to edit")),
                new MenuItem(23, "minecraft:chainmail_helmet", Optional.of("SORROW_HELMET"), 1, "Loadout 4",
                        List.of("Helmet: Ancient Sorrow Helmet", "Pet: [Lvl 137] Golden Dragon",
                                "Left-click to equip!", "Right-click to edit")),
                new MenuItem(24, "minecraft:player_head", Optional.of("GLOSSY_MINERAL_HELMET"), 1, "Loadout 5",
                        List.of("Helmet: Jaded Glossy Mineral Helmet", "Pet: [Lvl 100] Scatha ✦",
                                "Left-click to equip!", "Right-click to edit")),
                new MenuItem(25, "minecraft:player_head", Optional.of("FROGGLES_DIAMOND"), 1, "Loadout 6",
                        List.of("Helmet: Geometric Diamond Froggles", "Pet: [Lvl 100] Spinosaurus",
                                "Left-click to equip!", "Right-click to edit")),
                new MenuItem(32, "minecraft:player_head", Optional.of("POWER_WITHER_HELMET"), 1, "Loadout 7",
                        List.of("Helmet: Ancient Necron's Helmet ✪✪✪✪✪", "Pet: [Lvl 137] Golden Dragon",
                                "Left-click to equip!", "Right-click to edit")),
                new MenuItem(33, "minecraft:player_head", Optional.of("WITHER_GOGGLES"), 1, "Loadout 8",
                        List.of("Helmet: Wise Wither Goggles ✪✪✪✪✪", "Pet: [Lvl 100] Sheep",
                                "Left-click to equip!", "Right-click to edit")),
                new MenuItem(34, "minecraft:player_head", Optional.of("THUNDER_HELMET"), 1, "Loadout 9",
                        List.of("Helmet: Submerged Thunder Helmet ✪✪✪✪✪", "Pet: [Lvl 100] Squid",
                                "Left-click to equip!", "Right-click to edit")));
    }

    @Test
    void recordedIcons() {
        book.read(LOADOUTS, recorded());
        assertTrue(book.modified());
        book.read(LOADOUTS, recorded());
        assertFalse(book.modified());
        assertEquals(9, book.known(LOADOUTS).size());
        assertTrue(book.known(LOADOUTS).values().stream().allMatch(i -> i.state() == READY));
        var four = book.known(LOADOUTS).get(4);
        assertEquals("Ancient Sorrow Helmet · Golden Dragon", four.label());
        assertEquals(Optional.of("SORROW_HELMET"), four.iconId());
        assertEquals(Optional.of("Golden Dragon"), book.pet(4));
        assertFalse(book.known(LOADOUTS).get(3).label().endsWith("…"), "a whole piece with stars and pet fits");
        assertEquals(64, SetBook.shorten("x".repeat(80)).length());
        assertEquals(Optional.of("Golden Dragon"), SetBook.load(book.save()).pet(3));
    }

    @Test
    void columnsAndPagesStayIndependent() {
        var pane = new MenuItem(39, "minecraft:glass_pane", Optional.empty(), 1, "Slot 4: Mystery", List.of());
        var first = book.read(ARMOR, menu("wardrobe", 1, item(0, "Helm"), item(9, "Chest"),
                item(36, "Slot 1: Equipped"), item(37, "Slot 2: Mystery"), item(38, "Slot 3: Locked"), pane));
        assertFalse(first.changed());
        assertEquals("Helm", book.known(ARMOR).get(1).label());
        assertEquals(READY, book.known(ARMOR).get(2).state());
        assertEquals(LOCKED, book.known(ARMOR).get(3).state());
        assertEquals(EMPTY, book.known(ARMOR).get(4).state());
        book.read(EQUIPMENT, menu("equipment_and_stats", 2, item(10, "Cloak"), item(37, "Slot 15: Equipped")));
        assertEquals("Cloak", book.known(EQUIPMENT).get(15).label());
        book.read(ARMOR, menu("wardrobe", 2, item(36, "Slot 11: Ready")));
        assertEquals(OptionalInt.of(1), book.equipped(ARMOR));
        var change = book.read(ARMOR, menu("wardrobe", 2, item(36, "Slot 11: Equipped")));
        assertTrue(change.changed());
        assertEquals(OptionalInt.of(1), change.previousEquipped());
        assertEquals(OptionalInt.of(11), change.nowEquipped());
        assertEquals(READY, book.known(ARMOR).get(1).state());
        assertEquals(OptionalInt.of(15), book.equipped(EQUIPMENT));
        assertEquals(OptionalInt.of(2), book.pageOf(ARMOR, 11));
        assertEquals(3, book.pages(ARMOR));
    }

    @Test
    void absoluteNumbersAndEscapedStorage() {
        book.read(LOADOUTS, recorded());
        book.read(LOADOUTS, menu("loadouts", 2,
                item(14, "Loadout 10", "Helmet: A;,= +%", "Pet: None", "Right-click to edit"),
                item(15, "Loadout 11", "You must customize this loadout first!", "Right-click to edit"),
                item(16, "Loadout 12 Locked")));
        book.favourites(LOADOUTS, "10, , junk,-1, 2");
        var restored = SetBook.load(book.save());
        assertEquals(book.save(), restored.save());
        assertEquals(OptionalInt.of(10), restored.equipped(LOADOUTS));
        assertEquals(OptionalInt.of(2), restored.pageOf(LOADOUTS, 10));
        assertEquals("A;,= +%", restored.known(LOADOUTS).get(10).label());
        assertEquals(UNUSED, restored.known(LOADOUTS).get(11).state());
        assertEquals(LOCKED, restored.known(LOADOUTS).get(12).state());
        assertTrue(restored.favourite(LOADOUTS, 10));
        assertFalse(restored.favourite(LOADOUTS, -1));
        for (String bad : List.of("", "garbage", "v1;ARMOR,3,;1,READY,1,%,,")) {
            assertEquals(new SetBook().save(), SetBook.load(bad).save());
        }
    }
    @Test
    void earlyChatKeepsSavedLabelsWhenTheProfileArrives() {
        book.read(LOADOUTS, recorded());
        var pending = new SetBook();
        pending.equipLoadout(1);
        pending.equipLoadout(2);
        book.merge(pending);
        assertTrue(book.lastLoadout(2));
        assertEquals("Scatha", book.pet(2).orElseThrow());
        assertEquals("Jade Dragon", book.pet(1).orElseThrow());
        assertEquals("Jaded Helmet of Divan · Scatha", book.known(LOADOUTS).get(2).label());
    }

    @Test
    void renamedLoadoutsUseTheirSlot() {
        // A loadout renamed through "Rename Loadout" keeps its icon slot; page 2 starts at number 13.
        book.read(LOADOUTS, menu("loadouts", 2,
                item(15, "Mining", "Helmet: Jaded Helmet of Divan", "Pet: [Lvl 100] Scatha ✦", "Right-click to edit"),
                item(16, "Fishing", "Left-click to equip!", "Right-click to edit"),
                item(23, "Decoration"), item(49, "Close", "Right-click to edit")));
        assertEquals(2, book.known(LOADOUTS).size());
        assertEquals(EQUIPPED, book.known(LOADOUTS).get(14).state());
        assertEquals("Jaded Helmet of Divan · Scatha", book.known(LOADOUTS).get(14).label());
        assertEquals(READY, book.known(LOADOUTS).get(15).state());
    }

    @Test
    void wardrobeStatesFallBackToTheButtonDye() {
        // SkyHanni AbstractWardrobeApi / Skyblocker WardrobeKeybinds: lime equipped, gray ready, red locked.
        book.read(ARMOR, menu("wardrobe", 1,
                new MenuItem(36, "minecraft:lime_dye", Optional.empty(), 1, "Slot 1: Worn", List.of()),
                new MenuItem(37, "minecraft:gray_dye", Optional.empty(), 1, "Slot 2: Swap", List.of()),
                new MenuItem(38, "minecraft:red_dye", Optional.empty(), 1, "Slot 3: Not Unlocked", List.of())));
        assertEquals(EQUIPPED, book.known(ARMOR).get(1).state());
        assertEquals(READY, book.known(ARMOR).get(2).state());
        assertEquals(LOCKED, book.known(ARMOR).get(3).state());
    }
}
