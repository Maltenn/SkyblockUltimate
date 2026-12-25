package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.HoppityCollectionPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class HoppityCollectionPatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        catalog.add(RABBIT, Confidence.OBSERVED, "SkyHanni HoppityEggsManager.kt rabbit.found");
        catalog.add(NEW, Confidence.OBSERVED, "SkyHanni HoppityEggsManager.kt rabbit.found.new");
        catalog.add(DUPLICATE, Confidence.OBSERVED, "SkyHanni HoppityEggsManager.kt rabbit.duplicate");
        catalog.add(CRUSHED, Confidence.OBSERVED, "SkyHanni CFBarnManager.kt rabbit.crushed");
        catalog.add(EGG, Confidence.OBSERVED, "SkyHanni HoppityEggsManager.kt egg.found");
        catalog.add(HITMAN, Confidence.OBSERVED, "SkyHanni HoppityEggsManager.kt egg.found.hitman");
        catalog.add(BOUGHT, Confidence.OBSERVED, "SkyHanni HoppityEggsManager.kt egg.bought");
        catalog.add(VISITOR, Confidence.OBSERVED, "SkyHanni HoppityEggsManager.kt hoppity.visitor.accepted");
        catalog.add(COLLECTION_TITLE, Confidence.OBSERVED, "SkyHanni HoppityCollectionStats.kt page.current");
        catalog.add(DUPLICATES, Confidence.OBSERVED, "SkyHanni HoppityCollectionStats.kt duplicates.found");
        catalog.add(NOT_FOUND, Confidence.OBSERVED, "SkyHanni HoppityCollectionStats.kt rabbit.notfound");
        catalog.add(PROGRESS, Confidence.VERIFIED, "Recording 2026-12-14_09-51-05");
        catalog.add(FOUND_PERCENT, Confidence.VERIFIED, "Recording 2026-12-14_09-51-05");
        catalog.add(BOOST, Confidence.VERIFIED, "Recording 2026-12-14_09-51-05");
        catalog.add(RARITY, Confidence.UNVERIFIED, "no reference");
        catalog.add(MILESTONES, Confidence.OBSERVED, "SkyHanni HoppityApi.kt inventory.misc");
        catalog.add(REQUIREMENT, Confidence.OBSERVED, "SkyHanni HoppityCollectionStats.kt rabbit.requirement.notmet.amount");
        catalog.add(EGG_LOCATIONS, Confidence.OBSERVED, "SkyHanni HoppityCollectionStats.kt rabbit.requirement.location");
        catalog.add(RESIDENT, Confidence.OBSERVED, "SkyHanni HoppityCollectionStats.kt rabbit.requirement.resident");
        catalog.add(HOTSPOT, Confidence.OBSERVED, "SkyHanni HoppityCollectionStats.kt rabbit.hotspot");
        for (var pattern : ALL) {
            for (String example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
            }
        }
    }

    @Test
    void boundariesAndGlyphs() {
        for (String line : EGG.examples()) assertFalse(RABBIT.compiled().matcher(line).matches());
        assertFalse(RABBIT.compiled().matcher(HITMAN.examples().getFirst()).matches());
        assertFalse(RABBIT.compiled().matcher("You found Arnie (COMMON)!").matches());
        // The live factory says "Max Rabbit Rarity: SPECIAL".
        assertTrue(RABBIT.compiled().matcher("HOPPITY'S HUNT You found Test (SPECIAL)!").matches());
        assertTrue(RARITY.compiled().matcher("SPECIAL RABBIT").matches());
        assertFalse(NEW.compiled().matcher(DUPLICATE.examples().getFirst()).matches());
        assertFalse(DUPLICATE.compiled().matcher("DUPLICATE RABBIT!").matches());
        assertFalse(DUPLICATE.compiled().matcher(NEW.examples().get(1)).matches());
        assertFalse(CRUSHED.compiled().matcher("BARN FULL!").matches());
        assertFalse(COLLECTION_TITLE.compiled().matcher("Chocolate Factory").matches());
        assertFalse(COLLECTION_TITLE.compiled().matcher("Hoppity").matches());
        assertFalse(NOT_FOUND.compiled().matcher("Duplicates Found: 0").matches());
        assertFalse(REQUIREMENT.compiled().matcher("✔ Requirement").matches());
        assertFalse(EGG_LOCATIONS.compiled().matcher("Find 15 unique egg").matches());
        var fresh = NEW.compiled().matcher("NEW RABBIT! +2 \ue001Chocolate and +0.003x \ue001 Chocolate per second!");
        assertTrue(fresh.matches());
        assertEquals("2", fresh.group("chocolate"));
        assertEquals("0.003", fresh.group("multiplier"));
        assertTrue(DUPLICATE.compiled().matcher("DUPLICATE RABBIT! +12 \ue001 Chocolate").matches());
    }
}
