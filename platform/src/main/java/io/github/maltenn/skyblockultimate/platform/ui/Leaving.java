package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;

/**
 * A page of ours on its way out over the game, in the player's {@link MotionStyle}: the screen itself is closed at
 * once, so the player walks and clicks again from the first frame, and only its picture is still seen going. The
 * calm slide closes at once, as it always did; so does everything with reduced motion.
 */
final class Leaving {
    /** Shorter than coming: the player is done with it. */
    static final double LEAVE_MS = 110;

    private final Entrance entrance = new Entrance();
    private final AlphaPainter fader = new AlphaPainter();
    private UiRoot root;
    private Rect sheet = Rect.EMPTY;
    private double since;

    /** Takes over a page that closes to the game. */
    void take(HudHost host, UiRoot page, Rect at) {
        if (host.clock().reducedMotion() || host.clock().style() == MotionStyle.SLIDE) {
            return;
        }
        root = page;
        sheet = at;
        since = host.clock().now();
    }

    /** Draws what is left of it; {@code screen} says that another screen is open, which ends it. */
    void draw(HudHost host, Painter painter, boolean screen) {
        if (root == null) {
            return;
        }
        float t = (float) ((host.clock().now() - since) / LEAVE_MS);
        if (screen || t >= 1 || host.clock().reducedMotion()) {
            root = null;
            return;
        }
        Theme theme = root.context().theme();
        entrance.leave(painter, host.clock().style(), t, Motion.SLIDE_PANEL, -1, sheet, Surfaces.pixel(theme));
        root.render(entrance.solid() >= 1 ? painter : fader.wrap(painter, entrance.solid()));
        entrance.end(painter, theme);
    }

    /** Whether something is still going, for the game test. */
    boolean going() {
        return root != null;
    }
}
