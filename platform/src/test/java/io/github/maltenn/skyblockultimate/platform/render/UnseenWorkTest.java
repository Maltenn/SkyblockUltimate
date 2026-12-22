package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UnseenWorkTest {
    @Test
    void aNameIsDrawnAsFarAsTheServerSays() {
        assertFalse(UnseenWork.nameDrawn(70 * 70, 64, 10));
        assertTrue(UnseenWork.nameDrawn(70 * 70, 128, 10));
        assertTrue(UnseenWork.nameDrawn(70 * 70, 64, 100), "the score below the name");
        assertFalse(UnseenWork.nameDrawn(64 * 64, 64, 10), "the game draws nothing at the very edge");
    }
}
