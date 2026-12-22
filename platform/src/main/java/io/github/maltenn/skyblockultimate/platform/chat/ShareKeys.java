package io.github.maltenn.skyblockultimate.platform.chat;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.features.mining.HollowsLocations;
import io.github.maltenn.skyblockultimate.features.mining.HollowsShare;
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
    private final KeyMapping catchKey, spotKey, hollowsKey;
    private final Edge hollowsEdge = new Edge();
    private final Edge catchEdge = new Edge();
    private final Edge spotEdge = new Edge();

    public ShareKeys(KeyMapping.Category category) {
        catchKey = register("share_catch", category);
        spotKey = register("share_spot", category);
        hollowsKey = register("share_hollows", category);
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
        boolean hollows = hollowsEdge.press(clicked(hollowsKey), hollowsKey.isDown());
        if (caught || spot) press(client, kernel, session, !caught);
        else if (hollows) pressHollows(client, kernel, session, "");
    }

    static String hollowsToken(String raw) {
        return HollowsShare.token(raw);
    }

    public static void pressHollows(Minecraft client, Kernel kernel, GameSession session, String place) {
        if (client.gui.screen() != null || client.player == null || !session.context().onSkyblock()
                || kernel.features().state(Id.of("mining.hollows_locations")) != FeatureState.ACTIVE
                || !"crystal_hollows".equals(Islands.id(session.values().get(SkyblockValues.ISLAND).orElse("")))) return;
        String token = hollowsToken(kernel.settings().get(HollowsLocations.SHARE_TOKEN));
        open(client, place.isEmpty() ? token : token + " " + place);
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
