package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CompactorReading.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;

class CompactorReadingTest {
    static SkyblockItem item(String id, String fields) {
        String json = "{\"id\":\"" + id + "\"" + (fields.isEmpty() ? "" : "," + fields) + "}";
        return ItemReader.read(ItemReader.parseJson(json), id, List.of(), 1).orElseThrow();
    }

    @Test
    void sortedSparseAndUnbounded() {
        Device device = read(item("PERSONAL_COMPACTOR_4000", """
                "personal_compact_11":"RARE_DROP","personal_compact_2":"COAL","personal_compact_0":"ICE",
                "personal_compact_1":" ","personal_compact_3":4,"personal_compact_x":"BAD",
                "personal_compact_99999999999":"BAD","personal_deletor_4":"BAD","PERSONAL_DELETOR_ACTIVE":1
                """)).orElseThrow();
        assertEquals(new Device(Kind.COMPACTOR, 4000, List.of(new Entry(0, "ICE"), new Entry(2, "COAL"),
                new Entry(11, "RARE_DROP")), Status.ON, OptionalInt.of(7)), device);
        assertEquals("Rare Drop", words(device.entries().getLast().skyblockId()));
    }

    @Test
    void flags() {
        for (String flag : List.of("1", "-2", "true", "0", "false", "\"yes\"")) {
            Status expected = switch (flag) {
                case "0", "false" -> Status.OFF;
                case "\"yes\"" -> Status.UNKNOWN;
                default -> Status.ON;
            };
            assertEquals(expected, read(item("PERSONAL_DELETOR_5000", "\"PERSONAL_DELETOR_ACTIVE\":" + flag))
                    .orElseThrow().status());
        }
    }

    @Test
    void compactorUsesItsOwnByte() {
        var data = new HashMap<String, Object>();
        data.put("id", "PERSONAL_COMPACTOR_7000");
        data.put("PERSONAL_DELETOR_ACTIVE", (byte) 0);
        data.put("PERSONAL_COMPACTOR_ACTIVE", (byte) 1);
        var stack = ItemReader.read(data, "Compactor", List.of(), 1).orElseThrow();
        assertEquals(Status.ON, read(stack).orElseThrow().status());
    }

    @Test
    void compactorFallsBackToTheDeletorByte() {
        // SkyHanni SkyBlockItemModifierUtils.getPersonalCompactorActive reads PERSONAL_DELETOR_ACTIVE for compactors.
        assertEquals(Status.OFF, read(item("PERSONAL_COMPACTOR_6000", "\"PERSONAL_DELETOR_ACTIVE\":0"))
                .orElseThrow().status());
    }

    @Test
    void tiers() {
        assertTrue(read(item("STONE", "")).isEmpty());
        Map.of(4000, 7, 5000, 14, 6000, 21, 7000, 28, 8000, -1).forEach((tier, hint) -> {
            var device = read(item("PERSONAL_DELETOR_" + tier, "")).orElseThrow();
            assertEquals(hint.intValue(), device.capacity().orElse(-1));
            assertEquals(Status.UNKNOWN, device.status());
            assertTrue(device.entries().isEmpty());
        });
    }
}
