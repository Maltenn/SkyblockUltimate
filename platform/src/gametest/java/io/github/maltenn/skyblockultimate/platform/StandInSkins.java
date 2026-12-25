package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Skins for a game test that cannot reach Minecraft's skin host, as in a cloud container: a plain skin per address, drawn
 * here, each in its own colour. Everything around the picture stays the game's own path. It is not kept on disk, so the
 * next run asks the host again. When the host answers that it has no such skin, that stays a failure.
 */
public final class StandInSkins {
    /** The game's own download. */
    public interface Download {
        NativeImage run() throws IOException;
    }

    private static final AtomicInteger REAL = new AtomicInteger();
    private static final AtomicInteger DRAWN = new AtomicInteger();

    private StandInSkins() {
    }

    public static NativeImage load(String url, Download download) throws IOException {
        try {
            NativeImage skin = download.run();
            REAL.incrementAndGet();
            return skin;
        } catch (IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("HTTP error code")) {
                throw e; // the host answered: this skin does not exist
            }
            DRAWN.incrementAndGet();
            return draw(url.hashCode());
        }
    }

    static String status() {
        return REAL + " from Minecraft's skin host, " + DRAWN + " drawn here because it cannot be reached";
    }

    /** 64 by 64: every part of the body in one colour, darker below, with two eyes. */
    private static NativeImage draw(int seed) {
        NativeImage skin = new NativeImage(64, 64, true);
        int colour = java.awt.Color.HSBtoRGB((seed & 0xFFFF) / 65536f, 0.55f, 0.85f);
        int dark = java.awt.Color.HSBtoRGB((seed & 0xFFFF) / 65536f, 0.6f, 0.5f);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                boolean second = y < 16 ? x >= 32 : y >= 32 && y < 48 || y >= 48 && (x < 16 || x >= 48);
                if (!second) { // the second layer stays clear
                    skin.setPixel(x, y, y < 16 ? colour : dark);
                }
            }
        }
        skin.setPixel(10, 12, 0xFF202030);
        skin.setPixel(13, 12, 0xFF202030);
        return skin;
    }
}
