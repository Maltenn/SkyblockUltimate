package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DragonCardTest {
    @Test void previewAndUnknown() {
        assertNotNull(DragonCard.preview().render());
        var board = new DragonBoard();
        board.spawn(DragonKind.BLUE, 0);
        assertEquals("68t", DragonCard.read(board, DragonKind.BLUE, 32, true, true).rows().getFirst().value());
        assertEquals("3.4s", DragonCard.read(board, DragonKind.BLUE, 32, false, true).rows().getFirst().value());
        board.tick(100);
        assertNull(DragonCard.read(board, DragonKind.BLUE, 100, true, true));
    }
}
