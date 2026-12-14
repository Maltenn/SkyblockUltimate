package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development smoke test: {@code gradlew :platform:runClient -PsbuSelfTest} starts the game,
 * checks after a few seconds that the mod came up, writes {@code sbu-selftest.txt} into the run
 * folder and quits. It needs no account and joins no server.
 */
final class SelfTest {
    private static final Logger LOG = LoggerFactory.getLogger(SkyblockUltimateClient.MOD_ID);
    private static final int START_AFTER_TICKS = 100;

    private SelfTest() {
    }

    static void registerIfRequested(SkyblockUltimateClient mod) {
        if (!Boolean.getBoolean("sbu.selftest")) {
            return;
        }
        // A fresh run folder may open an onboarding screen before the title screen, so run once
        // the game has ticked for a few seconds, whatever screen is showing.
        boolean[] done = {false};
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!done[0] && mod.ticks() >= START_AFTER_TICKS) {
                done[0] = true;
                run(mod, client);
            }
        });
    }

    private static void run(SkyblockUltimateClient mod, Minecraft client) {
        List<String> failures = new ArrayList<>();
        List<String> report = new ArrayList<>();
        check(failures, report, "kernel started", mod.kernel() != null);
        check(failures, report, "running on the client thread", mod.kernel().clientThread().isCurrent());
        check(failures, report, "client ticks reached the mod", mod.ticks() > 0);
        check(failures, report, "packet hooks applied", mod.captureHooksApplied());
        check(failures, report, "no hook reported missing", CaptureHooks.watches().stream()
                .noneMatch(watch -> watch.status() == HookWatch.Status.MISSING));
        mod.settingsFile().flush();
        check(failures, report, "settings flush leaves nothing unsaved", !mod.settingsFile().hasUnsavedChanges());
        check(failures, report, "Hypixel Mod API mod present", FabricLoader.getInstance().isModLoaded("hypixel-mod-api"));

        GameText text = GameTexts.of(Component.literal("Purse: ").append(
                Component.literal("1,234").withStyle(net.minecraft.ChatFormatting.GOLD)));
        check(failures, report, "text conversion keeps plain text", text.plain().equals("Purse: 1,234"));
        check(failures, report, "text conversion keeps colours", text.formatted().equals("Purse: §r§61,234"));

        // The fact path from capture to session, on the real client thread.
        mod.queue().offer(new Facts.HypixelHello("PRODUCTION"));
        mod.queue().offer(new Facts.Location("selftest", "SKYBLOCK", null, "hub", "Hub"));
        mod.queue().drain(fact -> mod.session().accept(fact));
        check(failures, report, "facts reach the game session",
                mod.session().context().island().filter("hub"::equals).isPresent());
        mod.session().accept(new Facts.Connection(false));

        report.add(failures.isEmpty() ? "RESULT: PASS" : "RESULT: FAIL " + failures);
        Path file = FabricLoader.getInstance().getGameDir().resolve("sbu-selftest.txt");
        try {
            Files.write(file, report, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.error("Could not write the self-test report", e);
        }
        LOG.info("Skyblock Ultimate self-test: {}", String.join(" | ", report));
        client.stop();
    }

    private static void check(List<String> failures, List<String> report, String what, boolean ok) {
        report.add((ok ? "ok   " : "FAIL ") + what);
        if (!ok) {
            failures.add(what);
        }
    }
}
