package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.DistanceEnchant.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Map;

class WearingTest {
    @Test
    void addsEachIdOncePerPiece() {
        var piece = ItemReader.read(Map.of("id", "TEST", "enchantments",
                Map.of(LEGION.enchantId(), 5, BOBBIN.enchantId(), 3)), "", List.of(), 1).orElseThrow();
        var set = Wearing.of(piece, piece, piece, piece);
        assertEquals(20, set.levels(LEGION));
        assertEquals(12, set.levels(BOBBIN));
        assertTrue(set.wears(BOBBIN));
        var vanilla = ItemReader.read(Map.of(), "Helmet", List.of(), 1);
        assertFalse(Wearing.of(null, vanilla.orElse(null)).wears(LEGION));
        assertEquals(0, Wearing.of().levels(BOBBIN));
    }
}
