package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TeleportLog.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TeleportLogTest {
    final Pad start = new Pad(-1, 0, 0), end = new Pad(1, 0, 0);
    final Pad a = new Pad(-6, 0, -6), b = new Pad(6, 0, -6);
    final Pad c = new Pad(6, 0, 6), d = new Pad(-6, 0, 6);
    final Layout room = TeleportPads.read(Set.of(a, b, c, d, start, end));
    final TeleportLog log = new TeleportLog(room);

    @Test
    void pairingIsOptionalAndRealJumpsTakePrecedence() {
        for (boolean paired : List.of(true, false)) {
            var memory = new TeleportLog(room, paired);
            memory.jump(start, a);
            assertEquals(Set.of(start, a), memory.used());
            assertEquals(Optional.of(a), memory.destination(start));
            assertEquals(paired ? Optional.of(start) : Optional.empty(), memory.destination(a));
            memory.jump(a, b);
            assertEquals(Optional.of(b), memory.destination(a));
        }
    }

    @Test
    void lastUnusedOuterPad() {
        log.jump(start, a);
        log.jump(b, c);
        assertEquals(1, log.padsLeft());
        assertEquals(new Answer(Optional.of(d), Source.LAST_PAD, true, 1), log.answer());
    }

    @Test
    void usedAndCentreNeverVoteAndSeenBeatsFacing() {
        log.jump(start, a);
        log.look(a, List.of(start, end, b, c));
        assertEquals(2, log.answer().candidates());
        log.jump(a, b);
        assertEquals(new Answer(Optional.of(c), Source.LOOK, false, 1), log.answer());
        log.look(b, List.of(a, c));
        assertEquals(new Answer(Optional.of(c), Source.LOOK, true, 1), log.answer());
        log.jump(d, end);
        assertEquals(new Answer(Optional.of(d), Source.JUMP, true, 1), log.answer());
    }

    @Test
    void mostHitsAfterDisagreementRemainTentative() {
        log.look(a, List.of(c));
        log.look(b, List.of(c));
        log.look(d, List.of(b));
        assertEquals(new Answer(Optional.of(c), Source.LOOK, false, 1), log.answer());
    }
}
