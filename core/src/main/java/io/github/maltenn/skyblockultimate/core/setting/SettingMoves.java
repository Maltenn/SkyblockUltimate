package io.github.maltenn.skyblockultimate.core.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import java.util.Map;

/**
 * Settings that became one with another (docs/settings-search.md, "One voice"). Runs on the saved values when
 * the settings file is read: what the player chose goes to the setting that does the job now, and the old id
 * is dropped. A move depends on the old id only, so once it is gone nothing happens again. An old choice that
 * had no effect must not get one here.
 */
final class SettingMoves {
    private final Map<Id, JsonElement> saved;

    private SettingMoves(Map<Id, JsonElement> saved) {
        this.saved = saved;
    }

    static void apply(Map<Id, JsonElement> saved) {
        var moves = new SettingMoves(saved);
        moves.lowAir();
        moves.nameTags();
        moves.breakerSlot();
        moves.trophyFish();
        moves.sackAlert();
        moves.inventoryLook();
    }

    /** Speed, air and vitality warned too, but only while Low air was off. Who set that up keeps a warning. */
    private void lowAir() {
        String old = "everyday.extra_stats.";
        JsonElement alert = take(old + "air_alert");
        JsonElement seconds = take(old + "air_alert_seconds");
        JsonElement sound = take(old + "air_sound");
        boolean chosen = alert != null || seconds != null || sound != null;
        if (!chosen || is(alert, false) || !on(old + "enabled", true) || on("fishing.air.enabled", true)) return;
        put("fishing.air.enabled", new JsonPrimitive(true));
        put("fishing.air.seconds", seconds != null ? seconds : new JsonPrimitive(3));
        if (is(sound, false)) put("fishing.air.sound", sound);
    }

    /**
     * Hide players and clutter had its own name tag distance, used with "My own numbers" only. It is now the one of
     * Hide far-away things, which is turned on for it with nothing else hidden. Without that preset it had no effect
     * and waits under its old id. Who already hides far-away things on crowded islands only keeps it that way.
     * Crowded islands can have the preset to themselves: then the limit is for those only, and waits where the new
     * one is for every island.
     */
    private void nameTags() {
        String old = "performance.", now = "performance.distance.";
        boolean everywhere = "custom".equals(text(old + "preset"));
        if (!everywhere && !"custom".equals(text(old + "preset_busy")) || !on(old + "limits.enabled", true)) return;
        boolean enabled = on(now + "enabled", false);
        if (!everywhere && enabled && "everywhere".equals(text(now + "where"))) return;
        long distance = number(take(old + "name_tag_distance"));
        if (distance <= 0) return;
        long own = number(saved.get(id(now + "name_tags")));
        if (!enabled) {
            put(now + "enabled", new JsonPrimitive(true));
            put(now + "where", new JsonPrimitive(everywhere ? "everywhere" : "busy"));
            for (String kind : new String[] {"players", "mobs", "stands", "frames", "items"}) {
                put(now + kind, new JsonPrimitive(0));
            }
            own = 0;
        }
        put(now + "name_tags", new JsonPrimitive(own > 0 ? Math.min(own, distance) : distance));
        // Names that the old limit left alone and the new one would not.
        var keep = new StringBuilder("[lv, slayer");
        for (String key : new String[] {old + "keep_names", now + "keep_names"}) {
            String names = text(key);
            if (names != null && !names.isBlank()) keep.append(", ").append(names.strip());
        }
        put(now + "keep_names", new JsonPrimitive(keep.toString()));
    }

    /** Two switches for the number on the Dungeonbreaker; the feature's own is left. */
    private void breakerSlot() {
        if (is(take("dungeons.breaker.slot"), false)) put("dungeons.breaker_slots.enabled", new JsonPrimitive(false));
    }

    /** The notices for Trophy Fish, new ones and every Gold, moved from the Fishing card to Trophy Fish. */
    private void trophyFish() {
        JsonElement alert = take("fishing.tracker.trophy_alerts");
        if (alert != null) saved.putIfAbsent(id("fishing.trophy_collection.catch_alert"), alert);
        JsonElement gold = take("fishing.tracker.gold_alerts");
        if (gold != null && on("fishing.tracker.enabled", true)) {
            saved.putIfAbsent(id("fishing.trophy_collection.gold_alert"), gold);
        }
    }

    /** "Small notice with picture" is what every small notice looks like now. */
    private void sackAlert() {
        if ("title".equals(text("items.sack_watch.alert"))) put("items.sack_watch.alert", new JsonPrimitive("toast"));
    }

    /** The inventory on screen has a choice of looks now; one of them was a switch. */
    private void inventoryLook() {
        if (is(take("everyday.inventory_hud.compact"), true)) {
            saved.putIfAbsent(id("everyday.inventory_hud.look"), new JsonPrimitive("count"));
        }
    }

    private static Id id(String id) {
        return Id.of(id);
    }

    private JsonElement take(String id) {
        return saved.remove(id(id));
    }

    private void put(String id, JsonElement value) {
        saved.put(id(id), value);
    }

    private static boolean is(JsonElement value, boolean wanted) {
        return value instanceof JsonPrimitive p && p.isBoolean() && p.getAsBoolean() == wanted;
    }

    private boolean on(String id, boolean byDefault) {
        return saved.get(id(id)) instanceof JsonPrimitive p && p.isBoolean() ? p.getAsBoolean() : byDefault;
    }

    private String text(String id) {
        return saved.get(id(id)) instanceof JsonPrimitive p && p.isString() ? p.getAsString() : null;
    }

    private static long number(JsonElement value) {
        return value instanceof JsonPrimitive p && p.isNumber() ? p.getAsLong() : 0;
    }
}
