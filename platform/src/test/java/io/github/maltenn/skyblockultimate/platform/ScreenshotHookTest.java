package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.render.ScreenshotQueue;
import io.github.maltenn.skyblockultimate.core.render.ScreenshotRegistry;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class ScreenshotHookTest {
    private static final Path FILE = Path.of("a picture.png").toAbsolutePath();

    private static Component success() {
        return Component.translatable("screenshot.success",
                Component.literal("picture").withStyle(style -> style.withClickEvent(new ClickEvent.OpenFile(FILE))));
    }

    @Test void preservesLinkAndAddsOneResult() throws InterruptedException {
        for (boolean ok : new boolean[] {true, false}) {
            var lines = new LinkedBlockingQueue<Component>();
            var received = new LinkedBlockingQueue<Path>();
            try (var queue = new ScreenshotQueue(file -> {
                received.add(file);
                if (!ok) throw new IOException();
                return true;
            })) {
                var message = success();
                ScreenshotHook.capture(queue, lines::add).accept(message);
                var line = lines.poll(3, TimeUnit.SECONDS);
                assertNotNull(line);
                assertEquals(FILE, received.remove());
                assertTrue(received.isEmpty());
                assertEquals(FILE, ScreenshotHook.savedFile(line));
                var view = line.getSiblings().getLast();
                assertEquals(new net.minecraft.network.chat.ClickEvent.RunCommand(PicturesCommand.LAST), view.getStyle().getClickEvent());
                var label = (TranslatableContents) line.getSiblings().get(line.getSiblings().size() - 3).getContents();
                assertEquals(ok ? "sbu.screenshot.copied" : "sbu.screenshot.failed", label.getKey());
                assertTrue(message.getSiblings().isEmpty());
                assertTrue(lines.isEmpty());
            }
        }
    }

    @Test void unsupportedOrDisabledLeavesVanillaConsumerAlone() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var service = new ScreenshotRegistry(thread);
        java.util.function.Consumer<Component> vanilla = message -> fail();
        try {
            ScreenshotHook.install(service, null);
            var request = service.copyOnSave();
            assertSame(vanilla, ScreenshotHook.wrap(vanilla));
            assertFalse(service.available());
            request.close();
            request.close();
            ScreenshotHook.install(service, file -> fail());
            assertSame(vanilla, ScreenshotHook.wrap(vanilla));
            assertTrue(service.available());
        } finally {
            ScreenshotHook.close();
        }
    }

    @Test void failedSaveOrMissingLinkPassesThrough() {
        var lines = new LinkedBlockingQueue<Component>();
        try (var queue = new ScreenshotQueue(file -> fail())) {
            for (var message : java.util.List.of(Component.translatable("screenshot.failed"),
                    Component.translatable("screenshot.success", "picture"), Component.literal("screenshot.success"))) {
                ScreenshotHook.capture(queue, lines::add).accept(message);
                assertSame(message, lines.remove());
            }
        }
    }
}
