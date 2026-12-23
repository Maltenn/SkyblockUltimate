package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.performance.VanillaHud;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;

record HudFixGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                      SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.hud_fixes.enabled", false);

    void run() {
        var mode = context.computeOnClient(c -> c.gameMode.getPlayerMode());
        try {
            if (mode != GameType.SURVIVAL) world.getServer().runCommand("gamemode survival @a");
            context.waitTicks(6);
            context.runOnClient(this::verify);
        } finally {
            if (mode != GameType.SURVIVAL) world.getServer().runCommand("gamemode " + mode.getName() + " @a");
            context.waitTicks(5);
        }
    }

    private void verify(Minecraft client) {
        var settings = mod.kernel().settings();
        var restore = List.of(save(settings, ENABLED), save(settings, VanillaHud.BACK),
                save(settings, VanillaHud.CENTER), save(settings, VanillaHud.COMPACT), save(settings, VanillaHud.STEADY));
        var camera = client.options.getCameraType();
        var indicator = client.options.attackIndicator();
        var previous = indicator.get();
        var location = mod.session().location().orElseThrow();
        var limit = client.player.getAttribute(Attributes.MAX_ABSORPTION);
        double base = limit.getBaseValue();
        float amount = client.player.getAbsorptionAmount();
        float health = client.player.getHealth();
        try {
            mod.session().accept(new Facts.Location("gametest", "LOBBY", null, null, null));
            client.options.setCameraType(CameraType.FIRST_PERSON);
            indicator.set(AttackIndicatorStatus.CROSSHAIR);
            limit.setBaseValue(40);
            client.player.setAbsorptionAmount(25);
            client.player.resetOnlyAttackStrengthTicker();
            settings.override(ENABLED, true);
            settings.override(VanillaHud.CENTER, true);
            settings.override(VanillaHud.COMPACT, true);
            settings.override(VanillaHud.STEADY, true);
            settings.override(VanillaHud.BACK, false);
            mod.kernel().features().refresh();
            Probe fixed = new Probe(client);
            var window = client.getWindow();
            int scale = window.getGuiScale();
            check.accept("crosshair on physical pixels", centered(fixed.x, window.getWidth(), scale, 15)
                    && centered(fixed.y, window.getHeight(), scale, 15));
            check.accept("attack fill follows the background", centered(fixed.bar, window.getWidth(), scale, 16)
                    && fixed.bar == fixed.fill && Math.abs(fixed.barY - fixed.y - 16) < .001);
            check.accept("ten real hearts and extra half visible", fixed.rows.size() == 1
                    && fixed.containers == 10 && fixed.extra);
            client.player.setHealth(2);
            client.player.setAbsorptionAmount(0);
            Probe low = new Probe(client);
            check.accept("low hearts stay level", low.rows.equals(Set.of(low.guiHeight() - 39))
                    && low.containers == 10 && !low.extra);
            client.player.setHealth(health);
            client.player.setAbsorptionAmount(25);
            client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            check.accept("back hidden by default", Float.isNaN(new Probe(client).x));
            settings.override(VanillaHud.BACK, true);
            check.accept("back view draws", new Probe(client).x == fixed.x);
            client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            check.accept("front stays hidden", Float.isNaN(new Probe(client).x));
            settings.override(ENABLED, false);
            mod.kernel().features().refresh();
            client.options.setCameraType(CameraType.FIRST_PERSON);
            Probe vanilla = new Probe(client);
            check.accept("off restores vanilla rounding and three rows", vanilla.x == (vanilla.guiWidth() - 15) / 2
                    && vanilla.rows.size() == 3 && !vanilla.extra);
        } finally {
            client.player.setHealth(health);
            limit.setBaseValue(base);
            client.player.setAbsorptionAmount(amount);
            indicator.set(previous);
            client.options.setCameraType(camera);
            restore.forEach(Runnable::run);
            mod.session().accept(location);
            mod.kernel().features().refresh();
        }
    }

    private static boolean centered(float edge, int pixels, int scale, int size) {
        float pos = edge * scale;
        return Math.abs(pos - Math.round(pos)) < .001 && Math.abs(pos * 2 + size * scale - pixels) <= 1.001;
    }

    private static Runnable save(SettingsStore settings, Setting<Boolean> key) {
        boolean value = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, value) : () -> settings.clearOverride(key);
    }

    /** Observe vanilla's actual sprite calls and their active pose in an isolated draw list. */
    private static final class Probe extends GuiGraphicsExtractor {
        final Set<Integer> rows = new HashSet<>();
        int containers;
        boolean extra;
        float x = Float.NaN, y, bar = Float.NaN, barY, fill = Float.NaN;

        Probe(Minecraft client) {
            super(client, new GuiRenderState(), 0, 0);
            client.gui.hud.extractRenderState(this);
        }

        @Override
        public void blitSprite(GuiPipeline pipeline, Identifier sprite, int left, int top, int width, int height) {
            String path = sprite.getPath();
            if (path.equals("hud/crosshair")) {
                x = left + pose().m20();
                y = top + pose().m21();
            } else if (path.equals("hud/crosshair_attack_indicator_background")) {
                bar = left + pose().m20();
                barY = top + pose().m21();
            } else if (path.startsWith("hud/heart/container")) {
                rows.add(top);
                containers++;
            }
            super.blitSprite(pipeline, sprite, left, top, width, height);
        }

        @Override
        public void blitSprite(GuiPipeline pipeline, Identifier sprite, int width, int height, int u, int v,
                               int left, int top, int w, int h) {
            if (sprite.getPath().equals("hud/crosshair_attack_indicator_progress")) fill = left + pose().m20();
            super.blitSprite(pipeline, sprite, width, height, u, v, left, top, w, h);
        }

        @Override
        public void text(Font font, String text, int x, int y, int color, boolean shadow) {
            if (text.equals("+12.5")) extra = true;
            super.text(font, text, x, y, color, shadow);
        }
    }
}
