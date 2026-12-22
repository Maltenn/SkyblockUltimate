package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MuncherBookTest {
    @Test
    void orderedAndUnique() {
        assertEquals(List.of("UGLY_FOSSIL", "TUSK_FOSSIL", "HELIX", "CLUBBED_FOSSIL", "CLAW_FOSSIL",
                "WEBBED_FOSSIL", "SPINE_FOSSIL", "FOOTPRINT_FOSSIL"),
                MuncherBook.ALL.stream().map(MuncherBook.Fossil::key).toList());
        for (var f : MuncherBook.ALL) assertEquals(f, MuncherBook.lookup(f.riddle() + ".").orElseThrow());
        assertEquals("HELIX", MuncherBook.lookup("Live'd  underwater!").orElseThrow().key());
        assertTrue(MuncherBook.lookup("is a hint").isEmpty());
    }

    @Test
    void rejectsDamageAndDuplicates() {
        var rows = new ArrayList<String>();
        rows.add("key;name;riddle");
        for (var f : MuncherBook.ALL) rows.add(f.key() + ";" + f.name() + ";" + f.riddle());
        assertEquals(MuncherBook.ALL, MuncherBook.parse(rows));
        for (String bad : List.of("broken", "A;;clue", rows.getLast())) {
            rows.set(1, bad);
            assertThrows(IllegalArgumentException.class, () -> MuncherBook.parse(rows));
        }
    }
}
