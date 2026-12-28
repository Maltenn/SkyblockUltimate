package io.github.maltenn.skyblockultimate.platform.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.maltenn.skyblockultimate.core.world.FigureMesh;
import io.github.maltenn.skyblockultimate.core.world.FigureRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/** Draws the {@link FigureRegistry}'s figures as the game draws see-through mobs, so blocks in front hide them. */
public final class FigureRenderer {
    private static final Identifier PLAIN = Identifier.parse("skyblockultimate:textures/figure/plain.png");
    /** Further away a figure is a few pixels. */
    private static final double FAR = 96;
    private static volatile long drawn;
    private static volatile boolean failed;

    private final FigureRegistry figures;
    private final BooleanSupplier active;
    private final FigureMesh mesh = new FigureMesh();
    private final Map<String, RenderType> types = new HashMap<>();

    /** @param active true while figures may be drawn */
    public FigureRenderer(FigureRegistry figures, BooleanSupplier active) {
        this.figures = figures;
        this.active = active;
    }

    /** Figures drawn so far, for the tests. */
    public static long drawn() {
        return drawn;
    }

    public static boolean failed() {
        return failed;
    }

    public void register() {
        try {
            LevelRenderEvents.COLLECT_SUBMITS.register(this::submit);
        } catch (LinkageError | RuntimeException unavailable) {
            fail(unavailable);
        }
    }

    private void submit(LevelSubmitContext context) {
        var shown = figures.shown();
        if (failed || shown.isEmpty() || !WorldShapeRenderer.drawAnywhere && !active.getAsBoolean()) return;
        try {
            var camera = context.levelState().cameraRenderState.pos;
            long now = System.nanoTime();
            for (int i = 0; i < shown.size(); i++) {
                var figure = shown.get(i);
                var model = figure.model();
                var from = figure.from();
                var to = figure.to();
                var feet = to.feet();
                if (to.opacity() == 0 && from.opacity() == 0
                        || camera.distanceToSqr(feet.x(), feet.y(), feet.z()) > FAR * FAR) continue;
                double part = figure.part(now);
                var type = type(model.texture());
                context.submitNodeCollector().submitCustomGeometry(context.poseStack(), type,
                        (pose, out) -> mesh.build(model, from, to, part, camera.x, camera.y, camera.z, false,
                                (x, y, z, argb, u, v) -> corner(pose, out, x, y, z, argb, u, v)));
                if (model.rim() > 0) context.submitNodeCollector().order(1).submitCustomGeometry(context.poseStack(), type,
                        (pose, out) -> mesh.build(model, from, to, part, camera.x, camera.y, camera.z, true,
                                (x, y, z, argb, u, v) -> corner(pose, out, x, y, z, argb, u, v)));
                drawn++;
            }
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** The mesh carries the light of each side itself, so the game is told that every side looks up. */
    private static void corner(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, int argb, float u, float v) {
        out.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private RenderType type(String texture) {
        return types.computeIfAbsent(texture, name -> RenderTypes.entityTranslucent(name.isEmpty() ? PLAIN : Identifier.parse(name)));
    }

    private static void fail(Throwable failure) {
        failed = true;
        org.slf4j.LoggerFactory.getLogger("skyblockultimate").warn("No figures this session", failure);
    }
}
