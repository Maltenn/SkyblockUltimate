package io.github.maltenn.skyblockultimate.core.presence;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.presence.PresenceActivity;
import java.util.List;

final class DiscordPayloads {
    private DiscordPayloads() {}

    static String handshake(String id) {
        JsonObject hello = new JsonObject();
        hello.addProperty("v", 1);
        hello.addProperty("client_id", id);
        return hello.toString();
    }

    static String activity(String details, String state, String large, String small, long start, String island,
            List<PresenceActivity.Button> buttons) {
        JsonObject activity = new JsonObject();
        field(activity, "details", details);
        field(activity, "state", state);
        if (start > 0) {
            JsonObject time = new JsonObject();
            time.addProperty("start", start);
            activity.add("timestamps", time);
        }
        JsonObject assets = new JsonObject();
        assets.addProperty("large_image", !large.isEmpty() && DiscordApp.IMAGES.contains(island) ? island : "logo");
        field(assets, "large_text", large);
        assets.addProperty("small_image", "logo");
        field(assets, "small_text", small.isEmpty() ? "Skyblock Ultimate" : small);
        activity.add("assets", assets);
        if (!buttons.isEmpty()) {
            JsonArray links = new JsonArray();
            for (var button : buttons) {
                JsonObject link = new JsonObject();
                link.addProperty("label", button.label());
                link.addProperty("url", button.url());
                links.add(link);
            }
            activity.add("buttons", links);
        }
        return activity.toString();
    }

    private static void field(JsonObject object, String key, String text) {
        String value = text.strip();
        int length = value.codePointCount(0, value.length());
        if (length >= 2) object.addProperty(key, length <= 128 ? value
                : value.substring(0, value.offsetByCodePoints(0, 127)) + "\u2026");
    }

    static String command(String payload, long nonce) {
        JsonObject args = new JsonObject();
        args.addProperty("pid", ProcessHandle.current().pid());
        if (payload != null) args.add("activity", JsonParser.parseString(payload));
        JsonObject request = new JsonObject();
        request.addProperty("cmd", "SET_ACTIVITY");
        request.add("args", args);
        request.addProperty("nonce", Long.toString(nonce));
        return request.toString();
    }
}
