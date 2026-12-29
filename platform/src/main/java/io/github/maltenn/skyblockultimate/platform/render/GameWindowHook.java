package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.core.render.GameWindowRegistry;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** What the game window does while the player is in another one. */
public final class GameWindowHook {
    private static int limit = GameWindowRegistry.NONE;
    private static boolean seen;
    private static boolean failed;

    private GameWindowHook() {}

    public static boolean available() {
        return seen;
    }

    public static void tick(Minecraft client, GameWindowRegistry registry) {
        limit = registry.unfocusedLimit();
        if (failed) return;
        try {
            // Sodium turns exclusive full screen on at the first start. Leaving that minimizes the game and gives up the
            // picture's buffers, which Windows answers with a stutter in every other window.
            var exclusive = client.options.exclusiveFullscreen();
            if (registry.leaveExclusive(exclusive.get())) {
                exclusive.set(false);
                client.options.save();
            }
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            LoggerFactory.getLogger(GameWindowHook.class).warn("Leaving the full screen mode as it is", error);
        }
    }

    /** The game's own limit, or ours while another window has the focus. A minimized game keeps its lower one. */
    public static int framerate(int original) {
        seen = true;
        return limit < original && !Minecraft.getInstance().getWindow().isFocused() ? limit : original;
    }
}
