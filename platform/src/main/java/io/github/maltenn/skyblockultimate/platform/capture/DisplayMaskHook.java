package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Blocks;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Surface;
import io.github.maltenn.skyblockultimate.core.text.DisplayMaskRegistry;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.ArrayList;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.debug.*;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.scores.PlayerTeam;
import org.slf4j.LoggerFactory;

public final class DisplayMaskHook {
    public interface Sidebar {}
    public interface Team {}
    public interface Tab {}
    public interface Debug {}
    public interface Boss {}
    public interface Chat {}

    private static DisplayMaskRegistry registry;
    private static BooleanSupplier skyblock;
    private static boolean mismatch;
    private static boolean chatReached;
    private static int sidebarDepth;

    private DisplayMaskHook() {}

    public static void install(DisplayMaskRegistry masks, BooleanSupplier onSkyblock) {
        registry = masks;
        skyblock = onSkyblock;
        masks.onRefresh(() -> {
            var client = Minecraft.getInstance();
            if (client.gui != null && client.gui.hud != null) {
                var chat = client.gui.hud.getChat();
                if (chat instanceof ChatStyle.View view) view.sbu$refresh();
                else chat.rescaleChat();
            }
        });
    }

    public static Blocks blocks() {
        return registry == null ? Blocks.NONE : registry.blocks();
    }

    public static boolean enabled() { return registry != null && !registry.isEmpty(); }

    public static boolean sidebar() { return sidebarDepth > 0; }

    public static void drawSidebar(Runnable draw) {
        sidebarDepth++;
        try {
            draw.run();
        } finally {
            sidebarDepth--;
        }
    }

    public static GuiMessage display(GuiMessage message) {
        chatReached = true;
        if (registry == null || registry.isEmpty()) return message;
        Component original = message.content();
        String line = GameTexts.plain(original);
        // Local status also goes through the display queue. Never put a fake into sendFeedback.
        boolean local = line.startsWith("[SBU] ");
        if (!local && !skyblock.getAsBoolean()) return message;
        Component masked = rebuild(local ? Surface.COMMAND_OUTPUT : Surface.CHAT, original, line);
        return masked == original ? message : new GuiMessage(message.addedTime(), masked,
                message.signature(), message.source(), message.tag());
    }

    public static Component apply(Surface surface, Component original) {
        if (registry == null || registry.isEmpty()) return original;
        return rebuild(surface, original, GameTexts.plain(original));
    }

    static Component rebuild(Surface surface, Component original, String line) {
        var masks = registry.masks(surface, line);
        if (masks.isEmpty()) return original;
        var texts = new ArrayList<String>();
        var styles = new ArrayList<Style>();
        original.<Boolean>visitUnbounded((style, text) -> {
            ChatFilterHook.splitLegacy(style, text, texts, styles);
            return Optional.empty();
        }, Style.EMPTY);
        if (!String.join("", texts).equals(line)) {
            if (!mismatch) LoggerFactory.getLogger("skyblockultimate").warn("Display mask style offsets differ");
            mismatch = true;
            return original;
        }
        var copy = new StringBuilder(line);
        for (var mask : masks) copy.replace(mask.start(), mask.end(), mask.with());
        var result = Component.empty();
        int pos = 0;
        for (int i = 0; i < texts.size(); i++) {
            int end = pos + texts.get(i).length();
            result.append(Component.literal(copy.substring(pos, end)).setStyle(styles.get(i)));
            pos = end;
        }
        return result;
    }

    private static String health(boolean applied) { return applied ? "ok" : "missing"; }

    public static String status() {
        int debug = 0;
        for (Class<?> type : new Class<?>[] {DebugEntryPosition.class, DebugEntrySectionPosition.class,
                DebugEntryLookingAt.class, DebugEntryLookingAtEntity.class, DebugScreenOverlay.class})
            if (Debug.class.isAssignableFrom(type)) debug++;
        return "Display masks: " + registry.status() + "; hooks: sidebar "
                + health(Sidebar.class.isAssignableFrom(net.minecraft.client.gui.Hud.class)
                        && Team.class.isAssignableFrom(PlayerTeam.class))
                + ", tab " + health(Tab.class.isAssignableFrom(PlayerTabOverlay.class))
                + ", debug " + debug + "/5, boss " + health(Boss.class.isAssignableFrom(BossHealthOverlay.class))
                + ", chat " + (Chat.class.isAssignableFrom(ChatComponent.class) && chatReached
                        ? "ok" : "feature unavailable");
    }
}
