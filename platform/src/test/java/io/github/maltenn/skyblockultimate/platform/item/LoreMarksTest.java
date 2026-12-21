package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry.OwnedEdit;
import java.util.*;
import org.junit.jupiter.api.Test;

class LoreMarksTest {
    private static LoreLine text(String value) {
        return LoreLine.of(new LoreSpan(value, 123, false));
    }

    @Test
    void comparesOnlyWithinEachRangeAndKeepsFirstAppearance() {
        var lore = List.of("A", "B", "C");
        var first = new OwnedEdit(Id.of("test.b"), new LoreEdit(0, 2, List.of()));
        var second = new OwnedEdit(Id.of("test.a"), new LoreEdit(2, 3, List.of()));
        var marks = new LoreMarks(false, true);
        assertFalse(marks.rewrite(first, text("B"), lore));
        assertTrue(marks.rewrite(first, text("C"), lore));
        assertTrue(marks.rewrite(first, text("D"), lore));
        assertTrue(marks.rewrite(second, text("B"), lore));
        assertFalse(marks.rewrite(second, text("C"), lore));
        assertEquals("Edited by test.b, test.a", marks.note(true, true, false, id -> null));

        var colours = new LoreMarks(true, false);
        assertFalse(colours.rewrite(first, LoreLine.original(1), lore));
        assertFalse(colours.rewrite(first, text("  "), lore));
        assertTrue(colours.rewrite(first, text("B"), lore));
        assertTrue(colours.append(second.owner(), "extra", false));
        assertEquals("Edited by Lore", colours.note(true, true, false, id -> "Lore"));
    }

    @Test
    void onlyClassicMarksAdditionsAndOnlyVisibleShiftTrayNamesThem() {
        var marks = new LoreMarks(false, true);
        var owner = Id.of("test.lore");
        marks.rewrite(new OwnedEdit(owner, new LoreEdit(0, 0, List.of())), text("new"), List.of());
        assertFalse(marks.append(owner, "also added", true));
        assertFalse(marks.append(Id.of("test.blank"), " ", false));
        assertTrue(marks.append(Id.of("test.price"), "price", false));
        for (String id : List.of("test.cost", "test.cost", "test.x", "test.y")) {
            assertFalse(marks.append(Id.of(id), "extra", true));
        }
        assertEquals("Edited by test.lore · Added by test.price, test.cost +2",
                marks.note(true, true, false, Id::value));
        assertEquals("", marks.note(false, true, false, Id::value));
        assertEquals("", marks.note(true, false, false, Id::value));
        assertEquals("", marks.note(true, true, true, Id::value));
    }
}
