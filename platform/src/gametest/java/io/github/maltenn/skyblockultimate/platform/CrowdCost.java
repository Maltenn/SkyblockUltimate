package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sun.management.ThreadMXBean;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.LongSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;

/** What one frame and one tick of the current scene cost the client thread ({@code -PsbuCrowd}). */
final class CrowdCost {
    private static final int WARMUP = 200;
    private static final int ROUNDS = 200;
    private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    static String of(Minecraft client, String scene) throws ReflectiveOperationException {
        Method extract = Arrays.stream(LevelExtractor.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("extractVisibleEntities")).findFirst().orElseThrow();
        extract.setAccessible(true);
        Method submit = LevelRenderer.class.getDeclaredMethod("submitEntities", PoseStack.class,
                LevelRenderState.class, SubmitNodeCollector.class);
        submit.setAccessible(true);
        Field stateField = LevelExtractor.class.getDeclaredField("levelRenderState");
        stateField.setAccessible(true);
        LevelRenderState state = (LevelRenderState) stateField.get(client.levelExtractor);
        var camera = client.gameRenderer.mainCamera();
        var frustum = camera.getCullFrustum();
        int[] sizes = new int[4];
        String extracted = time(() -> {
            state.entityRenderStates.clear();
            call(extract, client.levelExtractor, camera, frustum, client.getDeltaTracker(), state);
            sizes[0] = state.entityRenderStates.size();
        });
        String submitted = time(() -> {
            SubmitNodeStorage storage = new SubmitNodeStorage();
            call(submit, client.levelRenderer, new PoseStack(), state, storage);
            sizes[1] = 0;
            storage.drainPhases(phase -> sizes[1]++);
        });
        Method extractBlocks = Arrays.stream(LevelExtractor.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("extractVisibleBlockEntities")).findFirst().orElseThrow();
        extractBlocks.setAccessible(true);
        Method submitBlocks = LevelRenderer.class.getDeclaredMethod("submitBlockEntities", PoseStack.class,
                LevelRenderState.class, SubmitNodeCollector.class);
        submitBlocks.setAccessible(true);
        String blocksExtracted = time(() -> {
            state.blockEntityRenderStates.clear();
            UnseenWork.withView(frustum, () -> call(extractBlocks, client.levelExtractor, camera, 1f, state));
            sizes[2] = state.blockEntityRenderStates.size();
        });
        String blocksSubmitted = time(() -> {
            SubmitNodeStorage storage = new SubmitNodeStorage();
            call(submitBlocks, client.levelRenderer, new PoseStack(), state, storage);
        });
        // Turning everything submitted into vertices, on the client thread too.
        FeatureRenderDispatcher features = client.gameRenderer.featureRenderDispatcher();
        Field bufferField = FeatureRenderDispatcher.class.getDeclaredField("stagedVertexBuffer");
        bufferField.setAccessible(true);
        StagedVertexBuffer vertices = (StagedVertexBuffer) bufferField.get(features);
        long[] spent = new long[1];
        String whole = time(() -> {
            SubmitNodeStorage storage = new SubmitNodeStorage();
            call(submit, client.levelRenderer, new PoseStack(), state, storage);
            call(submitBlocks, client.levelRenderer, new PoseStack(), state, storage);
            long start = System.nanoTime();
            FeatureRenderDispatcher.PreparedFrame frame = UnseenWork.inLevel(() -> features.prepareFrame(storage));
            spent[0] = System.nanoTime() - start;
            sizes[3] = corners(vertices);
            frame.close();
            vertices.endFrame();
        }, () -> spent[0]);
        state.entityRenderStates.clear();
        state.blockEntityRenderStates.clear();
        String ticked = time(() -> client.level.tickEntities());
        return "CROWD " + scene + ": " + client.level.getEntityCount() + " loaded, " + sizes[0]
                + " extracted | extract " + extracted + " | submit " + submitted + " | " + sizes[2] + " block entities, extract " + blocksExtracted + " | submit " + blocksSubmitted
                + " | build " + sizes[3] + " vertices, " + whole + " | tick " + ticked;
    }

    private static int corners(StagedVertexBuffer vertices) {
        try {
            Field draws = StagedVertexBuffer.class.getDeclaredField("draws");
            draws.setAccessible(true);
            Field count = StagedVertexBuffer.Draw.class.getDeclaredField("vertexCount");
            count.setAccessible(true);
            int all = 0;
            for (Object draw : (List<?>) draws.get(vertices)) all += count.getInt(draw);
            return all;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void call(Method method, Object target, Object... args) {
        try {
            method.invoke(target, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String time(Runnable work) {
        long[] began = new long[1];
        return time(() -> {
            began[0] = System.nanoTime();
            work.run();
            began[0] = System.nanoTime() - began[0];
        }, () -> began[0]);
    }

    private static String time(Runnable work, LongSupplier spent) {
        for (int i = 0; i < WARMUP; i++) work.run();
        long[] nanos = new long[ROUNDS];
        long bytes = THREADS.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < ROUNDS; i++) {
            work.run();
            nanos[i] = spent.getAsLong();
        }
        bytes = THREADS.getCurrentThreadAllocatedBytes() - bytes;
        Arrays.sort(nanos);
        return String.format(Locale.ROOT, "%.0f us, %,d B", nanos[ROUNDS / 2] / 1000.0, bytes / ROUNDS);
    }
}
