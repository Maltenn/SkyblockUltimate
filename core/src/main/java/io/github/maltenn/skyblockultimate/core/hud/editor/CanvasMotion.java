package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.HudRuntime;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Tween;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * How the HUD editor's canvas moves (round 8): cards glide to their new place after a drop, an undo
 * or a reset instead of jumping, the corner marks of a new selection snap shut around the card, and
 * the controls step back while a card is dragged. Only drawing moves; clicks always use the real
 * places. Reduced motion makes every tween end at once.
 */
public final class CanvasMotion {
    private final AnimationClock clock;
    private final Map<Id, Tween[]> cards = new HashMap<>();
    private final Tween grip;
    private final Tween controls;
    private Set<Id> selection = Set.of();

    public CanvasMotion(AnimationClock clock) {
        this.clock = clock;
        grip = new Tween(clock, 1);
        controls = new Tween(clock, 1);
    }

    /** Starts the motion for what changed since the last frame. Call before painting. */
    public void update(HudEditor editor, Theme theme) {
        double quick = theme.number(ThemeTokens.DURATION, 0);
        Set<Id> now = editor.selection();
        if (!now.equals(selection)) {
            if (!now.isEmpty() && !selection.containsAll(now)) {
                grip.set(0);
                grip.animateTo(1, quick, HudRuntime.ENTER);
            }
            selection = now;
        }
        float shown = editor.dragging() ? 0 : 1;
        if (controls.target() != shown) {
            controls.animateTo(shown, quick, HudRuntime.ENTER);
        }
    }

    /** Where a card is drawn now, on its way to {@code to}. A dragged card is always under the pointer. */
    Rect card(Id id, Rect to, boolean held, Theme theme) {
        Tween[] at = cards.get(id);
        if (at == null) {
            cards.put(id, new Tween[] {new Tween(clock, to.x()), new Tween(clock, to.y())});
            return to;
        }
        if (held) {
            at[0].set(to.x());
            at[1].set(to.y());
            return to;
        }
        double glide = theme.number(ThemeTokens.DURATION_SLOW, 0);
        if (at[0].target() != to.x()) {
            at[0].animateTo(to.x(), glide, HudRuntime.GLIDE);
        }
        if (at[1].target() != to.y()) {
            at[1].animateTo(to.y(), glide, HudRuntime.GLIDE);
        }
        return to.withPosition(at[0].value(), at[1].value());
    }

    /** A card that left the canvas starts where it belongs when it comes back. */
    void forget(Id id) {
        cards.remove(id);
    }

    /** 0 when a card was just selected, 1 once the corner marks sit on it. */
    float grip() {
        return grip.value();
    }

    /** 1 at rest, 0 while a card is dragged: how present the editor's controls are. */
    public float controls() {
        return controls.value();
    }

    /** True while anything still moves, so the screen records the view again. */
    public boolean moving() {
        if (!grip.isDone() || !controls.isDone()) {
            return true;
        }
        for (Tween[] t : cards.values()) {
            if (!t[0].isDone() || !t[1].isDone()) {
                return true;
            }
        }
        return false;
    }
}
