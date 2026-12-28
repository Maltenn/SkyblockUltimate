package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Kind;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.hud.XpBar;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.combat.MobHealth;
import io.github.maltenn.skyblockultimate.features.world.WaypointStyle;
import io.github.maltenn.skyblockultimate.platform.ui.DeathHud;
import io.github.maltenn.skyblockultimate.platform.ui.KeysScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.MomentLayer;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.WaypointsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;

/**
 * Key combinations through the real keyboard and their editor, the waypoint editor and look, drawn
 * health bars, the level inside the game's experience bar, and the Bazaar volume chart.
 */
final class BarsGameTest {
    private static final Setting<Boolean> LEVEL_IN_BAR = Setting.toggle("everyday.skyblock_level_bar.in_xp_bar", false);
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final List<String> sent = new CopyOnWriteArrayList<>();

    BarsGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        WorldShapeRenderer.drawAnywhere = true;
        var original = client(() -> {
            var sink = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().features().refresh();
            return sink;
        });
        var back = client(() -> net.minecraft.client.Minecraft.getInstance().player.position());
        run("fill -3 149 -14 40 149 14 smooth_stone");
        run("time set noon");
        run("tp @a 0.5 150 0.5 -90 0");
        context.waitTicks(20);
        try {
            combos();
            waypoints();
            health();
            levelBar();
            slab();
            moments();
            death();
            bazaar();
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                mod.commandKeys().sender.sink = original;
                Looks.choose(mod.kernel().settings(), "overhaul");
            });
            run("kill @e[tag=sbu_bars]");
            run("fill -3 149 -14 40 149 14 air");
            run("tp @a " + back.x + " " + back.y + " " + back.z);
            context.waitTicks(20);
        }
    }

    private void combos() {
        int ctrl = InputConstants.KEY_LCONTROL, shift = InputConstants.KEY_LSHIFT, alt = InputConstants.KEY_LALT;
        context.runOnClient(c -> {
            key(1, "sbutest one", "ctrl+g");
            key(2, "sbutest two", "shift+r t");
            key(3, "sbutest three", "alt+e");
        });
        try {
            context.waitTicks(2);
            press(InputConstants.KEY_G);
            check.accept("the key alone is not the combination " + sent, sent.isEmpty());
            context.getInput().holdKey(ctrl);
            context.getInput().holdKey(InputConstants.KEY_G);
            context.waitTicks(30);
            check.accept("one held combination sends one command " + sent, sent.equals(List.of("sbutest one")));
            context.getInput().releaseKey(InputConstants.KEY_G);
            context.getInput().releaseKey(ctrl);
            context.waitTicks(8);

            sent.clear();
            sequenceTime(3000L); // the presses take long on a slow machine
            chord(shift, InputConstants.KEY_R);
            check.accept("half a sequence sends nothing " + sent, sent.isEmpty());
            press(InputConstants.KEY_T);
            check.accept("the whole sequence sends one command " + sent, sent.equals(List.of("sbutest two")));
            check.accept("and its last key does not open chat", client(() -> screen() == null));
            context.setScreen(() -> null);
            context.waitTicks(8);
            sent.clear();
            sequenceTime(200L);
            chord(shift, InputConstants.KEY_R);
            context.waitTicks(30);
            press(InputConstants.KEY_T);
            check.accept("a sequence that took too long is over " + sent, sent.isEmpty());
            check.accept("and the key does its own work again", client(() -> screen() instanceof ChatScreen));
            chord(ctrl, InputConstants.KEY_G);
            check.accept("nothing is sent from an open screen " + sent, sent.isEmpty());
            context.setScreen(() -> null);
            context.waitTicks(8);

            chord(alt, InputConstants.KEY_E);
            check.accept("a combination on a game key runs instead of it " + sent, sent.equals(List.of("sbutest three"))
                    && client(() -> screen() == null));
            // Longer than the pause between two commands.
            context.waitTicks(30);
            sent.clear();
            context.getInput().holdKey(alt);
            context.getInput().holdKey(InputConstants.KEY_E);
            context.waitTicks(3);
            repeat(InputConstants.KEY_E);
            check.accept("holding a combination does not reach the game key " + sent, sent.equals(List.of("sbutest three"))
                    && client(() -> screen() == null));
            context.getInput().releaseKey(InputConstants.KEY_E);
            context.getInput().releaseKey(alt);
            context.waitTicks(8);
            heldThroughAScreen();
            press(InputConstants.KEY_E);
            check.accept("the game keeps the key without the modifier", client(() -> screen() instanceof AbstractContainerScreen<?>));
            context.setScreen(() -> null);
            context.waitTicks(5);

            context.runOnClient(c -> c.getConnection().sendCommand("sbu key edit"));
            context.waitTicks(15);
            check.accept("/sbu key edit opens the editor", client(() -> screen() instanceof KeysScreen));
            context.takeScreenshot("sbu-keys");
            context.runOnClient(c -> ((KeysScreen) screen()).page().select(2));
            context.waitTicks(5);
            context.takeScreenshot("sbu-keys-second");
            context.runOnClient(c -> Looks.choose(mod.kernel().settings(), "lite"));
            context.waitTicks(5);
            context.takeScreenshot("sbu-keys-lite");
            context.runOnClient(c -> {
                Looks.choose(mod.kernel().settings(), "overhaul");
                c.getConnection().sendCommand("sbu settings key");
            });
            context.waitTicks(15);
            check.accept("the settings open on the word key", client(() -> screen() instanceof SettingsScreen));
            context.takeScreenshot("sbu-keys-entry");
        } finally {
            context.runOnClient(c -> {
                mod.kernel().settings().clearOverride(KeyBook.SEQUENCE_MS);
                for (int n = 1; n <= 3; n++) key(n, "", "");
            });
            context.setScreen(() -> null);
            context.waitTicks(5);
        }
    }

    /** A warp's loading screen comes and goes while the finger is still on the key. */
    private void heldThroughAScreen() {
        sent.clear();
        bind(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_J));
        try {
            context.getInput().holdKey(InputConstants.KEY_J);
            context.waitTicks(3);
            check.accept("a held command key sends once " + sent, sent.equals(List.of("sbutest one")));
            context.setScreen(() -> new ChatScreen("", false));
            repeat(InputConstants.KEY_J);
            context.setScreen(() -> null);
            context.waitTicks(30);
            repeat(InputConstants.KEY_J);
            check.accept("and not again after a screen came and went " + sent, sent.size() == 1);
            context.getInput().releaseKey(InputConstants.KEY_J);
            context.waitTicks(30);
            press(InputConstants.KEY_J);
            check.accept("a new press sends again " + sent, sent.size() == 2);
        } finally {
            bind(InputConstants.UNKNOWN);
            context.waitTicks(8);
        }
    }

    private void bind(InputConstants.Key key) {
        context.runOnClient(c -> {
            KeyMapping.get("key.skyblockultimate.command_1").setKey(key);
            KeyMapping.resetMapping();
        });
    }

    /** What the keyboard sends while a key stays down; the test input only knows down and up. */
    private void repeat(int key) {
        for (int i = 0; i < 5; i++) {
            context.runOnClient(c -> c.keyboardHandler.keyPress(c.getWindow().handle(), InputConstants.REPEAT,
                    new KeyEvent(key, 0, 0, true)));
            context.waitTicks(1);
        }
    }

    private void key(int n, String command, String combo) {
        var settings = mod.kernel().settings();
        settings.set(KeyBook.commandSetting(n), command);
        settings.set(KeyBook.comboSetting(n), combo);
    }

    private void waypoints() {
        var points = List.of(new Waypoint("Forge", 9, 150, -5, 0xFF5B8CFF),
                new Waypoint("Outline", 9, 150, -2, 0xFFA66BFF, Waypoint.Mark.OUTLINE),
                new Waypoint("Half box", 9, 150, 1, 0x805BFFB0, Waypoint.Mark.BOX),
                new Waypoint("Beam", 9, 150, 4, 0xFFFFB05B, Waypoint.Mark.BEAM),
                new Waypoint("Name", 9, 150, 7, 0xFFFFFFFF, Waypoint.Mark.NAME));
        var before = client(() -> service(Waypoints.class).savedOn("hub"));
        context.runOnClient(c -> points.forEach(p -> service(Waypoints.class).put("hub", p)));
        var settings = mod.kernel().settings();
        try {
            context.waitTicks(10);
            SbuClientGameTest.frameShot(context, "sbu-waypoints");
            context.runOnClient(c -> {
                settings.set(WaypointStyle.LABEL_SHADOW, "off");
                settings.set(WaypointStyle.LINE_WIDTH, 6.0);
                settings.set(WaypointStyle.LABEL_OPACITY, 60L);
            });
            context.waitTicks(10);
            SbuClientGameTest.frameShot(context, "sbu-waypoints-shadow");
            context.runOnClient(c -> c.getConnection().sendCommand("sbu waypoint edit"));
            context.waitTicks(15);
            check.accept("/sbu waypoint edit opens the editor", client(() -> screen() instanceof WaypointsScreen));
            context.runOnClient(c -> ((WaypointsScreen) screen()).page().select(1));
            context.waitTicks(5);
            context.takeScreenshot("sbu-waypoint-editor");
            context.runOnClient(c -> ((WaypointsScreen) screen()).page().openExport());
            context.waitTicks(5);
            context.takeScreenshot("sbu-waypoint-export");
            // A place copied from chat, added with the button that has the focus.
            context.runOnClient(c -> {
                c.keyboardHandler.setClipboard("x: 9, y: 150, z: 10 | Copied");
                ((WaypointsScreen) screen()).page().openImport();
            });
            context.waitTicks(5);
            context.takeScreenshot("sbu-waypoint-import");
            check.accept("nothing is added before the button", client(() -> service(Waypoints.class).savedOn("hub").size()) == points.size());
            press(InputConstants.KEY_RETURN);
            check.accept("Enter adds the copied waypoint", client(() -> service(Waypoints.class).savedOn("hub").size()) == points.size() + 1);
        } finally {
            context.runOnClient(c -> {
                for (var setting : List.of(WaypointStyle.LABEL_SHADOW, WaypointStyle.LINE_WIDTH, WaypointStyle.LABEL_OPACITY))
                    settings.reset(setting);
                for (var point : service(Waypoints.class).savedOn("hub"))
                    if (!before.contains(point)) service(Waypoints.class).remove("hub", point.name());
            });
            context.setScreen(() -> null);
        }
    }

    /** Whether it becomes true within five seconds of the game. */
    private boolean soon(java.util.function.BooleanSupplier what) {
        for (int i = 0; i < 100; i++) {
            if (context.computeOnClient(c -> what.getAsBoolean())) return true;
            context.waitTick();
        }
        return false;
    }

    private void health() {
        mob(5, 0.5, "Zombie", "1.2k", "2k");
        mob(5, 3.5, "Zombie", "300", "2k");
        mob(10, -2.5, "Crypt Ghoul", "1.9k", "2k");
        mob(14, 5.5, "Zombie", "900", "2k");
        context.waitTicks(40);
        var settings = mod.kernel().settings();
        try {
            check.accept("four mobs carry a bar " + client(() -> service(Values.class).get(MobHealth.HEALTH_BARS)),
                    client(() -> service(Values.class).get(MobHealth.HEALTH_BARS).orElse(0L) == 4));
            SbuClientGameTest.frameShot(context, "sbu-health-bars");
            // Losing health makes the nearest one the target.
            run("data modify entity @e[tag=sbu_bars,type=armor_stand,x=5,y=151.6,z=0.5,distance=..1,limit=1] CustomName set value \"[Lv90] Zombie 800/2k❤\"");
            check.accept("the mob that lost health is the target", soon(() ->
                    service(Values.class).get(MobHealth.TARGET_HEALTH).orElse(0L) == 800));
            SbuClientGameTest.frameShot(context, "sbu-health-target");
            context.runOnClient(c -> Looks.choose(settings, "lite"));
            context.waitTicks(10);
            SbuClientGameTest.frameShot(context, "sbu-health-bars-lite");
            context.runOnClient(c -> {
                Looks.choose(settings, "overhaul");
                settings.set(MobHealth.NUMBER, "health");
            });
            run("tp @a -1.5 154 0.5 -90 8");
            context.waitTicks(20);
            SbuClientGameTest.frameShot(context, "sbu-health-bars-above");
            context.runOnClient(c -> settings.set(MobHealth.STYLE, "bar"));
            run("tp @a 0.5 150 0.5 -90 0");
            context.waitTicks(20);
            SbuClientGameTest.frameShot(context, "sbu-health-bars-text");
        } finally {
            context.runOnClient(c -> {
                settings.reset(MobHealth.STYLE);
                settings.reset(MobHealth.NUMBER);
            });
            run("kill @e[tag=sbu_bars]");
        }
    }

    private void mob(double x, double z, String name, String health, String most) {
        run("summon cow " + x + " 150 " + z + " {Tags:[\"sbu_bars\"],NoAI:1b,Silent:1b,Rotation:[90f,0f]}");
        run("summon armor_stand " + x + " 151.6 " + z + " {Tags:[\"sbu_bars\"],Marker:1b,Invisible:1b,CustomNameVisible:1b,"
                + "CustomName:\"[Lv90] " + name + " " + health + "/" + most + "❤\"}");
    }

    private void levelBar() {
        boolean creative = client(() -> Minecraft.getInstance().player.getAbilities().instabuild);
        run("gamemode survival @a");
        run("xp set @a 7 levels");
        var settings = mod.kernel().settings();
        context.waitTicks(10);
        context.takeScreenshot("sbu-xp-vanilla");
        context.runOnClient(c -> {
            settings.set(LEVEL_IN_BAR, true);
            var level = GameText.of("SB Level: [302] 45/100 XP");
            mod.session().accept(new Facts.TabList(GameText.of(""), GameText.of(""),
                    List.of(GameText.of("Info"), GameText.of("Profile: Apple"), level)));
        });
        context.waitTicks(10);
        check.accept("the level reaches the game's bar",
                client(() -> service(Values.class).get(XpBar.VALUE).equals(Optional.of(new XpBar(302, 0.45f)))));
        context.takeScreenshot("sbu-xp-level");
        context.runOnClient(c -> settings.reset(LEVEL_IN_BAR));
        if (creative) run("gamemode creative @a");
        context.waitTicks(5);
    }

    private void bazaar() {
        context.runOnClient(c -> {
            TooltipGameTest.prices(mod);
            history(service(Prices.class));
            mod.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        });
        var page = new SimpleContainer(54);
        page.setItem(13, SbuClientGameTest.skyblockItem(Items.REDSTONE, "WITHER_BLOOD", "Wither Blood"));
        try {
            for (String window : List.of("24h", "7d", "30d")) {
                context.runOnClient(c -> mod.kernel().settings().set(
                        Setting.choice("items.bazaar_graph.window", "24h", "6h", "24h", "7d", "30d"), window));
                SbuClientGameTest.open(context, world, page, 6, "Combat ➜ Wither Blood");
                context.waitTicks(10);
                context.takeScreenshot("sbu-bazaar-" + window);
                check.accept("the " + window + " chart has room beside the menu",
                        client(() -> mod.menuExtras().panelBounds()).isPresent());
                if (!window.equals("7d")) continue;
                var at = client(() -> mod.menuExtras().panelBounds()).orElseThrow();
                double gui = client(() -> (double) net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale());
                boolean found = false;
                for (double y = 0.1; y < 1 && !found; y += 0.04) {
                    context.getInput().setCursorPos((at.x() + at.width() * 0.6) * gui, (at.y() + at.height() * y) * gui);
                    context.waitTicks(3);
                    found = client(() -> mod.menuExtras().shownTip().filter(t -> t.name().endsWith(" ago")).isPresent());
                }
                check.accept("a chart column answers the pointer", found);
                context.takeScreenshot("sbu-bazaar-hover");
                context.getInput().setCursorPos(0, 0);
            }
        } finally {
            context.runOnClient(c -> mod.kernel().settings().reset(
                    Setting.choice("items.bazaar_graph.window", "24h", "6h", "24h", "7d", "30d")));
            context.setScreen(() -> null);
            // The server would go on sending the inventory to the chest.
            world.getServer().runOnServer(server ->
                    server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(5);
        }
    }

    /** Forty days of hourly samples, as a player who was always online would have. */
    static void history(Object service) {
        try {
            var field = service.getClass().getDeclaredField("history");
            field.setAccessible(true);
            Object history = field.get(service);
            var sample = java.util.Arrays.stream(history.getClass().getDeclaredMethods())
                    .filter(m -> m.getName().equals("sample")).findFirst().orElseThrow();
            sample.setAccessible(true);
            var make = Class.forName("io.github.maltenn.skyblockultimate.core.price.PackedBook").getDeclaredConstructors()[0];
            make.setAccessible(true);
            Instant now = Instant.now();
            for (int hour = 40 * 24; hour >= 0; hour--) {
                double wave = Math.sin(hour / 9.0) * 90_000 + Math.sin(hour / 70.0) * 200_000;
                Object book = make.newInstance(new double[0], new long[0], 0, (long) (52_000 + 9_000 * Math.cos(hour / 50.0)),
                        (long) (41_000 + 14_000 * Math.sin(hour / 60.0)));
                sample.invoke(history, Map.of("WITHER_BLOOD", new double[] {2_400_000 + wave, 2_200_000 + wave}),
                        Map.of("WITHER_BLOOD", book), now.minus(hour, ChronoUnit.HOURS));
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("The Bazaar history changed shape", e);
        }
    }

    private void sequenceTime(long millis) {
        context.runOnClient(c -> mod.kernel().settings().override(KeyBook.SEQUENCE_MS, millis));
    }

    private void chord(int modifier, int key) {
        context.getInput().holdKey(modifier);
        press(key);
        context.getInput().releaseKey(modifier);
        context.waitTicks(1);
    }

    private void press(int key) {
        context.getInput().pressKey(key);
        context.waitTicks(3);
    }

    private static net.minecraft.client.gui.screens.Screen screen() {
        return net.minecraft.client.Minecraft.getInstance().gui.screen();
    }

    private <T> T service(Class<T> type) {
        return mod.kernel().services().get(type);
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }

    /** Round 17: the carved experience bar and the hotbar block, each only with its choice, and the game's behind it. */
    private void slab() {
        var settings = mod.kernel().settings();
        boolean creative = client(() -> Minecraft.getInstance().player.getAbilities().instabuild);
        run("gamemode survival @a");
        run("item replace entity @a weapon.offhand with minecraft:shield[damage=100]");
        run("item replace entity @a hotbar.1 with minecraft:golden_carrot 12");
        context.waitTicks(8);
        for (VanillaStyle.Area area : List.of(VanillaStyle.Area.XP_BAR, VanillaStyle.Area.HOTBAR)) {
            long before = client(() -> VanillaStyle.frames(area));
            context.waitTicks(4);
            check.accept(area + " is ours", client(() -> VanillaStyle.frames(area)) > before);
        }
        context.takeScreenshot("sbu-slab");
        context.runOnClient(c -> {
            settings.set(VanillaStyle.XP_BAR, "game");
            settings.set(VanillaStyle.HOTBAR, "game");
        });
        context.waitTicks(3);
        long bars = client(() -> VanillaStyle.frames(VanillaStyle.Area.XP_BAR) + VanillaStyle.frames(VanillaStyle.Area.HOTBAR));
        context.waitTicks(4);
        check.accept("the game's own bars come back", bars == client(() -> VanillaStyle.frames(VanillaStyle.Area.XP_BAR)
                + VanillaStyle.frames(VanillaStyle.Area.HOTBAR)));
        context.takeScreenshot("sbu-slab-off");
        context.runOnClient(c -> {
            settings.reset(VanillaStyle.XP_BAR);
            settings.reset(VanillaStyle.HOTBAR);
        });
        run("item replace entity @a weapon.offhand with minecraft:air");
        run("item replace entity @a hotbar.1 with minecraft:air");
        if (creative) run("gamemode creative @a");
        context.waitTicks(4);
    }

    /** A level and a hit are drawn off the crosshair, and wait while a menu is open. */
    private void moments() {
        context.setScreen(() -> null);
        context.waitTicks(3);
        var stage = mod.services().moments();
        long before = client(MomentLayer::frames);
        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(false));
        context.waitTicks(3);
        context.runOnClient(c -> stage.show(new Moment(Kind.LEVEL_UP, "Farming", "49", "50")));
        context.waitTicks(5);
        check.accept("no moment behind a menu", client(MomentLayer::frames) == before);
        context.setScreen(() -> null);
        context.waitTicks(20);
        check.accept("the level shows when the menu closes", client(MomentLayer::frames) > before);
        context.takeScreenshot("sbu-moment-level");
        check.accept("the level is off the crosshair", client(MomentLayer::lastPlace) != null && offCrosshair());
        context.waitTicks(70);
        long level = client(MomentLayer::frames);
        context.waitTicks(4);
        check.accept("the level goes away", client(MomentLayer::frames) == level);
        context.runOnClient(c -> stage.show(new Moment(Kind.BEST_HIT, "Your best hit", "", "12.3M")));
        context.waitTicks(20);
        context.takeScreenshot("sbu-moment-hit");
        check.accept("the hit shows off the crosshair", client(MomentLayer::frames) > level && offCrosshair());
        context.waitTicks(70);
    }

    private boolean offCrosshair() {
        return client(() -> {
            var window = Minecraft.getInstance().getWindow();
            return !MomentLayer.lastPlace().intersects(new Rect(window.getGuiScaledWidth() / 2f - 8,
                    window.getGuiScaledHeight() / 2f - 8, 16, 16));
        });
    }

    /** The death screen has no hotbar and no crosshair behind it, and both are back once it is gone. */
    private void death() {
        long before = client(DeathHud::skipped);
        context.setScreen(() -> new net.minecraft.client.gui.screens.DeathScreen(
                net.minecraft.network.chat.Component.literal("You fell into the void"), false, Minecraft.getInstance().player));
        context.waitTicks(4);
        long hidden = client(DeathHud::skipped);
        check.accept("the death screen hides hotbar and crosshair", hidden > before);
        context.takeScreenshot("sbu-death");
        context.setScreen(() -> null);
        context.waitTicks(2);
        long after = client(DeathHud::skipped);
        context.waitTicks(4);
        check.accept("they are back after it", client(DeathHud::skipped) == after);
    }
}
