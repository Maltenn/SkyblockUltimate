package io.github.maltenn.skyblockultimate.platform;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.ErrorScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.OutOfMemoryScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.reporting.ChatReportScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.server.level.progress.LevelLoadListener;

/**
 * The game's screens a Hypixel player meets on the way in and in the options, in the Overhaul look (the other two
 * looks keep the game's). Part of {@link CritiqueSheets}; pictures only.
 */
final class GameScreenSheet {
    private final ClientGameTestContext context;
    private final int scale;
    private int number;

    GameScreenSheet(ClientGameTestContext context, int scale) {
        this.context = context;
        this.scale = scale;
    }

    /** Before a world is open: the server list, the ways into a server and what goes wrong. */
    void title() {
        context.runOnClient(client -> {
            var list = new ServerList(client);
            list.load();
            for (int i = 0; i < 3; i++) {
                list.add(new ServerData(List.of("Hypixel", "Creative with friends", "Old server").get(i), "server" + i + ".invalid",
                        ServerData.Type.OTHER), false);
            }
            list.save();
            var screen = new JoinMultiplayerScreen(new TitleScreen(false));
            client.gui.setScreen(screen);
            // Answers of our own before the list asks: no test of ours talks to a server.
            for (int i = 0; i < 3; i++) {
                var server = screen.getServers().get(i);
                boolean up = i < 2;
                server.setState(up ? ServerData.State.SUCCESSFUL : ServerData.State.UNREACHABLE);
                server.motd = up ? Component.literal(i == 0 ? "\u00a7aGames for everyone \u00a7c[1.8-26.4]\n\u00a7b\u00a7lSKYBLOCK \u00a7e\u00a7lEVENT" : "A Minecraft Server")
                        : Component.translatable("multiplayer.status.cannot_connect").withColor(0xFFAA0000);
                server.status = up ? Component.literal(i == 0 ? "48213/200000" : "2/20") : Component.empty();
                server.players = up ? new ServerStatus.Players(200, i, List.of()) : null;
                server.ping = 40 + 200L * i;
            }
        });
        double[] row = context.computeOnClient(client -> new double[] {
            client.getWindow().getGuiScaledWidth() / 2.0 * client.getWindow().getGuiScale(), 60.0 * client.getWindow().getGuiScale()});
        context.waitTicks(12);
        shot("server-list");
        context.getInput().setCursorPos(row[0] - 140 * scaleNow(), row[1]);
        context.waitTicks(4);
        shot("server-list-hover");
        context.setScreen(() -> null);
        context.runOnClient(client -> {
            var list = new ServerList(client);
            list.load();
            for (int i = 0; i < 3; i++) {
                var added = list.get("server" + i + ".invalid");
                if (added != null) {
                    list.remove(added);
                }
            }
            list.save();
        });
        var server = new ServerData("Hypixel", "mc.hypixel.net", ServerData.Type.OTHER);
        screen("server-add", () -> new ManageServerScreen(new TitleScreen(false), Component.translatable("manageServer.add.title"), yes -> { }, server));
        screen("server-direct", () -> new DirectJoinServerScreen(new TitleScreen(false), yes -> { }, server));
        screen("connecting", () -> make(ConnectScreen.class, new Class<?>[] {Screen.class, Component.class}, new TitleScreen(false),
                Component.translatable("connect.failed")));
        loading();
        screen("message", () -> new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        screen("popup", () -> new PopupScreen.Builder(new TitleScreen(false), Component.literal("Before you join"))
                .addMessage(Component.literal("This server is not run by the makers of the game."))
                .addButton(Component.literal("Continue"), s -> { }).addButton(Component.literal("Back"), s -> { }).build());
        screen("memory", OutOfMemoryScreen::new);
        screen("error", () -> new ErrorScreen(Component.literal("Something went wrong"), Component.literal("The world could not be read.")));
    }

    /** In a world: what a server asks, and the rest of the options. */
    void world(TestSingleplayerContext world) {
        screen("pack-prompt", () -> prompt(false));
        screen("pack-required", () -> prompt(true));
        screen("link", () -> new ConfirmLinkScreen(yes -> { }, URI.create("https://hypixel.net/skyblock"), false));
        loading();
        screen("skin", () -> new SkinCustomizationScreen(null, Minecraft.getInstance().options));
        screen("chat-options", () -> new ChatOptionsScreen(null, Minecraft.getInstance().options));
        screen("accessibility", () -> new AccessibilityOptionsScreen(null, Minecraft.getInstance().options));
        screen("controls", () -> new ControlsScreen(null, Minecraft.getInstance().options));
        screen("online", () -> new OnlineOptionsScreen(null, Minecraft.getInstance().options));
        screen("packs", () -> new PackSelectionScreen(Minecraft.getInstance().getResourcePackRepository(), packs -> { },
                Minecraft.getInstance().getResourcePackDirectory(), Component.translatable("resourcePack.title")));
        screen("world-options", () -> new WorldOptionsScreen(null, Minecraft.getInstance().level));
        screen("credits", () -> new CreditsAndAttributionScreen(null));
        screen("report", () -> new ChatReportScreen(null, Minecraft.getInstance().getReportingContext(), new UUID(1, 2)));
        screen("book", () -> new BookViewScreen(new BookViewScreen.BookAccess(List.of(
                Component.literal("Rules of the farm\n\nWater every plot. Leave the melons to the visitors, and close the gate behind you."),
                Component.literal("Page two")))));
        context.setScreen(() -> null);
        world.getServer().runCommand("dialog show @a {type:\"minecraft:confirmation\",title:\"Server rules\","
                + "body:{type:\"minecraft:plain_message\",contents:\"Be kind to other players.\"},"
                + "inputs:[{type:\"minecraft:text\",key:\"name\",label:\"Your name\"},{type:\"minecraft:boolean\",key:\"read\",label:\"I read them\"}],"
                + "yes:{label:\"Accept\"},no:{label:\"Decline\"}}");
        context.waitTicks(15);
        shot("dialog");
        context.setScreen(() -> null);
        context.runOnClient(client -> client.gui.toastManager().addToast(new TutorialToast(client.font, TutorialToast.Icons.RECIPE_BOOK,
                Component.literal("Open your inventory"), Component.literal("Press E"), true, 0)));
        context.waitTicks(20);
        shot("tutorial-toast");
        SbuClientGameTest.clearToasts(context);
    }

    /** What stands on the screen on every way between islands. */
    private void loading() {
        screen("loading", GameScreenSheet::loadingScreen);
    }

    /** One that never finishes. */
    static Screen loadingScreen() {
        var tracker = new LevelLoadTracker();
        tracker.start(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS, 100);
        tracker.update(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS, 60, 100);
        return new LevelLoadingScreen(tracker, LevelLoadingScreen.Reason.OTHER);
    }

    /** The question for a server's resource pack; its class belongs to the connection. */
    private static Screen prompt(boolean required) {
        try {
            var listener = Class.forName("net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl");
            Class<?> question = Class.forName(listener.getName() + "$PackConfirmScreen");
            var client = Minecraft.getInstance();
            return (Screen) make(question, new Class<?>[] {listener, Minecraft.class, Screen.class, List.class, boolean.class, Component.class},
                    client.getConnection(), client, null, List.of(), required, Component.literal("The pack shows every SkyBlock item as it is."));
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    private static <T> T make(Class<T> type, Class<?>[] parameters, Object... values) {
        try {
            var constructor = type.getDeclaredConstructor(parameters);
            constructor.setAccessible(true);
            return constructor.newInstance(values);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("could not open " + type, e);
        }
    }

    private double scaleNow() {
        return context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
    }

    private void screen(String name, Supplier<Screen> open) {
        context.setScreen(open);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(12);
        SbuClientGameTest.clearToasts(context);
        shot(name);
    }

    private void shot(String name) {
        context.takeScreenshot(String.format(java.util.Locale.ROOT, "crit-%d-overhaul-game-%02d-%s", scale, ++number, name));
    }
}
