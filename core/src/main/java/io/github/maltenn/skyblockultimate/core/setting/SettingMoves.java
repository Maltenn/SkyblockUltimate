package io.github.maltenn.skyblockultimate.core.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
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
    private static final String QUEST = "combat.quest_cleanup.", OLD_PUFFS = QUEST + "spawn_puffs", SPAWN = "combat.spawn_effects.enabled";
    private static final String FLASH = "everyday.sounds.flash";
    private static final String OLD_COMPACT = "everyday.inventory_hud.compact";
    private static final String TROPHY = "fishing.trophy_collection.catch_alert", GOLD = "fishing.trophy_collection.gold_alert";
    private static final String SLOTS = "dungeons.breaker_slots.enabled", LOOK = "everyday.inventory_hud.look";
    /** "Hide bobbers in crowds", which is a part of Less clutter while fishing now, and what each setting is called there. */
    private static final String CROWD = "performance.fishing.", CLUTTER = "fishing.clutter.";
    private static final Map<String, String> CROWDS = Map.of("crowd", "crowd", "crowd_fishing", "crowd_fishing",
            "keep_players", "keep_players", "hook_particle_radius", "hook_particle_radius", "measure", "measure",
            "linger_seconds", "linger_seconds", "bobbers", "other_bobbers", "chum", "chum", "particle_ids", "particle_ids");
    /** The Wardrobe and Loadouts are two menus. What each does was not kept apart before {@link #WARDROBE_APART}. */
    private static final String LOADOUTS = "items.loadouts.", WARDROBE = "items.wardrobe.";
    private static final List<String> TO_WARDROBE = List.of("complete", "favourites.armor", "favourites.equipment");
    /** The craft plan, which is a part of the shopping list now, and what keeps its name and meaning there. */
    private static final String PLAN = "items.supercraft_presets.", LIST = "items.shopping_list.";
    private static final List<String> TO_LIST = List.of("bazaar_click", "tooltip", "lore_minutes", "remember");
    private static final String FOLLOWED = LIST + "follow_plans";
    /**
     * How far a settings file has come with moves that cannot tell from an id whether they were made: that id is still in
     * use. The file says so only where such an id is in it. Older versions skip the key, because it is no id.
     */
    static final String DONE_KEY = "_moves";
    private static final int WARDROBE_APART = 1, DONE = WARDROBE_APART;
    private static final List<String> STILL_USED = List.of(LOADOUTS + "enabled", LOADOUTS + "numbers",
            LOADOUTS + "highlight_equipped", WARDROBE + "enabled");
    private static final List<String> KINDS = List.of("players", "mobs", "stands", "frames", "items");
    private static final String OLD_COOKIE = "items.cookie_bits.enabled", BITS = "everyday.bits.", BITS_SHOP = BITS + "shop_value";
    private static final List<String> BITS_VOICE = List.of("gain_line", "empty_alert", "drain_alert", "no_cookie_alert",
            "cookie_ending", "cookie_tooltip");
    private static final String FILTER = "everyday.chat_filter.", OLD_REPEAT = "everyday.chat_repeat.";
    /** Chat lines are hidden in Chat filter only (Marc, 2026-12-28). The same switch under another id, with the same default. */
    private static final Map<String, String> TO_FILTER = toFilter();
    /** What the player typed in for dyes counts for every drop now, with the same range and default. */
    private static final String OLD_FIND = "everyday.dyes.magic_find", FIND = "everyday.drop_odds.magic_find";
    private static final String PIXELS = "appearance.look.pixels", OPACITY = "appearance.style.card_opacity";
    /** Names that the old limit left alone and the new one would not. */
    private static final String KEEP = "[lv, slayer";

    /** One choice of how a thing is marked, in place of a switch for its name and one for walls ({@code api.world.MarkStyle}). */
    private record Mark(String id, String standard, String name, boolean named, String walls, boolean through) {
        static Mark named(String id, String standard, String name, boolean was) {
            return new Mark(id, standard, name, was, null, false);
        }

        Mark walls(String old, boolean was) {
            return new Mark(id, standard, name, named, old, was);
        }
    }

    /** The old switches with their old defaults, and the choice with its new one. */
    private static final List<Mark> MARKS = marks();
    private static final String PLANTS = "foraging.plants.";
    /** Switches of an outline, with the old switch of the name beside it. */
    private static final Map<String, String> NAME_ALONE = Map.of(
            "dungeons.starred.outline", "dungeons.starred.labels",
            "everyday.jerry_marker.outline", "everyday.jerry_marker.label",
            "fishing.trophy_spots.sulphur_box", "fishing.trophy_spots.labels");

    private final Map<Id, JsonElement> saved;

    private static List<Mark> marks() {
        var out = new ArrayList<Mark>();
        for (String was : List.of("combat.atoms.labels", "dungeons.room_marks.labels", "dungeons.starred.labels",
                "everyday.jerry_marker.label", "fishing.thunder_sparks.labels", "fishing.trophy_spots.labels", "foraging.capsule.label",
                "foraging.critters.labels", "foraging.floor_drops.label", "foraging.invisibug.labels", "mining.commission_target.labels",
                "world.rift_blobbercysts.label", "world.rift_orbs.label")) {
            out.add(Mark.named(mark(was), MarkStyle.OUTLINE, was, true));
        }
        for (String was : List.of("combat.vanquisher.labels", "dungeons.livid.label", "fishing.rare_highlight.label",
                "foraging.queen_ant.label", "world.diana_rare.labels")) {
            out.add(Mark.named(mark(was), MarkStyle.NAME, was, true));
        }
        out.add(Mark.named("combat.special_mobs.mark", MarkStyle.OUTLINE, "combat.special_mobs.label", false));
        out.add(Mark.named("dungeons.door_keys.mark", MarkStyle.BOTH, "dungeons.door_keys.labels", true));
        out.add(Mark.named("mining.treasure_chests.mark", MarkStyle.NAME, "mining.treasure_chests.label", true)
                .walls("mining.treasure_chests.through_walls", false));
        out.add(Mark.named("mining.tunnel_gems.mark", MarkStyle.OUTLINE, "mining.tunnel_gems.labels", true)
                .walls("mining.tunnel_gems.through_walls", false));
        out.add(Mark.named("world.diana_burrows.mark", MarkStyle.NAME, "world.diana_burrows.labels", true)
                .walls("world.diana_burrows.through_walls", false));
        out.add(new Mark("foraging.safari.spot_mark", MarkStyle.WALLS, null, false, "foraging.safari.spots_through_walls", true));
        out.add(new Mark("garden.farm_start.mark", MarkStyle.WALLS, null, false, "garden.farm_start.through_walls", true));
        out.add(new Mark("mining.mineshaft_marks.mark", MarkStyle.BOTH, null, false, "mining.mineshaft_marks.through_walls", true));
        out.add(new Mark("mining.hollows_veins.mark", MarkStyle.OUTLINE, null, false, "mining.hollows_veins.through_walls", false));
        out.add(new Mark("world.hoppity_eggs.mark", MarkStyle.OUTLINE, null, false, "world.hoppity_eggs.through_walls", false));
        return List.copyOf(out);
    }

    private static String mark(String old) {
        return old.substring(0, old.lastIndexOf('.')) + ".mark";
    }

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

    /** The settings file itself: the moves below, and what a look got new. A pack or a backup keeps the values it has. */
    static void file(Map<Id, JsonElement> saved, int done) {
        if (done < WARDROBE_APART) new SettingMoves(saved).wardrobeApart();
        apply(saved);
        new SettingMoves(saved).pixelLite();
    }

    /** What to write as {@link #DONE_KEY}, 0 for nothing. */
    static int done(Map<Id, JsonElement> saved) {
        return STILL_USED.stream().anyMatch(id -> saved.containsKey(id(id))) ? DONE : 0;
    }

    /**
     * Round 17: Lite draws the game's own screens and containers too, on more see-through cards. Choosing a look writes
     * its values, so whoever wore Lite has the old ones stored. Each that is still Lite's old one follows, once:
     * {@code appearance.look.pixels} says it is done, also for a look chosen since.
     */
    private void pixelLite() {
        if (!"lite".equals(text("appearance.look")) || saved.containsKey(id(PIXELS))) return;
        for (String surface : List.of("appearance.style.vanilla_menus", "appearance.surface.containers")) {
            if (is(saved.get(id(surface)), false)) take(surface);
        }
        if (number(saved.get(id(OPACITY))) == 85) put(OPACITY, new JsonPrimitive(73));
        put(PIXELS, new JsonPrimitive(true));
    }

    static void apply(Map<Id, JsonElement> saved) {
        var moves = new SettingMoves(saved);
        moves.wardrobe();
        moves.lowAir();
        moves.nameTags();
        moves.breakerSlot();
        moves.trophyFish();
        moves.sackAlert();
        moves.inventoryLook();
        moves.taskbar();
        moves.fishingCrowd();
        moves.shoppingList();
        moves.oneBitsCard();
        moves.chatFilter();
        moves.oneMarkChoice();
        moves.spawnPuffs();
        JsonElement find = moves.take(OLD_FIND);
        if (find != null) saved.putIfAbsent(id(FIND), find);
    }

    /** The last change of defaults in {@link #once}. */
    static final int DEFAULTS = 5;

    /**
     * Defaults that changed under something the player had set up. Only for the settings file, and only once: afterwards the
     * same words mean what they say. A pack leaves such settings out, so whoever puts it on keeps their own.
     *
     * @param done the last change this file went through, or null
     */
    static void once(Map<Id, JsonElement> saved, JsonElement done) {
        var moves = new SettingMoves(saved);
        if (number(done) < 2) moves.calmGuards();
        if (number(done) < 3) moves.fewerGuards();
        if (number(done) < 4) moves.keptNames();
        if (number(done) < 5) moves.chosenWarnings();
        if (number(done) >= 1) return;
        moves.reminders();
        // The chat's look hid lines on its own. It does so through Chat filter now.
        moves.filterForTheRest();
        // Cookie and Bits was on without a word in the file. Whoever turned Bits off had it all the same.
        if (is(saved.get(id(BITS + "enabled")), false)) saved.putIfAbsent(id(OLD_COOKIE), new JsonPrimitive(true));
    }

    /**
     * Item protection asked about every legendary item, every drop the Museum missed and most dungeon drops (Marc,
     * 2026-12-29). Who has the old defaults stored gets the new ones; any other choice stays.
     */
    private void calmGuards() {
        if ("legendary".equals(text("items.protection.min_rarity"))) take("items.protection.min_rarity");
        if (is(saved.get(id("items.museum.guard")), true)) take("items.museum.guard");
        if (number(saved.get(id("items.dungeon_salvage.keep_quality"))) == 45) take("items.dungeon_salvage.keep_quality");
    }

    /**
     * Using, crafting, salvaging and trading an item ask nothing any more (Marc, 2026-12-30: "it even asks me before I drink
     * a god potion"). A stored old default follows; other limits and lists stay.
     */
    private void fewerGuards() {
        for (String on : List.of("items.protect_use.enabled", "items.quick_craft.enabled", "items.protection.salvage",
                "items.protection.trade", "items.dungeon_salvage.guard")) {
            if (is(saved.get(id(on)), true)) take(on);
        }
        if (number(saved.get(id("items.protection.sell_min_loss"))) == 100_000) take("items.protection.sell_min_loss");
        if ("Recombobulator 3000, Booster Cookie".equals(text("items.bulk_sell.keep"))) take("items.bulk_sell.keep");
    }

    /**
     * The warnings before a slayer boss and before a new egg became off (Marc, 2026-12-30). Whoever had set one up keeps it;
     * a choice that is saved stays what it is.
     */
    private void chosenWarnings() {
        String soon = "combat.slayer.spawn_soon", egg = "world.hoppity_eggs.warn";
        for (String on : List.of(soon, egg)) {
            if (saved.keySet().stream().anyMatch(id -> id.value().startsWith(on + "_"))) {
                saved.putIfAbsent(id(on), new JsonPrimitive(true));
            }
        }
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
        if (old.containsKey(id(CROWD + "enabled")) && !is(old.get(id(CROWD + "enabled")), true)
                && !old.containsKey(id(CLUTTER + "enabled")) && on(CLUTTER + "enabled", false)) {
            // On because of the pack, or because the player wants it: nobody can tell.
            lost.add(CROWD + "enabled");
        }
        CROWDS.forEach((from, to) -> {
            if (old.containsKey(id(CROWD + from)) && !old.containsKey(id(CLUTTER + to))) take(CLUTTER + to);
        });
        for (String key : TO_WARDROBE) {
            if (old.containsKey(id(LOADOUTS + key)) && !old.containsKey(id(WARDROBE + key))) take(WARDROBE + key);
        }
        for (String key : TO_LIST) {
            // Off as a whole, the plan wrote nothing on ingredients either.
            boolean named = old.containsKey(id(PLAN + key)) || key.equals("tooltip") && old.containsKey(id(PLAN + "enabled"));
            if (named && !old.containsKey(id(LIST + key))) take(LIST + key);
        }
        if (old.containsKey(id(OLD_COOKIE))) {
            if (!old.containsKey(id(BITS_SHOP))) take(BITS_SHOP);
            // On was its default, and a switch that nobody touched says nothing to the move.
            if (old.get(id(OLD_COOKIE)).isJsonNull()) old.put(id(OLD_COOKIE), new JsonPrimitive(true));
        }
        TO_FILTER.forEach((before, now) -> {
            if (old.containsKey(id(before)) && !old.containsKey(id(now))) take(now);
        });
        if (old.containsKey(id(OLD_FIND)) && !old.containsKey(id(FIND))) take(FIND);
        for (Mark mark : MARKS) {
            boolean name = mark.name() != null && old.containsKey(id(mark.name()));
            boolean walls = mark.walls() != null && old.containsKey(id(mark.walls()));
            // Only the half that the pack changed goes back.
            if ((name || walls) && !old.containsKey(id(mark.id()))) {
                String now = now(mark);
                mark(mark, name ? MarkStyle.named(mark.standard()) : MarkStyle.named(now),
                        walls ? MarkStyle.throughWalls(mark.standard()) : MarkStyle.throughWalls(now));
            }
        }
        if (old.containsKey(id(OLD_TROPHY))) take(TROPHY);
        if (old.containsKey(id(OLD_PUFFS)) && !old.containsKey(id(SPAWN)) && is(saved.get(id(SPAWN)), false)) take(SPAWN);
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
     * Two features hid the bobbers of others, one while you fish and one in a crowd. Who had the second keeps exactly
     * what it hid. Who had both keeps the sum of them. One that was off moves only where that turns nothing on or over.
     */
    private void fishingCrowd() {
        boolean crowd = is(take(CROWD + "enabled"), true), clutter = on(CLUTTER + "enabled", false);
        String when = Objects.requireNonNullElse(text(CROWD + "when"), "auto").replace("auto", "crowd");
        boolean chosen = take(CROWD + "when") != null;
        var old = new HashMap<String, JsonElement>();
        CROWDS.forEach((from, to) -> {
            JsonElement value = take(CROWD + from);
            if (value != null) old.put(to, value);
        });
        if (!crowd) {
            if (clutter) return;
            old.forEach((to, value) -> saved.putIfAbsent(id(CLUTTER + to), value));
            if (chosen) saved.putIfAbsent(id(CLUTTER + "when"), new JsonPrimitive(when));
            return;
        }
        if (!clutter) {
            // What the other one had set did nothing, and what it alone could do stays off.
            saved.keySet().removeIf(id -> id.value().startsWith(CLUTTER));
            put(CLUTTER + "enabled", new JsonPrimitive(true));
            put(CLUTTER + "when", new JsonPrimitive(when));
            for (String more : List.of("particles", "sounds", "tadgang_tags")) put(CLUTTER + more, new JsonPrimitive(false));
            // Its default: alone, your own cast hid nothing.
            put(CLUTTER + "crowd_fishing", new JsonPrimitive(1));
            old.forEach((to, value) -> put(CLUTTER + to, value));
            return;
        }
        String now = Objects.requireNonNullElse(text(CLUTTER + "when"), "fishing");
        if (!now.equals("always") && !when.equals("fishing")) put(CLUTTER + "when", new JsonPrimitive(when));
        for (String hides : List.of("other_bobbers", "chum")) {
            if (!is(old.remove(hides), false)) take(CLUTTER + hides);
        }
        // The other one started with the cast, whoever was there.
        old.remove("crowd_fishing");
        if (old.remove("linger_seconds") instanceof JsonPrimitive p && p.isNumber()) {
            JsonElement own = saved.get(id(CLUTTER + "linger_seconds"));
            if (p.getAsLong() > (own == null ? 20 : number(own))) put(CLUTTER + "linger_seconds", p);
        }
        if (old.remove("particle_ids") instanceof JsonPrimitive p && p.isString()) {
            String own = text(CLUTTER + "particle_ids");
            put(CLUTTER + "particle_ids", new JsonPrimitive(own == null || own.isBlank() ? p.getAsString() : own + "," + p.getAsString()));
        }
        old.forEach((to, value) -> put(CLUTTER + to, value));
    }

    /** Favorite sets and the pages for /wd stood under Loadouts, but are the Wardrobe's. */
    private void wardrobe() {
        for (String key : TO_WARDROBE) {
            JsonElement value = take(LOADOUTS + key);
            if (value != null) saved.putIfAbsent(id(WARDROBE + key), value);
        }
    }

    /**
     * Loadouts put its numbers and marks on the sets of the Wardrobe too, and listed them while the Wardrobe was off. Now
     * each does its own menu. Who had turned something off there does not get it back, and who had only Loadouts on keeps
     * numbers, marks and the plain list in the Wardrobe, without what the Wardrobe has beyond that.
     */
    private void wardrobeApart() {
        boolean loadouts = on(LOADOUTS + "enabled", true), any = false;
        for (String key : List.of("numbers", "highlight_equipped", "complete")) {
            boolean did = loadouts && on(LOADOUTS + key, true);
            if (!did) saved.putIfAbsent(id(WARDROBE + key), new JsonPrimitive(false));
            any |= did;
        }
        boolean listed = loadouts && on(LOADOUTS + "panel", true);
        if (on(WARDROBE + "enabled", true) || !any && !listed) return;
        put(WARDROBE + "enabled", new JsonPrimitive(true));
        for (String more : List.of("hover", "model", "page_buttons", "worn_check", "hide_empty", "hide_locked")) {
            put(WARDROBE + more, new JsonPrimitive(false));
        }
        put(WARDROBE + "view", new JsonPrimitive("all"));
        put(WARDROBE + "panel", new JsonPrimitive(listed));
        JsonElement rows = saved.get(id(LOADOUTS + "panel_rows"));
        if (rows == null) take(WARDROBE + "panel_rows");
        else put(WARDROBE + "panel_rows", rows);
    }

    /**
     * Two lists of things to get, the buy list and the craft plan, are one. The targets of the plan wait under a hidden id,
     * from where every profile's list takes them once. Who had turned the buy list off but used the plan gets the list with
     * only what the plan did. Everyone else keeps the buy list as it was set, and a plan that was off brings nothing new.
     */
    private void shoppingList() {
        boolean plan = on(PLAN + "enabled", true), list = on(LIST + "enabled", true), followed = on(FOLLOWED, true);
        boolean panel = plan && on(PLAN + "panel", true);
        String goals = text(PLAN + "targets"), amounts = text(PLAN + "amounts");
        boolean aims = goals != null && !goals.isBlank(), checks = panel && amounts != null && !amounts.isBlank();
        for (String key : List.of("enabled", "panel", "targets", "amounts")) take(PLAN + key);
        take(FOLLOWED);
        JsonElement cost = take(PLAN + "cost"), rows = take(PLAN + "hud_rows"), line = take(PLAN + "done_alert");
        JsonElement depth = take(PLAN + "depth");
        for (String key : TO_LIST) {
            JsonElement value = take(PLAN + key);
            if (value != null) saved.putIfAbsent(id(LIST + key), value);
        }
        if (!plan) put(LIST + "tooltip", new JsonPrimitive(false));
        if (aims) put(LIST + "plans", new JsonPrimitive(goals));
        if (checks) put(LIST + "amounts", new JsonPrimitive(amounts));
        if (!plan || !aims && !checks) return;
        if (list) {
            if (panel && is(saved.get(id(LIST + "menu_panel")), false)) take(LIST + "menu_panel");
            String own = text(LIST + "items");
            if (aims && !followed && (own == null || own.isBlank())) put(LIST + "make", new JsonPrimitive("craft"));
            return;
        }
        put(LIST + "enabled", new JsonPrimitive(true));
        put(LIST + "make", new JsonPrimitive("craft"));
        put(LIST + "menu_panel", new JsonPrimitive(panel));
        for (String more : List.of("bazaar_panel", "sign")) put(LIST + more, new JsonPrimitive(false));
        if (cost != null) put(LIST + "cost", cost);
        if (rows != null) put(LIST + "rows", rows);
        if (line != null) put(LIST + "done_line", line);
        // The list counts the item itself as a step.
        put(LIST + "depth", new JsonPrimitive((depth instanceof JsonPrimitive p && p.isNumber() ? p.getAsLong() : 2) + 1));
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

    /** Particles where a boss spawns are a feature of their own, on by default. Who had chosen to see them still does. */
    private void spawnPuffs() {
        if (is(take(OLD_PUFFS), false) && on(QUEST + "enabled", false)) saved.putIfAbsent(id(SPAWN), new JsonPrimitive(false));
    }

    private void chatFilter() {
        if (on(OLD_REPEAT + "enabled", false)) filterForTheRest();
        TO_FILTER.forEach((old, now) -> {
            JsonElement value = take(old);
            if (value != null) saved.putIfAbsent(id(now), value);
        });
    }

    /**
     * A name or an outline through walls was a switch each, mostly on. Most things have only an outline now (Marc,
     * 2026-12-30), so a switch that was never touched, or that says what was the default anyway, asks for nothing. One that
     * the player had turned the other way still counts.
     */
    private void oneMarkChoice() {
        for (Mark mark : MARKS) {
            JsonElement name = mark.name() == null ? null : take(mark.name());
            JsonElement walls = mark.walls() == null ? null : take(mark.walls());
            String now = now(mark);
            boolean named = MarkStyle.named(now), through = MarkStyle.throughWalls(now);
            if (is(name, !mark.named())) named = !mark.named();
            if (is(walls, !mark.through())) through = !mark.through();
            if (named != MarkStyle.named(now) || through != MarkStyle.throughWalls(now)) mark(mark, named, through);
        }
    }

    /** Names went off by default. Who had asked for them, or had nothing else to see, keeps them. */
    private void keptNames() {
        // The nearest three plants had a name. A number of their own says that the player wanted names, or none.
        long plants = number(saved.get(id(PLANTS + "labels")));
        if (plants > 0 && plants != 3) saved.putIfAbsent(id(PLANTS + "mark"), new JsonPrimitive(MarkStyle.NAME));
        NAME_ALONE.forEach((box, name) -> {
            // With the outline off the name was all there was, and the new default would draw nothing.
            if (is(saved.get(id(box)), false) && !is(saved.get(id(name)), false)) {
                saved.putIfAbsent(id(mark(name)), new JsonPrimitive(MarkStyle.NAME));
            }
        });
    }

    private String now(Mark mark) {
        String now = text(mark.id());
        return now == null ? mark.standard() : now;
    }

    private void mark(Mark mark, boolean named, boolean through) {
        String style = MarkStyle.of(named, through);
        if (style.equals(mark.standard())) take(mark.id());
        else put(mark.id(), new JsonPrimitive(style));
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
