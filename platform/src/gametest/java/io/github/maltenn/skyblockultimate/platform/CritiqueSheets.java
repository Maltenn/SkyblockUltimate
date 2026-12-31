package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Kind;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.hud.VanillaMoves;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.item.MenuLayout;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPage;
import io.github.maltenn.skyblockultimate.core.world.IslandNames;
import io.github.maltenn.skyblockultimate.core.world.RouteNames;
import io.github.maltenn.skyblockultimate.core.world.WaypointCodec;
import io.github.maltenn.skyblockultimate.core.world.WaypointFormat;
import io.github.maltenn.skyblockultimate.core.world.WaypointsPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.CollectionLogScreen;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.LevelPlate;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Sizes;
import io.github.maltenn.skyblockultimate.platform.ui.StylesScreen;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMenus;
import io.github.maltenn.skyblockultimate.platform.ui.WaypointsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.WelcomeScreen;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;

/**
 * Every screen in every look at one window size, for judging the whole design at once
 * ({@code -PsbuCritique=<GUI scale>}; 0 with {@code -PsbuSmallWindow}'s 854 x 480 window). Pictures only:
 * what the screens do is checked by the full run.
 */
final class CritiqueSheets {
    /** A HUD someone could really have. */
    private static final List<Id> SCENE = List.of(Id.of("everyday.event_timers"), Id.of("everyday.coin_tracker"),
            Id.of("everyday.inventory_hud"), Id.of("everyday.inventory_hud.armor"), Id.of("everyday.inventory_hud.equipment"),
            Id.of("everyday.skill_tracker"), Id.of("garden.hud"), Id.of("everyday.pet"), Id.of("everyday.bits"),
            Id.of("everyday.waiting"));

    /** {@code -PsbuEverything}: every feature on and every card on the HUD at once. */
    static final boolean EVERYTHING = Boolean.getBoolean("sbu.gametest.everything");

    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final int scale;
    private String look = "";
    private int number;

    CritiqueSheets(ClientGameTestContext context, SkyblockUltimateClient mod, int scale) {
        this.context = context;
        this.mod = mod;
        this.scale = scale;
    }

    void title() {
        for (String each : Looks.LEVELS) {
            wear(each);
            screen("title", () -> new TitleScreen(false));
            with(Appearance.VANILLA_MENUS, true, () -> {
                for (String design : List.of("row", "words")) {
                    with(Appearance.TITLE_BUTTONS, design, () -> screen("title-" + design, () -> new TitleScreen(false)));
                }
            });
            screen("worlds", () -> new SelectWorldScreen(new TitleScreen(false)));
            screen("servers", () -> new JoinMultiplayerScreen(new TitleScreen(false)));
            screen("disconnected", () -> new DisconnectedScreen(new TitleScreen(false),
                    Component.literal("Connection lost"), Component.literal("You were kicked while joining that server!")));
        }
        wear("overhaul");
        new GameScreenSheet(context, scale).title();
        context.setScreen(() -> new TitleScreen(false));
        context.waitTicks(5);
    }

    /** A picture with one setting changed. */
    private <T> void with(Setting<T> setting, T value, Runnable pictures) {
        context.runOnClient(client -> mod.kernel().settings().override(setting, value));
        pictures.run();
        context.runOnClient(client -> mod.kernel().settings().clearOverride(setting));
    }

