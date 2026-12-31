package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Blocks;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Surface;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import io.github.maltenn.skyblockultimate.core.text.ChatDisplayRegistry;
import io.github.maltenn.skyblockultimate.core.text.DisplayMaskRegistry;
import io.github.maltenn.skyblockultimate.core.text.Glossary;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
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
    private static ChatDisplayRegistry display;
    private static BooleanSupplier skyblock;
    private static boolean mismatch;
    private static boolean chatReached;
    private static boolean decorationFailed;
    private static int sidebarDepth;

    private DisplayMaskHook() {}

    public static void install(DisplayMaskRegistry masks, ChatDisplayRegistry decorators, BooleanSupplier onSkyblock) {
        display = decorators;
        registry = masks;
        skyblock = onSkyblock;
        masks.onRefresh(DisplayMaskHook::refreshChat);
        display.onRefresh(DisplayMaskHook::refreshChat);
    }

    static void refreshChat() {
        var client = Minecraft.getInstance();
        if (client != null && client.gui != null && client.gui.hud != null) {
            var chat = client.gui.hud.getChat();
            if (chat instanceof ChatStyle.View view) view.sbu$refresh();
            else chat.rescaleChat();
        }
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

    /** Runs inside the sidebar's drawing with the server's words, not the masked or replaced ones. */
    static <T> T plainly(java.util.function.Supplier<T> read) {
        int depth = sidebarDepth;
        sidebarDepth = 0;
        try {
            return read.get();
        } finally {
            sidebarDepth = depth;
        }
    }

    public static GuiMessage display(GuiMessage message) {
        chatReached = true;
        return shown(message);
    }

    /** A chat line with what streamer mode covers, and no other change. */
    public static Component masked(Component original) {
        String line = GameTexts.plain(original);
        return mask(original, line, line.startsWith("[SBU] "));
    }

    private static Component mask(Component original, String line, boolean local) {
        return enabled() && (local || skyblock.getAsBoolean())
                ? rebuild(local ? Surface.COMMAND_OUTPUT : Surface.CHAT, original, line) : original;
    }

    /** The message as the chat draws it: covered in streamer mode, with the player's own words and decorations. */
    public static GuiMessage shown(GuiMessage message) {
        boolean rewrite = TextRewriteHook.enabled(Place.CHAT) && message.source() != GuiMessageSource.SYSTEM_CLIENT;
        boolean translate = GlossaryHook.enabled() && message.source() != GuiMessageSource.SYSTEM_CLIENT;
        if (!rewrite && !translate && !enabled() && (display == null || display.isEmpty())) return message;
        Component original = message.content();
        String line = GameTexts.plain(original);
        boolean local = line.startsWith("[SBU] ");
        Component masked = mask(original, line, local);
        if (!display.isEmpty() && !decorationFailed) {
            try {
                long stamp = ChatHistory.stamp(message);
                int start = stamp < 0 ? -1 : firstRow(line);
                if (start >= 0) {
                    var decision = display.decorate(new ChatDisplay.Line(line, start, stamp,
                            ChatFilterHook.beforeLayout(original, line)));
                    if (decision.decorates()) {
                        String visible = masked == original ? line : GameTexts.plain(masked);
                        masked = ChatFilterHook.decorate(masked, visible, decision);
                    }
                }
            } catch (RuntimeException | LinkageError error) {
                // Keep the streamer mask even if the wrapping API changes.
                decorationFailed = true;
                LoggerFactory.getLogger("skyblockultimate").warn("Chat decorations unavailable", error);
            }
        }
        if (rewrite && !local) masked = rewrite(Surface.CHAT, Place.CHAT, line, masked);
        if (translate && !local) masked = GlossaryHook.draw(Glossary.Place.CHAT, masked);
        return masked == original ? message : new GuiMessage(message.addedTime(), masked,
                message.signature(), message.source(), message.tag());
    }

    static int firstRow(String line) {
        return io.github.maltenn.skyblockultimate.api.text.ChatFormatPatterns.firstRow(line, ChatClassifier::isSeparator);
    }

    public static Component apply(Surface surface, Component original) {
        Place place = surface == Surface.SIDEBAR ? Place.SIDEBAR : Place.TAB;
        if (!enabled()) return TextRewriteHook.draw(place, original);
        String line = GameTexts.plain(original);
        Component masked = rebuild(surface, original, line);
        return rewrite(surface, place, line, masked);
    }

    private static Component rewrite(Surface surface, Place place, String line, Component masked) {
        Component result = TextRewriteHook.draw(place, masked);
        if (result == masked || !enabled()) return result;
        // Even a literal replacement of the alias must not reconstruct a private value.
        var masks = registry.masks(surface, line);
        if (masks.isEmpty()) return result;
        String visible = GameTexts.plain(result);
        for (var mask : masks) {
            if (visible.contains(line.substring(mask.start(), mask.end()))) return masked;
        }
        return result;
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
