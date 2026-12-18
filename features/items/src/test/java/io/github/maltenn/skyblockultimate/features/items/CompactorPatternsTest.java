package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CompactorPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class CompactorPatternsTest {
    @Test
    void groups() {
        for (var pattern : ALL) {
            for (String example : pattern.examples()) {
                var match = pattern.compiled().matcher(example);
                assertTrue(match.matches(), example);
                assertEquals(example.substring(example.indexOf('_') + 1, example.lastIndexOf('_')),
                        match.group(pattern == ID ? "type" : "kind"));
                if (pattern != ACTIVE_FIELD) assertEquals(example.substring(example.lastIndexOf('_') + 1),
                        match.group(pattern == ID ? "tier" : "slot"));
            }
        }
    }

    @Test
    void malformed() {
        for (String id : List.of("PERSONAL_COMPACTOR", "PERSONAL_COMPACTOR_ABC", "COMPACTOR_4000")) {
            assertFalse(ID.compiled().matcher(id).matches());
        }
        assertFalse(SLOT_FIELD.compiled().matcher("personal_compact_").matches());
    }
}
