package io.github.maltenn.skyblockultimate.platform.chat;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;

public final class ShareKeys {
    private static final Id FEATURE = Id.of("fishing.share_key");
    private static final Setting<String> CATCH = Setting.text("fishing.share_key.catch_token", "!catch");
    private static final Setting<String> SPOT = Setting.text("fishing.share_key.spot_token", "!spot");
    private final KeyMapping catchKey, spotKey;
    private final Edge catchEdge = new Edge();
    private final Edge spotEdge = new Edge();

    public ShareKeys(KeyMapping.Category category) {
        catchKey = register("share_catch", category);
        spotKey = register("share_spot", category);
    }

    private static KeyMapping register(String name, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate." + name,
                InputConstants.UNKNOWN.getValue(), category));
    }

    static final class Edge {
        private boolean held;

        boolean press(boolean clicked, boolean down) {
            boolean fresh = clicked && !held;
            held = down && (held || clicked);
            return fresh;
        }
    }

    private static boolean clicked(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        return pressed;
    }

    public void tick(Minecraft client, Kernel kernel, GameSession session) {
        boolean caught = catchEdge.press(clicked(catchKey), catchKey.isDown());
        boolean spot = spotEdge.press(clicked(spotKey), spotKey.isDown());
        if (caught || spot) press(client, kernel, session, !caught);
    }

    public static void press(Minecraft client, Kernel kernel, GameSession session, boolean spot) {
        if (client.gui.screen() != null || client.player == null || !session.context().onSkyblock()
                || kernel.features().state(FEATURE) != FeatureState.ACTIVE) return;
        open(client, token(kernel.settings().get(CATCH), kernel.settings().get(SPOT), spot));
    }

    static String token(String catchSetting, String spotSetting, boolean spot) {
        String caught = valid(catchSetting, "!catch");
        if (!spot) return caught;
        String location = valid(spotSetting, "!spot");
        if (!caught.equalsIgnoreCase(location)) return location;
        return caught.equalsIgnoreCase("!spot") ? "!fishspot" : "!spot";
    }

    private static String valid(String raw, String fallback) {
        String value = raw.strip();
        return value.isEmpty() || value.equalsIgnoreCase("!here") || value.startsWith("/")
                || value.length() > 256 || value.contains("§") || value.chars().anyMatch(Character::isWhitespace)
                ? fallback : value;
    }

    static void open(Minecraft client, String token) {
        var chat = new ChatScreen(token, false);
        client.gui.setScreen(chat);
        // InputHints runs first. Block vanilla submission when a warning offers no edit.
        ScreenKeyboardEvents.allowKeyPress(chat).register((screen, event) ->
                !event.isConfirmation() || !(chat.getFocused() instanceof EditBox field)
                        || !field.getValue().strip().equalsIgnoreCase(token));
    }
}
