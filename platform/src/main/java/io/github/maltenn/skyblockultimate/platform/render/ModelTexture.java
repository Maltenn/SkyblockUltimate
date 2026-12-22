package io.github.maltenn.skyblockultimate.platform.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.BitSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;

/**
 * What a texture makes of the boxes of a model. Many skins have an empty hat, jacket or sleeve layer, and the
 * game builds those boxes all the same, only for the graphics card to drop every pixel. A box without a single
 * hole, on the other hand, always hides its own far sides.
 */
final class ModelTexture {
    /** Larger than any entity texture worth looking through while the game loads it. */
    private static final int MAX_SIDE = 512;
    private static final Object CLEAR = new Object();
    private static final Object OTHER = new Object();

    private final int width;
    private final int height;
    private final BitSet drawn;
    private final BitSet holes;
    private final Map<ModelPart.Cube, Object> known = new WeakHashMap<>();

    ModelTexture(int width, int height, BitSet drawn, BitSet holes) {
        this.width = width;
        this.height = height;
        this.drawn = drawn;
        this.holes = holes;
    }

    /** Null when the image is not one we can read. */
    static ModelTexture of(NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (image.format() != NativeImage.Format.RGBA || width > MAX_SIDE || height > MAX_SIDE) return null;
        int[] pixels = image.getPixels();
        BitSet drawn = new BitSet(pixels.length);
        BitSet holes = new BitSet(pixels.length);
        for (int i = 0; i < pixels.length; i++) {
            int alpha = pixels[i] >>> 24;
            if (alpha != 0) drawn.set(i);
            if (alpha != 255) holes.set(i);
        }
        return new ModelTexture(width, height, drawn, holes);
    }

    /** True when not one pixel of the box can be seen with this texture. */
    boolean clear(ModelPart.Cube cube) {
        return look(cube) == CLEAR;
    }

    /** The box when it is closed and has no hole, or null. */
    SolidBox solid(ModelPart.Cube cube) {
        return look(cube) instanceof SolidBox box ? box : null;
    }

    private Object look(ModelPart.Cube cube) {
        Object look = known.get(cube);
        if (look != null) return look;
        if (allSides(cube, drawn)) {
            look = CLEAR;
        } else {
            SolidBox box = (Object) cube instanceof SolidBox.Made made && allSides(cube, holes)
                    ? SolidBox.of(cube.polygons, made.sbu$maker()) : null;
            look = box == null ? OTHER : box;
        }
        known.put(cube, look);
        return look;
    }

    private boolean allSides(ModelPart.Cube cube, BitSet unwanted) {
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
            if (!without(unwanted, left, top, right, bottom)) return false;
        }
        return true;
    }

    /** Whether the part of the texture between these corners, from 0 to 1, is see-through. */
    boolean clear(float left, float top, float right, float bottom) {
        return without(drawn, left, top, right, bottom);
    }

    /** Whether the part of the texture between these corners, from 0 to 1, has no see-through pixel. */
    boolean solid(float left, float top, float right, float bottom) {
        return without(holes, left, top, right, bottom);
    }

    private boolean without(BitSet unwanted, float left, float top, float right, float bottom) {
        // A texture repeats beyond its edges; no model needs that, so such a box is simply built.
        if (!(left >= 0 && top >= 0 && right <= 1 && bottom <= 1)) return false;
        int x0 = (int) Math.floor(left * width + 1e-3);
        int x1 = (int) Math.ceil(right * width - 1e-3);
        int y0 = (int) Math.floor(top * height + 1e-3);
        int y1 = (int) Math.ceil(bottom * height - 1e-3);
        for (int y = y0; y < y1; y++) {
            int next = unwanted.nextSetBit(y * width + x0);
            if (next >= 0 && next < y * width + x1) return false;
        }
        return true;
    }
}
