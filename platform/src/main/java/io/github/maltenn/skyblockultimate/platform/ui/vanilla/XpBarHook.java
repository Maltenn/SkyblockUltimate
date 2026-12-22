package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.hud.XpBar;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.function.Supplier;

/**
 * Feeds {@link XpBar} into the game's experience bar. Fill and number change together or not at
 * all: the fill waits until both number reads have been seen once, and the number follows only a
 * bar that was just drawn with our fill (the locator and jump bars leave it alone). A hook that is
 * missing therefore leaves the whole bar vanilla. Client thread only.
 */
public final class XpBarHook {
    private static Supplier<Values> values = () -> null;
    private static boolean shows, draws;
    private static XpBar drawn;

    private XpBarHook() {
    }

    public static void setValues(Supplier<Values> source) {
        values = source;
    }

    public static float fill(float vanilla) {
        Values current = shows && draws ? values.get() : null;
        drawn = current == null ? null : current.get(XpBar.VALUE).orElse(null);
        return drawn == null ? vanilla : drawn.progress();
    }

    /** The read that decides whether a number shows at all. */
    public static int shows(int vanilla) {
        shows = true;
        return drawn == null ? vanilla : drawn.level();
    }

    /** The read that is drawn, the last of the frame. */
    public static int draws(int vanilla) {
        draws = true;
        XpBar bar = drawn;
        drawn = null;
        return bar == null ? vanilla : bar.level();
    }
}
