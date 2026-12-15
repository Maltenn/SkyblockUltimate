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
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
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
                            .content(values -> Ui.card(Ui.header("ASPECT_OF_THE_END", "Items",
                                    Ui.chip("2", Tone.ACCENT)), List.of(Element.row(4,
                                    new Element.ItemIcon("diamond_sword", 16),
                                    new Element.ItemIcon("ASPECT_OF_THE_END", 16),
                                    Ui.flat(Span.of("Rounded ", ThemeTokens.TEXT_MUTED), Span.of("corners"))))))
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
            context.computeOnClient(client -> {
                if (client.gui.screen() instanceof HudEditorScreen editor) {
                    editor.editor().select(Id.of("gametest.sample"));
                }
                return null;
            });
            context.waitTicks(5);
            context.takeScreenshot("sbu-gametest-editor");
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
                mod.hud().layout().put(null, Id.of("gametest.sample"), null);
                return null;
            });
            gameUi(context, world);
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
        return List.of(
                hud.add(HudWidget.builder(garden.value())
                        .placement(Placement.screen(Anchor.TOP_LEFT, 6, 6))
                        .content(v -> Ui.card(Ui.header("minecraft:wheat", "Garden", Ui.chip("4 pests", Tone.WARNING)),
                                List.of(Ui.row("Copper", "12,480"),
                                        Ui.row("Visitors", "3/5"),
                                        Ui.row("Contest", "Wheat 4:12", Tone.SUCCESS),
                                        Ui.meter(0.72f))))
                        .build()),
                hud.add(HudWidget.builder(events.value())
                        .placement(Placement.below(garden, 4))
                        .content(v -> Ui.card("Events",
                                Ui.row("Dark Auction", "12:04"),
                                Ui.row("Jacob's Contest", "3:41", Tone.SUCCESS),
                                Ui.row("Spooky Festival", "2d 4h")))
                        .build()),
                hud.add(HudWidget.builder("gametest.slayer")
                        .placement(Placement.below(events, 4))
                        .content(v -> Ui.card(Ui.header("minecraft:rotten_flesh", "Revenant IV", Ui.chip("Boss", Tone.DANGER)),
                                List.of(Ui.row("Kills", Span.of("38", ThemeTokens.TEXT), Span.of("/h", ThemeTokens.TEXT_MUTED)),
                                        Ui.row("Profit", Span.of("1.2M", ThemeTokens.SUCCESS), Span.of("/h", ThemeTokens.TEXT_MUTED)),
                                        Ui.row("RNG", "41%"),
                                        Ui.meter(0.41f))))
                        .build()),
                hud.add(HudWidget.builder("gametest.skill")
                        .placement(Placement.screen(Anchor.TOP_CENTER, 0, 30))
                        .content(v -> Ui.card(Ui.header("minecraft:iron_pickaxe", "Mining 45", Ui.chip("+412k/h", Tone.ACCENT)),
                                List.of(Ui.meter(0.63f), Ui.hint("Next level in 38m"))))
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
     * Our look on the game's own UI (design-language.md 9.6 to 9.10), each through the real game
     * path: a SkyBlock-like item tooltip hovered with the real mouse in the inventory, chat lines,
     * the scoreboard, two boss bars and the action bar, and Hypixel's four-column tab list (fake
     * entries, as Hypixel sends them) while the real key is held.
     */
    private void gameUi(ClientGameTestContext context, TestSingleplayerContext world) {
        // Earlier clicks on the settings screen may have changed the theme or switched a feature off.
        context.computeOnClient(client -> {
            var settings = mod().kernel().settings();
            for (var setting : List.of(Appearance.THEME, Appearance.ACCENT, Appearance.FONT, VanillaStyle.TOOLTIPS,
                    VanillaStyle.CHAT, VanillaStyle.TAB_LIST, VanillaStyle.SCOREBOARD, VanillaStyle.BOSS_BAR,
                    VanillaStyle.ORIGINAL_COLORS)) {
                settings.reset(setting);
            }
            settings.reset(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("appearance.style.enabled", true));
            settings.reset(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("appearance.game_ui.enabled", true));
            return null;
        });
        context.waitTicks(3);
        check("game UI style is on", context.computeOnClient(client -> VanillaStyle.on(VanillaStyle.Area.TOOLTIPS)));
        String item = "give @a minecraft:diamond_sword[custom_name={text:\"Aspect of the Dragons\",color:\"gold\",italic:false},"
                + "lore=[" + String.join(",",
                        lore("§7Damage: §c+225"), lore("§7Strength: §c+100"), lore(""),
                        lore("§6Ability: Dragon Rage §e§lRIGHT CLICK"), lore("§7All Monsters in front of you"),
                        lore("§7take §a12,000 §7damage. Hit"), lore("§7monsters take large knockback."),
                        lore("§8Mana Cost: §3100"), lore(""), lore("§8This item can be reforged!"),
                        lore("§6§lLEGENDARY SWORD"),
                        tray("Lowest BIN: 1,249,000"), tray("NPC sell: 100,000"), tray("Sack: 12"),
                        tray("Craft cost: 1,180,000"))
                + "]] 1";
        for (String command : List.of(
                "clear @a",
                item,
                "scoreboard players display name Purse_1,234 sbu \"§fPurse: §61,234\"",
                "scoreboard players display name Bits_567 sbu \"§fBits: §b567\"",
                "scoreboard players display name www.example.test sbu \"§ewww.hypixel.net\"",
                "scoreboard players set date sbu 9",
                "scoreboard players display name date sbu \"§712/15/26 §8m22DG\"",
                "scoreboard players set blank1 sbu 8",
                "scoreboard players display name blank1 sbu \" \"",
                "scoreboard players set season sbu 7",
                "scoreboard players display name season sbu \" Late Winter 14th\"",
                "scoreboard players set place sbu 6",
                "scoreboard players display name place sbu \" §7⏣ §bVillage\"",
                "scoreboard players set blank2 sbu 5",
                "scoreboard players display name blank2 sbu \"  \"",
                "bossbar set sbu:test color purple",
                "bossbar set sbu:test style notched_10",
                "bossbar set sbu:test value 70",
                "bossbar add sbu:test2 \"Voidgloom Seraph IV\"",
                "bossbar set sbu:test2 color red",
                "bossbar set sbu:test2 value 40",
                "bossbar set sbu:test2 players @a",
                "tellraw @a \"§9Party §8> §b[MVP§c+§b] BlueWisp§f: ready?\"",
                "tellraw @a \"§9Party §8> §a[VIP] Mallow§f: yep!\"",
                "tellraw @a \"§eSunfinch joined the party.\"",
                "tellraw @a \"§8+5 Combat XP §7(§a12.4%§7)\"")) {
            world.getServer().runCommand(command);
        }
        world.getServer().runCommand("title @a actionbar \"§c1450/1450❤     §a612❈ Defense     §b1290/1290✎ Mana\"");
        context.waitTicks(10);
        long chatBefore = VanillaStyle.frames(VanillaStyle.Area.CHAT);
        long sidebarBefore = VanillaStyle.frames(VanillaStyle.Area.SCOREBOARD);
        long bossBefore = VanillaStyle.frames(VanillaStyle.Area.BOSS_BAR);
        context.waitTicks(5);
        check("chat draws one backing", VanillaStyle.frames(VanillaStyle.Area.CHAT) > chatBefore);
        report.add("chat backing: " + io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking.last());
        check("scoreboard draws as a card", VanillaStyle.frames(VanillaStyle.Area.SCOREBOARD) > sidebarBefore);
        check("boss bars draw in our palette", VanillaStyle.frames(VanillaStyle.Area.BOSS_BAR) > bossBefore);
        context.takeScreenshot("sbu-gametest-ui-hud");

        // The tooltip: open the inventory and put the real pointer on the sword's slot.
        context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(
                net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(5);
        double[] slot = context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof net.minecraft.client.gui.screens.Screen screen)) {
                return null;
            }
            var w = findSword(screen.children());
            if (w == null) {
                return null;
            }
            double scale = client.getWindow().getGuiScale();
            return new double[] {(w.getX() + 9) * scale, (w.getY() + 9) * scale};
        });
        check("the sword is in a slot", slot != null);
        if (slot != null) {
            long tooltipsBefore = VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS);
            context.getInput().setCursorPos(slot[0], slot[1]);
            context.waitTicks(5);
            check("hovering the slot draws our tooltip", VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS) > tooltipsBefore);
            context.takeScreenshot("sbu-gametest-ui-tooltip");
            context.getInput().holdShift();
            context.waitTicks(3);
            context.takeScreenshot("sbu-gametest-ui-tooltip-shift");
            context.getInput().releaseShift();
        }
        context.setScreen(() -> null);
        context.waitTicks(3);

        // The tab list: Hypixel's 80 entries in four columns, while the real key is held.
        List<net.minecraft.client.multiplayer.PlayerInfo> fakes = context.computeOnClient(SbuClientGameTest::addTabEntries);
        long tabBefore = VanillaStyle.frames(VanillaStyle.Area.TAB_LIST);
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(5);
        check("the tab list draws as our sheet", VanillaStyle.frames(VanillaStyle.Area.TAB_LIST) > tabBefore);
        context.takeScreenshot("sbu-gametest-ui-tablist");
        context.getInput().releaseKey(options -> options.keyPlayerList);
        context.computeOnClient(client -> {
            removeTabEntries(client, fakes);
            return null;
        });
        context.waitTicks(3);
        for (VanillaStyle.Area area : VanillaStyle.Area.values()) {
            check("game UI " + area + " never failed", !VanillaStyle.broken(area));
        }
        world.getServer().runCommand("bossbar remove sbu:test2");
    }

    /** The slot holding the diamond sword, searched through slot groups and other containers. */
    private static net.minecraft.client.gui.components.inventory.SlotWidget findSword(
            List<? extends net.minecraft.client.gui.components.events.GuiEventListener> children) {
        for (var child : children) {
            if (child instanceof net.minecraft.client.gui.components.inventory.SlotWidget w
                    && w.slot().getItem().is(net.minecraft.world.item.Items.DIAMOND_SWORD)) {
                return w;
            }
            if (child instanceof net.minecraft.client.gui.components.events.ContainerEventHandler container) {
                var found = findSword(container.children());
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String lore(String text) {
        return "{text:\"" + text + "\",italic:false}";
    }

    /** One of our tooltip lines, marked for the footer tray as ItemHooks marks them. */
    private static String tray(String text) {
        return "{text:\"" + text + "\",color:\"gold\",italic:false,insertion:\"" + TooltipStyle.TRAY + "\"}";
    }

    private static final String[][] TAB = {
        {"§a§lPlayers §f(4)", "§8[§b214§8] §bOakstep", "§8[§b186§8] §6BlueWisp", "§8[§b153§8] §aMallow",
                "§8[§b128§8] §7Sunfinch"},
        {"§b§lInfo", " Profile: §aKiwi", " Bank: §618.2M", " Soulflow: §36.24k"},
        {"§e§lSkills", " Combat: §a42", " Mining: §a38", " Farming: §a35", " Fishing: §a26"},
        {"§c§lStats", " Strength: §c684", " Crit chance: §9100%", " Crit damage: §9412%", " Speed: §f245"},
    };

    @SuppressWarnings("unchecked")
    private static List<net.minecraft.client.multiplayer.PlayerInfo> addTabEntries(net.minecraft.client.Minecraft client) {
        List<net.minecraft.client.multiplayer.PlayerInfo> added = new ArrayList<>();
        try {
            var connection = client.getConnection();
            var mapField = connection.getClass().getDeclaredField("playerInfoMap");
            var listedField = connection.getClass().getDeclaredField("listedPlayers");
            mapField.setAccessible(true);
            listedField.setAccessible(true);
            var map = (Map<java.util.UUID, net.minecraft.client.multiplayer.PlayerInfo>) mapField.get(connection);
            var listed = (java.util.Set<net.minecraft.client.multiplayer.PlayerInfo>) listedField.get(connection);
            for (int column = 0; column < 4; column++) {
                for (int row = 0; row < 20; row++) {
                    String name = "!" + (char) ('A' + column) + "-" + (char) ('a' + row);
                    java.util.UUID id = java.util.UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
                    var info = new net.minecraft.client.multiplayer.PlayerInfo(new com.mojang.authlib.GameProfile(id, name), false);
                    String text = row < TAB[column].length ? TAB[column][row] : "";
                    info.setTabListDisplayName(net.minecraft.network.chat.Component.literal(text));
                    map.put(id, info);
                    listed.add(info);
                    added.add(info);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new AssertionError("could not add tab list entries", e);
        }
        return added;
    }

    @SuppressWarnings("unchecked")
    private static void removeTabEntries(net.minecraft.client.Minecraft client, List<net.minecraft.client.multiplayer.PlayerInfo> fakes) {
        try {
            var connection = client.getConnection();
            var mapField = connection.getClass().getDeclaredField("playerInfoMap");
            var listedField = connection.getClass().getDeclaredField("listedPlayers");
            mapField.setAccessible(true);
            listedField.setAccessible(true);
            var map = (Map<java.util.UUID, net.minecraft.client.multiplayer.PlayerInfo>) mapField.get(connection);
            var listed = (java.util.Set<net.minecraft.client.multiplayer.PlayerInfo>) listedField.get(connection);
            for (var info : fakes) {
                map.remove(info.getProfile().id());
                listed.remove(info);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new AssertionError("could not remove tab list entries", e);
        }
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
