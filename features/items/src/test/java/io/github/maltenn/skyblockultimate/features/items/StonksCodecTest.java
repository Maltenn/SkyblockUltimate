package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class StonksCodecTest {
    @Test
    void roundTripAndInvalidSaves() {
        var round = new StonksRound(1000, 1040, 2000002L, 31L, true, true, true, 800);
        assertEquals(round, StonksCodec.decode(StonksCodec.encode(round)));
        for (String value : List.of("", "broken", "s1:1:2:b:4:5:6", "s1:10:9:1:2:3:4",
                "s1:1:2:3:4:8:9", "s1:1:2:3:4:7:9:", "s2:1:2:3:4:5:6")) {
            assertEquals(StonksRound.EMPTY, StonksCodec.decode(value));
        }
    }
}
