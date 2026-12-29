package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.ui.Rect;

/** Where the moments stand: off the crosshair on every window, and off the lines above the hotbar. In GUI pixels. */
public final class MomentPlace {
    /** Kept free around the middle of the screen, each way: the crosshair and what it points at. */
    public static final int CLEAR = 16;
    /** The words under a number, with the air above them. */
    public static final int LABEL = 14;
    private static final float SMALLEST = 0.5f;
    /** The hotbar with the hearts over it. */
    private static final int HOTBAR = 42;

    /** @param label whether the words under the number have room; {@code scale} of the box */
    public record Level(float centerX, float bottom, float scale, boolean label) {
    }

    private MomentPlace() {
    }

    /**
     * The box of a new level: over the bar it grows out of, as low as the lines there allow.
     *
     * @param ceiling the top of what is written above the hotbar now (the action bar, a quiet line of ours)
     * @param moved the experience bar's place when the player moved it, else null
     */
    public static Level level(int width, int height, float ceiling, Rect moved, float boxWidth, float boxHeight) {
        if (moved != null) {
            boolean upper = moved.centerY() < height / 2f;
            float bottom = upper ? moved.bottom() + 6 + boxHeight : moved.y() - 14 - LABEL;
            float x = Math.clamp(moved.centerX(), boxWidth / 2 + 4, Math.max(boxWidth / 2 + 4, width - boxWidth / 2 - 4));
            Rect place = new Rect(x - boxWidth / 2, bottom - boxHeight, boxWidth, boxHeight + LABEL);
            Rect middle = new Rect(width / 2f - CLEAR, height / 2f - CLEAR, 2 * CLEAR, 2 * CLEAR);
            if (place.y() >= 0 && place.bottom() <= height && !place.intersects(middle)) {
                return new Level(x, bottom, 1, true);
            }
        }
        float room = ceiling - (height / 2f + CLEAR);
        boolean label = room - LABEL >= SMALLEST * boxHeight;
        float bottom = ceiling - (label ? LABEL : 0);
        float scale = Math.clamp((bottom - height / 2f - CLEAR) / boxHeight, 0.4f, 1);
        return new Level(width / 2f, bottom, scale, label);
    }

    /**
     * What flies and shines around a box stays in here: the part of the window on the box's side of the crosshair.
     *
     * @param box where the box stands
     */
    public static Rect around(int width, int height, Rect box) {
        float midX = width / 2f;
        float midY = height / 2f;
        if (box.y() >= midY + CLEAR) {
            return new Rect(0, midY + CLEAR, width, midY - CLEAR);
        }
        if (box.bottom() <= midY - CLEAR) {
            return new Rect(0, 0, width, midY - CLEAR);
        }
        return box.centerX() < midX ? new Rect(0, 0, midX - CLEAR, height) : new Rect(midX + CLEAR, 0, midX - CLEAR, height);
    }

    /** How far something {@code size} long around {@code middle} has to move to lie between {@code from} and {@code to}. */
    public static float shift(float middle, float size, float from, float to) {
        float low = from + size / 2 - middle;
        float high = to - size / 2 - middle;
        return low > high ? (low + high) / 2 : Math.clamp(0, low, high);
    }

    /** How far rays reach down from {@code y}: to the end of the room, and not over the hotbar. */
    public static float down(Rect room, float y) {
        return Math.max(0, room.bottom() - (room.y() > 0 ? HOTBAR : 0) - y);
    }

    /** The left edge of a hit's number: right of the crosshair, centred on 74 when it is short enough. */
    public static float hitLeft(int width, float numberWidth) {
        float middle = width / 2f;
        return Math.max(middle + CLEAR + 4, middle + 74 - numberWidth / 2);
    }

    /** How much a hit's number shrinks to end before the window does. */
    public static float hitScale(int width, float numberWidth) {
        float room = width - 6 - hitLeft(width, numberWidth);
        return Math.clamp(room / Math.max(1, numberWidth), 0.3f, 1);
    }
}
