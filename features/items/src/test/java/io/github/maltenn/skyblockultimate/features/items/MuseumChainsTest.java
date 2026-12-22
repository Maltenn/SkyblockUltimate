package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.item.MuseumEntry;
import java.util.*;

class MuseumChainsTest {
    static MuseumEntry item(String id, String set, String parent) {
        return new MuseumEntry(id, "COMBAT", "STARTER", 4, Optional.ofNullable(set),
                Optional.ofNullable(parent), List.of("STARRED_" + id), id.equals("MEDAL"), false);
    }

    static final List<MuseumEntry> ITEMS = List.of(item("X", null, "X_2"), item("X_2", null, "X_3"),
            item("X_3", null, null), item("MEDAL", null, null), item("A", "TEST_SET", null),
            item("B", "TEST_SET", null), item("C", "TEST_SET", null), item("D", "TEST_SET", null));
    static final MuseumChains CHAINS = new MuseumChains(ITEMS);

    @Test void directionAndMembership() {
        assertTrue(CHAINS.covered("X").isEmpty());
        assertEquals(Set.of("X", "X_2"), CHAINS.covered("X_3"));
        assertEquals(List.of("X"), CHAINS.keys("STARRED_X"));
        var set = CHAINS.entries.get("TEST_SET");
        assertEquals(4, set.xp());
        assertEquals(4, set.pieces().size());
        assertEquals(5, CHAINS.entries.size());
    }
}
