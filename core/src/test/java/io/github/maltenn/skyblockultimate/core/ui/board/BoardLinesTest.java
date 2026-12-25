package io.github.maltenn.skyblockultimate.core.ui.board;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.ui.board.Board.*;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class BoardLinesTest {
    private static final Setting<String> LINES = Setting.text("test.lines", "");

    private static Row value(String label, String value) {
        return new Value(label, value, -1, null, false);
    }

    private static Row line(String text, boolean gap) {
        return new Line(List.of(new Run(text, -1)), null, gap);
    }

    private static Board board(Row... rows) {
        return new Board(null, "Hub", "map", "10:00am", 0, List.of(rows));
    }

    private static final Board HUB = board(value("Purse", "10"), value("Bits", "5"), line("Festival 5m", false),
            new Heading("Objective", null, true), line("Talk to Jerry", false), line("Extra", true));

    private static String said(Board board) {
        return board.rows().stream().map(r -> switch (r) {
            case Value v -> v.label();
            case Heading h -> h.word();
            case Line l -> l.text();
        }).collect(Collectors.joining(","));
    }

    @Test
    void untouchedIsTheServersOwn() {
        assertSame(HUB, BoardLines.parse("").apply(HUB));
    }

    @Test
    void hidesALineAndAHeadingWithItsLines() {
        assertEquals("Purse,Festival 5m,Extra", said(BoardLines.parse("-Bits;-Objective").apply(HUB)));
        var bare = BoardLines.parse("-Location;-Date and time;-Other lines").apply(HUB);
        assertNull(bare.place());
        assertNull(bare.icon());
        assertNull(bare.when());
        assertEquals("Purse,Bits,Objective,Talk to Jerry", said(bare));
    }

    @Test
    void ownOrderKeepsUnknownLinesBehindTheirNeighbour() {
        var lines = BoardLines.parse("#Objective;Bits;Purse");
        assertEquals("Objective,Talk to Jerry,Extra,Bits,Festival 5m,Purse", said(lines.apply(HUB)));
        assertEquals("Copper,Purse", said(lines.apply(board(value("Copper", "1"), value("Purse", "1")))));
        assertEquals("#Objective;Bits;Purse", lines.save());
    }

    @Test
    void movingOneLineLeavesTheOthersWhereTheServerHasThem() {
        // Moved Purse to the end while Copper had not been seen; Copper stays between the server's lines.
        var lines = BoardLines.parse("#Bits;-Motes;Objective;+Purse");
        assertEquals("#Bits;-Motes;Objective;+Purse", lines.save());
        var garden = board(value("Purse", "1"), value("Copper", "1"), value("Bits", "1"), value("Pests", "2"),
                new Heading("Objective", null, true), line("Talk", false), value("Plot", "3"));
        assertEquals("Copper,Bits,Pests,Objective,Talk,Purse,Plot", said(lines.apply(garden)));
        assertEquals("Purse,Bits", said(BoardLines.parse("#+Purse;Bits").apply(board(value("Bits", "1"), value("Purse", "1")))));
        // The line it was put behind is not on this board: the one before that counts.
        assertEquals("Bits,Purse,Date", said(lines.apply(board(value("Purse", "1"), value("Bits", "1"), value("Date", "1")))));
    }

    @Test
    void linesAreListedAsTheServerOrdersThem() {
        var seen = new java.util.LinkedHashMap<String, String>();
        BoardLines.see(seen, board(value("Purse", "1"), value("Bits", "1")), 100);
        BoardLines.see(seen, board(value("Purse", "2"), value("Copper", "1"), value("Bits", "1"), value("Pests", "1")), 100);
        assertEquals(List.of("Location", "Date and time", "Purse", "Copper", "Bits", "Pests"), List.copyOf(seen.keySet()));
        assertEquals("2", seen.get("Purse"));
    }

    @Test
    void theEditor() {
        var thread = new io.github.maltenn.skyblockultimate.core.ClientThread();
        thread.bindToCurrentThread();
        var store = new SettingsStore(thread);
        var seen = BoardLines.words(HUB);
        assertEquals("Talk to Jerry", seen.get("Objective"));
        var list = new BoardLinesList(store, LINES, () -> seen);
        assertEquals(List.of("Location", "Date and time", "Purse", "Bits", "Other lines", "Objective"),
                list.entries().stream().map(e -> e.id()).toList());
        list.set("Bits", "show", "false");
        assertEquals("-Bits", store.get(LINES), "the server's order stays");
        list.move("Purse", -1);
        assertEquals("-Bits", store.get(LINES), "nothing goes above the location");
        list.move("Objective", -1);
        assertTrue(store.get(LINES).startsWith("#"));
        list.set("Bits", "show", "true");
        assertEquals("Purse,Bits,Objective,Talk to Jerry,Festival 5m,Extra", said(BoardLines.parse(store.get(LINES)).apply(HUB)));
    }
}
