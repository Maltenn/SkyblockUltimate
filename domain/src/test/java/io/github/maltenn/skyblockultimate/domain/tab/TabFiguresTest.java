package io.github.maltenn.skyblockultimate.domain.tab;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.skyblock.PetPatterns;
import io.github.maltenn.skyblockultimate.domain.item.LorePatterns;
import io.github.maltenn.skyblockultimate.domain.tab.TabFigures.Figure;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class TabFiguresTest {
    private final TabSheet sheet;

    TabFiguresTest() {
        PatternCatalog catalog = new PatternCatalog();
        TabPatterns.register(catalog);
        LorePatterns.register(catalog);
        catalog.observed("SkyHanni PetStoragePatterns.kt", PetPatterns.LABEL);
        sheet = new TabSheet(catalog);
    }

    private List<Figure> pick(String... lines) {
        List<String> slots = List.of(lines);
        return TabFigures.pick(sheet.plan(slots).orElseThrow(), slots, 3);
    }

    @Test
    void whatWaitsHereComesFirstThenASkill() {
        assertEquals(List.of(new Figure("5", "Visitors", 1, -1), new Figure("8", "Pests alive", 2, 7),
                        new Figure("54", "Farming", 3, -1)),
                pick("Players (1)", "[1] Corvid", "               Info", "Area: Garden", " Gems: 120", "Visitors: (5)", "Pests:",
                        " Alive: 8", " Bonus: INACTIVE", "", "Skills:", " Farming 54: 81.2%", " Mining 40: 2%"));
    }

    @Test
    void thePlacesOwnNumbersFillTheRest() {
        assertEquals(List.of(new Figure("54", "Farming", 1, -1), new Figure("3,416", "Copper", 0, 4),
                        new Figure("246", "SkyBlock level", -1, -1)),
                pick("Players (1)", "[1] Corvid", "               Info", "Area: Garden", " Copper: 3,416", " Rain: in 28m", "",
                        "Profile: Kiwi", " SB Level: [246] 20/100 XP", "", "Skills:", " Farming 54: 81.2%"));
    }

    @Test
    void aZeroAndALongNumberAreLeftOut() {
        assertEquals(List.of(), pick("Players (1)", "[1] Corvid", "               Info", "Area: Garden", " Gems: 1,234,567,890",
                "Visitors: (0)", " Queue: 0"));
    }
}
