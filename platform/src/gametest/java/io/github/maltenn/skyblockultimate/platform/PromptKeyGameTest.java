package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.everyday.ChatBridge;
import io.github.maltenn.skyblockultimate.features.everyday.ChatConfirm;
import io.github.maltenn.skyblockultimate.features.everyday.SoundBoard;
import io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.SoundPickerScreen;
import java.net.URI;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

/** Yes and No through the real keyboard, on lines a real server sent; then the sound picker. */
final class PromptKeyGameTest {
    private static final String YES = "key.skyblockultimate.prompt_yes", NO = "key.skyblockultimate.prompt_no";
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final List<String> sent = new CopyOnWriteArrayList<>();

    PromptKeyGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var original = context.computeOnClient(c -> {
            var sink = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().features().refresh();
            return sink;
        });
        try {
            numbers();
            bind(InputConstants.KEY_Y, InputConstants.KEY_N);
            answers();
            hoppity();
            bridge();
            sounds();
        } finally {
            context.runOnClient(c -> mod.commandKeys().sender.sink = original);
            bind(-1, -1);
            context.setScreen(() -> null);
            context.waitTicks(5);
        }
    }

    /** Marc's own example, 2026-12-30: long answers, one number each, in the small box. */
    private void numbers() {
        Component question = Component.literal("Select an option: ").append(choice("[Why are you so cold?]", "/selectnpcoption cold 1"))
                .append(Component.literal(" ")).append(choice("[What can I find in the Glacite Tunnels?]", "/selectnpcoption cold 2"))
                .append(Component.literal(" ")).append(choice("[Why do you enjoy the cold so very much, of all the things down here?]",
                        "/selectnpcoption cold 3")).append(Component.literal(" ")).append(choice("[Bye.]", "/selectnpcoption cold 4"));
        say(question);
        context.waitTicks(10);
        check.accept("a question nobody asked for shows nothing", !shown());
        press(InputConstants.KEY_2);
        check.accept("and leaves the number keys to the hotbar", sent.isEmpty() && slot() == 1);

        int[] sizes = {2, 3, 4};
        for (int scale : sizes) {
            size(scale);
            talk("Cold Enjoyer", "The Glacite Tunnels are cold, and I would not have it any other way. What brings you down here?");
            say(question);
            context.waitTicks(25);
            check.accept("the answers show at size " + scale, shown() && context.computeOnClient(c ->
                    NpcDialogueHost.instance().model().answers().stream().map(a -> a.key()).toList()).equals(List.of("1", "2", "3", "4")));
            context.takeScreenshot("sbu-answers-" + scale);
            press(InputConstants.KEY_7);
            check.accept("a number without an answer is the hotbar's", slot() == 6 && shown());
            press(InputConstants.KEY_3);
            check.accept("one press gives that answer " + sent, sent.equals(List.of("selectnpcoption cold 3")) && slot() == 6);
            context.waitTicks(20);
            check.accept("then the box is gone", !context.computeOnClient(c -> NpcDialogueHost.showing()));
            sent.clear();
        }
        size(2);
        talk("Trevor", "Ready for another hunt?");
        say(offer("n"));
        context.waitTicks(20);
        context.setScreen(() -> new ChatScreen("", false));
        context.waitTicks(5);
        check.accept("answers stay with the chat open", shown());
        press(InputConstants.KEY_1);
        check.accept("a number is typing there " + sent, sent.isEmpty());
        var at = context.computeOnClient(c -> NpcDialogueHost.instance().answerPlaces().getFirst());
        context.getInput().setCursorPos(at.centerX() * 2, at.centerY() * 2);
        context.waitTicks(3);
        context.takeScreenshot("sbu-answers-chat");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        check.accept("a click gives the answer " + sent, sent.equals(List.of("chatprompt n YES")));
        context.setScreen(() -> null);
        sent.clear();

        talk("Trevor", "One more?");
        say(offer("m"));
        context.waitTicks(20);
        press(InputConstants.KEY_ESCAPE);
        check.accept("Escape closes the answers, not the game", !shown() && context.computeOnClient(c -> c.gui.screen() == null));
        context.waitTicks(20);
        press(InputConstants.KEY_1);
        check.accept("and they stay away", !shown() && sent.isEmpty() && slot() == 0);
    }

    private void talk(String who, String text) {
        context.runOnClient(c -> NpcDialogueHost.instance().talkTo(who));
        say(Component.literal("[NPC] " + who + ": " + text));
    }

    private int slot() {
        return context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
    }

    private void size(int scale) {
        context.runOnClient(c -> {
            c.options.guiScale().set(scale);
            c.resizeGui();
        });
        context.waitTicks(5);
    }

    private void answers() {
        say(Component.literal("[NPC] Trevor: Ready for another hunt?"));
        say(offer("a"));
        context.waitTicks(20);
        check.accept("with a Yes key the answers show", shown());
        context.takeScreenshot("sbu-prompt-card");

        context.setScreen(() -> new ChatScreen("", false));
        context.waitTicks(3);
        press(InputConstants.KEY_Y);
        context.setScreen(() -> null);
        context.waitTicks(20);
        check.accept("typing Y in chat answers nothing " + sent, sent.isEmpty() && shown());

        context.getInput().holdKey(InputConstants.KEY_Y);
        context.waitTicks(3);
        check.accept("one press of Yes runs the server's command " + sent, sent.equals(List.of("chatprompt a YES")));
        say(offer("b"));
        context.waitTicks(20);
        check.accept("holding Yes never answers the next question " + sent, sent.size() == 1 && shown());
        context.getInput().releaseKey(InputConstants.KEY_Y);
        context.waitTicks(3);
        press(InputConstants.KEY_N);
        check.accept("No runs the other command " + sent, sent.size() == 2 && sent.get(1).equals("chatprompt b NO"));
        context.waitTicks(5);
        check.accept("answered answers are gone", !shown());

        say(Component.literal("[NPC] Merchant: That will be 500,000 coins. Deal?"));
        say(offer("c"));
        context.waitTicks(20);
        context.takeScreenshot("sbu-prompt-careful");
        press(InputConstants.KEY_Y);
        check.accept("one Yes does not spend coins " + sent, sent.size() == 2);
        context.waitTicks(8);
        context.takeScreenshot("sbu-prompt-again");
        press(InputConstants.KEY_Y);
        check.accept("the second Yes does " + sent, sent.size() == 3 && sent.get(2).equals("chatprompt c YES"));

        // A line written on the client, as another mod can, looks the same but is not the server's.
        context.runOnClient(c -> c.player.sendSystemMessage(offer("forged")));
        context.waitTicks(20);
        press(InputConstants.KEY_N);
        check.accept("a line the server did not send has no answer " + sent, sent.size() == 3);

        say(offer("d"));
        context.waitTicks(20);
        // Any way out counts, as a click on the line does.
        context.runOnClient(c -> c.getConnection().sendCommand("chatprompt d NO"));
        context.waitTicks(5);
        check.accept("a click in chat ends the question", !shown());
        press(InputConstants.KEY_Y);
        check.accept("and leaves nothing to answer " + sent, sent.size() == 3);
    }

    private void hoppity() {
        int before = sent.size();
        say(Component.literal("✆ RING...  ").append(choice("[PICK UP]", "/cb 1-2")));
        say(Component.literal("✆ Hoppity ✆ "));
        context.waitTicks(10);
        check.accept("the later caller names the call", shown() && context.computeOnClient(c ->
                mod.session().values().get(ChatConfirm.SUBJECT).orElse("").equals("Hoppity")
                && NpcDialogueHost.instance().model().speaker().equals("Hoppity")));
        check.accept("the warning never answers a call", sent.size() == before);
        press(InputConstants.KEY_Y);
        check.accept("the shared Yes key still answers once", sent.size() == before + 1
                && sent.getLast().equals("cb 1-2"));
        say(Component.literal("[NPC] Hoppity: ✆ What's up, oBlazin?"));
    }

    private void bridge() {
        context.runOnClient(c -> mod.kernel().settings().set(ChatBridge.BOTS, "GuildBot"));
        try {
            say(Component.literal("§2Guild > §a[VIP] GuildBot §e[Bot]§f: Alex: anyone for F7?"));
            say(Component.literal("§2Guild > §a[VIP] GuildBot §e[Bot]§f: Sam.dev: look ").append(Component.literal(
                    "https://example.com/build").withStyle(s -> s.withClickEvent(
                    new ClickEvent.OpenUrl(URI.create("https://example.com/build"))))).append(Component.literal(" first")));
            say(Component.literal("§3Officer > §a[VIP] GuildBot §e[Bot]§f: Robin » on my way"));
            context.waitTicks(10);
            context.takeScreenshot("sbu-guild-bridge");
        } finally {
            context.runOnClient(c -> mod.kernel().settings().set(ChatBridge.BOTS, ""));
        }
    }

    private void sounds() {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu sound"));
        context.waitTicks(10);
        check.accept("/sbu sound opens the picker", picker());
        context.takeScreenshot("sbu-sounds");
        check.accept("the picker lists the game's sounds",
                context.computeOnClient(c -> ((SoundPickerScreen) c.gui.screen()).page().shown().size() > 500));
        // Our own boxes read key presses, not characters (KeyText).
        for (char c : "experience orb".toCharArray()) {
            context.getInput().pressKey(c == ' ' ? InputConstants.KEY_SPACE : InputConstants.KEY_A + (c - 'a'));
        }
        context.waitTicks(3);
        context.getInput().pressKey(InputConstants.KEY_DOWN);
        context.waitTicks(3);
        context.takeScreenshot("sbu-sounds-search");
        check.accept("typing narrows the list", context.computeOnClient(c -> {
            var page = ((SoundPickerScreen) c.gui.screen()).page();
            return page.search().valueText().equals("experience orb") && !page.shown().isEmpty() && page.shown().size() < 10;
        }));
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(3);
        check.accept("Enter keeps the picked sound", context.computeOnClient(c ->
                mod.kernel().settings().get(SoundBoard.PING)).equals("game:minecraft:entity.experience_orb.pickup"));
        context.runOnClient(c -> mod.kernel().settings().set(SoundBoard.PING, ""));
        context.setScreen(() -> new SettingsScreen(mod.kernel(), mod.hud(), "sound"));
        context.waitTicks(10);
        context.takeScreenshot("sbu-sounds-entry");
        context.runOnClient(c -> {
            var button = ((SettingsScreen) c.gui.screen()).page().soundsButton();
            button.onKey(new io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent(
                    io.github.maltenn.skyblockultimate.core.ui.input.Key.ENTER, 0));
        });
        context.waitTicks(3);
        check.accept("Sounds in the settings opens the picker", picker());
        context.runOnClient(c -> c.gui.screen().onClose());
        context.waitTicks(3);
        check.accept("closing it goes back to the settings", context.computeOnClient(c -> c.gui.screen() instanceof SettingsScreen));
        context.setScreen(() -> null);
    }

    private boolean picker() {
        return context.computeOnClient(c -> c.gui.screen() instanceof SoundPickerScreen);
    }

    private static Component offer(String id) {
        return Component.literal("Click an option: ").withStyle(ChatFormatting.YELLOW)
                .append(choice("§a§l[YES]", "/chatprompt " + id + " YES")).append(Component.literal(" - "))
                .append(choice("§c§l[NO]", "/chatprompt " + id + " NO"));
    }

    private static Component choice(String text, String command) {
        return Component.literal(text).withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand(command)));
    }

    /** From the server, through the real packet. */
    private void say(Component line) {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().sendSystemMessage(line));
        context.waitTicks(3);
    }

    private void press(int key) {
        context.getInput().pressKey(key);
        context.waitTicks(3);
    }

    private void bind(int yes, int no) {
        context.runOnClient(c -> {
            KeyMapping.get(YES).setKey(yes < 0 ? InputConstants.UNKNOWN : InputConstants.Type.KEYBOARD.getOrCreate(yes));
            KeyMapping.get(NO).setKey(no < 0 ? InputConstants.UNKNOWN : InputConstants.Type.KEYBOARD.getOrCreate(no));
            KeyMapping.resetMapping();
        });
        context.waitTicks(3);
    }

    private boolean shown() {
        return context.computeOnClient(c -> NpcDialogueHost.showing() && NpcDialogueHost.instance().model().asking());
    }
}
