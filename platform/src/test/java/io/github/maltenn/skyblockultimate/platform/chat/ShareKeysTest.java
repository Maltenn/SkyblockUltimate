package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ShareKeysTest {
    @Test
    void pressOnceUntilReleased() {
        var edge = new ShareKeys.Edge();
        assertTrue(edge.press(true, true));
        assertFalse(edge.press(false, true));
        assertFalse(edge.press(true, true));
        assertFalse(edge.press(false, false));
        assertTrue(edge.press(true, false));
    }

    @Test
    void tokens() {
        assertEquals("!place", ShareKeys.hollowsToken("!place"));
        for (String invalid : java.util.List.of("!HERE", "/ch", "a b", " ", "a/b"))
            assertEquals("!ch", ShareKeys.hollowsToken(invalid));
        assertEquals("!fish", ShareKeys.token("!fish", "!water", false));
        assertEquals("!water", ShareKeys.token("!fish", "!water", true));
        assertEquals("!spot", ShareKeys.token("!fish", "!FISH", true));
        assertEquals("!fishspot", ShareKeys.token("!spot", "!spot", true));
        assertEquals("!spot", ShareKeys.token("!fish", "!here", true));
    }
}
