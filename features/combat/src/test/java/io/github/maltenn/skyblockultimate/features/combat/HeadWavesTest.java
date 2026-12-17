package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class HeadWavesTest {
    private final HeadWaves waves = new HeadWaves();
    private final SkullWatch.Skull one = new SkullWatch.Skull(1, null, 5);
    private final SkullWatch.Skull two = new SkullWatch.Skull(2, null, 18);
    private final SkullWatch.Skull far = new SkullWatch.Skull(3, null, 19);

    private List<HeadWaves.Event> sample(long now, boolean looking, SkullWatch.Skull... heads) {
        return waves.update(List.of(heads), OptionalInt.of(1), looking, now);
    }

    @Test
    void joinsAndDepartures() {
        assertEquals(List.of(new HeadWaves.WaveStarted(1)), sample(0, true, one));
        assertTrue(sample(350, true, one, two, far).isEmpty());
        assertEquals(.7, waves.gaze(1));
        assertEquals(.4, waves.oldestAge(400));
        assertTrue(sample(400, false, one, two).isEmpty());
        assertEquals(0, waves.gaze(1));
        assertEquals(List.of(new HeadWaves.HeadGone(1, .5, true, 1)), sample(500, false, two));
        assertEquals(.15, waves.oldestAge(500));
        assertEquals(List.of(new HeadWaves.HeadGone(2, .65, false, 0)), sample(1000, false));
        assertTrue(sample(1999, false).isEmpty());
        assertEquals(List.of(new HeadWaves.WaveCleared(1, 2, 1)), sample(2000, false));
        assertTrue(sample(3000, false).isEmpty());
    }

    @Test
    void oldGazeExpiresAndBriefGapDoesNotSplitWave() {
        sample(0, true, one);
        sample(500, true, one);
        sample(600, false, one);
        assertEquals(List.of(new HeadWaves.HeadGone(1, 1.6, false, 0)), sample(1600, false));
        assertTrue(sample(1700, false, two).isEmpty());
        waves.reset();
        assertEquals(0, waves.oldestAge(1900));
        assertTrue(sample(3000, false).isEmpty());
        assertEquals(List.of(new HeadWaves.WaveStarted(1)), sample(3100, false, one));
    }
}
