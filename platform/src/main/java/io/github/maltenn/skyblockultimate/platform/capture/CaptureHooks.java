package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.menu.MenuArrival;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;

/**
 * The bridge from mixins into our code. Mixins cannot receive objects, so this is the one place
 * in the mod with static mutable state; it forwards transient titles and holds flags that the capture
 * code reads and clears once per client tick, all on the client thread.
 *
 * <p>The packet handlers the mixins hook first hand themselves over to the client thread, so the
 * hooks (injected at the end of those handlers) always run there.
 */
public final class CaptureHooks {
    static Consumer<Facts.Title> titleSink;
    private static final HookWatch TITLES = new HookWatch("Dance Room titles");
    private static boolean titleFailed;

    /** Titles are transient and cannot be recovered by polling. */
    public static void title(Component text, boolean subtitle) {
        if (titleSink == null || titleFailed) return;
        try {
            titleSink.accept(new Facts.Title(GameTexts.of(text), subtitle));
            TITLES.fired();
        } catch (RuntimeException | LinkageError failure) {
            titleFailed = true;
            TITLES.applied(false);
            System.getLogger(CaptureHooks.class.getName()).log(System.Logger.Level.WARNING,
                    "Dance Room unavailable until disconnect", failure);
        }
    }

    static Consumer<Facts.Border> borderSink;
    private static final HookWatch BORDER = new HookWatch("Shadow Assassin cue");
    private static boolean borderFailed;

    public static void border(boolean initialize, int warningTime, int warningBlocks) {
        if (borderSink == null || borderFailed) return;
        try {
            borderSink.accept(new Facts.Border(initialize, warningTime, warningBlocks));
            BORDER.fired();
        } catch (RuntimeException | LinkageError failure) {
            borderFailed = true;
            BORDER.applied(false);
            System.getLogger(CaptureHooks.class.getName()).log(System.Logger.Level.WARNING,
                    "Shadow Assassin cue unavailable until disconnect", failure);
        }
    }

    static boolean scoreboardChanged;
    private static int sidebarChanges;
    static boolean tabListChanged;
    static boolean menuChanged;
    static final MenuArrival ARRIVAL = new MenuArrival();

    public static void fullContainer(int id) {
        ARRIVAL.contents(id);
    }

    public static void containerSlot(int id, int slot) {
        ARRIVAL.slot(id, slot);
    }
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
        sidebarChanges++;
    }

    /** Another number after every packet that can change the sidebar; -1 while the hook has not proved itself. */
    public static int sidebarChanges() {
        return SIDEBAR.status() == HookWatch.Status.WORKING ? sidebarChanges : -1;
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
        TITLES.applied(applied);
        BORDER.applied(applied);
        if (!applied) System.getLogger(CaptureHooks.class.getName()).log(System.Logger.Level.WARNING,
                "Dance Room unavailable (title hook missing)");
        TAB_LIST.applied(applied);
        MENU.applied(applied);
    }

    /** The hooks and their health, for the status command and the self-test. */
    public static List<HookWatch> watches() {
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(SIDEBAR, TAB_LIST, MENU, TITLES, BORDER),
                NetworkHooks.watches().stream()).toList();
    }

    /** Forgets everything, on disconnect. */
    static void reset() {
        borderFailed = false;
        BORDER.applied(SIDEBAR.status() != HookWatch.Status.MISSING);
        titleFailed = false;
        TITLES.applied(SIDEBAR.status() != HookWatch.Status.MISSING);
        scoreboardChanged = true;
        sidebarChanges++;
        tabListChanged = true;
        menuChanged = false;
        tabHeader = null;
        tabFooter = null;
    }
}
