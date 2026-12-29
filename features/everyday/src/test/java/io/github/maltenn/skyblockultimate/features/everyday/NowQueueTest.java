package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.features.everyday.NowQueue.Note;
import io.github.maltenn.skyblockultimate.features.everyday.NowQueue.Rank;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class NowQueueTest {
    private final NowQueue queue = new NowQueue();
    private long now = 1_000_000;

    private static Note note(String key, Rank rank, long millis) {
        return new Note(key, rank, new Now.Row("clock", key, "", Tone.NEUTRAL), millis);
    }

    private String look(boolean fight, Note... notes) {
        now += 1000;
        return String.join(" ", queue.look(List.of(notes), fight, now).stream().map(Note::key).toList());
    }

    @Test
    void theMostUrgentRankFirstThenTheShorterTime() {
        assertEquals("bid full forge timer sam god zoo auction", look(false,
                note("auction", Rank.EVENT, 240_000), note("zoo", Rank.EVENT, 60_000), note("god", Rank.EFFECT, 5_000),
                note("sam", Rank.PARTY, NowQueue.READ), note("timer", Rank.YOURS, 40_000), note("forge", Rank.YOURS, NowQueue.READ),
                note("full", Rank.LOSING, NowQueue.STANDS), note("bid", Rank.LOSING, 200_000)));
    }

    @Test
    void aFightHoldsBackPotionsAndEvents() {
        Note[] all = {note("full", Rank.LOSING, NowQueue.STANDS), note("forge", Rank.YOURS, NowQueue.READ),
                note("sam", Rank.PARTY, NowQueue.READ), note("god", Rank.EFFECT, 5_000), note("zoo", Rank.EVENT, 5_000)};
        assertEquals("full forge sam", look(true, all));
        assertEquals("full forge sam god zoo", look(false, all));
    }

    @Test
    void newsIsReadForTwentySecondsAndOnlyWhileItStandsFirst() {
        Note forge = note("forge", Rank.YOURS, NowQueue.READ);
        Note mill = note("mill", Rank.YOURS, NowQueue.READ);
        for (int i = 0; i < 20; i++) assertEquals("full forge", look(false, note("full", Rank.LOSING, NowQueue.STANDS), forge));
        List<String> seen = new ArrayList<>();
        for (int i = 0; i < 41; i++) seen.add(look(false, forge, mill));
        assertEquals("forge mill", seen.get(0));
        assertEquals("forge mill", seen.get(19));
        assertEquals("mill", seen.get(20));
        assertEquals("mill", seen.get(39));
        assertEquals("", seen.get(40));
    }

    @Test
    void theSameNewsDoesNotComeBackAfterAShortGapButANewOneDoes() {
        Note sam = note("sam", Rank.PARTY, NowQueue.READ);
        for (int i = 0; i < 21; i++) look(false, sam);
        assertEquals("", look(false, sam));
        for (int i = 0; i < 30; i++) look(false);
        assertEquals("", look(false, sam), "a warp takes this long");
        for (int i = 0; i < 61; i++) look(false);
        assertEquals("sam", look(false, sam), "gone for a minute, so it happened again");
    }
}
