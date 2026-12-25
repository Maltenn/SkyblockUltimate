package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class DropCardTest {
    @Test
    void previewAndLiveRow() {
        var row = new DropBook.Recent("Sorrow", 3, OptionalDouble.of(1200), 0, true);
        String view = new DropCard(List.of(row), 70, 1, 1200).content().toString();
        for (String part : List.of("Sorrow ×3", "1.2k", "Loot share", "1m 10s", "Session · 1")) assertTrue(view.contains(part));
        assertFalse(DropCard.widget().previewValues().isEmpty());
    }
}
