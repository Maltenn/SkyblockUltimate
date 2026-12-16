package io.github.maltenn.skyblockultimate.platform.chat;

import static io.github.maltenn.skyblockultimate.platform.chat.CopyText.Variant.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.platform.chat.CopyText.Variant;
import java.util.List;
import org.junit.jupiter.api.Test;

class CopyTextTest {
    @Test
    void shiftWinsThenControlThenAltUnlessDisabled() {
        Variant[] expected = {MESSAGE, WITH_HOVER, LINE, LINE, FORMATTED, FORMATTED, FORMATTED, FORMATTED};
        for (int bits = 0; bits < 8; bits++) {
            boolean shift = (bits & 4) != 0;
            boolean ctrl = (bits & 2) != 0;
            boolean alt = (bits & 1) != 0;
            assertEquals(expected[bits], CopyText.variant(true, shift, ctrl, alt));
            assertEquals(MESSAGE, CopyText.variant(false, shift, ctrl, alt));
        }
    }

    @Test
    void removesOnlyTheTrailingTwoSpaceChip() {
        assertEquals("Buy  ×3 then sell ×3",
                CopyText.build(MESSAGE, "Buy  ×3 then sell ×3  ×3  ", "", "", List.of()));
        assertEquals("§aBuy §r§bnow",
                CopyText.build(FORMATTED, "", "§aBuy §r§bnow§r  ×3", "", List.of()));
        assertEquals("§c==========", CopyText.build(FORMATTED, "", "§c==========  ", "", List.of()));
    }

    @Test
    void removesSeparatorsButKeepsShortRulesAndEmbeddedDashes() {
        String input = "----------\nTitle  \n ▬▬▬▬▬▬▬▬▬▬  \n---------\n==========\n----------end  ";
        assertEquals("Title\n---------\n----------end", CopyText.build(MESSAGE, input, "", "", List.of()));
    }

    @Test
    void lineUsesOnlyTheClickedText() {
        assertEquals("next", CopyText.build(LINE, "first next", "§bfirst next", "next  ", List.of("detail")));
    }

    @Test
    void distinctPlainHoversInEncounterOrder() {
        assertEquals("Invite\n\nJoin\n\nFrom Alex", CopyText.build(WITH_HOVER, "==========\nInvite  ×3",
                "", "", List.of("§aJoin", "  ", "From Alex  ", "Join", "----------")));
    }

    @Test
    void emptyResultLeavesClipboardAlone() {
        for (Variant variant : Variant.values()) {
            assertEquals("", CopyText.build(variant, "", "", "", List.of()));
        }
        assertEquals("", CopyText.build(MESSAGE, "----------", "", "", List.of()));
        assertEquals("", CopyText.build(FORMATTED, "", "§r  ", "", List.of()));
    }
}
