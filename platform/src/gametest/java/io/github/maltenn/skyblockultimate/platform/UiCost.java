package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2f;

/**
 * What the screen as it is now costs the client thread per frame (docs/own-cost.md): the time to lay
 * the whole GUI out, the time to turn it into vertices, and how many elements, texts and vertices
 * that makes. No drawing on the graphics card, so software rendering does not distort it.
 */
final class UiCost {
    private static final int WARMUP = 300;
    private static final int FRAMES = 300;

    private UiCost() {
    }

    static void measure(ClientGameTestContext context, String scene, List<String> report) {
        report.add(context.computeOnClient(client -> measure(client, scene)));
    }

    /** Rectangles go to the game in batches (QuadBatch). Each corner must lie where the pose puts it, turned or not,
     * and a turned one among straight ones is no reason for another element. */
    static boolean rectangles(Minecraft client, MinecraftPainter painter) {
        var state = new GuiRenderState();
        var graphics = new GuiGraphicsExtractor(client, state, 0, 0);
        var random = new Random(1374);
        List<float[]> expected = new ArrayList<>();
        List<float[]> drawn = new ArrayList<>();
        painter.begin(graphics);
        try {
            var pose = graphics.pose();
            for (int i = 0; i < 400; i++) {
                pose.pushMatrix();
                pose.translate(random.nextFloat() * 300, random.nextFloat() * 200).scale(.5f + random.nextFloat() * 2);
                if (i >= 100 && i / 9 % 4 == 1) pose.rotate(random.nextFloat() * 6);
                float x = random.nextFloat() * 20, y = random.nextFloat() * 20;
                float w = 1 + random.nextFloat() * 90, h = 1 + random.nextFloat() * 90;
                painter.fillRect(x, y, w, h, 0, 0xFF000000 | i);
                for (float[] corner : new float[][] {{x, y}, {x, y + h}, {x + w, y + h}, {x + w, y}}) {
                    var at = pose.transformPosition(corner[0], corner[1], new Vector2f());
                    expected.add(new float[] {at.x, at.y, i});
                }
                pose.popMatrix();
            }
        } finally {
            painter.end();
        }
        VertexConsumer[] sink = new VertexConsumer[1];
        sink[0] = (VertexConsumer) Proxy.newProxyInstance(UiCost.class.getClassLoader(),
                new Class<?>[] {VertexConsumer.class}, (proxy, method, args) -> {
                    if (method.getName().equals("addVertex")) drawn.add(new float[] {(float) args[0], (float) args[1], -1});
                    if (method.getName().equals("setColor")) drawn.getLast()[2] = (int) args[0] & 0xFFFFFF;
                    return method.getReturnType() == void.class ? null : proxy;
                });
        int[] elements = new int[1];
        state.forEachElement(e -> {
            elements[0]++;
            e.buildVertices(sink[0]);
        }, GuiRenderState.TraverseRange.ALL);
        if (elements[0] != 1 || drawn.size() != expected.size()) return false;
        for (int i = 0; i < drawn.size(); i++) {
            for (int k = 0; k < 3; k++) if (Math.abs(drawn.get(i)[k] - expected.get(i)[k]) > .01f) return false;
        }
        return true;
    }

    private static String measure(Minecraft client, String scene) {
        try {
            var field = Gui.class.getDeclaredField("guiRenderState");
            field.setAccessible(true);
            GuiRenderState state = (GuiRenderState) field.get(client.gui);
            long[] layout = new long[FRAMES];
            long[] build = new long[FRAMES];
            long[] bytes = new long[FRAMES];
            var threads = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
            int[] counts = new int[4];
            VertexConsumer[] sink = new VertexConsumer[1];
            sink[0] = (VertexConsumer) Proxy.newProxyInstance(UiCost.class.getClassLoader(),
                    new Class<?>[] {VertexConsumer.class}, (proxy, method, args) -> {
                        counts[2] += method.getName().startsWith("addVertex") ? 1 : 0;
                        return method.getReturnType() == void.class ? null : proxy;
                    });
            VertexConsumer nothing = new Nothing();
            for (int i = -WARMUP; i < FRAMES; i++) {
                state.reset();
                long before = threads.getCurrentThreadAllocatedBytes();
                long start = System.nanoTime();
                client.gui.extractRenderState(client.getDeltaTracker(), true, true);
                long laid = System.nanoTime();
                state.forEachElement(e -> e.buildVertices(nothing), GuiRenderState.TraverseRange.ALL);
                long built = System.nanoTime();
                long after = threads.getCurrentThreadAllocatedBytes();
                if (i >= 0) {
                    bytes[i] = after - before;
                    layout[i] = laid - start;
                    build[i] = built - laid;
                }
            }
            state.forEachElement(e -> {
                counts[0]++;
                e.buildVertices(sink[0]);
            }, GuiRenderState.TraverseRange.ALL);
            state.forEachText(t -> {
                counts[1]++;
                counts[3] += ownLetters(t) ? 0 : 1;
            });
            state.reset();
            if (counts[3] > 0) throw new AssertionError(scene + ": " + counts[3] + " texts carry letters of another");
            return String.format(Locale.ROOT, "COST %-28s layout %7.1f us  vertices %7.1f us  %5d elements %5d texts %7d vertices %,11d B",
                    scene, median(layout), median(build), counts[0], counts[1], counts[2],
                    (long) (median(bytes) * 1000));
        } catch (ReflectiveOperationException e) {
            return "COST " + scene + " unavailable: " + e;
        }
    }

    /** The copies of an outline share their letters (TextCopies). Placed anew they must come out the same. */
    private static boolean ownLetters(GuiTextRenderState text) {
        try {
            var anew = new GuiTextRenderState((Font) read(text, "font"), (FormattedCharSequence) read(text, "text"), text.pose,
                    (int) read(text, "x"), (int) read(text, "y"), (int) read(text, "color"),
                    (int) read(text, "backgroundColor"), (boolean) read(text, "dropShadow"),
                    (boolean) read(text, "includeEmpty"), text.scissor);
            return letters(text).equals(letters(anew)) && Objects.equals(text.bounds(), anew.bounds());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object read(GuiTextRenderState text, String name) throws ReflectiveOperationException {
        var field = GuiTextRenderState.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(text);
    }

    private static List<Object> letters(GuiTextRenderState text) {
        List<Object> all = new ArrayList<>();
        text.ensurePrepared().visit(new Font.GlyphVisitor() {
            @Override
            public void acceptRenderable(TextRenderable renderable) {
                all.add(renderable);
            }
        });
        return all;
    }

    private static double median(long[] nanos) {
        Arrays.sort(nanos);
        return nanos[nanos.length / 2] / 1000.0;
    }

    private static final class Nothing implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
