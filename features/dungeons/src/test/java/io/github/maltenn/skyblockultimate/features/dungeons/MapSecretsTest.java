package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.dungeons.MapSecrets.Count;
import java.util.List;
import org.junit.jupiter.api.Test;

class MapSecretsTest {
    private final MapRoom a = new MapRoom(List.of(1, 2), Kind.NORMAL, State.WHITE, "");
    private final MapRoom b = new MapRoom(List.of(3), Kind.NORMAL, State.DISCOVERED, "");
    private final MapSecrets secrets = new MapSecrets();

    @Test void theBarOfTheRoomBeforeCountsForNothing() {
        assertFalse(secrets.read(a, null, 0));
        assertTrue(secrets.read(a, new Count(2, 7), 500), "a new bar in this room");
        assertEquals("2/7", secrets.text(a));
        assertFalse(secrets.read(b, new Count(2, 7), 1_000));
        assertEquals("", secrets.text(b));
        assertTrue(secrets.read(b, new Count(0, 3), 1_400));
        assertTrue(secrets.read(b, new Count(1, 3), 1_500));
        assertFalse(secrets.read(b, new Count(1, 3), 1_600));
        assertEquals("1/3", secrets.text(b));
        assertFalse(secrets.read(null, new Count(1, 3), 2_000));
        assertEquals("2/7", secrets.text(a));
    }

    @Test void twoRoomsWithTheSameCount() {
        secrets.read(a, new Count(0, 4), 0);
        assertEquals("", secrets.text(a));
        assertTrue(secrets.read(a, new Count(0, 4), MapSecrets.LATE));
        secrets.read(b, new Count(0, 4), 5_000);
        assertEquals("", secrets.text(b));
        secrets.read(b, new Count(0, 4), 5_000 + MapSecrets.LATE);
        assertEquals("0/4", secrets.text(b));
    }

    @Test void nothingLeftToSay() {
        secrets.read(a, null, 0);
        secrets.read(a, new Count(7, 7), 10);
        assertEquals("", secrets.text(new MapRoom(a.tiles(), a.kind(), State.GREEN, "")));
        assertFalse(secrets.read(a, new Count(9, 7), 20));
        assertFalse(secrets.read(new MapRoom(List.of(9), Kind.UNOPENED, State.UNOPENED, ""), new Count(1, 2), 30));
    }
}
