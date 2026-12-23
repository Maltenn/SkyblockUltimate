package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry.OwnedEdit;
import java.util.*;
import org.junit.jupiter.api.Test;

class OwnedLoreSpliceTest {
    @Test
    void growthAndRemovalKeepOriginalIndicesAndOwnerOrder() {
        var lore = List.of("a", "b", "c");
        var lines = new ArrayList<>(List.of("title", "a", "b", "c", "tail"));
        var x = LoreLine.of(new LoreSpan("x", 0, false));
        var edits = List.of(
                new OwnedEdit(Id.of("test.a"), new LoreEdit(0, 1, List.of(x, LoreLine.original(2)))),
                new OwnedEdit(Id.of("test.b"), new LoreEdit(1, 2, List.of())),
                new OwnedEdit(Id.of("test.c"), new LoreEdit(2, 3, List.of(LoreLine.original(0), x))));
        assertEquals(List.of("x", "c", "a", "x"), LoreSplice.visible(lore, edits));
        var seen = new ArrayList<Id>();
        assertFalse(LoreSplice.apply(lines, -1, edits, lore::get, (edit, line) -> fail()));
        assertTrue(LoreSplice.apply(lines, 1, edits, lore::get, (edit, line) -> {
            seen.add(edit.owner());
            return line.plain();
        }));
        assertEquals(List.of(Id.of("test.a"), Id.of("test.c")), seen);
        assertEquals(List.of("title", "x", "c", "a", "x", "tail"), lines);
    }
}
