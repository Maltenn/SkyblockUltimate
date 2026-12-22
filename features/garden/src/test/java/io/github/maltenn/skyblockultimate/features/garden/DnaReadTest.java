package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.*;

class DnaReadTest {
    private Optional<DnaBoard> read(String title, int size, String name, char code) {
        var items = new ArrayList<MenuItem>();
        for (int i = 9; i <= 44; i++) {
            if (i == 9 && name == null) continue;
            items.add(new MenuItem(i, "paper", Optional.empty(), 1, i == 9 ? name : "DNA", List.of(),
                    false, i == 9 ? code : "ce9a".charAt(i / 9 - 1)));
        }
        return DnaRead.read(new Menu(Menu.UNKNOWN, title, Optional.empty(), size, items));
    }

    @Test void complete() {
        assertEquals("ce9a".repeat(9), read("Dustgrain DNA", 54, "DNA Strand", 'c').orElseThrow().key());
    }

    @Test void reject() {
        assertTrue(read("Crop Analyzer", 54, "DNA", 'c').isEmpty());
        assertTrue(read("Dustgrain DNA", 45, "DNA", 'c').isEmpty());
        assertTrue(read("Dustgrain DNA", 54, null, 'c').isEmpty());
        assertTrue(read("Dustgrain DNA", 54, "Ultimate DNA", 'c').isEmpty());
        assertTrue(read("Dustgrain DNA", 54, "DNA", '6').isEmpty());
        assertTrue(read("Dustgrain DNA", 54, "DNA", 'e').isEmpty());
    }
}
