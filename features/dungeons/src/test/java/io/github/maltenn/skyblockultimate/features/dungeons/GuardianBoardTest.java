package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.GuardianKind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class GuardianBoardTest {
    private GuardianBoard board = new GuardianBoard(0);
    private static final Vec3 HERE = new Vec3(0, 0, 0);

    private static NameTag tag(String kind, String hp, int distance) {
        return new NameTag(distance, kind + " Guardian " + hp + "❤", HERE.add(distance, 0, 0));
    }

    private void side(long now, String... lines) {
        board.sidebar(GuardianBoard.lines(List.of(lines), now), now);
        board.update(now, 10, 15, 30);
    }

    private void tags(long now, NameTag... names) {
        board.entities(List.of(names), HERE, now);
        board.update(now, 10, 15, 30);
    }

    @Test
    void balanceByEitherSource() {
        for (boolean sidebar : List.of(true, false)) {
            board = new GuardianBoard(0);
            if (sidebar) {
                side(1, "- Healthy 1M", "- Reinforced 1M", "- Laser 1M", "- Chaos 1M");
                side(2, "- Healthy 800k", "- Reinforced 900k", "- Laser 120k", "- Chaos 700k");
            } else {
                tags(2, tag("Healthy", "800k/1M", 2), tag("Reinforced", "900k/1M", 3),
                        tag("Laser", "120k/1M", 4), tag("Chaos", "700k/1M", 5));
            }
            assertEquals(2520000, board.total.hp());
            assertEquals(63, board.total.percent());
            assertEquals(LASER, board.low);
            assertEquals(REINFORCED, board.high);
            assertEquals(78, board.spread());
            assertTrue(board.announceAhead(LASER));
            assertFalse(board.announceAhead(LASER));
            assertFalse(board.ready);
        }
    }

    @Test
    void closestTagWinsUntilMissing() {
        side(1, "- Healthy 800k");
        tags(2, tag("Healthy", "1M", 2), tag("Healthy", "3M", 4));
        side(3, "- Healthy 700k");
        assertEquals(1000000, board.total.hp());
        tags(4);
        assertEquals(700000, board.total.hp());
        assertEquals(1000000, board.total.max());
        assertTrue(board.rows.get(HEALTHY).sidebar());
        assertTrue(board.down.isEmpty());
        assertFalse(board.rows.containsKey(CHAOS));
    }

    @Test
    void onlyFreshSidebarEvidenceCanReviveAMissingTag() {
        side(1, "- Chaos 1M", "- Healthy 100");
        tags(2, tag("Chaos", "0", 5));
        tags(3);
        assertEquals(0, board.revives);
        tags(4, tag("Chaos", "0", 5));
        side(5, "- Chaos 800k", "- Healthy 100");
        assertEquals(0, board.revives);
        tags(6);
        assertEquals(1, board.revives);
        assertEquals(80, board.rows.get(CHAOS).percent());
        assertNull(board.tenths);
    }

    @Test
    void disappearanceNeedsEvidence() {
        side(1, "- Healthy 10", "- Reinforced");
        side(2);
        assertTrue(board.down.isEmpty());
        side(3, "- Healthy 10", "- Chaos 2");
        side(4, "- Healthy");
        assertEquals(Set.of(CHAOS), board.down.keySet());
        tags(5, tag("Healthy", "10", 40), tag("Laser", "1", 45));
        tags(6);
        assertEquals(Set.of(CHAOS, HEALTHY), board.down.keySet());
        assertEquals(6L, board.down.get(HEALTHY));
        assertFalse(board.rows.containsKey(REINFORCED));
    }

    @Test
    void deadlinesAndAutomaticFinish() {
        for (long seconds : List.of(7, 10)) {
            board = new GuardianBoard(0);
            side(100, "- Healthy 0", "- Laser 1", "- Reinforced 2", "- Chaos 1");
            board.update(100, seconds, 15, 30);
            assertEquals(seconds * 10, board.tenths);
            side(200, "- Healthy 0", "- Laser 0", "- Reinforced 2", "- Chaos 1");
            board.update(200, seconds, 15, 30);
            assertEquals(seconds * 10 - 1, board.tenths);
            board.update(100 + seconds * 1000, seconds, 15, 30);
            assertTrue(board.late);
            assertNull(board.tenths);
            side(11000, "- Healthy 0", "- Laser 0", "- Reinforced 0", "- Chaos 0");
            assertFalse(board.late);
            assertNull(board.windowStart);
            assertFalse(board.done(13999));
            assertTrue(board.done(14000));
            board = new GuardianBoard(14000);
            assertEquals(0, board.alive());
            assertFalse(board.done(18000));
        }
    }

    @Test
    void revivalRearmsCallsButDoesNotOpenWindow() {
        tags(1, tag("Healthy", "10/100", 2), tag("Laser", "10/100", 3));
        assertFalse(board.ready);
        tags(2, tag("Healthy", "10", 2), tag("Laser", "10", 3),
                tag("Reinforced", "41/100", 4), tag("Chaos", "15/100", 5));
        assertEquals(HEALTHY, board.low);
        assertTrue(board.announceAhead(HEALTHY));
        assertTrue(board.announceAhead(LASER));
        for (int i = 0; i < 2; i++) {
            tags(3, tag("Healthy", "10", 2), tag("Laser", "10", 3),
                    tag("Reinforced", "15", 4), tag("Chaos", "15", 5));
            assertTrue(board.announceReady());
            assertFalse(board.announceReady());
            tags(4, tag("Healthy", "10", 2), tag("Laser", "10", 3),
                    tag("Reinforced", "0", 4), tag("Chaos", "15", 5));
            assertNotNull(board.tenths);
            tags(5, tag("Healthy", "10", 2), tag("Laser", "10", 3),
                    tag("Reinforced", "80", 4), tag("Chaos", "15", 5));
            assertEquals(i + 1, board.revives);
            assertEquals(100, board.rows.get(REINFORCED).max());
            assertTrue(board.announceAhead(HEALTHY));
            assertNull(board.tenths);
        }
    }

    @Test
    void namesTheOneLosingHealthFastest() {
        for (int i = 0; i <= 3; i++) {
            tags(i * 1000, tag("Healthy", (1000 - i * 10) + "k/1M", 2), tag("Laser", (1000 - i * 60) + "k/1M", 4));
        }
        assertEquals(LASER, board.falling);
        assertEquals(6, board.pace, .01);
        assertTrue(GuardianCard.fight(board, "both").rows().detail().endsWith("Laser −6%/s"));
        tags(4000, tag("Healthy", "970k/1M", 2), tag("Laser", "1M", 4));
        assertEquals(HEALTHY, board.falling, "a revival is no damage");
        board.update(9000, 10, 15, 30);
        assertNull(board.falling);
    }

    @Test
    void learningTheFullHealthIsNoDamage() {
        side(0, "- Laser 600k");
        tags(100, tag("Laser", "600k/1M", 4));
        tags(1000, tag("Laser", "590k/1M", 4));
        assertNull(board.falling, "from 100% to 60% only because the maximum is known now");
        tags(2000, tag("Laser", "580k/1M", 4));
        assertEquals(LASER, board.falling);
        assertEquals(1, board.pace, .1);
    }
}
