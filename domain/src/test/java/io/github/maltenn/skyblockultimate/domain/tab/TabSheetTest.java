package io.github.maltenn.skyblockultimate.domain.tab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.tab.TabSheet.Block;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet.Group;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet.Part;
import io.github.maltenn.skyblockultimate.api.skyblock.PetPatterns;
import io.github.maltenn.skyblockultimate.domain.item.LorePatterns;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TabSheetTest {
    private final PatternCatalog catalog = new PatternCatalog();
    private final TabSheet sheet;

    TabSheetTest() {
        TabPatterns.register(catalog);
        LorePatterns.register(catalog);
        catalog.observed("SkyHanni PetStoragePatterns.kt", PetPatterns.LABEL);
        sheet = new TabSheet(catalog);
    }

    /** The shape of a recorded Garden list (2026-12-17), with made-up names and numbers. */
    private static final List<String> GARDEN = List.of(
            "          Coop (3)", "[246] Oakstep", "Mallow (Offline 2d)", "", "          Guests (0)", "",
            "               Info", "Area: Garden", " Server: mini12AB", " Gems: 120", " Rain: in 28m ", "",
            "Profile: Kiwi", " SB Level: [246] 20/100 XP", " Bank: 24.6M / 1.2M", " Interest: 14 Hours (12.1k)", "",
            "Pet:", " [Lvl 100] Bee", " MAX LEVEL", "", "Skills:", " Farming 54: 100%",
            "               Info", "Stats:", " Speed: 320", "Visitors: (5)", " Pearl Dealer", "",
            "Election: 3d", " Paul: |||||||||| (60%)");

    @Test
    void everyLineHasOnePlace() {
        var plan = sheet.plan(GARDEN).orElseThrow();
        assertEquals(List.of(new Group(Part.PLAYERS, "Coop", "3", List.of(1, 2))), plan.players());
        assertEquals(List.of(new Block("Garden", "mini12AB"), new Block("Kiwi", "Level 246, bank 24.6M"),
                new Block("Bee", "Level 100, max")), plan.strip());
        assertEquals(List.of(
                new Group(Part.HERE, "This place", "", List.of(9, 10)),
                new Group(Part.HERE, "Visitors", "5", List.of(27)),
                new Group(Part.YOU, "Skills", "", List.of(22)),
                new Group(Part.YOU, "Stats", "", List.of(25)),
                new Group(Part.SOON, "Profile", "", List.of(15)),
                new Group(Part.SOON, "Election", "3d", List.of(30))), plan.groups());
    }

    @Test
    void theRepeatedPlayerHeadingShowsOnce() {
        List<String> slots = new ArrayList<>(List.of("         Players (3)", "[12] Oakstep", "[9] Mallow",
                "         Players (3)", "[1] Corvid", "", "               Info", "Area: Hub", " Server: mini1A"));
        var plan = sheet.plan(slots).orElseThrow();
        assertEquals(List.of(new Group(Part.PLAYERS, "Players", "3", List.of(1, 2, 4))), plan.players());
        assertEquals(List.of(), plan.groups());
    }

    @Test
    void aWidgetWeDoNotKnowStaysWithThisPlace() {
        var plan = sheet.plan(List.of("Players (1)", "[1] Corvid", "               Info", "Area: Hub", "",
                "Brand New Thing: 4", " Something: else")).orElseThrow();
        assertEquals(List.of(new Group(Part.HERE, "Brand New Thing", "4", List.of(6))), plan.groups());
    }

    @Test
    void otherListsAreLeftAlone() {
        assertTrue(sheet.plan(List.of("Oakstep", "Mallow")).isEmpty());
        assertTrue(sheet.plan(List.of("Party (2)", "[12] Oakstep (Mage X)", "Dungeon: Catacombs")).isEmpty());
        assertTrue(sheet.plan(List.of()).isEmpty());
    }
}
