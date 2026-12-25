package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.skyblock.PetPatterns;
import io.github.maltenn.skyblockultimate.domain.item.LorePatterns;
import io.github.maltenn.skyblockultimate.domain.tab.TabPatterns;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class TabListSectionsTest {
    private static List<String> list(String area, String section) {
        return List.of("Players (1)", "[1] Corvid", "               Info", "Area: " + area, "", section + ":", " Something: 4");
    }

    private static List<String> titles(TabSheet.Plan plan) {
        return plan.groups().stream().map(TabSheet.Group::title).toList();
    }

    /** After a warp the editor offers this island's sections, not those of the island where the key was held last. */
    @Test
    void theEditorOffersTheListOfTheIslandThePlayerIsOn() {
        var catalog = new PatternCatalog();
        TabPatterns.register(catalog);
        LorePatterns.register(catalog);
        catalog.observed("SkyHanni PetStoragePatterns.kt", PetPatterns.LABEL);
        TabListStyle.setCatalog(catalog);
        assertEquals(List.of("Election"), titles(TabListStyle.sections(list("Hub", "Election"))));
        assertEquals(List.of("Visitors"), titles(TabListStyle.sections(list("Garden", "Visitors"))));
        // While the next server loads there is no list to read.
        assertEquals(List.of("Visitors"), titles(TabListStyle.sections(List.of("Corvid"))));
    }
}
