package io.github.maltenn.skyblockultimate.platform;

import static net.minecraft.world.InteractionHand.MAIN_HAND;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.performance.SmoothTeleport;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Use the integrated server's real position packet and sample the very first extracted scene. */
record SmoothTeleportGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                              SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.smooth_teleport.enabled", false);
    private static final Setting<Boolean> REDUCE = Setting.toggle("appearance.style.reduce_motion", false);

    private static final class Probe {
        double target;
        double origin;
        double first;
        double last;
        double frustum;
        double player;
        boolean watching;

        void start(double from, double z) {
            origin = from;
            first = Double.NaN;
            last = Double.NaN;
            target = z;
            watching = true;
        }

        void register() {
            LevelExtractionEvents.END_EXTRACTION.register(scene -> {
                if (!watching) return;
                var local = Minecraft.getInstance().player;
                if (local == null || Math.abs(local.getZ() - origin) < 0.001) return;
                var state = scene.levelState().cameraRenderState;
                last = state.pos.z;
                if (Double.isNaN(first)) {
                    first = last;
                    player = local.getZ();
                    frustum = state.cullFrustum.getCamZ();
                }
            });
        }
    }

    void run() {
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(save(settings, ENABLED), save(settings, REDUCE),
                save(settings, SmoothTeleport.DURATION)));
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var screen = context.computeOnClient(c -> c.gui.screen());
        var view = context.computeOnClient(c -> c.options.getCameraType());
        var hand = context.computeOnClient(c -> c.player.getMainHandItem());
        var pos = context.computeOnClient(c -> c.player.position());
        String look = context.computeOnClient(c -> c.player.getYRot() + " " + c.player.getXRot());
        var probe = new Probe();
        try {
            context.runOnClient(c -> {
                probe.register();
                c.gui.setScreen(null);
                c.options.setCameraType(CameraType.FIRST_PERSON);
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(REDUCE, false);
                settings.override(SmoothTeleport.DURATION, 200L);
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            world.getServer().runCommand("tp @a 20.5 -60 20.5 0 0");
            context.waitTicks(10);
            jump(probe, 28.5, "ASPECT_OF_THE_END", true);
            jump(probe, 36.5, null, false);
            jump(probe, 102.5, "ETHERWARP_CONDUIT", false);
        } finally {
            context.runOnClient(c -> {
                probe.watching = false;
                c.player.setItemInHand(MAIN_HAND, hand);
                restore.forEach(Runnable::run);
                mod.session().accept(location);
                mod.kernel().features().refresh();
                c.options.setCameraType(view);
            });
            world.getServer().runCommand("tp @a " + pos.x + " " + pos.y + " " + pos.z + " " + look);
            context.waitTicks(5);
            context.runOnClient(c -> c.gui.setScreen(screen));
        }
    }

    private void jump(Probe probe, double z, String id, boolean glide) {
        context.runOnClient(c -> {
            c.player.setItemInHand(MAIN_HAND, id == null ? ItemStack.EMPTY
                    : SbuClientGameTest.skyblockItem(Items.DIAMOND_SWORD, id, id));
            probe.start(c.player.getZ(), z);
            UseItemCallback.EVENT.invoker().interact(c.player, c.level, MAIN_HAND);
        });
        world.getServer().runCommand("tp @a 20.5 -60 " + z + " 0 0");
        // Game-test ticks can run faster than the monotonic glide clock.
        context.waitFor(c -> probe.last == probe.target, 150);
        context.runOnClient(c -> {
            probe.watching = false;
            check.accept("teleport player at " + z + " immediately", probe.player == z);
            check.accept("teleport first picture " + probe.first + " toward " + z,
                    glide ? probe.first > z - 8 && probe.first < z : probe.first == z);
            check.accept("teleport culling follows picture", probe.frustum == probe.first);
            check.accept("teleport ends at real eye", probe.last == z && c.gameRenderer.mainCamera().position().z == z);
        });
    }

    private static <T> Runnable save(SettingsStore settings, Setting<T> setting) {
        T value = settings.get(setting);
        return settings.isOverridden(setting)
                ? () -> settings.override(setting, value) : () -> settings.clearOverride(setting);
    }
}
