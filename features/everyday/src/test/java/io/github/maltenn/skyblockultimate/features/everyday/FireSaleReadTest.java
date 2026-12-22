package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class FireSaleReadTest {
    static FireSaleRead read(int count, String... lines) {
        return FireSaleRead.read(new TabWidget("Fire Sales", "Fire Sales: (" + count + ")", List.of(lines), true));
    }

    @Test
    void liveSections() {
        var upcoming = read(1, "Starts in: 45h");
        assertEquals(1, upcoming.count().orElseThrow());
        assertEquals(new FireSaleRead.Starts(162000, 3600), upcoming.starts().orElseThrow());
        var running = read(2, "Sled Penguin: 1256/3k");
        assertEquals(2, running.count().orElseThrow());
        assertEquals(List.of(new FireSaleRead.Stock("Sled Penguin", OptionalLong.of(1256), 3000)), running.stocks());
        assertEquals(0, running.unread());
    }

    @Test
    void variantsAndUnread() {
        var sale = read(3, "Hat: /3k", "Hat: Blue: 1,256/2.5k", "Star: 0/500", "Other", "Bad: 1/0");
        assertEquals(List.of(new FireSaleRead.Stock("Hat", OptionalLong.empty(), 3000),
                new FireSaleRead.Stock("Hat: Blue", OptionalLong.of(1256), 2500),
                new FireSaleRead.Stock("Star", OptionalLong.of(0), 500)), sale.stocks());
        assertEquals(2, sale.unread());
        assertEquals(new FireSaleRead.Starts(187200, 3600), read(1, "STARTING IN: 2d 4h").starts().orElseThrow());
        assertTrue(read(0).stocks().isEmpty());
        assertTrue(read(0).starts().isEmpty());
    }
}
