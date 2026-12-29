package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;

/**
 * Draws a sheet, or a part of one, where the player's {@link MotionStyle} has it while it opens or closes: between
 * {@link #open} (or {@link #leave}) and {@link #end} everything is moved, or uncovered from an edge. The caller fades
 * by {@link #solid()}. At rest both do nothing. Reused; it allocates nothing.
 */
public final class Entrance {
    /** Outlines and shadows reach this far past a surface; the cut never takes them once it is open. */
    private static final float ROOM = 8;
    /** How wide the shade beside a turning page's fold is. */
    private static final float FOLD = 22;

    private MotionStyle style = MotionStyle.SLIDE;
    private boolean moving;
    private boolean cut;
    private boolean sheet;
    private float way = 1;
    private float solid = 1;
    private float side;
    private float room = ROOM;
    private Rect area = Rect.EMPTY;

    /**
     * Starts a whole sheet.
     *
     * @param t how much of its time has passed, 0 to 1
     * @param calm the curve of the calm motion
     * @param distance how far the calm motion goes
     * @param from the side it comes from: -1 the left, 1 the right
     */
    public Entrance open(Painter out, MotionStyle style, float t, Easing calm, float distance, float from, Rect area,
            boolean pixel) {
        return begin(out, style, t, style.way(t, calm), style.solid(t, calm), distance, from, area, pixel, true, false);
    }

    /** Starts what is on a page that was turned to: the next one comes from the right ({@code direction} 1). */
    public Entrance page(Painter out, MotionStyle style, float t, Easing calm, float distance, float direction, Rect area,
            boolean pixel) {
        return begin(out, style, t, style.way(t, calm), style.solid(t, calm), distance, direction, area, pixel,
                style == MotionStyle.PAGE, false);
    }

    /** Starts one part of a sheet, such as a row. */
    public Entrance part(Painter out, MotionStyle style, float t, float distance, float from, Rect area, boolean pixel) {
        return begin(out, style, t, style.way(t), style.solid(t, Easing.EASE_OUT), distance, from, area, pixel, false, false);
    }

    /** Starts a sheet on its way out, {@code t} of its time gone. Something dropped falls on instead of flying up again. */
    public Entrance leave(Painter out, MotionStyle style, float t, float distance, float to, Rect area, boolean pixel) {
        float gone = Easing.EASE_IN.apply(Math.clamp(t, 0, 1));
        float solid = style.uncovers() ? t < 1 ? 1 : 0 : 1 - gone;
        return begin(out, style, 1 - t, 1 - gone, solid, distance, to, area, pixel, true, style == MotionStyle.DROP);
    }

    /**
     * Uncovers a card like a page: {@code way} of it, from the edge on {@code from}'s side.
     *
     * @param room how far its outline reaches past {@code area}
     */
    public Entrance uncover(Painter out, float way, float from, Rect area, float room, boolean pixel) {
        return begin(out, MotionStyle.PAGE, Math.clamp(way, 0, 0.999f), Math.clamp(way, 0, 1), 1, 0, from, area, pixel, true, false,
                room);
    }

    private Entrance begin(Painter out, MotionStyle style, float t, float way, float solid, float distance, float from,
            Rect area, boolean pixel, boolean sheet, boolean down) {
        return begin(out, style, t, way, solid, distance, from, area, pixel, sheet, down, ROOM);
    }

    private Entrance begin(Painter out, MotionStyle style, float t, float way, float solid, float distance, float from,
            Rect area, boolean pixel, boolean sheet, boolean down, float room) {
        this.style = style;
        this.room = room;
        this.solid = Math.clamp(solid, 0, 1);
        moving = t < 1;
        if (!moving) {
            return this;
        }
        this.way = way;
        this.area = area;
        this.sheet = sheet;
        side = from;
        cut = style == MotionStyle.PAGE || style == MotionStyle.SNAP && sheet;
        if (cut) {
            if (style == MotionStyle.PAGE) {
                float wide = Motion.px((area.width() + 2 * room) * way, pixel);
                out.pushClip(from > 0 ? area.right() + room - wide : area.x() - room, area.y() - room, wide,
                        area.height() + 2 * room);
            } else {
                float tall = Motion.px((area.height() + 2) * way, pixel);
                out.pushClip(area.x() - room, area.centerY() - tall / 2, area.width() + 2 * room,
                        way >= 0.98f ? area.height() + 2 * room : tall);
            }
            return this;
        }
        float y = style.y(way, distance, 0);
        out.pushTransform(Motion.px(style.x(way, distance, from), pixel), Motion.px(down ? -y : y, pixel), 1);
        return this;
    }

    /** How solid the caller draws it, 0 to 1. */
    public float solid() {
        return solid;
    }

    /** Finishes what was started, with the light and shade on the edge it is uncovered from. */
    public void end(Painter out, Theme theme) {
        if (!moving) {
            return;
        }
        moving = false;
        if (!cut) {
            out.popTransform();
            return;
        }
        if (sheet && solid > 0) {
            if (style == MotionStyle.PAGE) {
                fold(out);
            } else {
                // The two halves of the cut glow as they fly apart.
                float half = area.height() * way / 2;
                int lit = Colors.scaleAlpha(theme.color(ThemeTokens.ACCENT), 1 - way * way);
                out.fillRect(area.x(), area.centerY() - half, area.width(), 1, 0, lit);
                out.fillRect(area.x(), area.centerY() + half - 1, area.width(), 1, 0, lit);
            }
        }
        out.popClip();
    }

    /** The page still lies in the shade of its fold; the fold itself catches the light. */
    private void fold(Painter out) {
        float wide = (area.width() + 2 * room) * way;
        boolean mirrored = side > 0;
        float at = mirrored ? area.right() + room - wide : area.x() - room + wide;
        if (at <= area.x() || at >= area.right()) {
            return;
        }
        int shade = Colors.withAlpha(0xFF05061A, Math.round(0xC0 * Math.min(1, 2 * (1 - way))));
        int none = shade & 0xFFFFFF;
        int half = Colors.scaleAlpha(shade, 0.35f);
        if (mirrored) {
            out.fillHorizontalGradient(at, area.y(), FOLD, area.height(), 0, shade, half, 0.5f, none);
        } else {
            out.fillHorizontalGradient(at - FOLD, area.y(), FOLD, area.height(), 0, none, half, 0.5f, shade);
        }
        out.fillRect(mirrored ? at : at - 1, area.y(), 1, area.height(), 0, 0xB0E9E8FF);
    }
}
