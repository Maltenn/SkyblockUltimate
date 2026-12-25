package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

/** Hypixel's progress bars are struck-through spaces, so they are content and not an indent. */
class ProgressBarTextTest {
    private static final Style STRUCK = Style.EMPTY.withStrikethrough(true);

    private static FormattedCharSequence line(String before, String bar, String after) {
        return FormattedCharSequence.composite(FormattedCharSequence.forward(before, Style.EMPTY),
                FormattedCharSequence.forward(bar, STRUCK), FormattedCharSequence.forward(after, Style.EMPTY));
    }

    @Test
    void aBarKeepsItsSpacesAndLosesOnlyTheIndent() {
        FormattedCharSequence bar = line("  ", "          ", " 9/21");
        assertTrue(StyledText.startsWithBar(bar));
        assertEquals("           9/21", StyledText.plain(StyledText.stripIndent(bar)));
        assertEquals("9/21", StyledText.plain(StyledText.stripLeading(bar)));
    }

    @Test
    void anIndentOrStruckWordsAreNoBar() {
        FormattedCharSequence indent = line("   9/21", "", "");
        assertFalse(StyledText.startsWithBar(indent));
        assertEquals("9/21", StyledText.plain(StyledText.stripIndent(indent)));
        assertFalse(StyledText.startsWithBar(line("", "+50", " +65")));
        assertFalse(StyledText.startsWithBar(FormattedCharSequence.EMPTY));
    }
}
