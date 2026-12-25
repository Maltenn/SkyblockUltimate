package io.github.maltenn.skyblockultimate.core.sound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class Mp3Test {
    private static byte[] tone() throws IOException {
        try (var in = Mp3Test.class.getResourceAsStream("/sounds/tone.mp3")) {
            return in.readAllBytes();
        }
    }

    /** The tone was 0.3 s of 440 Hz at half level on the left and 1000 Hz at a quarter on the right. */
    @Test
    void readsBothChannelsFromTheFirstSample() throws IOException {
        var pcm = Mp3.decode(tone(), 1 << 20);
        assertEquals(44100, pcm.rate());
        assertEquals(2, pcm.channels());
        assertEquals(13230 * 4, pcm.samples().length);
        double error = 0;
        for (int i = 2000; i < 11000; i++) {
            error = Math.max(error, Math.abs(sample(pcm, 2 * i) - 0.5 * Math.sin(2 * Math.PI * 440 * i / 44100)));
            error = Math.max(error, Math.abs(sample(pcm, 2 * i + 1) - 0.25 * Math.sin(2 * Math.PI * 1000 * i / 44100)));
        }
        assertEquals(0, error, 0.04, "MP3 itself loses a little");
    }

    private static double sample(Mp3.Pcm pcm, int at) {
        return (short) (pcm.samples()[2 * at] & 0xFF | pcm.samples()[2 * at + 1] << 8) / 32768.0;
    }

    @Test
    void refusesWhatIsNoClip() throws IOException {
        assertThrows(IOException.class, () -> Mp3.decode(new byte[0], 1 << 20));
        assertThrows(IOException.class, () -> Mp3.decode(new byte[5000], 1 << 20));
        byte[] tone = tone();
        assertThrows(IOException.class, () -> Mp3.decode(tone, 20_000));
    }

    @Test
    void damagedClipsEndInTime() throws IOException {
        byte[] tone = tone();
        var random = new Random(4);
        Assertions.assertTimeoutPreemptively(Duration.ofSeconds(30), () -> {
            for (int run = 0; run < 300; run++) {
                byte[] bad = Arrays.copyOf(tone, 1 + random.nextInt(tone.length));
                for (int i = 0; i < 40; i++) bad[random.nextInt(bad.length)] = (byte) random.nextInt();
                try {
                    Mp3.decode(bad, 1 << 20);
                } catch (IOException damaged) {
                    // Said beside the file.
                }
            }
        });
    }
}
