package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

final class ScreenshotGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.screenshots.enabled", false);

    static void run(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        var settings = mod.kernel().settings();
        var files = new ConcurrentLinkedQueue<Path>();
        var folder = context.computeOnClient(c -> c.gameDirectory.toPath().toAbsolutePath().resolve("screenshots"));
        boolean overridden = context.computeOnClient(c -> settings.isOverridden(ENABLED));
        boolean previous = context.computeOnClient(c -> settings.get(ENABLED));
        try {
            context.runOnClient(c -> {
                ScreenshotHook.install(mod.services().screenshots(), file -> {
                    if (Files.size(file) > 0) files.add(file);
                    return true;
                });
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            context.getInput().pressKey(InputConstants.KEY_F2);
            context.waitFor(c -> !files.isEmpty(), 200);
            context.waitTicks(4);
            check.accept("F2 copied one finished vanilla file", files.size() == 1
                    && pictures(folder).contains(files.element().normalize()));
            context.runOnClient(c -> {
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            var before = pictures(folder);
            context.getInput().pressKey(InputConstants.KEY_F2);
            for (int i = 0; i < 100 && pictures(folder).equals(before); i++) context.waitTicks(2);
            context.waitTicks(5);
            check.accept("F2 still saves with clipboard off", pictures(folder).size() > before.size() && files.size() == 1);
        } finally {
            context.runOnClient(c -> {
                if (overridden) settings.override(ENABLED, previous);
                else settings.clearOverride(ENABLED);
                mod.kernel().features().refresh();
                ScreenshotHook.install(mod.services().screenshots());
            });
        }
    }

    private static Set<Path> pictures(Path folder) {
        try (var paths = Files.list(folder)) {
            return paths.filter(p -> p.toString().endsWith(".png")).map(Path::normalize).collect(Collectors.toSet());
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
