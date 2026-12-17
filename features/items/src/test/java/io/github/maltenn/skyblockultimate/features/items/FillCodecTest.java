package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.items.DepthBook.Depth;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Level;
import java.util.List;
import org.junit.jupiter.api.Test;

class FillCodecTest {
    @Test void independentRowsAndVersion() {
        var state = new FillCodec.State();
        var entry = state.history().entry("a|b\t%+");
        entry.read(2, 10);
        entry.read(15, 600010);
        entry.top(true, 20);
        entry.status = FillModel.Status.LIKELY_FILLED;
        entry.alerted = true;
        state.depth().put(new Depth("W", false, List.of(new Level(5.6, 4, 1), new Level(6, 8, 3)), 20));
        String text = FillCodec.encode(state);
        assertEquals(text, FillCodec.encode(FillCodec.decode(text)));
        assertEquals(text, FillCodec.encode(FillCodec.decode(text.replace("\nd", "\nd\tX\ttrue\t5\tbad\t4\t1\nd"))));
        assertEquals("v1", FillCodec.encode(FillCodec.decode(text.replace("v1", "v2"))));
    }
}