    void world(TestSingleplayerContext world) {
        var server = world.getServer();
        for (String command : List.of("time set 4000", "weather clear", "gamerule show_advancement_messages false",
                "gamemode survival @a", "effect clear @a")) {
            server.runCommand(command);
        }
        context.runOnClient(client -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden"));
            mod.kernel().settings().set(HudEditorScreen.HINT_SEEN, true);
            mod.kernel().settings().set(HudEditorScreen.DRAWER_OPEN, false);
        });
        SbuClientGameTest.sidebar(world, SbuClientGameTest.SIDEBAR_GARDEN);
        var taken = new HashMap<String, Integer>();
        if (!CritiquePages.ONLY.isEmpty()) {
            if (!CritiquePages.PANELS.isEmpty()) {
                for (String each : Looks.LEVELS) {
                    wear(each);
                    panels(world);
                }
            }
            new CritiquePages(context, world, mod, this::shot).run(this::wear);
            wear("overhaul");
            return;
        }
        for (String each : Looks.LEVELS) {
            wear(each);
            hud(world);
            containers(world);
            panels(world);
            gameMenus(world);
            ours();
            taken.put(each, number);
        }
        new CritiquePages(context, world, mod, this::shot).run(each -> {
            wear(each);
            number = taken.get(each);
        });
        colorSets(world);
        wear("overhaul");
        new GameScreenSheet(context, scale).world(world);
    }

    /** The color sets that turn the panels too, on what a player sees most. */
    private void colorSets(TestSingleplayerContext world) {
        var settings = mod.kernel().settings();
        for (String each : List.of("overhaul", "lite")) {
            for (String set : List.of("tide", "moss", "graphite")) {
                wear(each);
                look = each + "-" + set;
                context.runOnClient(client -> settings.override(Appearance.ACCENT, set));
                context.waitTicks(10);
                SbuClientGameTest.clearToasts(context);
                shot("hud");
                context.getInput().holdKey(options -> options.keyPlayerList);
                strip(List.of("under"), 23);
                context.getInput().releaseKey(options -> options.keyPlayerList);
                context.waitTicks(3);
                world.getServer().runOnServer(s -> SbuClientGameTest.fillInventory(s.getPlayerList().getPlayers().getFirst()));
                screen("inventory", () -> new InventoryScreen(Minecraft.getInstance().player));
                screen("pause", () -> new PauseScreen(true));
                screen("sound", () -> new SoundOptionsScreen(null, Minecraft.getInstance().options));
                context.setScreen(() -> null);
                context.waitTicks(3);
            }
        }
        context.runOnClient(client -> settings.clearOverride(Appearance.ACCENT));
    }

    private void hud(TestSingleplayerContext world) {
        var server = world.getServer();
        context.runOnClient(client -> {
            mod.kernel().settings().override(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(
                    "everyday.inventory_hud.enabled", false), true);
            mod.kernel().features().refresh();
            ChatStyle.reset();
            client.gui.hud.getChat().clearMessages(false);
            var hud = mod.hud().runtime();
            SbuClientGameTest.usualCards(mod);
            for (Id id : hud.widgets()) {
                if (!id.value().startsWith("sbu.")) {
                    mod.hud().layout().put(null, id, hud.defaultLayout(id).withHidden(!EVERYTHING && !SCENE.contains(id)));
                }
            }
            hud.preview(EVERYTHING ? Set.copyOf(hud.widgets()) : Set.copyOf(SCENE));
            hud.wake();
        });
        for (String command : List.of(
                "bossbar add sbu:c1 \"" + SbuClientGameTest.BOSS_EVENT + "\"", "bossbar set sbu:c1 players @a",
                "bossbar add sbu:c2 \"§c§lThe Watcher\"", "bossbar set sbu:c2 value 60", "bossbar set sbu:c2 color red",
                "bossbar set sbu:c2 players @a",
                "tellraw @a \"§8[§3264§8] §b[MVP§c+§b] Lumen§f: anyone up for dungeons?\"",
                "tellraw @a \"§2Guild > §b[MVP§d+§b] Corvid §e[Em]§f: guild meeting at 8\"",
                "tellraw @a \"§6§lRARE DROP! §9Summoning Eye §b(+246% ✯ Magic Find)\"",
                "tellraw @a \"§aYou sold §fEnchanted Bread §afor §65 coins§a!\"")) {
            server.runCommand(command);
        }
        server.runCommand("title @a actionbar \"§c1450/1450❤     §a612❈ Defense     §b1290/1290✎ Mana\"");
        context.waitTicks(10);
        SbuClientGameTest.clearToasts(context);
        shot("hud");
        rhythm(io.github.maltenn.skyblockultimate.platform.ui.Appearance.HUD_RHYTHM, "free", "docked", "hud-free");
        rhythm(io.github.maltenn.skyblockultimate.platform.ui.Appearance.CARD_SIZE, 80L, 100L, "hud-smaller");
        bars(server);
        seasons();
        drop();
        with(VanillaStyle.BOSS_BAR, true, () -> with(VanillaStyle.BOSS_BAR_DESIGN, "inside", () -> {
            context.waitTicks(6);
            shot("boss-inside");
        }));
        with(AlertCenter.CARDS, true, () -> {
            context.runOnClient(client -> mod.services().alerts().forFeature(Id.of("garden.pests")).title("Pests in plot 4", 6));
            news();
            shot("alerts");
            context.waitTicks(130);
            with(AlertCenter.DESIGN, "unroll", () -> {
                news();
                context.waitTicks(8);
                shot("alerts-unroll");
                context.waitTicks(130);
            });
        });
        news(); // as it is by default: a quiet line in chat
        shot("alerts-chat");

        var fakes = context.computeOnClient(SbuClientGameTest::addTabEntries);
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(6);
        shot("tab");
        with(VanillaStyle.TAB_LIST, true, () -> {
            for (String design : List.of("strip", "numbers")) {
                with(VanillaStyle.TAB_DESIGN, design, () -> {
                    context.waitTicks(10);
                    shot("tab-" + design);
                });
            }
        });
        with(Sizes.TAB_LIST, 80L, () -> {
            context.waitTicks(10);
            shot("tab-small");
        });
        ownTabList();
        context.runOnClient(client -> SbuClientGameTest.removeTabEntries(client, fakes));
        strip(List.of("under"), 6, 23, 45);
        if (look.equals("overhaul")) {
            strip(List.of("beside", "flow"), 6, 23, 45); // the other two ways the names could stand
        }
        context.getInput().releaseKey(options -> options.keyPlayerList);

        context.runOnClient(client -> NpcDialogueHost.instance().talkTo("Farmer Jon"));
        server.runCommand("tellraw @a \"§e[NPC] §bFarmer Jon§f: Welcome to the Hub! The farms are just past the village, and"
                + " the wheat out east is ready to cut.\"");
        context.waitTicks(40);
        shot("npc");
        context.runOnClient(client -> NpcDialogueHost.instance().model().reset());

        context.setScreen(() -> new ChatScreen("/sbu settings", false));
        context.waitTicks(6);
        shot("chat");
        context.setScreen(() -> null);
        movedParts(server);
        nextStep();
        floating(server);
        marks(server);
        server.runCommand("bossbar remove sbu:c1");
        server.runCommand("bossbar remove sbu:c2");
        context.waitTicks(3);
    }

    /** The HUD with another setting, and back. */
    private <T> void rhythm(io.github.maltenn.skyblockultimate.api.setting.Setting<T> setting, T value, T usual, String name) {
        context.runOnClient(client -> mod.kernel().settings().set(setting, value));
        context.waitTicks(10);
        shot(name);
        context.runOnClient(client -> mod.kernel().settings().set(setting, usual));
        context.waitTicks(10);
    }

    /** Round 17: a filled hotbar under the bars, then a level up and a best hit on the way in and at rest. */
    private void bars(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
        List<String> slots = List.of("hotbar.0 with minecraft:diamond_sword[enchantment_glint_override=true]",
                "hotbar.1 with minecraft:bow[damage=200]", "hotbar.2 with minecraft:golden_carrot 12",
                "hotbar.4 with minecraft:ender_pearl 16", "hotbar.8 with minecraft:nether_star",
                "weapon.offhand with minecraft:shield[damage=90]");
        slots.forEach(slot -> server.runCommand("item replace entity @a " + slot));
        server.runCommand("xp set @a 37 levels");
        server.runCommand("xp set @a 60 points");
        context.runOnClient(client -> client.player.getInventory().setSelectedSlot(2));
        context.waitTicks(20);
        shot("bars");
        with(Sizes.HOTBAR, 130L, () -> with(Sizes.STAT_BARS, 140L, () -> with(Sizes.SCOREBOARD, 80L, () -> with(Sizes.BOSS_BARS, 130L, () -> {
            context.waitTicks(10);
            shot("sizes");
        }))));
        context.waitTicks(5);
        var clock = context.computeOnClient(client -> mod.hud().clock());
        try {
            context.runOnClient(client -> {
                clock.hold(true);
                mod.services().moments().show(new Moment(Kind.LEVEL_UP, "Farming", "49", "50"));
                mod.services().moments().show(new Moment(Kind.BEST_HIT, "Your best hit", "", "12.3M"));
            });
            context.waitTicks(3);
            int at = 0;
            for (int age : new int[] {250, 400, 550, 1500}) {
                for (; at < age; at += 50) context.runOnClient(client -> clock.advanceMillis(50));
                context.waitTicks(3);
                shot("moments-" + age);
            }
        } finally {
            context.runOnClient(client -> clock.hold(false));
        }
        context.waitTicks(40);
        slots.forEach(slot -> server.runCommand("item replace entity @a " + slot.substring(0, slot.indexOf(' '))
                + " with minecraft:air"));
        server.runCommand("xp set @a 0 levels");
        server.runCommand("xp set @a 0 points");
        context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
        context.waitTicks(5);
    }

    private void news() {
        context.runOnClient(client -> {
            var alerts = mod.services().alerts();
            alerts.forFeature(Id.of("everyday.event_timers")).notice("minecraft:clock", "Dark Auction · in 2 minutes", 6);
            alerts.forFeature(Id.of("everyday.bits")).notice("BOOSTER_COOKIE", "Booster Cookie · ends in 6 hours", 6);
        });
        context.waitTicks(8);
    }

    /** The Next step of a dungeon in its four styles, and what stands under the crosshair. */
    private void nextStep() {
        int[] down = {8, 76, 108, 152};
        var shown = context.computeOnClient(client -> {
            var hud = mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.hud.Hud.class);
            var out = new java.util.ArrayList<io.github.maltenn.skyblockultimate.api.event.Subscription>();
            var samples = io.github.maltenn.skyblockultimate.features.dungeons.DungeonCopilot.samples();
            for (int i = 0; i < samples.size(); i++) {
                var sample = samples.get(i);
                var at = i < down.length ? io.github.maltenn.skyblockultimate.api.hud.Placement.screen(Anchor.TOP_CENTER, 0, down[i])
                        : new io.github.maltenn.skyblockultimate.api.hud.Placement(io.github.maltenn.skyblockultimate.api.hud.Placement.Target.SCREEN,
                                Anchor.CENTER, Anchor.TOP_CENTER, 0, 15, 1);
                out.add(hud.add(io.github.maltenn.skyblockultimate.api.hud.HudWidget.builder("gametest.next_" + i).name("Next " + i)
                        .placement(at).show(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS).content(v -> sample).build()));
            }
            mod.hud().runtime().preview(Set.of());
            return out;
        });
        context.waitTicks(20);
        shot("next-step");
        context.runOnClient(client -> {
            shown.forEach(io.github.maltenn.skyblockultimate.api.event.Subscription::close);
            mod.hud().runtime().preview(EVERYTHING ? Set.copyOf(mod.hud().runtime().widgets()) : Set.copyOf(SCENE));
        });
    }

    /** The card edges on each holiday. */
    private void seasons() {
        var settings = mod.kernel().settings();
        for (String day : List.of("2026-12-24", "2026-10-31", "2027-03-28")) {
            context.runOnClient(client -> {
                HudHost.today = () -> java.time.LocalDate.parse(day);
                settings.override(Appearance.SEASON, true);
                mod.hud().dressForToday();
            });
            context.waitTicks(4);
            shot("season-" + day.substring(5, 7));
        }
        context.runOnClient(client -> {
            HudHost.today = java.time.LocalDate::now;
            settings.override(Appearance.SEASON, false);
            mod.hud().dressForToday();
        });
    }

    /** The unlock moment of the collection log, at rest among the cards. */
    private void drop() {
        Id banner = Id.of("everyday.collection_banner");
        var settings = mod.kernel().settings();
        context.runOnClient(client -> {
            settings.override(Appearance.REDUCE_MOTION, true);
            mod.kernel().features().refresh();
            var hud = mod.hud().runtime();
            mod.hud().layout().put(null, banner, hud.defaultLayout(banner));
            var shown = new java.util.HashSet<>(EVERYTHING ? hud.widgets() : SCENE);
            shown.add(banner);
            hud.preview(shown);
            hud.wake();
        });
        context.waitTicks(6);
        shot("drop");
        context.runOnClient(client -> {
            settings.override(Appearance.REDUCE_MOTION, false);
            var hud = mod.hud().runtime();
            if (!EVERYTHING) mod.hud().layout().put(null, banner, hud.defaultLayout(banner).withHidden(true));
            hud.preview(EVERYTHING ? Set.copyOf(hud.widgets()) : Set.copyOf(SCENE));
            hud.wake();
        });
        context.waitTicks(4);
    }

    /** Floating text of the game: holograms near and far, a player's kind of name, a mob's with its symbols. */
    private void floating(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
        server.runCommand("execute as @p at @s rotated as @s run tp @s ~ ~ ~ 0 0");
        for (int[] at : new int[][] {{-1, 7}, {3, 16}, {0, 30}}) {
            server.runCommand("execute at @p run summon text_display ~" + at[0] + " ~1.6 ~" + at[1] + " {billboard:\"center\",Tags:[\"critf\"],"
                    + "text:[{text:\"Travel to:\\n\",color:\"aqua\"},{text:\"Crystal Nucleus\\n\",color:\"green\"},{text:\"TOO MANY VISITS\",color:\"red\",bold:true}]}");
        }
        String stand = " {Invisible:1b,NoGravity:1b,Marker:1b,CustomNameVisible:1b,Tags:[\"critf\"],CustomName:";
        server.runCommand("execute at @p run summon armor_stand ~1 ~0.8 ~6" + stand + "[{text:\"[\",color:\"dark_gray\"},{text:\"333\",color:\"dark_purple\"},"
                + "{text:\"] \",color:\"dark_gray\"},{text:\"Oakstep ⸕\",color:\"aqua\"}]}");
        server.runCommand("execute at @p run summon armor_stand ~-3 ~0.6 ~10" + stand + "[{text:\"[Lv55] \",color:\"gray\"},{text:\"Crypt Ghoul \",color:\"red\"},"
                + "{text:\"2,000\",color:\"green\"},{text:\"/\",color:\"white\"},{text:\"2,000❤\",color:\"green\"}]}");
        context.waitTicks(15);
        shot("floating");
        server.runCommand("kill @e[tag=critf]");
        context.waitTicks(3);
    }

    /** Marks of features no other picture shows: a catch, coins, Splatter hearts, Timite that turns back. Guide lines over walked and unwalked ground, and a beam. */
    private void marks(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
        server.runCommand("execute as @p at @s rotated as @s run tp @s ~ ~ ~ 0 12");
        server.runCommand("execute at @p run summon item ~-2 ~1 ~5 {Item:{id:\"minecraft:cod\",count:3},NoGravity:1b,Tags:[\"crit\"]}");
        server.runCommand("execute at @p run summon item ~2 ~1 ~5 {Item:{id:\"minecraft:gold_nugget\",count:1},NoGravity:1b,Tags:[\"crit\"]}");
        context.waitTicks(10);
        var handle = context.computeOnClient(client -> {
            var feet = client.player.position();
            var items = new java.util.ArrayList<Integer>();
            client.level.entitiesForRendering().forEach(e -> {
                if (e instanceof net.minecraft.world.entity.item.ItemEntity) items.add(e.getId());
            });
            var shapes = new java.util.ArrayList<Shape>();
            if (!items.isEmpty()) shapes.add(new Shape.Tag(items.getFirst(), 0.7, "Enchanted Cod ×3 · 16k", 0xFF55FF55));
            if (items.size() > 1) shapes.add(new Shape.Tag(items.get(1), 0.7, "Coins · 36.1k", 0xFFFFAA00));
            for (int i = 0; i < 2; i++) {
                shapes.add(new Shape.Outline(Box.around(new Vec3(feet.x - 4 + i * 2, feet.y + 0.3, feet.z + 8), 1, 1), 0xFFE05555, true, false));
            }
            for (int i = 0; i < 2; i++) {
                int x = (int) Math.floor(feet.x) + 2 + i * 2, y = (int) Math.floor(feet.y), z = (int) Math.floor(feet.z) + 8;
                int color = i == 0 ? 0xFF5A7BFF : 0xFFB04FE0;
                shapes.add(new Shape.Outline(Box.block(x, y, z), color, false, false));
                shapes.add(new Shape.Label(new Vec3(x + .5, y + 1.25, z + .5), i == 0 ? "<5s" : "3s", color, false, false));
            }
            for (int side = 0; side < 3; side++) {
                var ground = new io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground[] {
                        io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground.WALKED,
                        io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground.MAPPED,
                        io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground.LEAP}[side];
                for (int i = 0; i < 14; i++) {
                    double x = feet.x - 1.6 + side * 1.6;
                    shapes.add(new Shape.Line(new Vec3(x, feet.y + .6, feet.z + 1 + i), new Vec3(x, feet.y + .6, feet.z + 2 + i),
                            ground == io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground.LEAP ? 0x805B8CFF : 0xFF5B8CFF, false, ground));
                }
            }
            shapes.add(new Shape.Beam(new Vec3(feet.x + 7, feet.y, feet.z + 14), 0xFF8F88FF));
            shapes.add(new Shape.Label(new Vec3(feet.x + 7, feet.y + 1.8, feet.z + 14), "Fairy Soul 12", 0xFF8F88FF, true, true));
            return mod.kernel().services().get(WorldShapes.class).add(shapes);
        });
        // This world is no SkyBlock server, and the picture is of the marks alone.
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        WorldShapeRenderer.drawAnywhere = true;
        context.runOnClient(client -> client.gui.hud.toggle());
        context.waitTicks(20);
        DrawnFrame.save(context, net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots")
                .resolve(String.format(java.util.Locale.ROOT, "crit-%d-%s-%02d-marks.png", scale, look, ++number)));
        context.runOnClient(client -> {
            client.gui.hud.toggle();
            handle.close();
        });
        WorldShapeRenderer.drawAnywhere = anywhere;
        server.runCommand("kill @e[tag=crit]");
        context.waitTicks(3);
    }

    /** The side strip on a mining island with so many players, over labels in the world: none may show through it. */
    private void strip(List<String> ways, int... players) {
        var labels = context.computeOnClient(client -> {
            var eyes = client.player.getEyePosition();
            var ahead = client.player.getLookAngle();
            var shapes = new java.util.ArrayList<Shape>();
            for (int i = -3; i <= 3; i++) {
                var at = eyes.add(ahead.scale(12)).add(new net.minecraft.world.phys.Vec3(-ahead.z, 0, ahead.x).normalize().scale(i * 4.2));
                shapes.add(new Shape.Label(new Vec3(at.x, at.y, at.z), "Umber Collector 0%", 0xFF8FB4FF, true, true));
            }
            return mod.kernel().services().get(WorldShapes.class).add(shapes);
        });
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        WorldShapeRenderer.drawAnywhere = true;
        with(VanillaStyle.TAB_LIST, true, () -> with(VanillaStyle.TAB_DESIGN, "strip", () -> {
            for (int count : players) {
                // Hypixel has room for 38 names; a fuller lobby is counted further than it is listed.
                var fakes = context.computeOnClient(client -> SbuClientGameTest.addTabEntries(client,
                        SbuClientGameTest.miningTab(count, Math.max(0, count - 38))));
                for (String way : ways) {
                    context.runOnClient(client -> io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle.sampleNames(way));
                    context.waitTicks(8);
                    // The labels in the world are only on a frame the game drew itself.
                    DrawnFrame.save(context, net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots")
                            .resolve(String.format(java.util.Locale.ROOT, "crit-%d-%s-%02d-strip-%s-%d.png", scale, look, ++number, way, count)));
                }
                context.runOnClient(client -> SbuClientGameTest.removeTabEntries(client, fakes));
            }
        }));
        WorldShapeRenderer.drawAnywhere = anywhere;
        context.runOnClient(client -> {
            io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle.sampleNames("under");
            labels.close();
        });
    }

    /** The player's own list (/sbu tablist): no levels, names alone, narrow, one section hidden. */
    private void ownTabList() {
        var settings = mod.kernel().settings();
        context.runOnClient(client -> {
            mod.services().modCommands().run("tablist hide skills");
            settings.override(VanillaStyle.TAB_NAMES, "name");
            settings.override(VanillaStyle.TAB_LEVELS, false);
            settings.override(VanillaStyle.TAB_NARROW, true);
        });
        context.waitTicks(6);
        shot("tab-own");
        context.runOnClient(client -> mod.services().modCommands().run("tablist edit"));
        context.waitTicks(6);
        shot("tab-own-editor");
        context.runOnClient(client -> {
            client.gui.setScreen(null);
            mod.services().modCommands().run("tablist reset");
            settings.clearOverride(VanillaStyle.TAB_NAMES);
            settings.clearOverride(VanillaStyle.TAB_LEVELS);
            settings.clearOverride(VanillaStyle.TAB_NARROW);
        });
    }

    /** The game's own parts, moved to the lower left as a player might; the scoreboard smaller, at the bottom right. */
    private void movedParts(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
        var layout = mod.hud().layout();
        var saved = context.computeOnClient(client -> layout.copy());
        context.runOnClient(client -> {
            place(VanillaElement.HOTBAR, Anchor.BOTTOM_LEFT, 8, -8, 1);
            place(VanillaElement.EXPERIENCE_BAR, Anchor.BOTTOM_LEFT, 8, -34, 1);
            place(VanillaElement.HEALTH_AND_FOOD, Anchor.BOTTOM_LEFT, 8, -42, 1);
            place(VanillaElement.HELD_ITEM_NAME, Anchor.BOTTOM_LEFT, 8, -66, 1);
            place(VanillaElement.ACTION_BAR, Anchor.BOTTOM_LEFT, 8, -80, 1);
            place(VanillaElement.SIDEBAR, Anchor.BOTTOM_RIGHT, -8, -8, 0.8f);
        });
        server.runCommand("title @a actionbar \"§c1450/1450❤     §a612❈ Defense     §b1290/1290✎ Mana\"");
        context.waitTicks(10);
        shot("hud-moved");
        context.setScreen(() -> new HudEditorScreen(mod.hud()));
        context.waitTicks(10);
        shot("hud-moved-editor");
        context.setScreen(() -> null);
        context.runOnClient(client -> layout.replaceWith(saved));
        context.waitTicks(3);
    }

    private void place(VanillaElement part, Anchor at, float x, float y, float scale) {
        mod.hud().layout().put(null, VanillaMoves.id(part),
                WidgetLayout.of(new Placement(Placement.Target.SCREEN, at, at, x, y, scale)));
    }

    private void containers(TestSingleplayerContext world) {
        var server = world.getServer();
        server.runOnServer(s -> SbuClientGameTest.fillInventory(s.getPlayerList().getPlayers().getFirst()));
        context.waitTicks(5);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(6);
        pointAtSlot(0, true);
        SbuClientGameTest.clearToasts(context);
        shot("inventory");
        context.setScreen(() -> null);

        Set<Integer> filler = new HashSet<>();
        for (int i = 0; i < 54; i++) {
            if (!SbuClientGameTest.BUTTONS.containsKey(i)) {
                filler.add(i);
            }
        }
        ContainerStyle.forceSkyblockMenu(Optional.of(new MenuLayout("skyblock_menu", MenuLayout.Kind.BUTTONS, filler)));
        SbuClientGameTest.open(context, world, SbuClientGameTest.skyblockMenu(), 6, "SkyBlock Menu");
        SbuClientGameTest.clearToasts(context);
        pointAtSlot(19, false);
        shot("skyblock-menu");
        close(world);
        ContainerStyle.clearForcedMenu();
        SbuClientGameTest.open(context, world, new SimpleContainer(27), 3, "Chest");
        shot("chest");
        close(world);
        for (String block : List.of("anvil", "crafting_table", "furnace", "enchanting_table", "brewing_stand", "hopper", "smithing_table", "loom")) {
            // An anvil falls: it stands on glass.
            server.runCommand("execute as @p at @s run setblock ~ ~2 ~ minecraft:glass");
            server.runCommand("execute as @p at @s run setblock ~ ~3 ~ minecraft:" + block);
            context.waitTicks(3);
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                var at = player.blockPosition().above(3);
                var menu = player.level().getBlockState(at).getMenuProvider(player.level(), at);
                if (menu != null) {
                    player.openMenu(menu);
                }
            });
            context.waitTicks(8);
            shot("block-" + block);
            close(world);
        }
        server.runCommand("execute as @p at @s run setblock ~ ~3 ~ minecraft:air");
        server.runCommand("execute as @p at @s run setblock ~ ~2 ~ minecraft:air");
        screen("sign", () -> {
            var client = Minecraft.getInstance();
            var sign = new SignBlockEntity(client.player.blockPosition(), Blocks.OAK_SIGN.defaultBlockState());
            sign.setLevel(client.level);
            return new SignEditScreen(sign, SignTextSlot.FRONT, false);
        });
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().clearContent());
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    /** Panels and cards beside open menus, over the scoreboard. */
    private void panels(TestSingleplayerContext world) {
        context.runOnClient(client -> {
            TooltipGameTest.prices(mod);
            var prices = mod.kernel().services().get(Prices.class);
            BarsGameTest.history(prices);
            mod.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "dungeon_hub", "Dungeon Hub"));
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        var page = new SimpleContainer(54);
        page.setItem(13, SbuClientGameTest.skyblockItem(Items.REDSTONE, "WITHER_BLOOD", "Wither Blood"));
        menu(world, page, "Combat \u279c Wither Blood", -1, "panel-bazaar");

        var finder = new SimpleContainer(54);
        String[] lore = {"Dungeon: Master Mode The Catacombs", "Floor: Floor VII", "", "Class Level Required: 30",
                "Dungeon Level Required: 36", "", "Members:", " Moss_Lantern: Mage (42)", " Quillfin: Archer (39)",
                " Tern_: Tank (35)", " Empty", " Empty"};
        for (int slot : new int[] {10, 11, 12}) {
            finder.setItem(slot, SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "", "Moss_Lantern's Party", lore));
        }
        menu(world, finder, "Party Finder", 11, "panel-party");

        var sets = world.getServer().computeOnServer(s -> WardrobeGameTest.chest(s.registryAccess(), 1));
        menu(world, sets, "Armor Sets (1/2)", -1, "panel-wardrobe");
        menu(world, sets, "Armor Sets (1/2)", 9, "panel-wardrobe-set");
        new CritiquePanels(context, mod, world, look, this::shot).run();
        context.runOnClient(client -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden"));
            mod.kernel().features().refresh();
        });
        context.waitTicks(3);
    }

    private void menu(TestSingleplayerContext world, SimpleContainer items, String title, int hover, String name) {
        context.getInput().setCursorPos(0, 0);
        SbuClientGameTest.open(context, world, items, 6, title);
        if (hover >= 0) pointAtSlot(hover, false);
        context.waitTicks(25); // past the second at which panels ask again
        SbuClientGameTest.clearToasts(context);
        shot(name);
        close(world);
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    private void gameMenus(TestSingleplayerContext world) {
        context.runOnClient(client -> LevelPlate.preview(new long[] {246, 64}));
        VanillaMenus.collapse();
        screen("pause", () -> new PauseScreen(true));
        context.runOnClient(client -> LevelPlate.preview(null));
        screen("options", () -> new OptionsScreen(null, Minecraft.getInstance().options));
        screen("video", () -> new VideoSettingsScreen(null, Minecraft.getInstance(), Minecraft.getInstance().options));
        screen("sound", () -> new SoundOptionsScreen(null, Minecraft.getInstance().options));
        screen("keys", () -> new KeyBindsScreen(null, Minecraft.getInstance().options));
        screen("language", () -> new LanguageSelectScreen(null, Minecraft.getInstance().options,
                Minecraft.getInstance().getLanguageManager()));
        screen("advancements", () -> new AdvancementsScreen(Minecraft.getInstance().getConnection().getAdvancements()));
        screen("stats", () -> new StatsScreen(null, Minecraft.getInstance().player.getStats()));
        screen("social", SocialInteractionsScreen::new);
        screen("confirm", () -> new ConfirmScreen(yes -> { }, Component.literal("Open this link?"),
                Component.literal("https://hypixel.net/threads/skyblock-patch-notes")));
        context.setScreen(() -> new DeathScreen(Component.literal("You fell into the void"), false,
                Minecraft.getInstance().player));
        context.waitTicks(30);
        shot("death");
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    /** The mod's own screens. */
    private void ours() {
        screen("settings-areas", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), ""));
        screen("settings-area", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "Garden"));
        // A new player's preset with one area on its own and some changes, so that every button of the choice is there.
        context.runOnClient(client -> {
            mod.kernel().presets().pick("everything");
            mod.kernel().presets().pick("garden", "minimal");
            mod.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("garden.shops.enabled", true), true);
        });
        screen("settings-presets", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "Garden"));
        context.runOnClient(client -> {
            mod.kernel().settings().reset(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("garden.shops.enabled", true));
            mod.kernel().presets().pick("garden", "everything");
            mod.kernel().presets().pick("balanced");
        });
        screen("settings-feature", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "everyday.event_timers"));
        // The pointer on a line that is cut shows all of it.
        context.getInput().setCursorPos(610, 418);
        context.waitTicks(4);
        context.getInput().setCursorPos(620, 418);
        context.waitTicks(12);
        shot("settings-line");
        screen("settings-color", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "ashfang color"));
        // The worst cases: the most settings with the fine tuning open, and the longest names and choices.
        screen("settings-many", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "everyday.chat_filter"));
        context.runOnClient(client -> {
            var page = ((SettingsScreen) client.gui.screen()).page();
            page.toggleMore();
            page.list().scrollTo(page.list().contentHeight() / 2);
        });
        context.waitTicks(12);
        shot("settings-many-more");
        screen("settings-long", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "combat.ragnarock"));
        screen("settings-long-names", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "combat.ghosts"));
        screen("settings-search", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "timer"));
        with(SettingsPage.ROWS, "block", () -> {
            screen("settings-block", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "everyday.event_timers"));
            screen("settings-block-many", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "everyday.chat_filter"));
            screen("settings-block-search", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "timer"));
        });
        screen("settings-none", () -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "zzzz"));
        screen("log", () -> new CollectionLogScreen(mod.hud(), mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class), ""));
        // The sheets' own pictures so far; the grid needs a moment to load them.
        screen("pictures", () -> new io.github.maltenn.skyblockultimate.platform.ui.PicturesScreen(mod.hud(), "24h", file -> true, false, () -> null));
        screen("picture-large", () -> new io.github.maltenn.skyblockultimate.platform.ui.PicturesScreen(mod.hud(), "24h", file -> true, true, () -> null));
        waypoints();
        screen("editor", () -> new HudEditorScreen(mod.hud()));
        double[] card = SbuClientGameTest.editorPoint(context, Id.of("everyday.skill_tracker"), 0.5f, 0.5f);
        if (card != null) {
            context.getInput().setCursorPos(card[0] - 4, card[1]);
            context.waitTicks(2);
            context.getInput().setCursorPos(card[0], card[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(8);
            shot("editor-selected");
        }
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.waitTicks(12);
        shot("editor-list");
        if (card != null) {
            editorAtWork();
        }
        screen("styles", () -> new StylesScreen(mod.hud(), null));
        screen("pack", () -> mod.packScreen(() -> null));
        screen("pack-featured", () -> mod.packDesk(() -> null).browse());
        new RadialGameTest(context, null, mod, (name, passed) -> { }, line -> { }).sheet(() -> shot("wheel"));
        context.setScreen(() -> null);
        context.runOnClient(client -> client.getConnection().sendCommand("sbu practice order"));
        context.waitTicks(12);
        shot("practice");

        context.setScreen(() -> null);
        context.runOnClient(client -> mod.services().alerts().forFeature(Id.of("garden.pests")).title("Pests in plot 4", 1));
        context.waitTicks(40);
        context.getInput().pressKey(InputConstants.KEY_BACKSLASH);
        context.waitTicks(12);
        shot("note");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);

        screen("tour-0", () -> new WelcomeScreen(mod.hud(), null));
        int last = context.computeOnClient(client -> ((WelcomeScreen) client.gui.screen()).steps()) - 1;
        for (int i = 1; i <= last; i++) {
            int page = i;
            context.runOnClient(client -> ((WelcomeScreen) client.gui.screen()).go(page));
            context.waitTicks(12);
            shot("tour-" + i + "-" + context.computeOnClient(client -> ((WelcomeScreen) client.gui.screen()).part()));
        }
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    /** The editor while working: a card dragged onto a guide, its own page, two cards at once. */
    private void editorAtWork() {
        Id skill = Id.of("everyday.skill_tracker");
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.waitTicks(12);
        double unit = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
        double[] from = SbuClientGameTest.editorPoint(context, skill, 0.5f, 0.5f);
        double[] left = SbuClientGameTest.editorPoint(context, skill, 0, 0);
        double[] beside = SbuClientGameTest.editorPoint(context, Id.of("everyday.inventory_hud"), 0, 0);
        context.getInput().setCursorPos(from[0], from[1]);
        context.waitTicks(2);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        for (int step = 1; step <= 8; step++) {
            context.getInput().setCursorPos(from[0] + (beside[0] - left[0] + 2 * unit) * step / 8,
                    from[1] + (beside[1] - left[1] - 36 * unit) * step / 8);
            context.waitTicks(1);
        }
        context.waitTicks(8);
        shot("editor-drag");
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        context.runOnClient(client -> ((HudEditorScreen) client.gui.screen()).editor().undo());
        context.waitTicks(12);
        from = SbuClientGameTest.editorPoint(context, skill, 0.5f, 0.5f);
        context.getInput().setCursorPos(from[0], from[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(15);
        shot("editor-page");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(12);
        context.runOnClient(client -> ((HudEditorScreen) client.gui.screen()).editor().select(skill, Id.of("everyday.pet")));
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(8);
        shot("editor-two");
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.waitTicks(4);
        shot("editor-keys");
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.waitTicks(2);
    }

    /** Every card with its example values, in every look. */
    int cards() {
        var cards = CardSheet.collect(context, mod);
        for (String each : Looks.LEVELS) {
            wear(each);
            CardSheet.shoot(context, mod, cards, 0, "crit-" + scale + "-" + each + "-cards");
            CardSheet.shoot(context, mod, cards, 0, true, "crit-" + scale + "-" + each + "-held");
            context.computeOnClient(client -> CardSheet.narrow(mod, cards)).forEach(line ->
                    System.out.println("CRITIQUE LOST " + each + " " + line));
        }
        wear("overhaul");
        return cards.size();
    }

    private void wear(String each) {
        look = each;
        number = 0;
        context.runOnClient(client -> {
            Looks.choose(mod.kernel().settings(), each);
            client.options.guiScale().set(scale);
            client.resizeGui();
            if (scale > 0 && client.getWindow().getGuiScale() != scale) {
                client.getWindow().setGuiScale(scale);
            }
        });
        context.runOnClient(client -> mod.kernel().settings().set(HudEditorScreen.DRAWER_OPEN, false));
        context.waitTicks(5);
    }

    /** The waypoint screen with single waypoints, a route and a hidden one, then with an import and an export over it. */
    private void waypoints() {
        var store = mod.services().waypoints();
        var points = new java.util.ArrayList<>(List.of(new Waypoint("Bank", -3, 71, -42, 0xFF5B8CFF),
                new Waypoint("Museum shortcut", 44, 76, 12, 0xFFFFB05B).shown(false)));
        for (int i = 1; i <= 5; i++) points.add(new Waypoint("Vein " + i, 30 * i, 90, -20 * i, 0xFF5BFFB0));
        context.runOnClient(client -> points.forEach(p -> store.put("hub", p)));
        try {
            context.setScreen(() -> null);
            context.runOnClient(client -> client.getConnection().sendCommand("sbu waypoint edit"));
            context.waitTicks(12);
            shot("waypoints");
            page(page -> page.openExport());
            shot("waypoints-export");
            page(page -> {
                var groups = new java.util.ArrayList<>(RouteNames.groupsOf(points.subList(2, 5), "hub"));
                groups.addAll(RouteNames.groupsOf(points.subList(0, 2), "garden"));
                Minecraft.getInstance().keyboardHandler.setClipboard(WaypointCodec.write(WaypointFormat.SBU, groups, IslandNames.none()));
                page.openImport();
            });
            shot("waypoints-import");
        } finally {
            context.runOnClient(client -> points.forEach(p -> store.remove("hub", p.name())));
            context.setScreen(() -> null);
        }
    }

    private void page(java.util.function.Consumer<WaypointsPage> work) {
        context.runOnClient(client -> {
            if (client.gui.screen() instanceof WaypointsScreen screen) work.accept(screen.page());
        });
        context.waitTicks(8);
    }

    private void screen(String name, Supplier<Screen> open) {
        context.setScreen(open);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(12);
        SbuClientGameTest.clearToasts(context);
        shot(name);
    }

    private void pointAtSlot(int index, boolean own) {
        double[] at = SbuClientGameTest.slotCentre(context, index, own);
        if (at != null) {
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(5);
        }
    }

    private void close(TestSingleplayerContext world) {
        world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(4);
    }

    private void shot(String name) {
        context.takeScreenshot(String.format(java.util.Locale.ROOT, "crit-%d-%s-%02d-%s", scale, look, ++number, name));
    }
}
