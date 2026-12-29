package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.features.performance.TabOut;
import io.github.maltenn.skyblockultimate.platform.render.GameWindowHook;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/** Another window in front, played by telling the game that it lost the focus. */
record TabOutGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var settings = mod.kernel().settings();
        boolean focused = context.computeOnClient(c -> c.getWindow().isFocused());
        int before = context.computeOnClient(c -> c.options.framerateLimit().get());
        boolean pause = context.computeOnClient(c -> c.options.pauseOnLostFocus);
        try {
            context.runOnClient(c -> {
                c.options.pauseOnLostFocus = false;
                c.options.framerateLimit().set(200);
                focus(c, true);
            });
            context.waitTicks(3);
            check.accept("in front, the player's own frame limit counts", limit() == 200);
            context.runOnClient(c -> focus(c, false));
            check.accept("behind another window, the game draws 30 frames", limit() == 30 && GameWindowHook.available());
            context.runOnClient(c -> settings.set(TabOut.FPS, 60L));
            context.waitTicks(2);
            check.accept("or as many as the player says", limit() == 60);
            context.runOnClient(c -> c.options.framerateLimit().set(20));
            check.accept("a lower limit of the player stays", limit() == 20);

            context.runOnClient(c -> {
                settings.set(TabOut.BORDERLESS, false);
                c.options.exclusiveFullscreen().set(true);
                settings.set(TabOut.BORDERLESS, true);
            });
            context.waitTicks(3);
            check.accept("exclusive full screen is switched off once",
                    !context.computeOnClient(c -> c.options.exclusiveFullscreen().get()));
            context.runOnClient(c -> c.options.exclusiveFullscreen().set(true));
            context.waitTicks(3);
            check.accept("exclusive picked by the player stays, and our switch goes off",
                    context.computeOnClient(c -> c.options.exclusiveFullscreen().get() && !settings.get(TabOut.BORDERLESS)));
        } finally {
            context.runOnClient(c -> {
                c.options.exclusiveFullscreen().set(false);
                c.options.framerateLimit().set(before);
                c.options.pauseOnLostFocus = pause;
                focus(c, focused);
                settings.set(TabOut.FPS, 30L);
                settings.set(TabOut.BORDERLESS, true);
            });
            context.waitTicks(2);
        }
    }

    private int limit() {
        return context.computeOnClient(c -> c.getFramerateLimitTracker().getFramerateLimit());
    }

    private static void focus(Minecraft client, boolean focused) {
        try {
            var field = client.getWindow().getClass().getDeclaredField("focused");
            field.setAccessible(true);
            field.setBoolean(client.getWindow(), focused);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
