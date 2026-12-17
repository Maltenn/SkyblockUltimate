package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ShareTextTest {
    private final ShareText share = new ShareText("!vq");

    @Test
    void boundedLiteralAndLength() {
        assertEquals("here X !vq", share.apply("here !VQ !vq", "X").orElseThrow());
        for (String bad : new String[]{"!vqx", "a!vq", "/warp !vq", "/msg !vq hi"}) {
            assertTrue(share.apply(bad, "X").isEmpty());
        }
        assertEquals("X!", new ShareText(".*").apply(".*!", "X").orElseThrow());
        for (String invalid : new String[]{"", "a", "a b", "123456789"}) {
            assertEquals("!vq", new ShareText(invalid).token());
        }
        assertTrue(share.apply("!vq", "x".repeat(256)).isPresent());
        assertTrue(share.apply("!vq", "x".repeat(257)).isEmpty());
    }

    @Test
    void coordinatesAndChannels() {
        var point = new Vec3(-12.5, 70.1, 3);
        String expected = "x: -13, y: 70, z: 3 | Vanquisher";
        assertEquals(expected, ShareText.fill(point, ""));
        assertEquals(expected + " mini1A", ShareText.fill(point, "mini1A"));
        Map.of("/pc", "party", "/p chat", "party", "/gc", "guild", "/oc", "officer",
                "/cc", "co-op", "/ac", "all chat", "/msg Alice", "private", "/w Bob", "private",
                "/r", "private", "here", "current channel").forEach((prefix, channel) -> {
                    String input = prefix + " !vq";
                    assertEquals(channel, ShareText.channel(input).orElseThrow());
                    assertEquals(prefix + " X", share.apply(input, "X").orElseThrow());
                });
        assertTrue(ShareText.channel("/warp !vq").isEmpty());
    }
}
