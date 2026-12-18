package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarMenusTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CancelReadTest {
    @Test
    void readsByNameAndRejectsInvalidLore() {
        String title = "Order options";
        var moved = new MenuItem(22, "paper", Optional.empty(), 1, "Cancel Order", List.of("from 50x missing items."));
        assertEquals(new CancelRead(true, 50, false), CancelRead.read(menu(title, moved)).orElseThrow());
        assertEquals(new CancelRead(false, 1520, false),
                CancelRead.read(menu(title, button("Cancel Order", "1,520x items."))).orElseThrow());
        assertTrue(CancelRead.read(menu(title, button("Cancel Order", "Cannot cancel order while there are",
                "64x items."))).orElseThrow().blocked());
        assertTrue(CancelRead.read(menu("Chest", moved)).isEmpty());
        assertTrue(CancelRead.read(menu(title, button("Other", "64x items."))).isEmpty());
        assertTrue(CancelRead.read(menu(title, button("Cancel Order", "1,,2x items.", "9".repeat(100) + "x items."))).isEmpty());
    }
}
