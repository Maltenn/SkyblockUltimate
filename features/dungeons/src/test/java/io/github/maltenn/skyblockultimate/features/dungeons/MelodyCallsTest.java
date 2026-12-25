package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MelodyCallsTest {
    private static String read(String line) {
        var m = MelodyCalls.CALL.compiled().matcher(line);
        return m.matches() ? m.group("player") + ":" + MelodyCalls.progress(m.group("done"), m.group("total"), m.group("percent")) : null;
    }

    @Test void readsWhatOtherModsWrite() {
        assertEquals("Alex:1/3", read("Party > [MVP+] Alex: Melody 33%"));
        assertEquals("Alex:2/3", read("Party > Alex: melody 67%"));
        assertEquals("Alex:2/4", read("Party > Alex: Melody ♪ Terminal [2/4]!"));
        assertEquals("Alex:3/4", read("Party > Alex: Melody terminal is at 75%"));
        assertEquals("Alex:", read("Party > Alex: Melody Terminal Start"));
        assertEquals("Alex:1/3", read("Party > Alex: I ❤ Melody 1/3"));
    }

    @Test void nothingElseCounts() {
        for (String line : List.of("Party > Alex: who has melody?", "Party > Alex: 2/3", "Party > Alex: melody is so bad",
                "Party > Alex: not melody", "Guild > Alex: Melody 33%", "Alex: Melody 33%", "Party > Alex: 33%")) assertNull(read(line), line);
    }

    @Test void goesWhenDoneOrOld() {
        var calls = new MelodyCalls();
        calls.heard("Alex", "", 0);
        calls.heard("alex", "1/3", 5_000);
        calls.heard("Sam", "2/3", 30_000);
        assertEquals(List.of("alex 1/3", "Sam 2/3"), calls.open(31_000).stream().map(c -> c.player() + " " + c.progress()).toList());
        assertEquals(1, calls.open(46_000).size());
        calls.done("SAM");
        assertTrue(calls.open(46_000).isEmpty());
    }
}
