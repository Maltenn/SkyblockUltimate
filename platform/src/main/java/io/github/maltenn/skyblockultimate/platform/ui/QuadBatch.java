package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2fc;

/**
 * The painter's plain and gradient rectangles, handed to the game together when they follow each
 * other. The game compares every element with every one before it to find the layer it belongs on,
 * so a menu of a thousand bevel lines took milliseconds a frame to sort. Inside one element the
 * rectangles draw in the order they were asked for.
 *
 * <p>{@code GuiRenderStateMixin} calls {@link #beforeOther} before anything else joins the frame,
 * so what was asked for first is still drawn first, whoever draws next. Without that hook every
 * rectangle goes to the game alone, as before. Client thread only.
 */
public final class QuadBatch {
    /** Numbers of one rectangle: all four corners, or two opposite ones while nothing in the batch is turned. */
    private static final int TURNED = 8;
    private static final int STRAIGHT = 4;
    private static final int COLORS = 2;

    private static float[] corners = new float[TURNED * 64];
    private static int[] colors = new int[COLORS * 64];
    private static int count;
    private static int floats = STRAIGHT;
    private static float left;
    private static float top;
    private static float right;
    private static float bottom;
    private static GuiGraphicsExtractor graphics;
    private static ScreenRectangle clip;
    private static int calls;
    private static Boolean hooked;

    private QuadBatch() {
    }

    /** Called by the mixin before the game adds an element, changes the layer or reads the frame. */
    public static void beforeOther() {
        calls++;
        flush();
    }

    /** Whether every way into the frame is hooked, tried once on a frame of our own. */
    static boolean on() {
        if (hooked == null) {
            hooked = tryHooks();
        }
        return hooked;
    }

    /** For {@code /sbu status}. */
    public static String status() {
        return on() ? "ok" : "off, rectangles are drawn one by one";
    }

    private static boolean tryHooks() {
        GuiRenderState state = new GuiRenderState();
        List<Runnable> ways = List.of(state::nextStratum, state::up, state::blurBeforeThisStratum,
                () -> state.addGuiElement(null), () -> state.addText(null), () -> state.addItem(null),
                () -> state.addPicturesInPictureState(null), () -> state.forEachItem(item -> { }),
                () -> state.forEachText(text -> { }), () -> state.forEachPictureInPicture(picture -> { }),
                () -> state.forEachElement(element -> { }, GuiRenderState.TraverseRange.ALL), state::reset);
        int before = calls;
        for (Runnable way : ways) {
            try {
                way.run();
            } catch (RuntimeException e) {
                // Nothing was passed to add; only the hook before it matters here.
            }
        }
        return calls - before >= ways.size();
    }

    /** Adds the unit square under the pose, {@code first} along its top and {@code last} along its bottom. */
    static void add(GuiGraphicsExtractor out, int first, int last) {
        ScreenRectangle now = out.scissorStack.peek();
        Matrix3x2fc pose = out.pose();
        boolean turned = pose.m01() != 0 || pose.m10() != 0;
        if (count > 0 && (graphics != out || clip != now)) {
            flush();
        }
        if (count == 0) {
            graphics = out;
            clip = now;
            floats = STRAIGHT;
            left = top = Float.POSITIVE_INFINITY;
            right = bottom = Float.NEGATIVE_INFINITY;
        }
        if (turned && floats == STRAIGHT) {
            allCorners();
        }
        int f = count * floats;
        if (f == corners.length) {
            corners = Arrays.copyOf(corners, corners.length * 2);
        }
        if (count * COLORS == colors.length) {
            colors = Arrays.copyOf(colors, colors.length * 2);
        }
        float x = pose.m20();
        float y = pose.m21();
        corner(f, x, y);
        if (floats == STRAIGHT) {
            corner(f + 2, x + pose.m00(), y + pose.m11());
        } else {
            // Counter-clockwise from the top left, as the game's own rectangles.
            corner(f + 2, x + pose.m10(), y + pose.m11());
            corner(f + 4, x + pose.m00() + pose.m10(), y + pose.m01() + pose.m11());
            corner(f + 6, x + pose.m00(), y + pose.m01());
        }
        colors[count * COLORS] = first;
        colors[count * COLORS + 1] = last;
        count++;
    }

    /**
     * A turned rectangle joins straight ones: they get all four corners too. A batch of its own for it would
     * give the game twice the elements to sort in a look with bent edges.
     */
    private static void allCorners() {
        floats = TURNED;
        if (corners.length < count * TURNED) {
            corners = Arrays.copyOf(corners, corners.length * 2);
        }
        for (int i = count - 1; i >= 0; i--) { // from the end: the wide ones lie over the narrow ones
            float x = corners[i * STRAIGHT];
            float y = corners[i * STRAIGHT + 1];
            float toX = corners[i * STRAIGHT + 2];
            float toY = corners[i * STRAIGHT + 3];
            int f = i * TURNED;
            corners[f] = corners[f + 2] = x;
            corners[f + 1] = corners[f + 7] = y;
            corners[f + 3] = corners[f + 5] = toY;
            corners[f + 4] = corners[f + 6] = toX;
        }
    }

    private static void corner(int at, float x, float y) {
        corners[at] = x;
        corners[at + 1] = y;
        left = Math.min(left, x);
        right = Math.max(right, x);
        top = Math.min(top, y);
        bottom = Math.max(bottom, y);
    }

    /** Hands what was added to the game. */
    static void flush() {
        if (count == 0) {
            return;
        }
        int size = count;
        count = 0; // first: adding the element calls beforeOther()
        int x = (int) Math.floor(left);
        int y = (int) Math.floor(top);
        ScreenRectangle bounds = new ScreenRectangle(x, y, (int) Math.ceil(right) - x, (int) Math.ceil(bottom) - y);
        if (clip != null) {
            bounds = clip.intersection(bounds);
        }
        if (bounds != null) {
            graphics.guiRenderState.addGuiElement(new Quads(floats, Arrays.copyOf(corners, size * floats),
                    Arrays.copyOf(colors, size * COLORS), clip, bounds));
        }
    }

    private record Quads(int floats, float[] corners, int[] colors, ScreenRectangle scissorArea, ScreenRectangle bounds)
            implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer out) {
            if (floats == STRAIGHT) {
                for (int f = 0, c = 0; f < corners.length; f += STRAIGHT, c += COLORS) {
                    out.addVertex(corners[f], corners[f + 1], 0).setColor(colors[c]);
                    out.addVertex(corners[f], corners[f + 3], 0).setColor(colors[c + 1]);
                    out.addVertex(corners[f + 2], corners[f + 3], 0).setColor(colors[c + 1]);
                    out.addVertex(corners[f + 2], corners[f + 1], 0).setColor(colors[c]);
                }
                return;
            }
            for (int f = 0, c = 0; f < corners.length; f += TURNED, c += COLORS) {
                out.addVertex(corners[f], corners[f + 1], 0).setColor(colors[c]);
                out.addVertex(corners[f + 2], corners[f + 3], 0).setColor(colors[c + 1]);
                out.addVertex(corners[f + 4], corners[f + 5], 0).setColor(colors[c + 1]);
                out.addVertex(corners[f + 6], corners[f + 7], 0).setColor(colors[c]);
            }
        }

        @Override
        public GuiPipeline pipeline() {
            return GuiPipeline.DEFAULT;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }
    }
}
