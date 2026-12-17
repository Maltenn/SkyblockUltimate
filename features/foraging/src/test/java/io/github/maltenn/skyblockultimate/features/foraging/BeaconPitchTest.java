package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BeaconPitchTest {
    private final BeaconPitch pitch = new BeaconPitch();
    private final BeaconPitch.Window window = new BeaconPitch.Window();
    private long now;

    private void note(boolean own, String name, float value) {
        now += 1000;
        window.move(now, pitch, own, name);
        window.hear(now + 10, value);
        window.flush(now + 200);
    }

    @Test
    void closestIncludingLaterMovesAndAmbiguousNotes() {
        window.move(100, pitch, false, "Low");
        window.hear(180, 0.3f);
        window.move(190, pitch, true, "Low");
        window.flush(400);
        window.hear(500, 1.7f);
        window.flush(650);
        window.move(700, pitch, true, "Low");
        window.move(700, pitch, false, "Low");
        window.hear(700, 0.3f);
        window.flush(820);
        assertEquals("listening", pitch.answer("Low").confidence());
        window.hear(800, 0.9f);
        window.flush(930);
        assertEquals("higher", pitch.answer("Low").direction());
    }

    @Test
    void majorityOverLastFiveAndPersistedArbitraryPitches() {
        note(true, "High", 1.7f);
        note(false, "High", 0.9f);
        assertEquals("lower", pitch.answer("High").direction());
        note(true, "Normal", 0.9f);
        note(true, "Low", 0.3f);
        for (float n : new float[]{0.3f, 0.91f, 1.7f, 0.9f, 0.89f}) note(false, "Low", n);
        assertEquals("Normal", pitch.answer("Low").pitch());
        var copy = new BeaconPitch();
        copy.restore("Low=junk,Normal=NaN," + pitch.saved());
        assertEquals(pitch.saved(), copy.saved());
    }
}
