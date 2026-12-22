package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.core.text.ChatPeekRegistry;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import org.slf4j.LoggerFactory;

/** Client-thread bridge. The draw hooks only read the cached state once installed. */
public final class ChatPeekHook {
    public interface ChatApplied {
        int sbu$peekScroll();
    }
    public interface WheelApplied {}

    private static ChatPeekRegistry registry;
    private static BooleanSupplier onSkyblock;
    private static SinglePress key;
    private static boolean heightSeen;
    private static boolean drawSeen;
    private static boolean failed;
    private static boolean open;
    // After both probes fire, a closed draw or height hook costs just this flag read.
    private static boolean probingOrOpen = true;

    private ChatPeekHook() {}

    public static void install(ChatPeekRegistry service, BooleanSupplier skyblock) {
        registry = service;
        onSkyblock = skyblock;
    }

    public static void register(KeyMapping.Category category) {
        key = new SinglePress("chat_peek", category);
    }

    // Optional injectors can miss individually even when the mixin marker is present.
    public static boolean height() {
        if (!probingOrOpen) return false;
        heightSeen = true;
        return open;
    }

    public static boolean draw() {
        if (!probingOrOpen) return false;
        drawSeen = true;
        return open;
    }

    public static boolean open() {
        return open;
    }

    public static boolean available() {
        return !failed && heightSeen && drawSeen && key != null && key.registered()
                && ChatApplied.class.isAssignableFrom(ChatComponent.class)
                && WheelApplied.class.isAssignableFrom(MouseHandler.class);
    }

    private static boolean blocked(Minecraft client) {
        return client.level == null || client.player == null || client.gui.screen() != null
                || client.gui.hud.isHidden() || !onSkyblock.getAsBoolean();
    }

    public static void tick(Minecraft client) {
        if (failed) return;
        try {
            boolean ready = available();
            registry.report(ready);
            boolean blocked = !ready || blocked(client);
            boolean fresh = key != null && key.fresh(blocked);
            registry.input(fresh, !blocked && (fresh || open) && key.held(), blocked);
            boolean wasOpen = open;
            open = registry.open();
            probingOrOpen = open || !heightSeen || !drawSeen;
            if (wasOpen && !open && !(client.gui.screen() instanceof ChatScreen)) {
                client.gui.hud.getChat().resetChatScroll();
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    public static boolean scroll(double vertical) {
        if (!open || vertical == 0 || !Double.isFinite(vertical)) return false;
        try {
            var client = Minecraft.getInstance();
            if (!registry.open() || !registry.config().scroll() || blocked(client)) return false;
            int step = client.hasShiftDown() ? 1 : 7;
            client.gui.hud.getChat().scrollChat(vertical > 0 ? step : -step);
            return true;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
            return false;
        }
    }

    public static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        boolean reset = open;
        open = false;
        probingOrOpen = false;
        try {
            if (registry != null) registry.report(false);
            var client = Minecraft.getInstance();
            if (reset && !(client.gui.screen() instanceof ChatScreen)) client.gui.hud.getChat().resetChatScroll();
        } catch (RuntimeException | LinkageError | AssertionError cleanup) {
            if (cleanup != error) error.addSuppressed(cleanup);
        }
        LoggerFactory.getLogger(ChatPeekHook.class).warn("Chat peek unavailable this session", error);
    }
}
