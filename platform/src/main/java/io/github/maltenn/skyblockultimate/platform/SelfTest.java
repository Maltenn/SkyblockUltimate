package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.core.hud.LayoutCodec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development smoke test: {@code gradlew :platform:runClient -PsbuSelfTest} starts the game,
 * checks after a few seconds that the mod came up, opens the HUD editor with a sample widget and
 * saves a screenshot of it ({@code screenshots/sbu-hud-editor.png}), checks that closing the editor
 * saves the layout, writes {@code sbu-selftest.txt} into the run folder and quits. It needs no
 * account and joins no server.
 */
final class SelfTest {
    private static final Logger LOG = LoggerFactory.getLogger(SkyblockUltimateClient.MOD_ID);
    private static final int START_AFTER_TICKS = 100;
    private static final String SCREENSHOT = "sbu-hud-editor.png";

    static void registerIfRequested(SkyblockUltimateClient mod) {
        if (!Boolean.getBoolean("sbu.selftest")) {
            return;
        }
        // A fresh run folder may open an onboarding screen before the title screen, so start once
        // the game has ticked for a few seconds, whatever screen is showing. The HUD part then
        // opens the editor, waits for it to draw, takes a screenshot, closes it and checks the save.
        SelfTest test = new SelfTest(mod);
        ClientTickEvents.END_CLIENT_TICK.register(test::tick);
    }

    private final SkyblockUltimateClient mod;
    private final List<String> failures = new ArrayList<>();
    private final List<String> report = new ArrayList<>();
    private int step;
    private long stepTick;
    private HudEditorScreen editorScreen;
    private Path screenshot;
    private Subscription sample;

    private SelfTest(SkyblockUltimateClient mod) {
        this.mod = mod;
    }

    private void tick(Minecraft client) {
        long now = mod.ticks();
        try {
            runStep(client, now);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            // A broken step reports FAIL and the run still finishes, instead of crashing the game.
            LOG.error("Skyblock Ultimate self-test step {} threw", step, e);
            check("step " + step + " ran without an exception (" + e + ")", false);
            if (step < 3) {
                step = 3;
                stepTick = now - 20;
            } else {
                step = 4;
            }
        }
    }

    private void runStep(Minecraft client, long now) {
        switch (step) {
            case 0 -> {
                // On a slow computer the first screen comes later, and would close the editor.
                if (now >= START_AFTER_TICKS && client.gui.overlay() == null && client.gui.screen() != null) {
                    basics(client);
                    openEditor(client);
                    next(now);
                }
            }
            case 1 -> {
                if (now - stepTick >= 40) {
                    takeScreenshot(client);
                    next(now);
                }
            }
            case 2 -> {
                if (now - stepTick >= 40) {
                    closeEditor(client);
                    next(now);
                }
            }
            case 3 -> {
                if (now - stepTick >= 20) {
                    finish(client);
                    next(now);
                }
            }
            default -> {
            }
        }
    }

    private void next(long now) {
        step++;
        stepTick = now;
    }

