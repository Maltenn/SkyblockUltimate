package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class MobTypeTest {
    @Test
    void alphabeticalSheetAndEvidence() {
        var names = List.of("Airborne", "Animal", "Aquatic", "Arcane", "Arthropod", "Construct", "Cubic",
                "Elusive", "Ender", "Frozen", "Glacial", "Humanoid", "Infernal", "Magmatic", "Mythological",
                "Pest", "Shielded", "Skeletal", "Spooky", "Subterranean", "Undead", "Wither", "Woodland",
                "Critter", "Timid");
        assertEquals(TypeBook.ALL, names.size());
        assertEquals(names.size(), MobType.values().length);
        var ids = new HashSet<String>();
        for (int i = 0; i < names.size(); i++) {
            var type = MobType.of(0xE070 + i).orElseThrow();
            assertEquals(names.get(i), type.longName());
            assertTrue(type.id().matches("[a-z_]+"));
            assertTrue(ids.add(type.id()));
            assertTrue(type.shortName().length() <= 4);
        }
        assertEquals(List.of(MobType.MYTHOLOGICAL, MobType.PEST, MobType.UNDEAD),
                Arrays.stream(MobType.values()).filter(MobType::anchored).toList());
    }

    @Test
    void aliasesAndUnknowns() {
        assertEquals(MobType.PEST, MobType.of(0xE018).orElseThrow());
        assertEquals(MobType.AQUATIC, MobType.of('⚓').orElseThrow());
        assertEquals(MobType.ARCANE, MobType.of('♃').orElseThrow());
        assertEquals(MobType.MYTHOLOGICAL, MobType.of('✿').orElseThrow());
        for (char glyph : "\uE089\uE08A☃☠".toCharArray()) assertFalse(MobType.of(glyph).isPresent());
    }
}
