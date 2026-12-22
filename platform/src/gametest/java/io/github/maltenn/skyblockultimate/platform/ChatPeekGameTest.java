package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.features.everyday.ChatPeekKey;
import io.github.maltenn.skyblockultimate.features.everyday.Zoom;
import io.github.maltenn.skyblockultimate.platform.chat.ChatPeekHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;

/** Real keyboard and wheel, in the survival Hub context of InputGameTest. */
final class ChatPeekGameTest {
    private static final int J = InputConstants.KEY_J;
    private static final int Z = InputConstants.KEY_Z;
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.chat_peek.enabled", true);
    private static final Setting<Boolean> ZOOM = Setting.toggle("everyday.zoom.enabled", true);
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    ChatPeekGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(
                save(settings, ENABLED), save(settings, ChatPeekKey.MODE), save(settings, ChatPeekKey.SCROLL),
                save(settings, ZOOM), save(settings, Zoom.MODE), save(settings, Zoom.REMEMBER),
                save(settings, Zoom.LEVEL), save(settings, Zoom.SCROLL),
                binding("chat_peek"), binding("zoom")));
        var screen = context.computeOnClient(c -> c.gui.screen());
        var saved = context.computeOnClient(c -> c.gui.hud.getChat().storeState());
        int slot = slot();
        int offset = offset();
        try {
            context.runOnClient(c -> {
                c.gui.setScreen(null);
                settings.override(ENABLED, true);
                settings.override(ChatPeekKey.MODE, "hold");
                settings.override(ChatPeekKey.SCROLL, true);
                settings.override(ZOOM, true);
                settings.override(Zoom.MODE, "hold");
                settings.override(Zoom.REMEMBER, "off");
                settings.override(Zoom.LEVEL, 4.0);
                settings.override(Zoom.SCROLL, true);
                mod.kernel().features().refresh();
                KeyMapping.get("key.skyblockultimate.chat_peek").setKey(InputConstants.Type.KEYBOARD.getOrCreate(J));
                KeyMapping.get("key.skyblockultimate.zoom").setKey(InputConstants.Type.KEYBOARD.getOrCreate(Z));
                KeyMapping.resetMapping();
                var chat = c.gui.hud.getChat();
                chat.resetChatScroll();
                for (int i = 1; i <= 60; i++) chat.addClientSystemMessage(Component.literal("Peek line " + i));
            });
            context.waitTicks(210);
            int closed = context.computeOnClient(c -> c.gui.hud.getChat().getLinesPerPage());
            check.accept("closed chat uses its closed page", !open() && lines() == closed);
            hold();
            check.accept("peek expands faded chat", open() && lines() > closed);
            context.takeScreenshot("sbu-chat-peek");
            var older = context.computeOnClient(c -> ((ChatStyle.View) c.gui.hud.getChat()).sbu$lines().get(7));
            wheel();
            check.accept("peek scrolls seven lines without moving the hotbar", slot() == slot && bottom() == older);
            context.runOnClient(c -> c.gui.hud.getChat().addClientSystemMessage(Component.literal("Peek line 61")));
            context.waitTicks(2);
            check.accept("arrival preserves the bottom line", bottom() == older && offset() == 8);
            context.getInput().holdKey(InputConstants.KEY_LSHIFT);
            try {
                wheel();
                check.accept("Shift scrolls one line", offset() == 9 && slot() == slot);
            } finally {
                context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
            }
            release();
            check.accept("release restores closed chat at the latest line", !open() && lines() == closed && offset() == 0);
            wheel();
            check.accept("wheel selects a slot again", slot() != slot);

            hold();
            wheel();
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(3);
            check.accept("opening chat keeps the peek position", !open() && offset() == 7);
            release();
            hold();
            context.setScreen(() -> null);
            context.waitTicks(10);
            check.accept("typing through screen close cannot peek", !open());
            release();
            hold();
            check.accept("a fresh press can peek", open());
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(3);
            check.accept("inventory closes peek", !open());
            release();
            hold();
            check.accept("inventory blocks peek", !open());
            release();
            context.setScreen(() -> null);
            context.runOnClient(c -> settings.override(ChatPeekKey.MODE, "toggle"));
            tap();
            check.accept("tap opens peek", open());
            tap();
            check.accept("tap closes peek", !open());

            context.runOnClient(c -> settings.override(ChatPeekKey.MODE, "hold"));
            context.getInput().holdKey(Z);
            hold();
            double before = context.computeOnClient(c -> mod.services().cameraZoom().target());
            wheel();
            check.accept("zoom takes the wheel before peek", open() && offset() == 0 && before == 4
                    && context.computeOnClient(c -> mod.services().cameraZoom().target() > before));
            context.getInput().releaseKey(Z);
            context.waitTicks(3);
            context.runOnClient(c -> settings.override(ChatPeekKey.SCROLL, false));
            int previous = slot();
            wheel();
            check.accept("scroll off leaves the wheel to the hotbar", open() && slot() != previous && offset() == 0);
        } finally {
            context.getInput().releaseKey(J);
            context.getInput().releaseKey(Z);
            context.waitTicks(3);
            context.runOnClient(c -> {
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
                restore.forEach(Runnable::run);
                KeyMapping.resetMapping();
                mod.kernel().features().refresh();
                c.player.getInventory().setSelectedSlot(slot);
                c.gui.setScreen(screen);
                var chat = c.gui.hud.getChat();
                chat.restoreState(saved);
                chat.resetChatScroll();
                chat.scrollChat(offset);
            });
            context.waitTicks(3);
        }
    }

    private static Runnable binding(String name) {
        var key = KeyMapping.get("key.skyblockultimate." + name);
        var bound = KeyMappingHelper.getBoundKeyOf(key);
        return () -> key.setKey(bound);
    }

    private static <T> Runnable save(SettingsStore settings, Setting<T> key) {
        T value = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, value) : () -> settings.clearOverride(key);
    }

    private boolean open() {
        return context.computeOnClient(c -> mod.session().values().get(ChatPeekKey.OPEN).orElseThrow());
    }

    private int slot() {
        return context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
    }

    private int lines() {
        return context.computeOnClient(c -> ((ChatStyle.View) c.gui.hud.getChat()).sbu$visibleLines());
    }

    private int offset() {
        return context.computeOnClient(c -> ((ChatPeekHook.ChatApplied) c.gui.hud.getChat()).sbu$peekScroll());
    }

    private GuiMessage.Line bottom() {
        return context.computeOnClient(c -> {
            var chat = c.gui.hud.getChat();
            return ((ChatStyle.View) chat).sbu$lines().get(((ChatPeekHook.ChatApplied) chat).sbu$peekScroll());
        });
    }

    private void wheel() {
        context.getInput().scroll(1);
        context.waitTicks(3);
    }

    private void hold() {
        context.getInput().holdKey(J);
        context.waitTicks(3);
    }

    private void release() {
        context.getInput().releaseKey(J);
        context.waitTicks(3);
    }

    private void tap() {
        context.getInput().pressKey(J);
        context.waitTicks(3);
    }
}
