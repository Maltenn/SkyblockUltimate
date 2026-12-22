package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ColorVerdict.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;

class ColorVerdictTest {
    private static ColorVerdict verdict(String id, int rgb) {
        return classify(id, rgb, false, OptionalInt.of(0x123456), Optional.empty(), key -> OptionalInt.empty());
    }

    @Test
    void normalPalettesAreSpecificToThePiece() {
        assertEquals(ORIGINAL, verdict("BOOTS", 0x123456));
        Map.of("RANCHERS_BOOTS", 0, "ADAPTIVE_BOOTS", 0x169F57, "ADAPTIVE_CHESTPLATE", 0x3ABE78,
                "STARRED_ADAPTIVE_CHESTPLATE", 0x82E3D8, "REAPER_BOOTS", 0xFF0000, "FAIRY_BOOTS", 0xFF99FF,
                "CRYSTAL_LEGGINGS", 0x1F0030, "GREAT_SPOOK_BOOTS", 0x070008).forEach((id, normal) -> {
            assertEquals(ORIGINAL, verdict(id, normal), id);
            assertEquals(EXOTIC, verdict(id, 0x112233), id);
        });
        assertEquals(EXOTIC, verdict("STARRED_ADAPTIVE_CHESTPLATE", 0x169F57));
        assertEquals(EXOTIC, verdict("ADAPTIVE_BOOTS", 0x3ABE78));
        for (String id : List.of("GHOST_BOOTS", "LEATHER_BOOTS", "VELVET_TOP_HAT", "CASHMERE_JACKET",
                "SATIN_TROUSERS", "OXFORD_SHOES")) {
            assertEquals(ORIGINAL, verdict(id, 0x1F0030));
        }
    }

    @Test
    void foreignColoursAndDyePrecedence() {
        assertEquals(CRYSTAL, verdict("FAIRY_CHESTPLATE", 0x1F0030));
        assertEquals(FAIRY, verdict("REAPER_BOOTS", 0xFF66B2));
        assertEquals(SPOOK, verdict("FAIRY_BOOTS", 0x070008));
        assertEquals(EXOTIC, verdict("REAPER_BOOTS", 0x070008));
        assertEquals(GLITCHED, verdict("SHARK_SCALE_BOOTS", 0xFFDC51));
        assertEquals(GLITCHED, verdict("FROZEN_BLAZE_LEGGINGS", 0xF7DA33));
        assertEquals(GLITCHED, verdict("BAT_PERSON_CHESTPLATE", 0x606060));
        assertEquals(UNKNOWN, classify("FAIRY_BOOTS", 0, false, OptionalInt.empty(), Optional.empty(), k -> fail()));
        for (var original : List.of(OptionalInt.empty(), OptionalInt.of(0), OptionalInt.of(0x1F0030))) {
            assertEquals(DYED, classify("FAIRY_BOOTS", 0x1F0030, true, original, Optional.empty(), k -> fail()));
        }
    }

    @Test
    void witherUsesOnlySameSlotAndRespectsBlackCutoff() {
        for (String slot : List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS")) {
            String id = "POWER_WITHER_" + slot;
            assertEquals(GLITCHED, classify(id, 42, false, OptionalInt.of(1), Optional.empty(),
                    k -> k.equals("WISE_WITHER_" + slot) ? OptionalInt.of(42) : OptionalInt.empty()));
            assertEquals(EXOTIC, classify(id, 42, false, OptionalInt.of(1), Optional.empty(),
                    k -> k.endsWith(slot) ? OptionalInt.empty() : OptionalInt.of(42)));
        }
        assertEquals(EXOTIC, black(Optional.empty()));
        assertEquals(EXOTIC, black(Optional.of(LocalDate.of(2020, 11, 19))));
        assertEquals(GLITCHED, black(Optional.of(LocalDate.of(2020, 11, 20))));
    }

    private static ColorVerdict black(Optional<LocalDate> date) {
        return classify("POWER_WITHER_CHESTPLATE", 0, false, OptionalInt.of(0xE7413C), date,
                k -> k.equals("WITHER_CHESTPLATE") ? OptionalInt.of(0) : OptionalInt.empty());
    }
}
