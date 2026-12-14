package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;

/**
 * World-based client game test: {@code gradlew :platform:runClientGameTest} creates a singleplayer
 * world, sets up a boss bar, a sidebar, effects and an action bar with commands, and checks that
 * the HUD measures them, draws a widget with rounded corners and item icons, and that the HUD
 * editor opens in the world. Screenshots go to {@code platform/build/run/clientGameTest/screenshots}
 * (Fabric's test folder), the result to {@code sbu-gametest.txt} next to them. A failed check
 * fails the run.
 */
public final class SbuClientGameTest implements FabricClientGameTest {
    private final List<String> failures = new ArrayList<>();
    private final List<String> report = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        SkyblockUltimateClient mod = mod();
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60); // let the world load and the HUD settle
            for (String command : List.of(
                    "bossbar add sbu:test \"SBU test boss\"",
                    "bossbar set sbu:test players @a",
                    "scoreboard objectives add sbu dummy \"SKYBLOCK ULTIMATE\"",
                    "scoreboard objectives setdisplay sidebar sbu",
                    "scoreboard players set Purse_1,234 sbu 3",
                    "scoreboard players set Bits_567 sbu 2",
                    "scoreboard players set www.example.test sbu 1",
                    "effect give @a minecraft:speed 300 0",
                    "effect give @a minecraft:slowness 300 0")) {
                world.getServer().runCommand(command);
            }
            context.waitTicks(10);
            world.getServer().runCommand("title @a actionbar \"Skyblock Ultimate game test\"");
            world.getServer().runCommand("title @a subtitle \"rounded corners\"");
            world.getServer().runCommand("title @a title \"SBU\"");
            context.waitTicks(10);

            VanillaLayout.State state = context.computeOnClient(client -> mod.hud().vanilla().state());
            report.add("measured: " + state);
            check("boss bar counted", state.bossBars() == 1);
            check("sidebar lines counted", state.sidebarLines() == 3);
            check("sidebar width measured", state.sidebarWidth() > 0);
            check("good and bad effects counted", state.beneficialEffects() == 1 && state.harmfulEffects() == 1);
            check("action bar measured", state.actionBarWidth() > 0);
            check("title and subtitle measured", state.titleWidth() > 0 && state.subtitleWidth() > 0);
            check("vanilla measurement never failed", mod.hud().vanilla().failures() == 0);
            Map<VanillaElement, Rect> rects = context.computeOnClient(client ->
                    mod.hud().vanilla().at(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight()));
            check("every vanilla element has a position", rects.size() == VanillaElement.values().length);
            report.add("rects: " + rects);

            Subscription widget = context.computeOnClient(client -> mod.hud().runtime().add(
                    HudWidget.builder("gametest.sample")
                            .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                                    Anchor.TOP_RIGHT, Anchor.BOTTOM_RIGHT, 0, -4, 1f))
                            .content(values -> new Element.Box(Element.row(4,
                                    new Element.ItemIcon("diamond_sword", 16),
                                    new Element.ItemIcon("ASPECT_OF_THE_END", 16),
                                    Element.text(Span.of("Rounded ", ThemeTokens.TEXT_MUTED), Span.of("corners"))),
                                    BoxStyle.HUD_PANEL.withRadius(5).withBorder(ThemeTokens.ACCENT, 1)))
                            .build()));
            context.waitTicks(5);
            long framesBefore = mod.hud().frames();
            context.waitTicks(10);
            check("HUD draws in the world", mod.hud().frames() > framesBefore);
            report.add("item list: " + mod.items().status());
            check("SkyBlock item read from a stack's custom data",
                    context.computeOnClient(client -> SelfTest.readsSkyblockItem(mod)));
            context.takeScreenshot("sbu-gametest-hud");

            context.setScreen(() -> new HudEditorScreen(mod.hud()));
            context.waitTicks(10);
            boolean editorOpen = context.computeOnClient(client -> client.gui.screen() instanceof HudEditorScreen);
            check("HUD editor opens in a world", editorOpen);
            context.computeOnClient(client -> {
                if (client.gui.screen() instanceof HudEditorScreen editor) {
                    editor.editor().select(Id.of("gametest.sample"));
                }
                return null;
            });
            context.waitTicks(5);
            context.takeScreenshot("sbu-gametest-editor");
            context.setScreen(() -> null);
            context.waitTicks(5);
            context.computeOnClient(client -> {
                widget.close();
                mod.hud().layout().put(null, Id.of("gametest.sample"), null);
                return null;
            });
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    private void check(String name, boolean ok) {
        report.add((ok ? "PASS " : "FAIL ") + name);
        if (!ok) {
            failures.add(name);
        }
    }

    private void write() {
        Path file = FabricLoader.getInstance().getGameDir().resolve("sbu-gametest.txt");
        List<String> lines = new ArrayList<>();
        lines.add(failures.isEmpty() ? "PASS" : "FAIL " + failures.size());
        lines.addAll(report);
        try {
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            report.add("could not write " + file + ": " + e);
        }
    }

    private static SkyblockUltimateClient mod() {
        return FabricLoader.getInstance().getEntrypointContainers("client", ClientModInitializer.class).stream()
                .map(EntrypointContainer::getEntrypoint)
                .filter(SkyblockUltimateClient.class::isInstance)
                .map(SkyblockUltimateClient.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Skyblock Ultimate's client entrypoint is not loaded"));
    }
}
