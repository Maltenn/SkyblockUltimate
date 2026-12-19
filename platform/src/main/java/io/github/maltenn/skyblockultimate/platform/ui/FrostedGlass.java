package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A blurred copy of the world for glass cards (round 8, Marc: "want it to look more like glass").
 *
 * <p>The game's own GUI blur ({@code blurBeforeThisStratum}) works once a frame and on the whole
 * screen, so it cannot sit behind one card. Instead, just before the GUI is drawn, the finished
 * world is shrunk to a quarter and then an eighth of its size and blurred there in three tiny
 * steps: together about an eighth of the screen's pixels, and only in frames where a card asked for
 * it. A card then draws its own piece of that picture.
 *
 * <p>The hook is an optional mixin ({@code GuiRendererMixin}). Until it has fired once, or after
 * any error, {@link #draw} returns false and the card uses its plain translucent recipe. Render
 * thread only.
 */
public final class FrostedGlass {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final RenderPipeline SHRINK = pipeline("shrink", 1f, 1f);
    private static final RenderPipeline NEAR = pipeline("near", 1.5f, 1f);
    private static final RenderPipeline FAR = pipeline("far", 2.5f, 1f);
    private static final RenderPipeline LAST = pipeline("last", 1.5f, 0.55f);

    private static RenderTarget quarter;
    private static RenderTarget ping;
    private static RenderTarget pong;
    private static boolean hooked;
    private static boolean wanted;
    private static boolean broken;
    private static long frames;

    private FrostedGlass() {
    }

    private static RenderPipeline pipeline(String name, float spread, float saturation) {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("skyblockultimate", "pipeline/frost_" + name))
                .withVertexShader("core/screentriangle")
                .withFragmentShader(Identifier.fromNamespaceAndPath("skyblockultimate", "post/frost"))
                .withShaderDefine("SPREAD", spread)
                .withShaderDefine("SATURATION", saturation)
                .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withColorTargetState(ColorTargetState.DEFAULT)
                .build();
    }

    /** Called by the mixin when the world is finished and the GUI is about to be drawn. */
    public static void beforeGui() {
        hooked = true;
        if (!wanted || broken) {
            return;
        }
        wanted = false;
        try {
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            pass(SHRINK, main, quarter);
            pass(SHRINK, quarter, ping);
            pass(NEAR, ping, pong);
            pass(FAR, pong, ping);
            pass(LAST, ping, pong);
            frames++;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    private static void pass(RenderPipeline pipeline, RenderTarget from, RenderTarget to) {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Frosted glass", RenderPassLayouts.COLOR_ONLY, to.getColorTextureView(), new GpuTextureView[0])) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("InSampler", from.getColorTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3, 1, 0, 0);
        }
    }

    /**
     * Draws the blurred world behind the rectangle (in the current pose, which must not be
     * rotated) and returns true, or false when the blur is not available.
     */
    public static boolean draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        if (broken || !hooked) {
            return false;
        }
        try {
            ensureTargets();
            wanted = true;
            Matrix3x2fStack pose = graphics.pose();
            float screenWidth = graphics.guiWidth();
            float screenHeight = graphics.guiHeight();
            float left = pose.m20() + x * pose.m00();
            float top = pose.m21() + y * pose.m11();
            float right = left + width * pose.m00();
            float bottom = top + height * pose.m11();
            // The target's rows run bottom to top.
            graphics.blit(pong.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
                    x, y, x + width, y + height, left / screenWidth, right / screenWidth,
                    1 - top / screenHeight, 1 - bottom / screenHeight);
            return true;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    private static void ensureTargets() {
        var window = Minecraft.getInstance().getWindow();
        int width = Math.max(8, window.getWidth());
        int height = Math.max(8, window.getHeight());
        int w = (width + 3) / 4;
        int h = (height + 3) / 4;
        if (quarter != null && quarter.width == w && quarter.height == h) {
            return;
        }
        if (quarter == null) {
            quarter = new TextureTarget("Frosted glass quarter", w, h, GpuFormat.RGBA8_UNORM, null);
            ping = new TextureTarget("Frosted glass ping", (w + 1) / 2, (h + 1) / 2, GpuFormat.RGBA8_UNORM, null);
            pong = new TextureTarget("Frosted glass pong", (w + 1) / 2, (h + 1) / 2, GpuFormat.RGBA8_UNORM, null);
            return;
        }
        quarter.resize(w, h);
        ping.resize((w + 1) / 2, (h + 1) / 2);
        pong.resize((w + 1) / 2, (h + 1) / 2);
    }

    private static void fail(Throwable e) {
        broken = true;
        LOG.error("Skyblock Ultimate: the frosted glass blur failed; glass cards use their plain look", e);
    }

    /** Frames the world was blurred in (for the game test). */
    public static long frames() {
        return frames;
    }

    /** Whether the blur switched itself off after an error. */
    public static boolean broken() {
        return broken;
    }
}
