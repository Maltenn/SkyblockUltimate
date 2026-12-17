package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import java.util.List;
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

    /**
     * Health of each hook. The mixin config is not "required", so a hook that cannot be installed
     * (another mod changed the same code, or Minecraft changed) leaves the game running; the
     * capture code then polls instead (see {@link HookWatch}).
     */
    static final HookWatch SIDEBAR = new HookWatch("sidebar hook");
    static final HookWatch TAB_LIST = new HookWatch("tab list hook");
    static final HookWatch MENU = new HookWatch("menu hook");

    private CaptureHooks() {
    }

    /** Implemented by {@code ClientPacketListener} once our mixin applied; checked at startup. */
    public interface Applied {
    }

    public static void scoreboardChanged() {
        SIDEBAR.fired();
        scoreboardChanged = true;
    }

    public static void tabListChanged() {
        TAB_LIST.fired();
        tabListChanged = true;
    }

    public static void tabHeaderAndFooter(Component header, Component footer) {
        TAB_LIST.fired();
        tabHeader = header;
        tabFooter = footer;
        tabListChanged = true;
    }

    public static void menuChanged() {
        MENU.fired();
        menuChanged = true;
    }

    /** Records at startup whether the packet mixin was installed at all. */
    public static void installed(boolean applied) {
        SIDEBAR.applied(applied);
        TAB_LIST.applied(applied);
        MENU.applied(applied);
    }

    /** The hooks and their health, for the status command and the self-test. */
    public static List<HookWatch> watches() {
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(SIDEBAR, TAB_LIST, MENU),
                NetworkHooks.watches().stream()).toList();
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
