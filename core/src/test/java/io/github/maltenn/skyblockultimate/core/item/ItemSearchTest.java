package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

/** The words players type, against items as they are remembered. */
class ItemSearchTest {
    private final MenuSearchState box = new MenuSearchState();
    private final MenuSearch.Text sword = box.text("§6Heroic Aspect of the Void §6✪✪", "ASPECT_OF_THE_VOID",
            List.of("§7Damage: §c+120", "§9Sharpness VI, Critical VII", "§9Fire Aspect III", "§9§d§lUltimate Wise V"));
    private final MenuSearch.Text veil = box.text("Fire Veil Wand", "FIRE_VEIL_WAND", List.of("Deals fire 5 times"));

    private boolean finds(String words, MenuSearch.Text item) {
        return box.filter(words).matches(item, () -> OptionalDouble.of(2e6));
    }

    @Test
    void wordsNamesAndIds() {
        assertTrue(finds("", sword));
        assertTrue(finds("void aspect", sword));
        assertTrue(finds("ASPECT_OF_THE", sword));
        assertTrue(finds("damage -diamond", sword));
        assertFalse(finds("aspect -sharp", sword));
        assertTrue(finds(">1m aspect", sword));
        assertFalse(finds("<1m aspect", sword));
        assertFalse(box.filter(">1").matches(sword, OptionalDouble::empty));
    }

    @Test
    void initialsStandForANameOrId() {
        assertTrue(finds("aotv", sword));
        assertTrue(finds("AOTV fire", sword));
        assertFalse(finds("aote", sword));
        assertTrue(finds("fvw", veil));
        assertFalse(finds("ha", box.text("Hot Axe", "", List.of())), "two letters say too little");
        assertTrue(box.filter("aotv").names(sword));
        assertTrue(box.filter("void").names(sword));
        assertFalse(box.filter("sharpness").names(sword));
    }

    @Test
    void aNumberIsTheLevelOfTheWordBeforeIt() {
        for (String words : List.of("sharpness 6", "sharp 6", "sharpness vi", "crit 7", "fire aspect 3", "wise 5")) {
            assertTrue(finds(words, sword), words);
        }
        for (String words : List.of("sharpness 7", "sharpness 5", "critical vi", "fire aspect 2", "wise 4")) {
            assertFalse(finds(words, sword), words);
        }
        assertTrue(finds("damage 120", sword), "no level, so anywhere");
        assertTrue(finds("aspect 120", sword), "three digits are no level");
        assertTrue(finds("fire v", veil), "on the way to Fire Veil");
        assertTrue(finds("pet 14", box.text("Pet", "", List.of("Combat 14"))));
    }

    @Test
    void featuresReadTheBoxOnlyWhileItIsOn() {
        var changes = new ArrayList<String>();
        boolean[] on = {true};
        box.onChange(() -> changes.add(box.query()));
        box.shownWhile(() -> on[0]);
        box.set("cake");
        box.set("cake");
        box.clear();
        assertEquals(List.of("cake", ""), changes);
        box.menuClosed(0, 10);
        box.show("aotv");
        box.menuClosed(60_000_000_000L, 10);
        assertEquals("aotv", box.query(), "kept for the menu that opens next");
        on[0] = false;
        assertEquals("", box.query());
    }
}
