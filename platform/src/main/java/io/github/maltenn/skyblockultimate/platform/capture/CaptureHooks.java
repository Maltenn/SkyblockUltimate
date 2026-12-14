package io.github.maltenn.skyblockultimate.platform.capture;

import net.minecraft.network.chat.Component;

/**
 * The bridge from mixins into our code. Mixins cannot receive objects, so this is the one place
 * in the mod with static mutable state; it holds only "something changed" flags that the capture
 * code reads and clears once per client tick, all on the client thread.
 *
 * <p>The packet handlers the mixins hook first hand themselves over to the client thread, so the
 * hooks (injected at the end of those handlers) always run there.
 */
public final class CaptureHooks {
    static boolean scoreboardChanged;
    static boolean tabListChanged;
    static boolean menuChanged;
    static Component tabHeader;
    static Component tabFooter;

    private CaptureHooks() {
    }

    /** Implemented by {@code ClientPacketListener} once our mixin applied; checked at startup. */
    public interface Applied {
    }

    public static void scoreboardChanged() {
        scoreboardChanged = true;
    }

    public static void tabListChanged() {
        tabListChanged = true;
    }

    public static void tabHeaderAndFooter(Component header, Component footer) {
        tabHeader = header;
        tabFooter = footer;
        tabListChanged = true;
    }

    public static void menuChanged() {
        menuChanged = true;
    }

    /** Forgets everything, on disconnect. */
    static void reset() {
        scoreboardChanged = true;
        tabListChanged = true;
        menuChanged = false;
        tabHeader = null;
        tabFooter = null;
    }
}
