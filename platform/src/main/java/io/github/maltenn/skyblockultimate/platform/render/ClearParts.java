package io.github.maltenn.skyblockultimate.platform.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.BitSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Which boxes of a model a texture leaves fully see-through. Many skins have an empty hat, jacket or sleeve
 * layer, and the game builds those boxes all the same, only for the graphics card to drop every pixel.
 */
final class ClearParts {
    /** Larger than any entity texture worth looking through while the game loads it. */
    private static final int MAX_SIDE = 512;

    private final int width;
    private final int height;
    private final BitSet drawn;
    private final Map<ModelPart.Cube, Boolean> known = new WeakHashMap<>();

    ClearParts(int width, int height, BitSet drawn) {
        this.width = width;
        this.height = height;
        this.drawn = drawn;
    }

    /** Null when the image has nothing to leave out or is not one we can read. */
    static ClearParts of(NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (image.format() != NativeImage.Format.RGBA || width > MAX_SIDE || height > MAX_SIDE) return null;
        int[] pixels = image.getPixels();
        BitSet drawn = new BitSet(pixels.length);
        for (int i = 0; i < pixels.length; i++) if (pixels[i] >>> 24 != 0) drawn.set(i);
        return drawn.cardinality() == pixels.length ? null : new ClearParts(width, height, drawn);
    }

    /** True when not one pixel of the box can be seen with this texture. */
    boolean clear(ModelPart.Cube cube) {
        Boolean clear = known.get(cube);
        if (clear == null) known.put(cube, clear = look(cube));
        return clear;
    }

    private boolean look(ModelPart.Cube cube) {
        for (ModelPart.Polygon side : cube.polygons) {
            float left = Float.MAX_VALUE;
            float top = Float.MAX_VALUE;
            float right = -Float.MAX_VALUE;
            float bottom = -Float.MAX_VALUE;
            for (ModelPart.Vertex corner : side.vertices()) {
                left = Math.min(left, corner.u());
                right = Math.max(right, corner.u());
                top = Math.min(top, corner.v());
                bottom = Math.max(bottom, corner.v());
            }
            if (!clear(left, top, right, bottom)) return false;
        }
        return true;
    }

    /** Whether the part of the texture between these corners, from 0 to 1, is see-through. */
    boolean clear(float left, float top, float right, float bottom) {
        // A texture repeats beyond its edges; no model needs that, so such a box is simply built.
        if (!(left >= 0 && top >= 0 && right <= 1 && bottom <= 1)) return false;
        int x0 = (int) Math.floor(left * width + 1e-3);
        int x1 = (int) Math.ceil(right * width - 1e-3);
        int y0 = (int) Math.floor(top * height + 1e-3);
        int y1 = (int) Math.ceil(bottom * height - 1e-3);
        for (int y = y0; y < y1; y++) {
            int next = drawn.nextSetBit(y * width + x0);
            if (next >= 0 && next < y * width + x1) return false;
        }
        return true;
    }
}
