package io.github.maltenn.skyblockultimate.platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;

/**
 * A picture of the last frame the game drew. {@code takeScreenshot} draws its frame inside the game tick, where our
 * marks in the world go to the tick's collector and never reach the picture: use this one wherever marks matter.
 * Wait a few ticks after a change, so that a frame has shown it.
 */
final class DrawnFrame {
    private DrawnFrame() {
    }

    static void save(ClientGameTestContext context, Path file) {
        try {
            Files.createDirectories(file.getParent());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        var written = new CompletableFuture<Void>();
        context.runOnClient(c -> Screenshot.takeScreenshot(c.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(file);
                written.complete(null);
            } catch (IOException | RuntimeException e) {
                written.completeExceptionally(e);
            }
        }));
        context.waitFor(c -> written.isDone());
        written.join();
    }
}
