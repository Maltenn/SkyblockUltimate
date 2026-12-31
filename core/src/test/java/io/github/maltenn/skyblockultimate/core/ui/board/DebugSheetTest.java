package io.github.maltenn.skyblockultimate.core.ui.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The lines are the ones on Marc's screen with Sodium, Iris and ImmediatelyFast (2026-12-30). */
class DebugSheetTest {
    private static String said(Board board) {
        StringBuilder out = new StringBuilder(String.valueOf(board.place()));
        for (Board.Row row : board.rows()) {
            out.append(" | ").append(row instanceof Board.Value v ? v.label() + "=" + v.value() : ((Board.Line) row).text());
        }
        return out.toString();
    }

    private static Board board(String title, List<DebugSheet.Fact> facts, String... lines) {
        return DebugSheet.board(new DebugSheet.Group(title, facts, List.of(lines)), 1, 2, 3);
    }

    @Test
    void factsAndLinesBecomeRows() {
        assertEquals("Iris | Version=1.12.5+mc26.4.1 | Shader Pack=(off)",
                said(board("Iris", List.of(new DebugSheet.Fact("Version", "1.12.5+mc26.4.1", 9)), "Shader Pack: (off)")));
        assertEquals("System Specs | NVIDIA GeForce RTX 5080 (dGPU) | Vulkan 1.4.351 NVIDIA 616.92",
                said(board("System Specs", List.of(), "NVIDIA GeForce RTX 5080 (dGPU)", "Vulkan 1.4.351 NVIDIA 616.92")));
        assertEquals(9, ((Board.Value) board("Iris", List.of(new DebugSheet.Fact("Version", "1", 9))).rows().getFirst()).argb());
    }

    @Test
    void aModWithoutAGroupIsNamedByItsFirstLine() {
        assertEquals("ImmediatelyFast 1.18.1+26.4.1 | Map Atlas=0x2048x2048 (0 maps)",
                said(board("", List.of(), "ImmediatelyFast 1.18.1+26.4.1", "Map Atlas: 0x2048x2048 (0 maps)")));
        assertEquals("null | Server=\"Hypixel BungeeCord\" | Packets=65 tx, 1796 rx",
                said(board("", List.of(), "Server: \"Hypixel BungeeCord\"", "", "Packets: 65 tx, 1796 rx")));
        assertEquals("null | one line", said(board("", List.of(), "one line")), "nothing would be left under it");
    }

    @Test
    void theHelpIsOneRowPerKey() {
        Board keys = DebugSheet.keys("Keys", List.of("Debug charts: [F3+1] Profiler hidden; [F3+2] fps visible;",
                "[F3+3] Bandwidth + Ping hidden; [F3+4] Lightmap hidden", "To edit: press [F3+F6]"), "Choose lines", 1, 2, 3, 4);
        assertEquals("Keys | Profiler=F3+1 | fps=F3+2 | Bandwidth + Ping=F3+3 | Lightmap=F3+4 | Choose lines=F3+F6", said(keys));
        assertEquals(4, ((Board.Value) keys.rows().get(1)).argb(), "a chart that is open stands out");
    }

    @Test
    void boardsNeverLieOverEachOther() {
        var sizes = List.of(new DebugSheet.Size(200, 90, -1), new DebugSheet.Size(180, 60, 1), new DebugSheet.Size(150, 80, 1),
                new DebugSheet.Size(120, 40, 0), new DebugSheet.Size(210, 100, 1), new DebugSheet.Size(100, 50, 0),
                new DebugSheet.Size(140, 70, -1));
        for (int width = 420; width <= 1280; width += 20) {
            for (int height = 240; height <= 720; height += 20) {
                var spots = DebugSheet.place(sizes, width, height, 4, 130, 160, height - 60, 3);
                if (spots == null) continue;
                for (int i = 0; i < spots.size(); i++) {
                    var a = spots.get(i);
                    var s = sizes.get(i);
                    assertFalse(a.x() < 4 || a.y() < 4 || a.x() + s.width() > width - 4 || a.y() + s.height() > height - 4,
                            "outside at " + width + "x" + height);
                    assertFalse(a.x() < 164 && a.y() < 130, "over the clean card");
                    assertFalse(a.x() < 164 && a.y() + s.height() > height - 60, "over the chat");
                    for (int j = 0; j < i; j++) {
                        var b = spots.get(j);
                        var t = sizes.get(j);
                        assertFalse(a.x() < b.x() + t.width() && b.x() < a.x() + s.width() && a.y() < b.y() + t.height()
                                && b.y() < a.y() + s.height(), i + " over " + j + " at " + width + "x" + height);
                    }
                }
            }
        }
        assertNotNull(DebugSheet.place(sizes, 1280, 720, 4, 130, 160, 700, 3));
        assertNull(DebugSheet.place(sizes, 300, 200, 4, 130, 160, 196, 3));
    }
}
