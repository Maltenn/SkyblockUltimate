package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class HighlightCommandTest {
    private String saved = "";

    private String type(String input) {
        var result = HighlightCommand.run(saved, input);
        if (result.saved() != null) saved = result.saved();
        return result.message();
    }

    @Test
    void addsAndRemovesOneByOne() {
        assertEquals("No mobs highlighted. Add one: /sbu highlight add zealot", type(""));
        assertEquals("Highlighting zealot", type("add zealot"));
        assertEquals("Highlighting Enderman, Ghost", type("add Enderman, Ghost"));
        assertEquals("zealot, Enderman, Ghost", saved);
        assertEquals("Zealot is highlighted already", type("add Zealot"));
        assertEquals("Removed Enderman", type("remove enderman"));
        assertEquals("Highlighted: zealot, Ghost", type("list"));
        assertEquals("No highlight called \"wolf\". See /sbu highlight list", type("remove wolf"));
        assertEquals("Highlights cleared: zealot, Ghost", type("clear"));
        assertEquals("", saved);
        assertEquals("No mobs highlighted", type("off"));
    }

    @Test
    void theOldFormsStillWork() {
        saved = "zealot";
        assertEquals("Highlighting only Wolf, Ghast", type("Wolf, Ghast"));
        assertEquals("Wolf, Ghast", saved);
        type("off");
        assertEquals("", saved);
    }

    @Test
    void aBestiaryMobGoesByItsFirstName() {
        saved = "wolf, \"Enderman|Nest Enderman\"";
        assertEquals("Highlighted: wolf, Enderman", type(""));
        assertEquals(List.of("wolf", "Enderman"), HighlightCommand.names(saved));
        type("remove Enderman");
        assertEquals("wolf", saved);
    }

    @Test
    void saysWhatIsMissing() {
        saved = "wolf";
        for (String input : List.of("add", "remove", ",")) {
            assertTrue(type(input).startsWith("Which mob? For example /sbu highlight "), input);
            assertEquals("wolf", saved);
        }
    }

    @Test
    void aMistypedVerbKeepsTheList() {
        saved = "zealot, wolf";
        for (String input : List.of("ad ghast", "Addd ghast", "remov wolf", "remvoe wolf", "delete wolf", "claer", "lsit")) {
            assertTrue(type(input).startsWith("Did you mean /sbu highlight "), input);
            assertEquals("zealot, wolf", saved, input);
        }
        assertEquals("To take one off: /sbu highlight remove wolf. To mark none: /sbu highlight clear", type("clear wolf"));
        assertEquals("zealot, wolf", saved);
        type("Lost Adventurer");
        assertEquals("Lost Adventurer", saved);
    }
}
