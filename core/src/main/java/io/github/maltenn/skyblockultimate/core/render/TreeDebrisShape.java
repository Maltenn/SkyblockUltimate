package io.github.maltenn.skyblockultimate.core.render;

/** Observed tree display geometry, pending live verification. */
public final class TreeDebrisShape {
    public enum Kind { BREAK, RUNE, UNKNOWN }

    private TreeDebrisShape() {}

    public static Kind classify(float pitch, float scaleX, float scaleY, float scaleZ) {
        if (!Float.isFinite(pitch) || !Float.isFinite(scaleX)
                || !Float.isFinite(scaleY) || !Float.isFinite(scaleZ)) return Kind.UNKNOWN;
        float min = Math.min(scaleX, Math.min(scaleY, scaleZ));
        float max = Math.max(scaleX, Math.max(scaleY, scaleZ));
        return Math.abs(pitch) <= 1e-6f && min >= 0.4f && max <= 1f && max - min <= 1e-4f
                ? Kind.BREAK : Kind.RUNE;
    }
}
