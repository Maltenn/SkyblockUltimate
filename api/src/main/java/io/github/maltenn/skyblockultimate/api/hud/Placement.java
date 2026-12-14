package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import java.util.Objects;

/**
 * Where a HUD widget sits: the point {@code self} of the widget is put on the point {@code at} of
 * the target, moved by the offset. Offsets are in HUD pixels (GUI pixels divided by the global HUD
 * scale). The stored placement is never clamped; the widget is only kept on screen when drawn, so
 * a small window for a moment never destroys a layout.
 *
 * @param scale the widget's own scale, multiplied with the global HUD scale
 */
@Experimental
public record Placement(Target target, Anchor at, Anchor self, float offsetX, float offsetY, float scale) {
    public static final float MIN_SCALE = 0.25f;
    public static final float MAX_SCALE = 8f;

    public Placement {
        Objects.requireNonNull(target);
        Objects.requireNonNull(at);
        Objects.requireNonNull(self);
        if (!Float.isFinite(offsetX) || !Float.isFinite(offsetY)) {
            throw new IllegalArgumentException("offset must be finite");
        }
        scale = Float.isFinite(scale) ? Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale)) : 1f;
    }

    /** What a widget is placed against. */
    public sealed interface Target {
        /** The whole screen. */
        record Screen() implements Target {
        }

        /** Another HUD widget, so stacks follow their top widget. */
        record Widget(Id id) implements Target {
            public Widget {
                Objects.requireNonNull(id);
            }
        }

        /** A part of the game's own HUD. */
        record Vanilla(VanillaElement element) implements Target {
            public Vanilla {
                Objects.requireNonNull(element);
            }
        }

        Target SCREEN = new Screen();
    }

    /** The same point on the widget and the screen, for example the top-left corner, moved by the offset. */
    public static Placement screen(Anchor corner, float offsetX, float offsetY) {
        return new Placement(Target.SCREEN, corner, corner, offsetX, offsetY, 1f);
    }

    /** Directly below another widget, left edges aligned. */
    public static Placement below(Id widget, float gap) {
        return new Placement(new Target.Widget(widget), Anchor.BOTTOM_LEFT, Anchor.TOP_LEFT, 0, gap, 1f);
    }

    public Placement withOffset(float x, float y) {
        return new Placement(target, at, self, x, y, scale);
    }

    public Placement withScale(float value) {
        return new Placement(target, at, self, offsetX, offsetY, value);
    }
}
