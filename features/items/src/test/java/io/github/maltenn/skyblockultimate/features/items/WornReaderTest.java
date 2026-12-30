package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.WornKind.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WornReaderTest {
    private final WornReader reader = new WornReader();

    static MenuItem item(int slot, String id, String name, String... lore) {
        return new MenuItem(slot, "minecraft:paper", Optional.ofNullable(id), 1, name, List.of(lore));
    }

    // Relevant slots and final lore lines at tick 1494 of 2026-12-14-menus.jsonl.gz.
    static Menu stats() {
        return new Menu("unknown", "Stats & Equipment", Optional.empty(), 54, List.of(
                item(10, "MOLTEN_NECKLACE", "Strengthened Molten Necklace", "EPIC NECKLACE"),
                item(11, "BURNING_CRIMSON_HELMET", "Ancient Burning Crimson Helmet ✪✪✪✪✪", "a MYTHIC HELMET a"),
                item(14, null, "Combat Stats", "Click for details!"),
                item(15, null, "Mining Stats", "Click for details!"),
                item(19, "DAVIDS_CLOAK", "Strengthened David's Cloak", "MYTHIC CLOAK"),
                item(28, "IMPLOSION_BELT", "Strengthened Implosion Belt", "EPIC BELT"),
                item(32, null, "Hunting Stats", "Click for details!"),
                item(37, "MANTICORE_CLAW", "Strengthened Manticore Claw", "LEGENDARY GLOVES"),
                item(47, "PET", "[Lvl 100] Ghoul", "LEGENDARY PET"),
                item(48, null, "Go Back", "To SkyBlock Menu"), item(49, null, "Close")));
    }

    static Menu with(List<MenuItem> items) {
        return new Menu("unknown", "Stats & Equipment", Optional.empty(), 54, items);
    }

    @Test
    void recordedPiecesAndPartialContents() {
        var full = reader.read(stats()).orElseThrow().slots();
        assertEquals(Map.of(
                NECKLACE, WornSlot.worn("MOLTEN_NECKLACE", "Strengthened Molten Necklace", "NECKLACE"),
                CLOAK, WornSlot.worn("DAVIDS_CLOAK", "Strengthened David's Cloak", "CLOAK"),
                BELT, WornSlot.worn("IMPLOSION_BELT", "Strengthened Implosion Belt", "BELT"),
                GLOVES, WornSlot.worn("MANTICORE_CLAW", "Strengthened Manticore Claw", "GLOVES")), full);
        var partial = with(stats().items().stream().filter(i -> i.slot() <= 32).toList());
        assertEquals(Map.of(NECKLACE, full.get(NECKLACE), CLOAK, full.get(CLOAK), BELT, full.get(BELT)),
                reader.read(partial).orElseThrow().slots());
    }

    @Test
    void completeButAmbiguous() {
        var items = new ArrayList<>(stats().items());
        items.removeIf(i -> i.slot() == 28);
        items.add(item(31, "OTHER", "Other", "RARE NECKLACE", "", "Click to view!"));
        items.add(item(33, null, "Button", "EPIC BELT"));
        var slots = reader.read(with(items)).orElseThrow().slots();
        assertEquals(WornSlot.EMPTY, slots.get(BELT));
        assertFalse(slots.containsKey(NECKLACE));
    }

    static Menu sets(String state) {
        return new Menu("equipment_and_stats", "(1/2) Equipment Sets", Optional.empty(), 54, List.of(
                item(0, "OTHER", "Other", "RARE NECKLACE"), item(36, null, "Slot 1: Ready"),
                item(1, "CHAIN", "Chain", "RARE NECKLACE"), item(10, "CAPE", "Cape", "EPIC CLOAK"),
                item(28, "BAND", "Band", "EPIC BRACELET"), item(37, null, "Slot 2: " + state)));
    }

    @Test
    void equippedColumnOnly() {
        var reading = reader.read(sets("Equipped")).orElseThrow();
        assertEquals("equipment_sets", reading.source());
        assertEquals(Map.of(NECKLACE, WornSlot.worn("CHAIN", "Chain", "NECKLACE"),
                CLOAK, WornSlot.worn("CAPE", "Cape", "CLOAK"), BELT, WornSlot.EMPTY,
                GLOVES, WornSlot.worn("BAND", "Band", "BRACELET")), reading.slots());
        assertTrue(reader.read(sets("Ready")).isEmpty());
    }

    /** Worn pieces as a live recording of 2026-12-30 has them, 0.13 to 0.17 s after a click on a loadout. */
    static Menu loadouts(int worn) {
        var items = new ArrayList<>(worn == 1 ? List.of(
                item(10, "HONEYCOMB_NECKLACE", "Marshy Honeycomb Necklace", "Right-click to equip!", "", "EPIC NECKLACE"),
                item(19, "DAVIDS_CLOAK", "Marshy David's Cloak", "Right-click to equip!", "", "MYTHIC CLOAK"),
                item(28, "SAFARI_BELT", "Majestic Safari Belt", "Right-click to equip!", "", "MYTHIC BELT"),
                item(37, "VEILSHROOM_BRACELET", "Marshy Veilshroom Bracelet", "Right-click to equip!", "", "EPIC BRACELET"))
                : stats().items().stream().filter(i -> List.of(10, 19, 28, 37).contains(i.slot())).toList());
        // A loadout without armor has its necklace as icon. It is not what is worn.
        items.add(item(15, "TITANIUM_NECKLACE", "Loadout 2", "Necklace: Blazing Titanium Necklace", "RARE NECKLACE"));
        items.add(item(49, null, "Close"));
        return new Menu("loadouts", "(1/3) Loadouts", Optional.empty(), 54, items);
    }

    @Test
    void loadoutsShowWhatIsWorn() {
        var reading = reader.read(loadouts(1)).orElseThrow();
        assertEquals("loadouts", reading.source());
        assertEquals(Map.of(NECKLACE, WornSlot.worn("HONEYCOMB_NECKLACE", "Marshy Honeycomb Necklace", "NECKLACE"),
                CLOAK, WornSlot.worn("DAVIDS_CLOAK", "Marshy David's Cloak", "CLOAK"),
                BELT, WornSlot.worn("SAFARI_BELT", "Majestic Safari Belt", "BELT"),
                GLOVES, WornSlot.worn("VEILSHROOM_BRACELET", "Marshy Veilshroom Bracelet", "BRACELET")), reading.slots());
        var bare = new Menu("loadouts", "(1/3) Loadouts", Optional.empty(), 54,
                loadouts(1).items().stream().filter(i -> i.slot() != 28).toList());
        assertEquals(WornSlot.EMPTY, reader.read(bare).orElseThrow().slots().get(BELT));
    }

    @Test
    void ignoresEditorAtTick12434AndUnrelatedMenus() {
        var editor = new Menu("unknown", "Loadout 1", Optional.empty(), 54, List.of(
                item(10, "HONEYCOMB_NECKLACE", "Marshy Honeycomb Necklace", "Right-click to clear!"),
                item(19, "DAVIDS_CLOAK", "Marshy David's Cloak", "Right-click to clear!"),
                item(28, "SAFARI_BELT", "Majestic Safari Belt", "Right-click to clear!"),
                item(37, "VEILSHROOM_BRACELET", "Marshy Veilshroom Bracelet", "Right-click to clear!"),
                item(49, null, "Close")));
        assertTrue(reader.read(editor).isEmpty());
        assertTrue(reader.read(with(List.of())).isEmpty());
        assertTrue(reader.read(new Menu("unknown", "Chest", Optional.empty(), 54, stats().items())).isEmpty());
    }
}
