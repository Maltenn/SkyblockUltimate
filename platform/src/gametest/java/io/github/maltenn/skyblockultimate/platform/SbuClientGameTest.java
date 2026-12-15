package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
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
                    HudWidget.builder("gametest.sample").name("Items")
                            .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                                    Anchor.TOP_RIGHT, Anchor.BOTTOM_RIGHT, 0, -4, 1f))
                            .content(values -> Ui.card(Ui.header("ASPECT_OF_THE_END", "Items", Ui.value("2")),
                                    List.of(Element.row(4,
                                    new Element.ItemIcon("diamond_sword", 16),
                                    new Element.ItemIcon("ASPECT_OF_THE_END", 16),
                                    Ui.flat(Span.of("Rounded ", ThemeTokens.HUD_LABEL), Span.of("corners"))))))
                            .build()));
            List<Subscription> showcase = context.computeOnClient(client -> showcase(mod));
            context.waitTicks(5);
            long framesBefore = mod.hud().frames();
            context.waitTicks(10);
            check("HUD draws in the world", mod.hud().frames() > framesBefore);
            report.add("item list: " + mod.items().status());
            check("SkyBlock item read from a stack's custom data",
                    context.computeOnClient(client -> SelfTest.readsSkyblockItem(mod)));
            context.takeScreenshot("sbu-gametest-hud");
            context.waitTicks(10);
            context.takeScreenshot("sbu-gametest-design");
            appearanceChoices(context, mod);
            roundTwo(context, mod);

            // World shapes (waypoint beam, box and label) a few blocks in front of the player.
            WorldShapeRenderer.drawAnywhere = true;
            long shapeFramesBefore = WorldShapeRenderer.frames();
            WorldShapes.Handle shapes = context.computeOnClient(client -> {
                var p = client.player.position();
                Waypoint w = new Waypoint("Test", (int) Math.floor(p.x) + 3, (int) Math.floor(p.y), (int) Math.floor(p.z) + 3,
                        0xFF55FFFF);
                return mod.services().worldShapes().add(List.of(
                        new Shape.Outline(Box.block(w.x(), w.y(), w.z()), w.argb(), true, true),
                        new Shape.Beam(w.center(), w.argb()),
                        new Shape.Label(w.center().add(0, 1.5, 0), w.name(), w.argb(), true, true)));
            });
            context.waitTicks(10);
            check("world shapes draw", WorldShapeRenderer.frames() > shapeFramesBefore);
            check("world shapes never failed", WorldShapeRenderer.failures() == 0);
            context.takeScreenshot("sbu-gametest-world-shapes");
            context.computeOnClient(client -> {
                shapes.close();
                return null;
            });
            WorldShapeRenderer.drawAnywhere = false;

            context.setScreen(() -> new HudEditorScreen(mod.hud()));
            context.waitTicks(10);
            boolean editorOpen = context.computeOnClient(client -> client.gui.screen() instanceof HudEditorScreen);
            check("HUD editor opens in a world", editorOpen);
            hudEditor(context, mod);
            context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                    mod.hud().kernel(), mod.hud(), ""));
            context.waitTicks(10);
            context.takeScreenshot("sbu-gametest-settings");
            clickFirstToggle(context);
            context.setScreen(() -> null);
            context.waitTicks(5);
            context.computeOnClient(client -> {
                widget.close();
                showcase.forEach(Subscription::close);
                for (String id : List.of("gametest.sample", "gametest.clock", "gametest.events", "gametest.skill",
                        "gametest.garden")) {
                    mod.hud().layout().put(null, Id.of(id), null);
                }
                return null;
            });
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /**
     * Realistic cards built only from the design system's components (docs/design-system.md), so
     * the screenshots show what players will see.
     */
    private static List<Subscription> showcase(SkyblockUltimateClient mod) {
        var hud = mod.hud().runtime();
        Id garden = Id.of("gametest.garden");
        Id events = Id.of("gametest.events");
        // design-language.md 9.11 and its hud mock: untitled cards whose rows name themselves, one
        // titled skill card with a meter, values in Medium, one warning; two stacks 8 from the edges.
        Id clock = Id.of("gametest.clock");
        Id skill = Id.of("gametest.skill");
        return List.of(
                hud.add(HudWidget.builder(clock.value()).name("Clock")
                        .placement(Placement.screen(Anchor.TOP_LEFT, 8, 8))
                        .content(v -> Ui.card(Ui.row("Spring 12th", "8:40 am")))
                        .build()),
                hud.add(HudWidget.builder(events.value()).name("Events")
                        .placement(Placement.below(clock, 4))
                        .content(v -> Ui.card(
                                Ui.row("Jacob's contest", "4m 12s"),
                                Ui.row("Star cult", "! 25s", Tone.WARNING)))
                        .build()),
                hud.add(HudWidget.builder(skill.value()).name("Skill")
                        .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                                Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 6, 1f))
                        .content(v -> Ui.card(Ui.header("Farming 42", Ui.value("61%")),
                                List.of(Ui.row("XP/h", "412k"), Ui.meter(0.61f))))
                        .build()),
                hud.add(HudWidget.builder(garden.value()).name("Garden")
                        .placement(Placement.below(skill, 4))
                        .content(v -> Ui.card(
                                Ui.row("Pests", "2"),
                                Ui.row("Next visitor", "3m 05s"),
                                Ui.row("Copper", Span.of("+1.2k", ThemeTokens.SUCCESS))))
                        .build()));
    }

    /**
     * The Appearance choices (design-language.md 2.3 and 2.5): each accent, the lowest card
     * opacity, Text only and the vanilla theme, applied live, with a screenshot of each. Then the
     * Appearance page of the settings screen, where a real click on the Accent choice must change
     * the HUD's accent at once.
     */
    private void appearanceChoices(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        context.computeOnClient(client -> {
            // Start from the defaults: an earlier run's clicks may have saved other values.
            settings.reset(Appearance.THEME);
            settings.reset(Appearance.CARD_OPACITY);
            settings.reset(Appearance.TEXT_ONLY);
            return null;
        });
        for (Themes.Accent accent : Themes.ACCENTS) {
            context.computeOnClient(client -> {
                settings.set(Appearance.ACCENT, accent.name());
                return null;
            });
            context.waitTicks(3);
            int shown = context.computeOnClient(client -> mod.hud().runtime().theme().color(ThemeTokens.ACCENT));
            check("accent " + accent.name() + " applies live", shown == accent.accent());
            context.takeScreenshot("sbu-gametest-accent-" + accent.name());
        }
        context.computeOnClient(client -> {
            settings.reset(Appearance.ACCENT);
            settings.set(Appearance.CARD_OPACITY, 80L);
            return null;
        });
        context.waitTicks(3);
        int floor = context.computeOnClient(client -> mod.hud().runtime().theme().color(ThemeTokens.HUD_BACKGROUND) >>> 24);
        check("card opacity 80 % applies live", floor == Math.round(80 * 255 / 100.0));
        context.takeScreenshot("sbu-gametest-opacity-80");
        context.computeOnClient(client -> {
            settings.reset(Appearance.CARD_OPACITY);
            settings.set(Appearance.TEXT_ONLY, true);
            return null;
        });
        context.waitTicks(3);
        int none = context.computeOnClient(client -> mod.hud().runtime().theme().color(ThemeTokens.HUD_BACKGROUND) >>> 24);
        check("Text only drops the card", none == 0);
        context.takeScreenshot("sbu-gametest-text-only");
        context.computeOnClient(client -> {
            settings.reset(Appearance.TEXT_ONLY);
            settings.set(Appearance.THEME, "vanilla");
            return null;
        });
        context.waitTicks(3);
        context.takeScreenshot("sbu-gametest-theme-vanilla");
        context.computeOnClient(client -> {
            settings.reset(Appearance.THEME);
            return null;
        });
        context.waitTicks(3);
        check("Appearance defaults give the modern theme",
                context.computeOnClient(client -> mod.hud().runtime().theme() == Themes.MODERN));

        // The Appearance page: a real click on the Accent value moves to the next accent, live.
        context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                mod.hud().kernel(), mod.hud(), "accent"));
        context.waitTicks(10);
        context.takeScreenshot("sbu-gametest-settings-appearance");
        clickCenter(context, io.github.maltenn.skyblockultimate.core.ui.widget.Choice.class, 0.9f);
        int clicked = context.computeOnClient(client -> mod.hud().runtime().theme().color(ThemeTokens.ACCENT));
        check("clicking the Accent choice changes the HUD accent live", clicked == Themes.ACCENTS.get(1).accent());
        context.takeScreenshot("sbu-gametest-settings-accent-clicked");
        context.computeOnClient(client -> {
            settings.reset(Appearance.ACCENT);
            return null;
        });
        context.setScreen(() -> null);
        context.waitTicks(5);
    }

    /**
     * The round 2 foundation (design-language.md 3.2, 4.5 and 7.1): Inter loads and is the text
     * path; the ambient clock moves and stops with Ambient motion off and with Reduce motion; the
     * HUD and the settings sheet at GUI scale 2 and 3 (lit surfaces, grain, shadows, Inter); the
     * Game font fallback; and a real click on the Font choice switching the text path live.
     */
    private void roundTwo(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        context.computeOnClient(client -> {
            settings.reset(Appearance.FONT);
            settings.reset(Appearance.AMBIENT_MOTION);
            settings.reset(Appearance.REDUCE_MOTION);
            return null;
        });
        context.waitTicks(3);
        check("Inter is the UI text path", context.computeOnClient(client -> UiFonts.smooth()));
        report.add("text path: " + context.computeOnClient(client -> UiFonts.status()));
        report.add("font probe: " + context.computeOnClient(client -> UiFonts.probe()));
        float first = context.computeOnClient(client -> mod.hud().ambient().drift());
        context.waitTicks(20);
        float later = context.computeOnClient(client -> mod.hud().ambient().drift());
        report.add("ambient drift " + first + " -> " + later);
        check("the ambient clock moves", first != later);
        context.computeOnClient(client -> {
            settings.set(Appearance.AMBIENT_MOTION, false);
            return null;
        });
        context.waitTicks(3);
        check("Ambient motion off stops the loops", context.computeOnClient(client -> mod.hud().ambient().drift()) == 0);
        context.computeOnClient(client -> {
            settings.reset(Appearance.AMBIENT_MOTION);
            settings.set(Appearance.REDUCE_MOTION, true);
            return null;
        });
        context.waitTicks(3);
        check("Reduce motion stops the loops", context.computeOnClient(client -> mod.hud().ambient().drift()) == 0);
        context.computeOnClient(client -> {
            settings.reset(Appearance.REDUCE_MOTION);
            return null;
        });

        int before = context.computeOnClient(client -> client.options.guiScale().get());
        for (int scale : new int[] {2, 3}) {
            context.runOnClient(client -> {
                client.options.guiScale().set(scale);
                client.resizeGui();
                if (client.getWindow().getGuiScale() != scale) {
                    client.getWindow().setGuiScale(scale); // above the window's normal maximum
                }
            });
            context.waitTicks(5);
            int actual = context.computeOnClient(client -> client.getWindow().getGuiScale());
            context.takeScreenshot("sbu-gametest-round2-hud-scale" + actual);
            context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                    mod.hud().kernel(), mod.hud(), "appearance"));
            context.waitTicks(10);
            context.takeScreenshot("sbu-gametest-round2-settings-scale" + actual);
            context.setScreen(() -> null);
            context.waitTicks(3);
        }
        context.runOnClient(client -> {
            client.options.guiScale().set(before);
            client.resizeGui();
        });
        context.waitTicks(5);

        // The Font choice on the settings screen: a real click switches to the game font, live.
        context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                mod.hud().kernel(), mod.hud(), "font"));
        context.waitTicks(10);
        clickCenter(context, io.github.maltenn.skyblockultimate.core.ui.widget.Choice.class, 0.9f);
        context.waitTicks(3);
        check("clicking the Font choice switches to the game font",
                context.computeOnClient(client -> "game".equals(settings.get(Appearance.FONT)) && !UiFonts.smooth()));
        context.takeScreenshot("sbu-gametest-round2-settings-game-font");
        context.setScreen(() -> null);
        context.waitTicks(5);
        context.takeScreenshot("sbu-gametest-round2-hud-game-font");
        context.computeOnClient(client -> {
            settings.reset(Appearance.FONT);
            return null;
        });
        context.waitTicks(3);
        check("Smooth font is back after reset", context.computeOnClient(client -> UiFonts.smooth()));
    }

    /**
     * The HUD editor (design-language.md 9.13) through the real mouse: a click selects the skill
     * card (selection ring, handles, selection bar), a drag moves it (coordinates in the strip,
     * snap guides, drag shadow) and the drop commits one undo step; the selection bar's + scales
     * it; Widgets opens the list. Screenshots of each state.
     */
    private void hudEditor(ClientGameTestContext context, SkyblockUltimateClient mod) {
        Id skill = Id.of("gametest.skill");
        double[] center = editorPoint(context, skill, 0.5f, 0.5f);
        check("editor shows the skill card", center != null);
        if (center == null) {
            return;
        }
        context.getInput().setCursorPos(center[0], center[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(0);
        context.waitTicks(3);
        check("a click selects the card",
                context.computeOnClient(client -> editorScreen(client) != null
                        && editorScreen(client).editor().selection().equals(java.util.Set.of(skill))));
        context.getInput().setCursorPos(center[0], center[1] - 200); // pointer off the card for the screenshot
        context.waitTicks(3);
        context.takeScreenshot("sbu-gametest-editor");

        // A real drag: hold, move in steps towards the screen centre, screenshot mid-drag, drop.
        double[] start = editorPoint(context, skill, 0, 0);
        double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        double screenCenter = context.computeOnClient(client -> client.getWindow().getGuiScaledWidth() / 2.0) * scale;
        context.getInput().setCursorPos(center[0], center[1]);
        context.waitTicks(1);
        context.getInput().holdMouse(0);
        context.waitTicks(1);
        double[] grabbed = editorPoint(context, skill, 0.5f, 0.5f);
        double dx = screenCenter - grabbed[0];
        for (int step = 1; step <= 8; step++) {
            context.getInput().setCursorPos(center[0] + dx * step / 8, center[1] + 8 * scale * step / 8);
            context.waitTicks(1);
        }
        context.waitTicks(2);
        check("dragging shows in the editor", context.computeOnClient(client -> editorScreen(client) != null
                && editorScreen(client).editor().dragging()));
        context.takeScreenshot("sbu-gametest-editor-drag");
        context.getInput().releaseMouse(0);
        context.waitTicks(3);
        double[] end = editorPoint(context, skill, 0, 0);
        report.add("drag moved the skill card from " + start[0] + "," + start[1] + " to " + end[0] + "," + end[1]
                + " (window px)");
        check("a real mouse drag moves the card", Math.abs(end[0] - start[0]) > 20 * scale);
        check("the drop is one undo step", context.computeOnClient(client -> editorScreen(client) != null
                && editorScreen(client).editor().history().canUndo()));
        context.getInput().setCursorPos(10, 10);
        context.waitTicks(3);
        context.takeScreenshot("sbu-gametest-editor-dropped");

        // The selection bar's + scales the card, through the real mouse.
        double[] plus = chromeButton(context, io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.SCALE_UP);
        check("the selection bar shows after the drop", plus != null);
        if (plus != null) {
            context.getInput().setCursorPos(plus[0], plus[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            float scaled = context.computeOnClient(client -> mod.hud().layout().effective(skill, null)
                    .map(e -> e.placement().scale()).orElse(1f));
            check("clicking + on the selection bar scales the card (" + scaled + ")", scaled > 1.05f);
            context.takeScreenshot("sbu-gametest-editor-scaled");
        }

        // Widgets opens the list at the left; Escape closes it.
        double[] widgets = chromeButton(context, io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.WIDGETS);
        check("the strip has Widgets", widgets != null);
        if (widgets != null) {
            context.getInput().setCursorPos(widgets[0], widgets[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            check("clicking Widgets opens the list", context.computeOnClient(client -> editorScreen(client) != null
                    && editorScreen(client).chrome().widgetListOpen()));
            context.takeScreenshot("sbu-gametest-editor-widgets");
            // The wheel over the list scrolls the list; it never rescales the selected card.
            float before = context.computeOnClient(client -> mod.hud().layout().effective(skill, null)
                    .map(e -> e.placement().scale()).orElse(1f));
            double[] row = context.computeOnClient(client -> {
                HudEditorScreen s = editorScreen(client);
                if (s == null) {
                    return null;
                }
                double sc = client.getWindow().getGuiScale();
                return s.chrome().buttons().stream()
                        .filter(b -> b.action() == io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.WIDGET)
                        .findFirst().map(b -> new double[] {b.rect().centerX() * sc, b.rect().centerY() * sc}).orElse(null);
            });
            check("the widget list has rows", row != null);
            if (row != null) {
                context.getInput().setCursorPos(row[0], row[1]);
                context.waitTicks(2);
                context.getInput().scroll(-1);
                context.waitTicks(3);
                float after = context.computeOnClient(client -> mod.hud().layout().effective(skill, null)
                        .map(e -> e.placement().scale()).orElse(1f));
                check("the wheel over the widget list leaves the card's scale alone (" + after + ")", after == before);
            }
            context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            check("Escape closes the list first", context.computeOnClient(client -> editorScreen(client) != null
                    && !editorScreen(client).chrome().widgetListOpen()));
        }
    }

    private static HudEditorScreen editorScreen(net.minecraft.client.Minecraft client) {
        return client.gui.screen() instanceof HudEditorScreen s ? s : null;
    }

    /** A point inside a card on the editor canvas, in window pixels, or null. */
    private static double[] editorPoint(ClientGameTestContext context, Id widget, float fx, float fy) {
        return context.computeOnClient(client -> {
            HudEditorScreen s = editorScreen(client);
            if (s == null) {
                return null;
            }
            var editor = s.editor();
            Rect r = editor.rects().get(widget);
            if (r == null) {
                return null;
            }
            r = io.github.maltenn.skyblockultimate.core.hud.PlacementResolver.clamp(r, editor.screen());
            float view = editor.viewScale() * editor.space().factor();
            double scale = client.getWindow().getGuiScale();
            return new double[] {(editor.viewOffsetX() + (r.x() + r.width() * fx) * view) * scale,
                    (editor.viewOffsetY() + (r.y() + r.height() * fy) * view) * scale};
        });
    }

    /** The centre of an editor control as last drawn, in window pixels, or null. */
    private static double[] chromeButton(ClientGameTestContext context,
                                         io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action action) {
        return context.computeOnClient(client -> {
            HudEditorScreen s = editorScreen(client);
            if (s == null) {
                return null;
            }
            double scale = client.getWindow().getGuiScale();
            for (var b : s.chrome().buttons()) {
                if (b.action() == action && b.enabled()) {
                    return new double[] {b.rect().centerX() * scale, b.rect().centerY() * scale};
                }
            }
            return null;
        });
    }

    /** Clicks the first switch on the settings screen with the real mouse path and checks it flipped. */
    private void clickFirstToggle(ClientGameTestContext context) {
        float[] target = context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen s)) {
                return null;
            }
            for (var c : s.root().focusOrder()) {
                if (c instanceof io.github.maltenn.skyblockultimate.core.ui.widget.Toggle t) {
                    Rect b = t.bounds();
                    double scale = client.getWindow().getGuiScale();
                    return new float[] {(float) ((b.x() + 5) * scale), (float) ((b.y() + b.height() / 2) * scale),
                            t.isOn() ? 1 : 0, b.x(), b.y()};
                }
            }
            return null;
        });
        check("settings screen has a switch", target != null);
        if (target == null) {
            return;
        }
        report.add("click at window " + target[0] + "," + target[1] + " (gui " + target[3] + "," + target[4] + ")");
        context.getInput().setCursorPos(target[0], target[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(0);
        context.waitTicks(5);
        boolean after = context.computeOnClient(client -> {
            if (client.gui.screen() instanceof io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen s) {
                for (var c : s.root().focusOrder()) {
                    if (c instanceof io.github.maltenn.skyblockultimate.core.ui.widget.Toggle t) {
                        return t.isOn();
                    }
                }
            }
            return target[2] == 1;
        });
        check("clicking a settings switch flips it", after != (target[2] == 1));
        context.takeScreenshot("sbu-gametest-settings-clicked");

        // A choice: clicking moves to the next value.
        String before = context.computeOnClient(client -> firstOf(client, io.github.maltenn.skyblockultimate.core.ui.widget.Choice.class) instanceof io.github.maltenn.skyblockultimate.core.ui.widget.Choice c ? c.value() : null);
        clickCenter(context, io.github.maltenn.skyblockultimate.core.ui.widget.Choice.class, 0.9f);
        String afterChoice = context.computeOnClient(client -> firstOf(client, io.github.maltenn.skyblockultimate.core.ui.widget.Choice.class) instanceof io.github.maltenn.skyblockultimate.core.ui.widget.Choice c ? c.value() : null);
        check("clicking a settings choice changes it (" + before + " -> " + afterChoice + ")", before != null && !before.equals(afterChoice));

        // A slider: clicking near its left end sets a low value (the first slider is Card opacity,
        // 80 to 100, default 92).
        double sliderBefore = context.computeOnClient(client -> firstOf(client, io.github.maltenn.skyblockultimate.core.ui.widget.Slider.class) instanceof io.github.maltenn.skyblockultimate.core.ui.widget.Slider s ? Double.valueOf(s.value()) : Double.valueOf(-1));
        clickCenter(context, io.github.maltenn.skyblockultimate.core.ui.widget.Slider.class, 0.05f);
        double sliderValue = context.computeOnClient(client -> firstOf(client, io.github.maltenn.skyblockultimate.core.ui.widget.Slider.class) instanceof io.github.maltenn.skyblockultimate.core.ui.widget.Slider s ? Double.valueOf(s.value()) : Double.valueOf(-1));
        report.add("slider " + sliderBefore + " -> " + sliderValue + " after a click near its left end");
        check("clicking a settings slider sets it", sliderValue >= 0 && sliderValue < sliderBefore && sliderValue <= 85);

        // The wheel: one notch down scrolls a few rows down, one up comes back.
        context.getInput().setCursorPos(target[0], target[1] + 40);
        context.getInput().scroll(-1);
        context.waitTicks(2);
        float scrolled = context.computeOnClient(client -> list(client) == null ? Float.valueOf(-1) : Float.valueOf(list(client).scroll()));
        context.getInput().scroll(1);
        context.waitTicks(2);
        float back = context.computeOnClient(client -> list(client) == null ? Float.valueOf(-1) : Float.valueOf(list(client).scroll()));
        report.add("scroll down " + scrolled + ", back " + back);
        check("mouse wheel scrolls the settings list a few rows", scrolled > 0 && scrolled <= 64 && back == 0);
    }

    private static io.github.maltenn.skyblockultimate.core.ui.widget.Component firstOf(net.minecraft.client.Minecraft client,
            Class<?> type) {
        if (client.gui.screen() instanceof io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen s) {
            for (var c : s.root().focusOrder()) {
                if (type.isInstance(c)) {
                    return c;
                }
            }
        }
        return null;
    }

    private static io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList list(net.minecraft.client.Minecraft client) {
        var c = firstOf(client, io.github.maltenn.skyblockultimate.core.ui.widget.Toggle.class);
        while (c != null && !(c instanceof io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList)) {
            c = c.parent();
        }
        return (io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList) c;
    }

    /** Clicks the first component of a type at a fraction of its width, through the real mouse. */
    private void clickCenter(ClientGameTestContext context, Class<?> type, float across) {
        double[] at = context.computeOnClient(client -> {
            var c = firstOf(client, type);
            if (c == null) {
                return null;
            }
            Rect b = c.bounds();
            double scale = client.getWindow().getGuiScale();
            return new double[] {(b.x() + b.width() * across) * scale, (b.y() + b.height() / 2) * scale};
        });
        if (at == null) {
            check("settings screen has a " + type.getSimpleName(), false);
            return;
        }
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(0);
        context.waitTicks(3);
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
