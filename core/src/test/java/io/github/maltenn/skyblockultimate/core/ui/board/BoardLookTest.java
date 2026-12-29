package io.github.maltenn.skyblockultimate.core.ui.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class BoardLookTest {
    private static final FixedWidthMeasurer MEASURE = new FixedWidthMeasurer();
    private static final Board BOARD = new Board("SKYBLOCK", "The Garden", "minecraft:sunflower",
            "10:40pm, Late Winter 14th", 0xFF7BE87B, List.of(
                    new Board.Value("Purse", "1,240,500", 0xFFFFD27A, Board.COIN, false),
                    new Board.Value("Bits", "3,120", 0xFF8FE6FF, "minecraft:diamond", false),
                    new Board.Value("Copper", "412", 0xFFFF9F6B, null, true),
                    new Board.Heading("Objective", "⬈ 12m", true),
                    new Board.Line(List.of(new Board.Run("Talk to ", 0xFFFFFFFF), new Board.Run("Jacob", 0xFFFFE07A)), null,
                            false)));

    private static BoardLook.Pen pen(boolean crisp) {
        return new BoardLook.Pen(MEASURE, crisp ? Themes.VANILLA : Themes.MODERN, crisp, TextShadow.SHADOW, 1,
                BoardLook.Rise.STILL);
    }

    /** Every word a board shows, and that each stays inside the board. */
    private static List<String> words(BoardLook.Drawn drawn) {
        List<String> words = new ArrayList<>();
        drawn.list().replay(new Painter() {
            @Override
            public void fillRect(float x, float y, float w, float h, float radius, int argb) {
                assertTrue(w > 0 && h > 0 && y + h <= drawn.height() + 1.01f, "a box ends at " + (y + h));
            }

            @Override
            public void strokeRect(float x, float y, float w, float h, float line, float radius, int argb) {
            }

            @Override
            public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
                assertTrue(x >= 0 && x + MEASURE.width(text, style) <= drawn.width() + 0.01f, text + " leaves the board");
                assertTrue(y >= 0 && y + 8 <= drawn.height(), text + " at " + y + " of " + drawn.height());
                words.add(text.strip());
            }

            @Override
            public void item(String id, float x, float y, float size) {
                assertTrue(x >= 0 && x + size <= drawn.width() && y + size <= drawn.height(), id);
            }

            @Override
            public void pushClip(float x, float y, float w, float h) {
            }

            @Override
            public void popClip() {
            }

            @Override
            public void pushTransform(float x, float y, float scale) {
            }

            @Override
            public void popTransform() {
            }
        });
        return words;
    }

    @ParameterizedTest
    @EnumSource(BoardLook.class)
    void everyDesignSaysEverythingInsideItsOwnEdges(BoardLook look) {
        for (boolean crisp : new boolean[] {false, true}) {
            var pen = pen(crisp);
            float natural = look.width(BOARD, pen);
            for (float width : new float[] {natural, natural + 30}) {
                List<String> words = words(look.draw(BOARD, pen, width));
                for (String wanted : List.of("The Garden", "10:40pm, Late Winter 14th", "1,240,500", "3,120", "412",
                        "Objective", "⬈ 12m", "Talk to", "Jacob")) {
                    assertTrue(words.contains(wanted), look + " leaves out " + wanted + ": " + words);
                }
                assertEquals(look == BoardLook.HYPIXEL, words.contains("SKYBLOCK"), "only Hypixel's own has its title");
            }
        }
    }

    @ParameterizedTest
    @EnumSource(BoardLook.class)
    void aBoardWithoutAPlaceOrRowsStillDraws(BoardLook look) {
        Board lobby = new Board("Kills", null, null, null, 0xFFA78BFF,
                List.of(new Board.Line(List.of(new Board.Run("Alex", 0xFFFFFFFF)), "12", false)));
        List<String> words = words(look.draw(lobby, pen(false), look.width(lobby, pen(false))));
        assertTrue(words.containsAll(List.of("Kills", "Alex", "12")), look + ": " + words);
        var bare = look.draw(new Board(null, "Hub", null, null, 0xFFA78BFF, List.of()), pen(false), 120);
        assertTrue(bare.height() > 8 && words(bare).contains("Hub"), look.name());
    }

    @Test
    void aReceiptsNumbersStandOneStepApartWhereverTheServerLeftALineEmpty() {
        var pen = pen(false);
        var tight = new Board(null, "The Garden", null, null, BOARD.tint(), List.of(BOARD.rows().get(0),
                BOARD.rows().get(1), new Board.Value("Copper", "412", 0xFFFF9F6B, null, false)));
        var open = new Board(null, "The Garden", null, null, BOARD.tint(), BOARD.rows().subList(0, 3));
        assertEquals(BoardLook.RECEIPT.draw(tight, pen, 120).height(), BoardLook.RECEIPT.draw(open, pen, 120).height());
    }

    @Test
    void aStoredNameFindsItsDesignAndAnOldOneTheDefault() {
        for (BoardLook look : BoardLook.values()) {
            assertEquals(look, BoardLook.of(look.id()));
        }
        assertEquals(BoardLook.RECEIPT, BoardLook.of("glass"));
    }

    /** "Symbols without words": the picture stands for the word, a row without one keeps its word. */
    @ParameterizedTest
    @EnumSource(BoardLook.class)
    void symbolsStandForTheirWords(BoardLook look) {
        Board board = new Board(null, "The Garden", null, null, 0xFF7BE87B, List.of(
                new Board.Value("Purse", "1,240,500", -1, Board.COIN, false, true),
                new Board.Value("Sowdust", "287,461", -1, io.github.maltenn.skyblockultimate.api.ui.Ui.SOWDUST, false, true),
                new Board.Value("Brass", "4,432", -1, "minecraft:brick", false, true),
                new Board.Value("Cleanup", "12%", -1, null, false, true)));
        for (boolean crisp : new boolean[] {false, true}) {
            BoardLook.Pen pen = pen(crisp);
            List<String> words = words(look.draw(board, pen, look.width(board, pen)));
            assertTrue(words.containsAll(List.of("1,240,500", "287,461", "4,432", "12%")), words.toString());
            assertTrue(words.stream().anyMatch(word -> word.startsWith("Cleanup")), words.toString());
            assertTrue(words.stream().noneMatch(word -> word.startsWith("Purse") || word.startsWith("Sowdust")
                    || word.startsWith("Brass")), words.toString());
        }
    }
}
