package io.github.maltenn.skyblockultimate.core.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Map;

/** Cards that became one with another. Their place in a saved or shared layout goes to the card that is left. */
final class CardMoves {
    /** One Bits card (Marc, 2026-12-28). */
    private static final Map<String, String> MOVED = Map.of("items.cookie_bits", "everyday.bits");

    private CardMoves() {}

    /** One layer of a layout under the ids of now. A layer without an old id comes back as it is. */
    static JsonObject apply(JsonObject layer) {
        JsonObject out = layer;
        for (var move : MOVED.entrySet()) out = move(out, move.getKey(), move.getValue());
        return out;
    }

    private static JsonObject move(JsonObject layer, String old, String now) {
        JsonElement before = layer.get(old), left = layer.get(now);
        // The one the player sees keeps its place. With both in sight it is the one that is left.
        boolean taken = before != null && (left == null || hidden(left) && !hidden(before) || targets(left, old));
        JsonObject out = new JsonObject();
        layer.entrySet().forEach(entry -> {
            String id = entry.getKey();
            if (id.equals(old) || id.equals(now) && taken) return;
            out.add(id, follow(entry.getValue(), old, now, id.equals(now)));
        });
        if (taken) {
            JsonElement card = follow(before, old, now, true);
            if (left != null && !hidden(left) && hidden(card)) {
                card = card.getAsJsonObject().deepCopy();
                card.getAsJsonObject().remove("hidden");
            }
            out.add(now, card);
        }
        return out;
    }

    /** What hung on the old card hangs on the new one. A card never hangs on itself: it goes to its usual place. */
    private static JsonElement follow(JsonElement entry, String old, String now, boolean self) {
        if (!targets(entry, old) && !(self && targets(entry, now))) return entry;
        JsonObject copy = entry.getAsJsonObject().deepCopy();
        copy.addProperty("target", self ? "screen" : "widget:" + now);
        if (self) copy.addProperty("default", true);
        return copy;
    }

    private static boolean targets(JsonElement entry, String id) {
        return entry instanceof JsonObject o && o.get("target") instanceof JsonPrimitive target
                && target.isString() && target.getAsString().equals("widget:" + id);
    }

    private static boolean hidden(JsonElement entry) {
        return entry instanceof JsonObject o && o.get("hidden") instanceof JsonPrimitive hidden && hidden.getAsBoolean();
    }
}
