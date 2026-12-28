package io.github.maltenn.skyblockultimate.core.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Settings that became one with another (docs/settings-search.md, "One voice"). Runs on the saved values when
 * the settings file is read: what the player chose goes to the setting that does the job now, and the old id
 * is dropped. A move depends on the old id only, so once it is gone nothing happens again. An old choice that
 * had no effect must not get one here.
 *
 * <p>Packs and their backups ({@code core.pack}) hold a part of such a file, also from an older version. They go through
 * the same moves, in {@link #pack} and {@link #backup}: a new move needs a look at both.
 */
final class SettingMoves {
    private static final String STATS = "everyday.extra_stats.", AIR = "fishing.air.", DISTANCE = "performance.distance.";
    private static final List<String> OLD_AIR = List.of(STATS + "air_alert", STATS + "air_alert_seconds", STATS + "air_sound");
    private static final String OLD_DISTANCE = "performance.name_tag_distance", OLD_SLOT = "dungeons.breaker.slot";
    private static final String OLD_TROPHY = "fishing.tracker.trophy_alerts", OLD_GOLD = "fishing.tracker.gold_alerts";
    private static final String OLD_PARTY_FLASH = "everyday.party_full.flash", OLD_CONTEST_FLASH = "garden.contest.flash";
    private static final String FLASH = "everyday.sounds.flash";
    private static final String OLD_COMPACT = "everyday.inventory_hud.compact";
    private static final String TROPHY = "fishing.trophy_collection.catch_alert", GOLD = "fishing.trophy_collection.gold_alert";
    private static final String SLOTS = "dungeons.breaker_slots.enabled", LOOK = "everyday.inventory_hud.look";
    private static final List<String> KINDS = List.of("players", "mobs", "stands", "frames", "items");
    private static final String OLD_COOKIE = "items.cookie_bits.enabled", BITS = "everyday.bits.", BITS_SHOP = BITS + "shop_value";
    private static final List<String> BITS_VOICE = List.of("gain_line", "empty_alert", "drain_alert", "no_cookie_alert",
            "cookie_ending", "cookie_tooltip");
    private static final String FILTER = "everyday.chat_filter.", OLD_REPEAT = "everyday.chat_repeat.";
    /** Chat lines are hidden in Chat filter only (Marc, 2026-12-28). The same switch under another id, with the same default. */
    private static final Map<String, String> TO_FILTER = toFilter();
    /** Names that the old limit left alone and the new one would not. */
    private static final String KEEP = "[lv, slayer";

    private final Map<Id, JsonElement> saved;

    private static Map<String, String> toFilter() {
        var out = new LinkedHashMap<String, String>();
        out.put(OLD_REPEAT + "enabled", FILTER + "repeats");
        for (String key : List.of("window", "adjacent", "blank_lines", "keep_hover", "min_length", "burst")) {
            out.put(OLD_REPEAT + key, FILTER + "repeats_" + key);
        }
        for (String key : List.of("stash_repeats", "stash_min")) out.put("everyday.chat_compact." + key, FILTER + key);
        for (String key : List.of("separators", "lobby", "ability", "ads", "sky_mall", "sacks", "travel", "presence")) {
            out.put("appearance.chat.fold_" + key, FILTER + "tab_" + key);
        }
        return out;
    }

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
        moves.taskbar();
        moves.oneBitsCard();
        moves.chatFilter();
    }

    /** The last change of defaults in {@link #once}. */
    static final int DEFAULTS = 1;

    /**
     * Defaults that changed under something the player had set up. Only for the settings file, and only once: afterwards the
     * same words mean what they say. A pack leaves such settings out, so whoever puts it on keeps their own.
     *
     * @param done the last change this file went through, or null
     */
    static void once(Map<Id, JsonElement> saved, JsonElement done) {
        if (number(done) >= 1) return;
        var moves = new SettingMoves(saved);
        moves.reminders();
        // The chat's look hid lines on its own. It does so through Chat filter now.
        moves.filterForTheRest();
        // Cookie and Bits was on without a word in the file. Whoever turned Bits off had it all the same.
        if (is(saved.get(id(BITS + "enabled")), false)) saved.putIfAbsent(id(OLD_COOKIE), new JsonPrimitive(true));
    }

    /**
     * Reminders of events became off (Marc, 2026-12-28). Whoever had set up when or of what they are reminded keeps the ones
     * that were on for them; a choice that is saved stays what it is.
     */
    private void reminders() {
        String clock = "everyday.event_timers.", contest = "garden.contest.";
        String earlier = text(clock + "remind_earlier");
        boolean chosen = saved.keySet().stream().anyMatch(id -> id.value().startsWith(clock + "remind."))
                || saved.containsKey(id(clock + "remind_seconds")) || number(saved.get(id(clock + "soon_minutes"))) > 0
                || on(clock + "remind", false) || earlier != null && !earlier.isBlank();
        if (chosen && on(clock + "remind", true)) {
            for (String event : List.of("dark_auction", "jacobs_contest", "spooky_festival", "fishing_festival", "traveling_zoo",
                    "jerrys_workshop", "season_of_jerry", "new_year")) {
                saved.putIfAbsent(id(clock + "remind." + event), new JsonPrimitive(true));
            }
        }
        String crops = text(contest + "crops"), medal = text(contest + "medal");
        JsonElement minutes = saved.get(id(contest + "warn_minutes"));
        if (number(minutes) > 0 || minutes == null && (crops != null && !crops.isBlank() || medal != null && !medal.equals("off"))) {
            saved.putIfAbsent(id(contest + "remind"), new JsonPrimitive(true));
        }
        if (on("mining.dailies.cult_anywhere", false)) {
            saved.putIfAbsent(id("mining.dailies.cult_remind_seconds"), new JsonPrimitive(60));
        }
    }

    /**
     * The settings of a pack. A pack names what its maker changed, so what it leaves out was at its default there. Two
     * choices stay under their old id, which the reader does not know: an air warning without a word about Low air,
     * which it could only turn on by a guess, and the name tag distance. That one needs the names which stay visible,
     * and no pack may carry those.
     */
    static Map<String, JsonElement> pack(Map<String, ? extends JsonElement> part) {
        var out = new LinkedHashMap<String, JsonElement>(part);
        var saved = new LinkedHashMap<Id, JsonElement>();
        part.forEach((id, value) -> {
            if (isId(id) && !id.equals(OLD_DISTANCE)) {
                saved.put(id(id), value);
                out.remove(id);
            }
        });
        var moves = new SettingMoves(saved);
        if (!saved.containsKey(id(AIR + "enabled")) && moves.airSpoke()) {
            for (String old : OLD_AIR) {
                JsonElement value = moves.take(old);
                if (value != null) out.put(old, value);
            }
        }
        apply(saved);
        saved.forEach((id, value) -> out.put(id.value(), value));
        return out;
    }

    /**
     * What puts back the settings of a backup, where JSON null stands for a default. The player's settings of now fill in
     * what the backup does not name: the pack left that alone. Only what the pack itself brought under an old id is in
     * them too, moved when the file was read, and goes first. A feature is turned on where the backup names its switch
     * or nobody ever touched it, never against a switch that is off.
     *
     * @param now what the player has stored, which stays as it is
     */
    static SettingsStore.Moved backup(Map<String, JsonElement> part, Map<Id, JsonElement> now) {
        var old = new LinkedHashMap<Id, JsonElement>();
        part.forEach((id, value) -> {
            if (isId(id)) old.put(id(id), value);
        });
        var saved = new HashMap<>(now);
        var lost = new ArrayList<String>();
        var moves = new SettingMoves(saved);
        // One that waits in the file and that the backup does not speak of.
        saved.remove(id(OLD_DISTANCE));
        moves.withoutThePack(old, lost);
        old.forEach((id, value) -> {
            if (value.isJsonNull()) saved.remove(id);
            else saved.put(id, value);
        });
        if (!old.containsKey(id(AIR + "enabled")) && !moves.on(AIR + "enabled", true) && moves.airSpoke()) {
            for (String air : OLD_AIR) if (moves.take(air) != null) lost.add(air);
        }
        if (!old.containsKey(id(DISTANCE + "enabled")) && is(saved.get(id(DISTANCE + "enabled")), false)
                && moves.take(OLD_DISTANCE) != null) lost.add(OLD_DISTANCE);
        apply(saved);
        // It waits in a settings file. Here the backup keeps it.
        if (moves.take(OLD_DISTANCE) != null) lost.add(OLD_DISTANCE);
        var out = new LinkedHashMap<String, JsonElement>();
        old.keySet().forEach(id -> out.put(id.value(), saved.getOrDefault(id, JsonNull.INSTANCE)));
        Stream.concat(saved.keySet().stream(), now.keySet().stream()).distinct().sorted()
                .filter(id -> !old.containsKey(id) && !id.value().equals(OLD_DISTANCE) && !Objects.equals(saved.get(id), now.get(id)))
                .forEach(id -> out.put(id.value(), saved.getOrDefault(id, JsonNull.INSTANCE)));
        return new SettingsStore.Moved(out, lost);
    }

    /**
     * An old id in a backup was changed by the pack, and what the pack chose may have been moved since. Takes that out,
     * or says that nobody can tell it from the player's own choice.
     */
    private void withoutThePack(Map<Id, JsonElement> old, List<String> lost) {
        for (String air : OLD_AIR) {
            // Low air may be on because of the pack, or because the player wants it.
            if (old.containsKey(id(air)) && !is(old.get(id(AIR + "enabled")), false) && on(AIR + "enabled", false)
                    && saved.containsKey(id(AIR + "seconds"))) {
                lost.add(air);
                break;
            }
        }
        String names = text(DISTANCE + "keep_names");
        if (old.containsKey(id(OLD_DISTANCE)) && on(DISTANCE + "enabled", false) && names != null && names.startsWith(KEEP)) {
            if (KINDS.stream().allMatch(kind -> saved.get(id(DISTANCE + kind)) instanceof JsonPrimitive p && p.isNumber() && p.getAsLong() == 0)) {
                String own = ownNames();
                for (String key : List.of("enabled", "where", "name_tags", "keep_names")) take(DISTANCE + key);
                for (String kind : KINDS) take(DISTANCE + kind);
                if (!own.isEmpty()) put(DISTANCE + "keep_names", new JsonPrimitive(own));
            } else {
                // It was on before, with a limit of its own that is gone.
                old.remove(id(OLD_DISTANCE));
                lost.add(OLD_DISTANCE);
            }
        }
        if (old.containsKey(id(OLD_SLOT)) && !is(old.get(id(OLD_SLOT)), false) && !old.containsKey(id(SLOTS)) && !on(SLOTS, true)) {
            lost.add(OLD_SLOT);
        }
        for (String flash : List.of(OLD_PARTY_FLASH, OLD_CONTEST_FLASH)) {
            if (!old.containsKey(id(flash)) || is(old.get(id(flash)), true) || !on(FLASH, false)) continue;
            // The one switch may be on for the other of the two, which the backup knows nothing of.
            if (old.containsKey(id(OLD_PARTY_FLASH)) && old.containsKey(id(OLD_CONTEST_FLASH))) take(FLASH);
            else lost.add(flash);
        }
        if (old.containsKey(id(OLD_COOKIE))) {
            if (!old.containsKey(id(BITS_SHOP))) take(BITS_SHOP);
            // On was its default, and a switch that nobody touched says nothing to the move.
            if (old.get(id(OLD_COOKIE)).isJsonNull()) old.put(id(OLD_COOKIE), new JsonPrimitive(true));
        }
        TO_FILTER.forEach((before, now) -> {
            if (old.containsKey(id(before)) && !old.containsKey(id(now))) take(now);
        });
        if (old.containsKey(id(OLD_TROPHY))) take(TROPHY);
        if (old.containsKey(id(OLD_GOLD)) && on("fishing.tracker.enabled", true)) take(GOLD);
        if (old.containsKey(id(OLD_COMPACT)) && (is(old.get(id(OLD_COMPACT)), true) || "count".equals(text(LOOK)))) take(LOOK);
    }

    /** What the player had typed for Hide far-away things before the move put other names in front. */
    private String ownNames() {
        String names = text(DISTANCE + "keep_names").substring(KEEP.length());
        String before = text("performance.keep_names");
        if (before != null && !before.isBlank() && names.startsWith(", " + before.strip())) names = names.substring(2 + before.strip().length());
        return names.startsWith(", ") ? names.substring(2) : names;
    }

    /** Whether an old air warning is set up that could have spoken. */
    private boolean airSpoke() {
        return OLD_AIR.stream().anyMatch(old -> saved.containsKey(id(old))) && !is(saved.get(id(OLD_AIR.getFirst())), false)
                && on(STATS + "enabled", true);
    }

    /** Speed, air and vitality warned too, but only while Low air was off. Who set that up keeps a warning. */
    private void lowAir() {
        boolean spoke = airSpoke();
        take(OLD_AIR.get(0));
        JsonElement seconds = take(OLD_AIR.get(1));
        JsonElement sound = take(OLD_AIR.get(2));
        if (!spoke || on(AIR + "enabled", true)) return;
        put(AIR + "enabled", new JsonPrimitive(true));
        put(AIR + "seconds", seconds != null ? seconds : new JsonPrimitive(3));
        if (is(sound, false)) put(AIR + "sound", sound);
    }

    /**
     * Hide players and clutter had its own name tag distance, used with "My own numbers" only. It is now the one of
     * Hide far-away things, which is turned on for it with nothing else hidden. Without that preset it had no effect
     * and waits under its old id. Who already hides far-away things on crowded islands only keeps it that way.
     * Crowded islands can have the preset to themselves: then the limit is for those only, and waits where the new
     * one is for every island.
     */
    private void nameTags() {
        String old = "performance.", now = DISTANCE;
        boolean everywhere = "custom".equals(text(old + "preset"));
        if (!everywhere && !"custom".equals(text(old + "preset_busy")) || !on(old + "limits.enabled", true)) return;
        boolean enabled = on(now + "enabled", false);
        if (!everywhere && enabled && "everywhere".equals(text(now + "where"))) return;
        long distance = number(take(OLD_DISTANCE));
        if (distance <= 0) return;
        long own = number(saved.get(id(now + "name_tags")));
        if (!enabled) {
            put(now + "enabled", new JsonPrimitive(true));
            put(now + "where", new JsonPrimitive(everywhere ? "everywhere" : "busy"));
            for (String kind : KINDS) put(now + kind, new JsonPrimitive(0));
            own = 0;
        }
        put(now + "name_tags", new JsonPrimitive(own > 0 ? Math.min(own, distance) : distance));
        var keep = new StringBuilder(KEEP);
        for (String key : new String[] {old + "keep_names", now + "keep_names"}) {
            String names = text(key);
            if (names != null && !names.isBlank()) keep.append(", ").append(names.strip());
        }
        put(now + "keep_names", new JsonPrimitive(keep.toString()));
    }

    /** Two switches for the number on the Dungeonbreaker; the feature's own is left. */
    private void breakerSlot() {
        if (is(take(OLD_SLOT), false)) put(SLOTS, new JsonPrimitive(false));
    }

    /** The notices for Trophy Fish, new ones and every Gold, moved from the Fishing card to Trophy Fish. */
    private void trophyFish() {
        JsonElement alert = take(OLD_TROPHY);
        if (alert != null) saved.putIfAbsent(id(TROPHY), alert);
        JsonElement gold = take(OLD_GOLD);
        if (gold != null && on("fishing.tracker.enabled", true)) {
            saved.putIfAbsent(id(GOLD), gold);
        }
    }

    /** "Small notice with picture" is what every small notice looks like now. */
    private void sackAlert() {
        if ("title".equals(text("items.sack_watch.alert"))) put("items.sack_watch.alert", new JsonPrimitive("toast"));
    }

    /** The inventory on screen has a choice of looks now; one of them was a switch. */
    private void inventoryLook() {
        if (is(take(OLD_COMPACT), true)) {
            saved.putIfAbsent(id(LOOK), new JsonPrimitive("count"));
        }
    }

    /** Two switches for the same flash. One that was on for a feature that is off did nothing. */
    private void taskbar() {
        boolean party = is(take(OLD_PARTY_FLASH), true) && on("everyday.party_full.enabled", true);
        boolean contest = is(take(OLD_CONTEST_FLASH), true) && on("garden.contest.enabled", true);
        if (party || contest) saved.putIfAbsent(id(FLASH), new JsonPrimitive(true));
    }

    /**
     * Cookie and Bits is a part of Bits now. Who had only the first keeps the card and the coins per Bit, and hears
     * nothing of what they had turned off. Who had only the second gets no line on shop items.
     */
    private void oneBitsCard() {
        JsonElement cookie = take(OLD_COOKIE);
        boolean bits = on(BITS + "enabled", true);
        if (is(cookie, false) && bits) {
            saved.putIfAbsent(id(BITS_SHOP), new JsonPrimitive(false));
        } else if (is(cookie, true) && !bits) {
            put(BITS + "enabled", new JsonPrimitive(true));
            put(BITS + "warn_at", new JsonPrimitive(0));
            for (String own : BITS_VOICE) put(BITS + own, new JsonPrimitive(false));
        }
    }

    private void chatFilter() {
        if (on(OLD_REPEAT + "enabled", false)) filterForTheRest();
        TO_FILTER.forEach((old, now) -> {
            JsonElement value = take(old);
            if (value != null) saved.putIfAbsent(id(now), value);
        });
    }

    /** Whoever had Chat filter off keeps chat as it was: it goes on, and none of its own kinds hides anything. */
    private void filterForTheRest() {
        if (!is(saved.get(id(FILTER + "enabled")), false)) return;
        saved.keySet().removeIf(id -> id.value().startsWith(FILTER));
    }

    /** A code or a file made by hand can hold anything. */
    private static boolean isId(String text) {
        try {
            Id.of(text);
            return true;
        } catch (IllegalArgumentException no) {
            return false;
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