    private void basics(Minecraft client) {
        check("kernel started", mod.kernel() != null);
        check("Recipe viewer: " + RecipeAccess.viewer(),
                mod.services().recipes().available() == !RecipeAccess.viewer().equals("none"));
        check("running on the client thread", mod.kernel().clientThread().isCurrent());
        check("client ticks reached the mod", mod.ticks() > 0);
        check("packet hooks applied", mod.captureHooksApplied());
        check("no hook reported missing", CaptureHooks.watches().stream()
                .noneMatch(watch -> watch.status() == HookWatch.Status.MISSING));
        mod.settingsFile().flush();
        check("settings flush leaves nothing unsaved", !mod.settingsFile().hasUnsavedChanges());
        check("Hypixel Mod API mod present", FabricLoader.getInstance().isModLoaded("hypixel-mod-api"));

        GameText text = GameTexts.of(Component.literal("Purse: ").append(
                Component.literal("1,234").withStyle(net.minecraft.ChatFormatting.GOLD)));
        check("text conversion keeps plain text", text.plain().equals("Purse: 1,234"));
        check("text conversion keeps colours", text.formatted().equals("Purse: \u00a7r\u00a761,234"));

        // The fact path from capture to session, on the real client thread.
        mod.queue().offer(new Facts.HypixelHello("PRODUCTION"));
        mod.queue().offer(new Facts.Location("selftest", "SKYBLOCK", null, "hub", "Hub"));
        mod.queue().drain(fact -> mod.session().accept(fact));
        check("facts reach the game session",
                mod.session().context().island().filter("hub"::equals).isPresent());
        check("HUD context follows the island", Id.of("island.hub").equals(mod.hud().contextId()));
        mod.session().accept(new Facts.Connection(false));

        MinecraftTextMeasurer measurer = new MinecraftTextMeasurer();
        float plain = measurer.width("Purse", false);
        check("game font measures text", plain > 0 && measurer.lineHeight() > 0);
        // The game font has no bold in some looks.
        check("bold text never measures narrower", measurer.width("Purse", true) >= plain);
        check("Hud service registered", mod.kernel().services().get(Hud.class) == mod.hud().runtime());
        check("everyday features loaded", mod.kernel().modules().stream()
                .anyMatch(m -> m.id().value().equals("everyday")));
        check("items features loaded", mod.kernel().modules().stream()
                .anyMatch(m -> m.id().value().equals("items")));
        check("combat, fishing, world, garden, dungeon and performance features loaded", mod.kernel().modules().stream()
                .filter(m -> List.of("combat", "fishing", "world", "garden", "dungeons", "performance", "mining").contains(m.id().value())).count() == 7);
        check("mobs, world shapes and waypoints registered",
                mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.world.Mobs.class) != null
                        && mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.world.WorldShapes.class) != null
                        && mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.world.Waypoints.class) != null);
        check("command keys registered", mod.commandKeys() != null
                && CommandKeys.normalize(" /warp garden ").equals("warp garden"));
        check("prices, tooltips and slot overlays registered",
                mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.price.Prices.class) != null
                        && mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.item.Tooltips.class) != null
                        && mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.item.SlotOverlays.class) != null);
        // Reading a real ItemStack needs a loaded world in 26.4 (item components are bound then), so
        // that check lives in the world-based client game test (SbuClientGameTest).
        check("item protection hook applied", io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook.applied());
        check("render limit hooks applied (entities, particles)",
                io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.entityHookApplied()
                        && io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.particleHookApplied());
        check("name tag text", io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook.applied());
        check("alerts, trackers and triggers registered",
                mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.alert.Alerts.class) != null
                        && mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class) != null
                        && mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.trigger.Triggers.class) != null);
        var settings = mod.kernel().settings();
        settings.set(io.github.maltenn.skyblockultimate.platform.ui.Appearance.ACCENT, "blue");
        boolean accentLive = mod.hud().runtime().theme()
                .color(io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.ACCENT) == 0xFF6E8BFF;
        settings.reset(io.github.maltenn.skyblockultimate.platform.ui.Appearance.ACCENT);
        check("appearance settings change the HUD theme live", accentLive
                && mod.hud().runtime().theme().color(io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.ACCENT)
                        == io.github.maltenn.skyblockultimate.core.ui.Themes.MODERN.color(
                                io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.ACCENT));
        check("no part of the mod failed while ticking", mod.tickFailures().isEmpty());
        // None left is fine (#159): then there is nothing to list.
        var verified = mod.session().patterns().entries().stream()
                .filter(e -> e.confidence() == io.github.maltenn.skyblockultimate.domain.text.Confidence.VERIFIED)
                .map(e -> e.declared().key()).collect(java.util.stream.Collectors.toSet());
        check("recording guide lists only what is still unverified",
                mod.guide().guide().items().stream().noneMatch(item -> verified.contains(item.key())));
        check("recording guide says what to do for each of them " + mod.guide().guide().withoutHint(),
                mod.guide().guide().withoutHint().isEmpty());
        check("recording guide panel on the HUD",
                mod.hud().runtime().widgets().contains(Id.of("sbu.recording_guide")));
        check("data notices panel on the HUD",
                mod.hud().runtime().widgets().contains(Id.of("sbu.data_notices")));
    }

    private void openEditor(Minecraft client) {
        Hud hud = mod.kernel().services().get(Hud.class);
        sample = hud.add(HudWidget.builder("selftest.sample")
                .show(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS) // the self-test screenshot must show it
                .placement(Placement.screen(Anchor.TOP_RIGHT, -8, 24))
                .content(values -> values.get(SkyblockValues.PURSE)
                        // Rounded and outlined, so the screenshot shows the rounded-corner drawing.
                        .map(purse -> (Element) new Element.Box(Element.row(4,
                                new Element.ItemIcon("gold_ingot", 16),
                                Element.text(Span.of("Purse: ", ThemeTokens.TEXT_MUTED),
                                        Span.of(String.format(java.util.Locale.ROOT, "%,d", purse)))),
                                BoxStyle.HUD_PANEL.withRadius(4).withBorder(ThemeTokens.ACCENT, 1)))
                        .orElse(Element.EMPTY))
                .preview(SkyblockValues.PURSE, 1_234_567L)
                .build());
        editorScreen = new HudEditorScreen(mod.hud());
        client.gui.setScreen(editorScreen);
        editorScreen.editor().select(Id.of("selftest.sample"));
        check("editor lists the sample widget", editorScreen.editor().catalog().widgets().contains(Id.of("selftest.sample")));
        check("editor shows the translated name",
                editorScreen.editor().catalog().name(Id.of("selftest.sample")).equals("Self-test sample"));
    }

    private void takeScreenshot(Minecraft client) {
        check("editor screen is open", client.gui.screen() == editorScreen);
        check("editor drew frames", editorScreen.frames() > 0);
        File dir = client.gameDirectory;
        screenshot = dir.toPath().resolve("screenshots").resolve(SCREENSHOT);
        try {
            Files.deleteIfExists(screenshot);
        } catch (IOException e) {
            LOG.warn("Could not delete the old self-test screenshot", e);
        }
        Screenshot.grab(dir, SCREENSHOT, client.gameRenderer.mainRenderTarget(), 1, message -> LOG.info("{}", message.getString()));
    }

    private void closeEditor(Minecraft client) {
        check("screenshot of the editor written", Files.isRegularFile(screenshot) && size(screenshot) > 0);
        // Move the sample one step through the editor, so closing has something to save.
        editorScreen.editor().nudge(1, 0);
        client.gui.setScreen(null);
        sample.close();
    }

    private void finish(Minecraft client) {
        Path layout = mod.hud().file();
        boolean saved = false;
        try {
            saved = LayoutCodec.load(layout)
                    .map(loaded -> loaded.layout().at(null, Id.of("selftest.sample")).isPresent())
                    .orElse(false);
        } catch (IOException e) {
            LOG.error("Could not read the saved HUD layout", e);
        }
        check("closing the editor saves hud_layout.json", saved);
        // Leave no trace of the sample in the developer's layout.
        mod.hud().layout().put(null, Id.of("selftest.sample"), null);
        mod.hud().save();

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

    private static long size(Path file) {
        try {
            return Files.size(file);
        } catch (IOException e) {
            return 0;
        }
    }

    private void check(String what, boolean ok) {
        report.add((ok ? "ok   " : "FAIL ") + what);
        if (!ok) {
            failures.add(what);
        }
    }

    /** Reads a Guardian pet whose head carries a skin and checks that its icon knows the skin. */
    static boolean learnsPetSkin(SkyblockUltimateClient mod) {
        net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
        data.putString("id", "PET");
        data.putString("petInfo", "{\"type\":\"GUARDIAN\",\"tier\":\"LEGENDARY\",\"exp\":0}");
        String skin = mod.items().catalog().appearance("ANITA_TALISMAN").flatMap(a -> a.skin()).orElse("e30=");
        net.minecraft.world.item.ItemStack stack = io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter.build(
                new io.github.maltenn.skyblockultimate.core.item.ItemAppearance("minecraft:player_head",
                        java.util.Optional.of(skin), java.util.OptionalInt.empty(), false));
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(data));
        var bridge = mod.itemHooks().bridge();
        return bridge.read(stack).isPresent() && bridge.skins().skin("PET:GUARDIAN").filter(skin::equals).isPresent();
    }

    /** A stack built like Hypixel's: custom data with id, reforge, stars and an enchantment. */
    static boolean readsSkyblockItem(SkyblockUltimateClient mod) {
        net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
        data.putString("id", "HYPERION");
        data.putString("modifier", "heroic");
        data.putInt("upgrade_level", 5);
        net.minecraft.nbt.CompoundTag enchantments = new net.minecraft.nbt.CompoundTag();
        enchantments.putInt("ultimate_wise", 5);
        data.put("enchantments", enchantments);
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(
                net.minecraft.world.item.Items.IRON_SWORD);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(data));
        var item = mod.itemHooks().bridge().read(stack);
        return item.isPresent() && item.get().id().equals("HYPERION") && item.get().stars() == 5
                && item.get().reforge().orElse("").equals("heroic")
                && item.get().enchantments().getOrDefault("ultimate_wise", 0) == 5;
    }
}
