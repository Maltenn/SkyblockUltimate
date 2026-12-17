package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Ride;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class LaserPhaseTest {
    private final LaserPhase phase = new LaserPhase();
    private LaserPhase.Options options = new LaserPhase.Options(LaserThresholds.parse(""), 3, true, 8);
    private int boss = 1;
    private int tier;
    private boolean shield;
    private boolean readable = true;

    private LaserPhase.Snapshot read(long now, long hp, Ride... rides) {
        return phase.update(new LaserPhase.Sample(now, boss,
                rides.length == 0 ? Optional.empty() : Optional.of(rides[0]), readable,
                OptionalLong.of(hp), OptionalLong.of(210_000_000), shield, tier), options);
    }

    private Ride seat(int id, long age) {
        return new Ride(id, "minecraft:armor_stand", age);
    }

    @Test
    void confirmsDismountWithoutAddingTheConfirmationDelay() {
        var start = read(0, 175_000_000, seat(1, 0));
        assertEquals(LaserPhase.Stage.LASER, start.stage());
        assertEquals(8, start.secondsLeft());
        assertEquals(List.of(new LaserPhase.Started(1, 0, 8, LaserPhase.Source.RIDE)), start.events());
        assertEquals(6.4, read(1600, 175_000_000).secondsLeft());
        assertTrue(read(1800, 175_000_000, seat(1, 36)).events().isEmpty());
        var late = read(9000, 175_000_000);
        assertEquals(0, late.secondsLeft());
        assertEquals(LaserPhase.Stage.LASER, late.stage());
        assertEquals(List.of(new LaserPhase.Ended(1, 9, true)), read(9200, 170_000_000).events());
    }

    @Test
    void lateJoinReplacementAndLossDoNotTrain() {
        assertEquals(5, read(0, 100, seat(1, 60)).secondsLeft());
        read(4000, 100);
        assertEquals(List.of(new LaserPhase.Ended(1, 7, false)), read(4200, 100).events());
        assertEquals(2, read(5000, 90, seat(2, 0)).index());
        var replacement = read(6000, 80, seat(3, 0));
        assertEquals(3, replacement.index());
        assertEquals(0, replacement.total());
        assertEquals(new LaserPhase.Ended(2, 1, false), replacement.events().getFirst());
        var gone = phase.gone(8000);
        assertEquals(LaserPhase.Stage.NONE, gone.stage());
        assertEquals(List.of(new LaserPhase.Ended(3, 2, false)), gone.events());
    }

    @Test
    void tierFourNumbersEvenWhenFirstSeenAtSecondLaser() {
        tier = 4;
        for (int i = 1; i <= 3; i++) {
            boss++;
            var s = read(1000L * i, 245_000_000 - i * 70_000_000L, seat(i, 0));
            assertEquals(i, s.index());
            assertEquals(3, s.total());
            assertEquals(i < 3 ? OptionalLong.of(70_000_000) : OptionalLong.empty(), s.healthToNext());
        }
    }

    @Test
    void oneWarningPerPointUntilHealingBeyondTwiceTheMargin() {
        assertTrue(read(0, 180_000_000).healthToNext().isEmpty());
        tier = 4;
        var first = List.of(new LaserPhase.Soon(1, 5_000_000));
        assertEquals(first, read(200, 180_000_000).events());
        assertTrue(read(400, 179_000_000).events().isEmpty());
        read(600, 187_600_000);
        assertTrue(read(800, 180_000_000).events().isEmpty());
        read(1000, 187_600_001);
        assertEquals(first, read(1200, 180_000_000).events());
        assertEquals(List.of(new LaserPhase.Soon(2, 1_000_000)), read(1400, 106_000_000).events());
        boss++;
        assertEquals(first, read(1600, 180_000_000).events());
    }

    @Test
    void estimateNeedsUnreadableSeatsNoShieldAndOneSecondUnchanged() {
        tier = 4;
        read(0, 175_000_000);
        assertEquals(LaserPhase.Stage.DAMAGE, read(1200, 175_000_000).stage());
        readable = false;
        shield = true;
        assertEquals(LaserPhase.Stage.SHIELD, read(1400, 175_000_000).stage());
        shield = false;
        read(2600, 175_000_001);
        read(2800, 175_000_000);
        assertTrue(read(3799, 175_000_000).events().isEmpty());
        var pinned = read(3800, 175_000_000);
        assertEquals(List.of(new LaserPhase.Started(1, 3, 7, LaserPhase.Source.HEALTH)), pinned.events());
        assertEquals(LaserPhase.Stage.LASER, read(4000, 173_950_000).stage());
        assertEquals(List.of(new LaserPhase.Ended(1, 1.4, false)), read(4200, 173_949_999).events());
        read(5000, 105_000_000);
        read(6000, 105_000_000);
        assertEquals(List.of(new LaserPhase.Ended(2, 11, false)), read(16000, 105_000_000).events());
        assertEquals(LaserPhase.Stage.DAMAGE, read(18000, 105_000_000).stage());
    }

    @Test
    void nextBossStartsAtOneWithTheSameLearnedTiming() {
        var timing = new LaserTiming();
        for (int id = 1; id <= 2; id++) {
            long now = 10000L * id;
            read(now, 100, seat(id, 0));
            read(now + 7000, 100);
            var end = (LaserPhase.Ended) read(now + 7200, 100).events().getFirst();
            assertTrue(end.measured());
            timing.add(end.lastedSeconds());
        }
        boss++;
        options = new LaserPhase.Options(options.thresholds(), 3, true, timing.length(80));
        var start = read(30000, 100, seat(4, 0));
        assertEquals(1, start.index());
        assertEquals(7, start.secondsLeft());
    }
}
