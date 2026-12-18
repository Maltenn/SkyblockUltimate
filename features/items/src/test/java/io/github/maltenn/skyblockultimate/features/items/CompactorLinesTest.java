package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CompactorReading.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import java.util.stream.IntStream;

class CompactorLinesTest {
    @Test
    void compactAndExpanded() {
        var device = new Device(Kind.COMPACTOR, 7000, IntStream.range(0, 9)
                .mapToObj(i -> new Entry(i, "ITEM_" + i)).toList(), Status.ON, OptionalInt.empty());
        var lines = CompactorLines.lines(device, CompactorReading::words, false);
        assertEquals(new TooltipLine("Compactor 7000 · 9 items · On", TooltipLine.GREEN), lines.getFirst());
        assertEquals(8, lines.size());
        assertEquals("Item 5", lines.get(6).text());
        assertEquals("+3 more", lines.getLast().text());
        var all = CompactorLines.lines(device, CompactorReading::words, true);
        assertEquals(10, all.size());
        assertEquals("Item 8", all.getLast().text());
    }

    @Test
    void empty() {
        Map.of(Status.OFF, TooltipLine.RED, Status.UNKNOWN, TooltipLine.GRAY).forEach((status, color) -> {
            var device = new Device(Kind.DELETOR, 5000, List.of(), status, OptionalInt.empty());
            assertEquals(List.of(new TooltipLine("Deletor 5000 · no items set · " + words(status.name()), color)),
                    CompactorLines.lines(device, id -> fail(), false));
        });
    }
}
