package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;

/** Accept invite and Send again through the real keyboard, on lines a real server sent. */
final class CommandOfferGameTest {
    private static final Id INVITE = Id.of("everyday.party_invite"), RETRY = Id.of("everyday.command_retry");
    private static final String ACCEPT = "key.skyblockultimate.accept_invite", AGAIN = "key.skyblockultimate.send_again";
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final List<String> sent = new CopyOnWriteArrayList<>();

    CommandOfferGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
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
            invites();
            retry();
        } finally {
            context.getInput().releaseKey(InputConstants.KEY_J);
            bind(-1, -1);
            context.runOnClient(c -> mod.commandKeys().sender.sink = original);
            context.setScreen(() -> null);
            context.waitTicks(12);
        }
    }

    private void invites() {
        invite("Steve");
        context.waitTicks(20);
        check.accept("the invite card shows without a key", shown(INVITE));
        press(InputConstants.KEY_J);
        check.accept("an unbound key accepts nothing " + sent, sent.isEmpty());

        bind(InputConstants.KEY_J, InputConstants.KEY_J);
        context.waitTicks(20);
        press(InputConstants.KEY_J);
        check.accept("one key for both does nothing " + sent, sent.isEmpty());

        bind(InputConstants.KEY_J, InputConstants.KEY_K);
        context.waitTicks(20);
        context.takeScreenshot("sbu-party-invite");
        context.setScreen(() -> new ChatScreen("", false));
        context.waitTicks(3);
        press(InputConstants.KEY_J);
        context.setScreen(() -> null);
        context.waitTicks(20);
        check.accept("typing J in chat accepts nothing " + sent, sent.isEmpty() && shown(INVITE));

        context.getInput().holdKey(InputConstants.KEY_J);
        context.waitTicks(3);
        check.accept("one press accepts the invite " + sent, sent.equals(List.of("party accept Steve")));
        invite("Alex");
        context.waitTicks(20);
        check.accept("holding the key never accepts the next one " + sent, sent.size() == 1 && shown(INVITE));
        context.getInput().releaseKey(InputConstants.KEY_J);
        context.waitTicks(3);
        say("The party invite from Alex has expired.");
        context.waitTicks(10);
        check.accept("an expired invite is gone", !shown(INVITE));
        press(InputConstants.KEY_J);
        check.accept("and its key does nothing " + sent, sent.size() == 1);
    }

    private void retry() {
        sent.clear();
        context.runOnClient(c -> c.getConnection().sendCommand("warp garden"));
        context.waitTicks(3);
        say("You may only use this command after 4s on the server!");
        context.waitTicks(20);
        check.accept("the refused command shows", shown(RETRY));
        context.takeScreenshot("sbu-command-retry");
        context.waitTicks(80);
        check.accept("nothing goes out by itself " + sent, sent.isEmpty());
        press(InputConstants.KEY_K);
        check.accept("one press sends it again " + sent, sent.equals(List.of("warp garden")));
        context.waitTicks(10);
        press(InputConstants.KEY_K);
        check.accept("and only once " + sent, sent.size() == 1 && !shown(RETRY));
    }

    private void invite(String player) {
        say("-----------------------------\n[MVP+] " + player + " has invited you to join their party!\n"
                + "You have 60 seconds to accept. Click here to join!\n-----------------------------");
    }

    /** From the server, through the real packet. */
    private void say(String line) {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
                .sendSystemMessage(Component.literal(line)));
        context.waitTicks(3);
    }

    private void press(int key) {
        context.getInput().pressKey(key);
        context.waitTicks(3);
    }

    private void bind(int accept, int again) {
        context.runOnClient(c -> {
            KeyMapping.get(ACCEPT).setKey(key(accept));
            KeyMapping.get(AGAIN).setKey(key(again));
            KeyMapping.resetMapping();
        });
        context.waitTicks(3);
    }

    private static InputConstants.Key key(int code) {
        return code < 0 ? InputConstants.UNKNOWN : InputConstants.Type.KEYBOARD.getOrCreate(code);
    }

    private boolean shown(Id card) {
        return context.computeOnClient(c -> mod.hud().runtime().onScreen(card));
    }
}
