package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaGearRead.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DianaGearReadTest {
    static SkyblockItem item(String id, String type, String... lore) {
        Optional<PetInfo> pet = id.equals("PET") ? Optional.of(new PetInfo("GRIFFIN", Rarity.MYTHIC,
                OptionalInt.of(92), 0, Optional.empty(), Optional.empty())) : Optional.empty();
        return new SkyblockItem(id, Optional.empty(), id, List.of(lore), 1, Optional.empty(), type,
                false, type.equals("Withered") ? Optional.of("withered") : Optional.empty(), 0, 0,
                false, Map.of(), Map.of(), List.of(), pet, Map.of());
    }

    @Test void enchantmentBookAndDirectStats() {
        var enchanted = new SkyblockItem("ENCHANTED_BOOK", Optional.empty(), "Looting VII", List.of(), 1,
                Optional.empty(), "BOOK", false, Optional.empty(), 0, 0, false, Map.of("looting", 7),
                Map.of(), List.of(), Optional.empty(), Map.of());
        assertTrue(relevant(enchanted));
        assertEquals("ENCHANTMENT_LOOTING_7", piece(enchanted).id());
        var worn = piece(item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +2", "Tracking: +3"));
        assertEquals(2, worn.mf());
        assertEquals(3, worn.tracking());
    }

    @Test void wrappedAndTiered() {
        var fleece = piece(item("GOLDEN_FLEECE", "CLOAK", "Grants +5\uE01A Magic Find on \uE07E",
                "Mythological mobs.", "Grants +15\uE077 Tracking on Griffin", "Burrows."));
        assertEquals(5, fleece.mf());
        assertEquals(15, fleece.tracking());
        var pet = piece(item("PET", "", "Grants +9.2\uE01A Magic Find on", "\uE07E Mythological mobs."));
        assertEquals(9.2, pet.mf());
        assertEquals(92, pet.level());
        assertEquals("GRIFFIN;5", pet.id());
        for (String name : List.of("", "Withered")) {
            var blade = piece(item("DAEDALUS_AXE", name, "+0.1 Magic Find on Mythological mobs per Bestiary tier",
                    "\uE07E Mythological Bestiary Tiers: 129", "  +12.9\uE01A Magic Find"));
            assertEquals(129, blade.tiers());
            assertEquals(12.9, blade.mf());
        }
        assertNull(piece(item("DAEDALUS_AXE", "", "+0.1\uE01A Magic Find on \uE07E Mythological mobs per Bestiary tier")).mf());
        assertNull(piece(item("SHARD_SPHINX", "", "Grants +5 +6.5")).tracking());
        assertEquals(8, piece(item("DEIFIC_SPADE", "", "Maximum Burrow Chain Length: 8")).chain());
    }

    private MenuItem entry(String name, String... lore) {
        return new MenuItem(1, "minecraft:paper", Optional.empty(), 1, name, List.of(lore));
    }

    @Test void catalogSources() {
        var catalog = new io.github.maltenn.skyblockultimate.domain.text.PatternCatalog();
        for (var pattern : DianaGearPatterns.ALL) catalog.observed(DianaGearPatterns.source(pattern), pattern);
        assertEquals(DianaGearPatterns.ALL.size(), catalog.entries().size());
        assertTrue(catalog.entries().stream().allMatch(e -> e.confidence()
                == io.github.maltenn.skyblockultimate.domain.text.Confidence.OBSERVED && !e.source().isBlank()));
    }

    @Test void categoriesAndPerks() {
        var menu = new Menu("unknown", "(1/2) Magic Find ➜ Flat Bonuses", Optional.empty(), 54, List.of(
                entry("Magic Find", "Attribute", "Value: +0.5\uE01A"),
                entry("Magic Find", "Community Shop", "Value: +2.4\uE01A"),
                entry("Skills", " +19\uE01A Combat Skill", " +5\uE01A Divine Gift", "And 6 more..."),
                entry("Tasks", "✔ Diana's Favor (3/3)", "✖ Elusive Hunter (0/2)", "✖ Storied Stinger (3/5)")));
        assertEquals(Map.of("Magic Find/Magic Find/Attribute", .5, "Magic Find/Magic Find/Community Shop", 2.4,
                "Magic Find/Combat Skill", 19d, "Magic Find/Divine Gift", 5d, "perk/Diana's Favor", 3d,
                "perk/Elusive Hunter", 0d, "perk/Storied Stinger", 3d), facts(menu));
        assertFalse(panel(new Menu("equipment_and_stats", "(1/2) Equipment Sets", Optional.empty(), 54, List.of())));
    }
}
