package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CompactorPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class CompactorPatternsTest {
    @Test
    void groups() {
        for (var pattern : List.of(ID, SLOT_FIELD, ACTIVE_FIELD)) {
            for (String example : pattern.examples()) {
                var match = pattern.compiled().matcher(example);
                assertTrue(match.matches(), example);
                String middle = example.substring(example.indexOf('_') + 1, example.lastIndexOf('_'));
                String skill = pattern == ID ? match.group("skill") : null;
                assertEquals(middle, match.group(pattern == ID ? "type" : "kind") + (skill == null ? "" : "_" + skill));
                if (pattern != ACTIVE_FIELD) assertEquals(example.substring(example.lastIndexOf('_') + 1),
                        match.group(pattern == ID ? "tier" : "slot"));
            }
        }
    }

    @Test
    void skillMenu() {
        var title = SKILL_TITLE.compiled().matcher("(1/2) Personal Farming Compactor");
        assertTrue(title.matches());
        assertEquals("1", title.group("page"));
        assertEquals("2", title.group("pages"));
        assertEquals("Farming", title.group("skill"));
        for (String other : List.of("Personal Compactor", "Personal Deletor", "Personal Compactor 4000")) {
            assertFalse(SKILL_TITLE.compiled().matcher(other).matches(), other);
        }
        assertFalse(SKILL_ENABLED.compiled().matcher("Not ENABLED").matches());
    }

    @Test
    void malformed() {
        for (String id : List.of("PERSONAL_COMPACTOR", "PERSONAL_COMPACTOR_ABC", "PERSONAL_COMPACTOR__4000", "COMPACTOR_4000")) {
            assertFalse(ID.compiled().matcher(id).matches());
        }
        assertFalse(SLOT_FIELD.compiled().matcher("personal_compact_").matches());
    }
}
