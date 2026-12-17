package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class SackCodecTest {
    @Test
    void canonicalAndChecked() {
        var sack = new SackBook.Sack("Mining Sack", 234);
        var entries = Arrays.stream(SackBook.Certainty.values()).map(c -> new SackBook.Entry("ID" + c.ordinal(),
                "Ore|\\\n%5C\r", Optional.of("ID" + c.ordinal()), "mining_sack", 27, OptionalLong.of(120),
                true, c, 123)).toList();
        String text = SackCodec.encode("mining_sack", sack, entries);
        assertEquals(new SackCodec.Saved(sack, entries), SackCodec.decode("mining_sack", text).orElseThrow());
        for (String bad : List.of("junk", "v1\n", text.substring(0, text.length() - 1),
                text.replace("v1", "v2"), text.replace("234", "0234"), text.replace("27", "29"))) {
            assertTrue(SackCodec.decode("mining_sack", bad).isEmpty());
        }
        assertTrue(SackCodec.decode("other", text).isEmpty());
        var meta = SackCodec.encodeMeta(List.of("unknown", "mining_sack"), 56);
        assertEquals(new SackCodec.Index(List.of("mining_sack", "unknown"), 56),
                SackCodec.decodeMeta(meta.index(), meta.timestamp()).orElseThrow());
        assertTrue(SackCodec.decodeMeta("bad,,slug", "0").isEmpty());
    }
}
