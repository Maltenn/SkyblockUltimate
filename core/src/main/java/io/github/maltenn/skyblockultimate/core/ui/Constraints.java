package io.github.maltenn.skyblockultimate.core.ui;

/**
 * The sizes a parent allows a child to take. Maximums may be infinite (unbounded). Layout follows
 * box constraints: constraints go down, sizes come up, parents place children.
 */
public record Constraints(float minWidth, float maxWidth, float minHeight, float maxHeight) {
    public static final Constraints UNBOUNDED = new Constraints(0, Float.POSITIVE_INFINITY, 0, Float.POSITIVE_INFINITY);

    public Constraints {
        if (minWidth < 0 || minHeight < 0 || maxWidth < minWidth || maxHeight < minHeight) {
            throw new IllegalArgumentException("invalid constraints " + minWidth + ".." + maxWidth + " x "
                    + minHeight + ".." + maxHeight);
        }
    }

    /** Anything from zero up to the given size. */
    public static Constraints loose(float maxWidth, float maxHeight) {
        return new Constraints(0, maxWidth, 0, maxHeight);
    }

    /** Exactly the given size. */
    public static Constraints tight(float width, float height) {
        return new Constraints(width, width, height, height);
    }

    public float clampWidth(float w) {
        return Math.max(minWidth, Math.min(maxWidth, w));
    }

    public float clampHeight(float h) {
        return Math.max(minHeight, Math.min(maxHeight, h));
    }

    /** Smaller by the given amounts on each axis, never below zero. */
    public Constraints deflate(float horizontal, float vertical) {
        float maxW = Math.max(0, maxWidth - horizontal);
        float maxH = Math.max(0, maxHeight - vertical);
        return new Constraints(Math.min(Math.max(0, minWidth - horizontal), maxW), maxW,
                Math.min(Math.max(0, minHeight - vertical), maxH), maxH);
    }

    /** The same maximums with no minimums. */
    public Constraints loosen() {
        return new Constraints(0, maxWidth, 0, maxHeight);
    }
}
