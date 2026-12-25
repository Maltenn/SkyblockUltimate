package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.render.ScreenshotQueue;
import io.github.maltenn.skyblockultimate.core.render.ScreenshotRegistry;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

public final class ScreenshotHook {
    private static boolean fired;
    private static ScreenshotRegistry registry;
    private static ScreenshotQueue queue;
    private static volatile boolean failed;

    private ScreenshotHook() {}

    static void install(ScreenshotRegistry service) {
        try {
            install(service, ImageClipboard.detect());
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
            service.report(false);
        }
    }

    static void install(ScreenshotRegistry service, ScreenshotQueue.Sink sink) {
        close();
        registry = service;
        failed = false;
        if (sink != null) queue = new ScreenshotQueue(file -> {
            try {
                return sink.copy(file);
            } catch (SecurityException | LinkageError error) {
                disable();
                throw error;
            }
        });
        registry.report(available());
    }

    static void close() {
        if (queue != null) queue.close();
        queue = null;
        if (registry != null) registry.report(false);
    }

    static boolean available() {
        return queue != null && !failed && fired;
    }

    private static void disable() {
        failed = true;
        Minecraft client = Minecraft.getInstance();
        if (client != null) client.execute(() -> {
            if (failed && registry != null) registry.report(false);
        });
    }

    public static Consumer<Component> wrap(Consumer<Component> vanilla) {
        try {
            // A marker interface can survive a missed optional injection. Prove the call site itself.
            fired = true;
            if (registry != null) registry.report(available());
            if (available() && registry.requested()) return capture(queue, vanilla);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
            if (registry != null) registry.report(false);
        }
        return vanilla;
    }

    // Vanilla's consumer schedules showDebugChat on the client thread. Call it exactly once.
    static Consumer<Component> capture(ScreenshotQueue copies, Consumer<Component> vanilla) {
        long ticket = copies.begin();
        return message -> {
            Path file;
            try {
                file = savedFile(message);
                if (file != null) {
                    copies.saved(ticket, file).thenAccept(ok -> vanilla.accept(withResult(message, ok)));
                    return;
                }
            } catch (RuntimeException | LinkageError | AssertionError error) {
                disable();
            }
            vanilla.accept(message);
        };
    }

    private static Component withResult(Component message, boolean ok) {
        try {
            return message.copy().append(" ").append(Component.translatable(
                    ok ? "sbu.screenshot.copied" : "sbu.screenshot.failed"))
                    .append(" ").append(Component.translatable("sbu.screenshot.view").withStyle(style -> style.withUnderlined(true)
                            .withClickEvent(new ClickEvent.RunCommand(PicturesCommand.LAST))));
        } catch (RuntimeException | LinkageError | AssertionError error) {
            disable();
            return message;
        }
    }

    static Path savedFile(Component message) {
        if (message.getContents() instanceof TranslatableContents text && text.getKey().equals("screenshot.success")) {
            for (Object argument : text.getArgs()) {
                if (argument instanceof Component link && link.getStyle().getClickEvent() instanceof ClickEvent.OpenFile open) {
                    return open.file().toPath();
                }
            }
        }
        return null;
    }
}
