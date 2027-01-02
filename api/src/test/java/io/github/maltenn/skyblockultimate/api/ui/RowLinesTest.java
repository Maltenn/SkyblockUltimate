package io.github.maltenn.skyblockultimate.api.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class RowLinesTest {
    @Test
    void aLongListGoesOnInTheNextLine() {
        assertEquals(List.of(Ui.row("Top", "Squid 42 · Yeti 1", Tone.NEUTRAL)),
                Ui.rowLines("Top", "Squid 42 · Yeti 1", Tone.NEUTRAL));
        assertEquals(List.of(Ui.row("Catches since", "Thunder 96 · Jawbus 94", Tone.WARNING),
                        Ui.row("", "Plhlegblast 92 · Fiery Scuttler 86", Tone.WARNING), Ui.row("", "Ragnarok 90", Tone.WARNING)),
                Ui.rowLines("Catches since", "Thunder 96 · Jawbus 94 · Plhlegblast 92 · Fiery Scuttler 86 · Ragnarok 90", Tone.WARNING));
    }

    @Test
    void onePartIsNeverCut() {
        String text = "One entry that is longer than a whole line of a card may be";
        assertEquals(List.of(Ui.row("A", text, Tone.NEUTRAL)), Ui.rowLines("A", text, Tone.NEUTRAL));
    }
}
