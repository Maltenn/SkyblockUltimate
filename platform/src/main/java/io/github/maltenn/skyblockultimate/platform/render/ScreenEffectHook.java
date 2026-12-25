package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.render.ScreenEffects.Drift;
import io.github.maltenn.skyblockultimate.api.render.ScreenEffects.Glow;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.render.ScreenEffectRegistry;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/** A single local layer inheriting the vanilla overlay's HUD visibility condition. */
public final class ScreenEffectHook {
    private static final Id COST = Id.of("drawing.screen_effects");
    private static HudHost hud;
    private static ScreenEffectRegistry registry;
    private static boolean failed;
    private static long clears, changed;
    private static float from, target;
    private static int fromColor, color;
    private static Fall fall;

    private ScreenEffectHook() {}

    public static void register(HudHost host) {
        if (hud != null || failed) return;
        try {
            HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
                    Identifier.fromNamespaceAndPath("skyblockultimate", "screen_effects"), ScreenEffectHook::draw);
            hud = host;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    public static boolean available() { return hud != null && !failed; }
    public static float strength() { return strength(progress(Util.getMillis())); }
    public static boolean drifting() { return fall != null && fall.elapsed(Util.getMillis()) < 1; }

    public static void tick(Minecraft client, ScreenEffectRegistry service, boolean skyblock) {
        if (!available()) return;
        registry = service;
        try {
            service.report(true);
            Drift pending = service.takeDrift();
            if (!skyblock || client.level == null || client.player == null) {
                reset();
                return;
            }
            if (clears != service.clears()) {
                clears = service.clears();
                fall = null;
            }
            Glow next = service.current();
            if (next.percent() == 0 && from == 0 && target == 0 && pending == null && fall == null) return;
            long now = Util.getMillis();
            if (fall != null && fall.elapsed(now) >= 1) fall = null;
            if (pending != null && !HudHost.calm()) fall = new Fall(pending, now);
            int rgb = next.percent() == 0 ? color : hud.runtime().theme().color(next.tone().color()) & 0xffffff;
            if (next.percent() != target || rgb != color) {
                float t = progress(now);
                from = strength(t);
                fromColor = from == 0 ? rgb : blend(t);
                target = next.percent();
                color = rgb;
                changed = now;
            } else if (now - changed >= 500) {
                from = target;
                fromColor = color;
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    private static float progress(long now) {
        if (HudHost.calm()) return 1;
        float t = Math.clamp((now - changed) / 500f, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    private static float strength(float t) { return from + (target - from) * t; }

    private static int blend(float t) {
        if (fromColor == color) return color;
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (fromColor >> shift) & 255;
            int b = (color >> shift) & 255;
            result |= Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        if (failed || (target == 0 && from == 0 && fall == null)) return;
        try {
            if (Minecraft.getInstance().gui.hud.isHidden()) return;
            Id before = CostMeter.enter(COST);
            try {
                long now = Util.getMillis();
                float t = progress(now);
                int alpha = Math.round(strength(t) * 2.55f);
                if (alpha > 0) edges(graphics, blend(t), alpha);
                if (fall != null) fall.draw(graphics, now);
            } finally {
                CostMeter.leave(before);
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    private static void edges(GuiGraphicsExtractor g, int rgb, int alpha) {
        int w = g.guiWidth(), h = g.guiHeight();
        int depth = Math.round(Math.min(w, h) * .12f);
        int edge = rgb | (alpha << 24);
        g.fillGradient(0, 0, w, depth, edge, rgb);
        g.fillGradient(0, h - depth, w, h, rgb, edge);
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate(w, 0);
            pose.rotate((float) (Math.PI / 2));
            g.fillGradient(0, 0, h, depth, edge, rgb);
            g.fillGradient(0, w - depth, h, w, rgb, edge);
        } finally {
            pose.popMatrix();
        }
    }

    /** Normalized coordinates keep the entire icon in its lane across GUI scale changes. */
    private static final class Fall {
        private final ItemStack stack;
        private final long began;
        private final double duration;
        private final float[] x, start, speed;

        Fall(Drift drift, long now) {
            stack = hud.painter().stack(drift.itemId());
            began = now;
            duration = drift.seconds() * 1000;
            int n = drift.count();
            x = new float[n];
            start = new float[n];
            speed = new float[n];
            var random = ThreadLocalRandom.current();
            for (int i = 0; i < n; i++) {
                x[i] = random.nextFloat();
                start[i] = .55f * i / n;
                // Every item clears the bottom by the deadline, the last just as it expires.
                float end = i == n - 1 ? 1 : .4f + start[i] + random.nextFloat() * .05f;
                speed[i] = 1 / (end - start[i]);
            }
        }

        double elapsed(long now) { return (now - began) / duration; }

        void draw(GuiGraphicsExtractor g, long now) {
            int width = g.guiWidth(), height = g.guiHeight();
            int lane = width / 5 - 16;
            if (lane < 0) return;
            double t = elapsed(now);
            for (int i = 0; i < x.length; i++) {
                double fraction = (t - start[i]) * speed[i];
                if (fraction <= 0 || fraction >= 1) continue;
                int offset = Math.round(x[i] * lane);
                int left = (i & 1) == 0 ? offset : width - 16 - offset;
                g.item(stack, left, (int) (fraction * (height + 16)) - 16);
            }
        }
    }

    private static void reset() {
        fall = null;
        from = target = 0;
    }

    private static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        reset();
        if (registry != null) registry.report(false);
        LoggerFactory.getLogger(ScreenEffectHook.class).warn("Screen effects unavailable", error);
    }
}
