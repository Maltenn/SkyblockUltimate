package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class TabCardContentTest {
    private Element build(String value, String... lines) {
        return TabCardContent.build(new TabSections.Section("test", "Test", value, List.of(lines), List.of()),
                List.of(), 6, true, true, true, false, List.of());
    }

    @Test
    void quiet() {
        for (var text : List.of("", "None", "Not announced")) assertEquals(Element.EMPTY, build(text));
        assertEquals(Element.EMPTY, build("", "None"));
        assertNotEquals(Element.EMPTY, build("None left"));
    }

    @Test
    void chipPairsAndMeters() {
        assertEquals(Ui.card(Ui.header("Test", Ui.chip("3", Tone.NEUTRAL)), List.of(
                Ui.row("Goblin Slayer", "40%"), Ui.meter(.4f, Tone.NEUTRAL),
                Ui.row("Bank", "25M / 3.4M"), Ui.line("640/2,000"), Ui.meter(.32f, Tone.NEUTRAL),
                Ui.line("12:30pm"), Ui.line("2/0"))),
                build("3", "Goblin Slayer: 40%", "Bank: 25M / 3.4M", "640/2,000", "12:30pm", "2/0"));
    }

    @Test
    void picturesForKnownSections() {
        var skills = new TabSections.Section("skills", "Skills", "", List.of("Mining 50"), List.of());
        assertTrue(TabCardContent.build(skills, List.of(), 6, true, true, true, false, List.of()).toString().contains("minecraft:diamond_sword"));
        assertFalse(TabCardContent.build(skills, List.of(), 6, true, true, false, false, List.of()).toString().contains("minecraft:"));
        assertNull(TabIcons.of("skills_2"));
    }

    @Test
    void explicitPicksRespectCap() {
        var s = new TabSections.Section("test", "Test", "", List.of("First", "Second", "Third"), List.of());
        String card = TabCardContent.build(s, List.of("3", "1", "2"), 2, false, true, true, false, List.of()).toString();
        assertTrue(card.contains("Third") && card.indexOf("Third") < card.indexOf("First"));
        assertFalse(card.contains("Second"));
    }
}
