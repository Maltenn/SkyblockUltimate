package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.core.chat.ChatSearchPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.ChatSearchScreen;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatSheet;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The chat search with real keys and clicks: Ctrl+F, the glass, typing, the jump and the hidden lines. */
final class ChatSearchGameTest {
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    ChatSearchGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var saved = client(() -> Minecraft.getInstance().gui.hud.getChat().storeState());
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                mod.kernel().features().refresh();
                var chat = c.gui.hud.getChat();
                chat.addClientSystemMessage(Component.literal("Party > Bob: fdg is here"));
                for (int i = 1; i <= 80; i++) chat.addClientSystemMessage(Component.literal("Search filler " + i));
                var filter = mod.services().chatFilter();
                filter.hiddenLines().clear();
                var hide = filter.add(Id.of("everyday.chat_filter"), line -> Decision.HIDE);
                filter.decide("A hidden sample");
                hide.close();
            });
            chat("half a message");
            control(InputConstants.KEY_F);
            check.accept("Ctrl+F in chat opens the search", client(() -> screen() instanceof ChatSearchScreen));
            press(InputConstants.KEY_F, InputConstants.KEY_D, InputConstants.KEY_G);
            check.accept("typing searches", client(() -> page().shown().size() == 1));
            context.takeScreenshot("sbu-chat-search");
            press(InputConstants.KEY_RETURN);
            check.accept("Enter goes to the line", client(() -> screen() instanceof ChatScreen && inSight("fdg is here")));
            context.takeScreenshot("sbu-chat-search-jump");
            press(InputConstants.KEY_ESCAPE);

            chat("");
            double[] glass = client(ChatSheet::searchCenter);
            check.accept("the glass stands beside the tabs", glass != null);
            if (glass != null) {
                click(glass[0], glass[1]);
                check.accept("a click on the glass opens the search", client(() -> screen() instanceof ChatSearchScreen));
                context.runOnClient(c -> page().showHidden(true));
                context.waitTicks(3);
                check.accept("hidden lines are listed", client(() -> page().shown().size() == 1));
                context.takeScreenshot("sbu-chat-search-hidden");
                press(InputConstants.KEY_ESCAPE);
                check.accept("Escape returns to the chat", client(() -> screen() instanceof ChatScreen));
            }
            context.setScreen(() -> null);
            context.runOnClient(c -> c.getConnection().sendCommand("sbu chat search filler 80"));
            context.waitTicks(5);
            check.accept("/sbu chat search looks for its words", client(() -> screen() instanceof ChatSearchScreen
                    && page().shown().stream().anyMatch(line -> line.text().equals("Search filler 80"))));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                mod.services().chatFilter().hiddenLines().clear();
                c.gui.hud.getChat().restoreState(saved);
            });
        }
    }

    private void chat(String typed) {
        context.setScreen(() -> new ChatScreen(typed, false));
        context.waitTicks(5);
    }

    private static boolean inSight(String text) {
        var chat = Minecraft.getInstance().gui.hud.getChat();
        var lines = ((ChatStyle.View) chat).sbu$lines();
        int from = ((io.github.maltenn.skyblockultimate.platform.chat.ChatPeekHook.ChatApplied) chat).sbu$peekScroll();
        return lines.stream().skip(from).limit(chat.getLinesPerPage())
                .anyMatch(line -> line.parent().content().getString().contains(text));
    }

    private void control(int key) {
        context.getInput().holdKey(InputConstants.KEY_LCONTROL);
        try {
            press(key);
        } finally {
            context.getInput().releaseKey(InputConstants.KEY_LCONTROL);
        }
        context.waitTicks(3);
    }

    private void press(int... keys) {
        for (int key : keys) {
            context.getInput().pressKey(key);
            context.waitTicks(2);
        }
    }

    private void click(double x, double y) {
        double scale = client(() -> (double) Minecraft.getInstance().getWindow().getGuiScale());
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }

    private static ChatSearchPage page() {
        return ((ChatSearchScreen) screen()).page();
    }

    private static Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
