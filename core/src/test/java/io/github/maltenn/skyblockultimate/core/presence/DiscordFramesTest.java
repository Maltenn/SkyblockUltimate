package io.github.maltenn.skyblockultimate.core.presence;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.presence.PresenceStatus;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class DiscordFramesTest {
    private final FakeTransport pipe = new FakeTransport();
    private final PresenceLink link = new PresenceLink(pipe, failure -> fail(failure), true);

    @Test void bytesAndPartialReads() throws IOException {
        assertArrayEquals(new byte[]{1,0,0,0,2,0,0,0,123,125}, DiscordFrames.encode(1, "{}"));
        pipe.reply(3, "h\u00e9");
        assertEquals(new DiscordFrames(3, "h\u00e9"), DiscordFrames.decode(pipe));
        pipe.replies.add(new byte[]{1,0,0,0,112,17,1,0});
        assertThrows(IOException.class, () -> DiscordFrames.decode(pipe));
        pipe.replies.add(new byte[]{1,0,0,0,-1,-1,-1,-1});
        assertThrows(IOException.class, () -> DiscordFrames.decode(pipe));
    }

    @Test void sequentialExchangeAndReconnect() {
        pipe.reply(1, "{\"evt\":\"READY\"}");
        pipe.reply(3, "{\"echo\":42}");
        pipe.reply(2, "{}");
        link.submit("123", "{}", 0);
        link.step(0);
        assertEquals(PresenceStatus.CONNECTED, link.status());
        link.step(0);
        assertArrayEquals(DiscordFrames.encode(4, "{\"echo\":42}"), pipe.writes.getLast());
        assertEquals(PresenceStatus.WAITING, link.status());
        link.step(4_999_999_999L);
        assertEquals(1, pipe.opens);
        pipe.reply(1, "{\"evt\":\"READY\"}");
        link.step(5_000_000_000L);
        assertEquals(2, pipe.opens);
    }

    @Test void shutdownClearsAndCloses() {
        pipe.reply(1, "{\"evt\":\"READY\"}");
        pipe.reply(1, "{}");
        pipe.reply(1, "{}");
        link.submit("123", "{}", 0);
        link.step(0);
        link.step(0);
        link.shutdown();
        assertEquals(3, pipe.writes.size());
        assertArrayEquals(DiscordFrames.encode(0, "{\"v\":1,\"client_id\":\"123\"}"), pipe.writes.getFirst());
        assertArrayEquals(DiscordFrames.encode(1, DiscordPayloads.command(null, 2)), pipe.writes.getLast());
        assertTrue(pipe.closed);
    }

    @Test void idleRestartWithoutHeartbeat() {
        pipe.reply(1, "{\"evt\":\"READY\"}");
        pipe.reply(1, "{}");
        link.submit("123", "{}", 0);
        link.step(0);
        link.step(0);
        link.step(60_000_000_000L);
        assertEquals(2, pipe.writes.size());
        pipe.gone = true;
        link.step(65_000_000_000L);
        assertEquals(PresenceStatus.WAITING, link.status());
        pipe.gone = false;
        pipe.reply(1, "{\"evt\":\"READY\"}");
        pipe.reply(1, "{}");
        link.step(70_000_000_000L);
        link.step(70_000_000_000L);
        assertEquals(4, pipe.writes.size());
        assertEquals(PresenceStatus.CONNECTED, link.status());
    }

    @Test void rejectionNeedsRetryOrNewId() {
        pipe.reply(2, "{\"code\":4000}");
        link.submit("1", "{}", 0);
        link.step(0);
        assertEquals(PresenceStatus.REJECTED, link.status());
        link.step(Long.MAX_VALUE);
        assertEquals(1, pipe.opens);
        pipe.reply(1, "{\"evt\":\"ERROR\"}");
        link.submit("1", "{}", 1);
        link.step(1);
        assertEquals(2, pipe.opens);
        assertEquals(PresenceStatus.REJECTED, link.status());
        pipe.reply(1, "{\"evt\":\"READY\"}");
        link.submit("2", "{}", 1);
        link.step(2);
        assertEquals(PresenceStatus.CONNECTED, link.status());
    }
}
