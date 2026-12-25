package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

class WrongPatternsTest {
    @Test
    void observed() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni HideMobNames.kt (slayer.hidemobname)", WrongPatterns.MOB);
        catalog.observed("SkyHanni SlayerApi.kt (checkTypeForCurrentArea), SlayerQuestWarning.kt (Stronghold); "
                + "Skyblocker Area.java (Dragon's Nest, Stillgore Château)", WrongPatterns.AREA);
        catalog.observed("SkyHanni BlockNotSpawnable.kt (slayer.notspawnable)", WrongPatterns.NOT_SPAWNABLE);
        catalog.observed("Skysoft item_list/items.json and recorded Slayer weapon lore", WrongPatterns.WEAPON);
        assertEquals(WrongPatterns.ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (String example : entry.declared().examples()) {
                assertTrue(catalog.compiled(entry.declared()).matcher(example).matches());
            }
        }
        assertFalse(WrongPatterns.NOT_SPAWNABLE.compiled().matcher("Click to slay!").matches());
    }

    @Test
    void groupsAndWholeNames() {
        for (String name : List.of("Zombie", "Zombie Villager", "Crypt Ghoul", "Graveyard Zombie")) {
            assertEquals(Optional.of(ZOMBIE), WrongPatterns.line(WrongPatterns.MOB, name), name);
        }
        for (String name : List.of("Dasher Spider", "Weaver Spider", "Splitter Spider", "Voracious Spider", "Silverfish", "Flaming Spider")) {
            assertEquals(Optional.of(SPIDER), WrongPatterns.line(WrongPatterns.MOB, name), name);
        }
        for (String name : List.of("Wolf", "Howling Spirit", "Pack Spirit")) {
            assertEquals(Optional.of(WOLF), WrongPatterns.line(WrongPatterns.MOB, name), name);
        }
        for (String name : List.of("Enderman", "Voidling Fanatic")) {
            assertEquals(Optional.of(ENDERMAN), WrongPatterns.line(WrongPatterns.MOB, name), name);
        }
        for (String name : List.of("Blaze", "Mutated Blaze", "Bezal", "Smoldering Blaze")) {
            assertEquals(Optional.of(BLAZE), WrongPatterns.line(WrongPatterns.MOB, name), name);
        }
        for (String name : List.of("Graveyard", "Crypts", "Revenant Cave")) {
            assertEquals(Optional.of(ZOMBIE), WrongPatterns.line(WrongPatterns.AREA, name), name);
        }
        for (String name : List.of("Spider Mound", "Arachne's Burrow", "Arachne's Sanctuary", "Burning Desert")) {
            assertEquals(Optional.of(SPIDER), WrongPatterns.line(WrongPatterns.AREA, name), name);
        }
        for (String name : List.of("Ruins", "Howling Cave", "Soul Cave", "Spirit Cave", "Restless Cave")) {
            assertEquals(Optional.of(WOLF), WrongPatterns.line(WrongPatterns.AREA, name), name);
        }
        for (String name : List.of("Void Sepulture", "Zealot Bruiser Hideout", "Dragon's Nest")) {
            assertEquals(Optional.of(ENDERMAN), WrongPatterns.line(WrongPatterns.AREA, name), name);
        }
        for (String name : List.of("Stronghold", "The Wasteland", "Smoldering Tomb")) {
            assertEquals(Optional.of(BLAZE), WrongPatterns.line(WrongPatterns.AREA, name), name);
        }
        for (String name : List.of("Stillgore Château", "Oubliette")) {
            assertEquals(Optional.of(VAMPIRE), WrongPatterns.line(WrongPatterns.AREA, name), name);
        }
        for (String name : List.of("Old Wolf", "Zealot", "Revenant Sycophant", "Crypt Ghoul Lord")) {
            assertFalse(WrongPatterns.MOB.compiled().matcher(name).matches());
        }
        for (String name : List.of("Village", "Spider's Den", "The End")) {
            assertTrue(SlayerAreas.area(name).isEmpty());
        }
    }
}
