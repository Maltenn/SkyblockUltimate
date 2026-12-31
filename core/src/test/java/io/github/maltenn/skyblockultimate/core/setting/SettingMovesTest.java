package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What a player saved keeps its effect after two settings became one (docs/settings-search.md, "One voice"). */
class SettingMovesTest {
    /** Loads the file as the game does and compares what it would save. A second load must change nothing. */
    private static void moves(String saved, String expected) {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var store = new SettingsStore(thread);
        store.loadJson("{\"_version\":1" + (saved.isEmpty() ? "" : "," + saved) + "}");
        var wanted = JsonParser.parseString("{\"_version\":1,\"_defaults\":5" + (expected.isEmpty() ? "" : "," + expected) + "}");
        assertEquals(wanted, JsonParser.parseString(store.toJson()));
        var again = new SettingsStore(thread);
        again.loadJson(store.toJson());
        assertEquals(wanted, JsonParser.parseString(again.toJson()));
    }

    @Test
    void nothingSavedStaysNothing() {
        moves("", "");
        moves("\"addon.other\":3", "\"addon.other\":3");
    }

    /** Item protection asks far less since 2026-12-29. */
    @Test
    void storedDefaultsOfItemProtectionFollow() {
        String old = "\"items.protection.min_rarity\":\"legendary\",\"items.museum.guard\":true,"
                + "\"items.dungeon_salvage.keep_quality\":45";
        moves(old, "");
        moves("\"_defaults\":1," + old, "");
        moves("\"_defaults\":3," + old, old);
        String own = "\"items.protection.min_rarity\":\"epic\",\"items.protection.min_value\":1000000,"
                + "\"items.dungeon_salvage.keep_quality\":40";
        moves(own, own);
        String second = "\"items.protect_use.enabled\":true,\"items.quick_craft.enabled\":true,"
                + "\"items.protection.salvage\":true,\"items.protection.trade\":true,\"items.dungeon_salvage.guard\":true,"
                + "\"items.protection.sell_min_loss\":100000,\"items.bulk_sell.keep\":\"Recombobulator 3000, Booster Cookie\"";
        moves("\"_defaults\":2," + second, "");
        moves("\"_defaults\":3," + second, second);
        String chosen = "\"items.protect_use.enabled\":false,\"items.protection.sell_min_loss\":50000,"
                + "\"items.bulk_sell.keep\":\"Recombobulator 3000\"";
        moves("\"_defaults\":2," + chosen, chosen);
    }

    private static final String EIGHT = """
            "everyday.event_timers.remind.dark_auction":true,"everyday.event_timers.remind.jacobs_contest":true,
            "everyday.event_timers.remind.spooky_festival":true,"everyday.event_timers.remind.fishing_festival":true,
            "everyday.event_timers.remind.traveling_zoo":true,"everyday.event_timers.remind.jerrys_workshop":true,
            "everyday.event_timers.remind.season_of_jerry":true,"everyday.event_timers.remind.new_year":true""";

    /** The warnings before a slayer boss and before a new egg are off by default since 2026-12-30. */
    @Test
    void whoSetUpAWarningKeepsIt() {
        String soon = "\"combat.slayer.spawn_soon_kills\":10", egg = "\"world.hoppity_eggs.warn_minutes\":5";
        for (String done : List.of("", "\"_defaults\":4,")) {
            moves(done + soon, soon + ",\"combat.slayer.spawn_soon\":true");
            moves(done + egg, egg + ",\"world.hoppity_eggs.warn\":true");
            moves(done + soon + ",\"combat.slayer.spawn_soon\":false", soon + ",\"combat.slayer.spawn_soon\":false");
        }
        moves("\"_defaults\":5," + soon, soon);
        moves("", "");
    }

    /** Every reminder of an event is off by default since 2026-12-28. */
    @Test
    void whoSetUpRemindersKeepsThem() {
        for (String own : List.of("\"everyday.event_timers.remind_seconds\":120", "\"everyday.event_timers.soon_minutes\":10",
                "\"everyday.event_timers.remind_earlier\":\"dark auction 5m\"", "\"everyday.event_timers.remind\":true",
                "\"everyday.event_timers.remind.hoppitys_hunt\":true")) {
            moves(own, own + "," + EIGHT);
        }
        moves("\"everyday.event_timers.remind.new_year\":false",
                EIGHT.replace("new_year\":true", "new_year\":false"));
        for (String none : List.of("\"everyday.event_timers.remind\":false,\"everyday.event_timers.remind_seconds\":120",
                "\"everyday.event_timers.soon_minutes\":0", "\"everyday.event_timers.remind_earlier\":\" \"",
                "\"everyday.event_timers.shown\":3")) {
            moves(none, none);
        }
    }

    @Test
    void whoChoseCropsKeepsTheContestReminder() {
        for (String own : List.of("\"garden.contest.crops\":\"Wheat\"", "\"garden.contest.medal\":\"gold\"",
                "\"garden.contest.warn_minutes\":5")) {
            moves(own, own + ",\"garden.contest.remind\":true");
        }
        for (String none : List.of("\"garden.contest.crops\":\"\"", "\"garden.contest.medal\":\"off\"",
                "\"garden.contest.crops\":\"Wheat\",\"garden.contest.warn_minutes\":0")) {
            moves(none, none);
        }
    }

    @Test
    void whoIsRemindedOfTheCultElsewhereStillIs() {
        moves("\"mining.dailies.cult_anywhere\":true",
                "\"mining.dailies.cult_anywhere\":true,\"mining.dailies.cult_remind_seconds\":60");
        moves("\"mining.dailies.cult_anywhere\":true,\"mining.dailies.cult_remind_seconds\":0",
                "\"mining.dailies.cult_anywhere\":true,\"mining.dailies.cult_remind_seconds\":0");
    }

    /** From the next save on, a time alone turns nothing on. */
    @Test
    void theNewDefaultsAreGoneThroughOnlyOnce() {
        String own = "\"_defaults\":1,\"everyday.event_timers.remind_seconds\":120,\"garden.contest.crops\":\"Wheat\"";
        moves(own, own.substring(own.indexOf(',') + 1));
    }

    @Test
    void whatLoadoutsKeptForTheWardrobeMovesThere() {
        moves("""
                "items.loadouts.complete":false,"items.loadouts.favourites.armor":"1,4","items.loadouts.favourites.equipment":"2",
                "items.loadouts.favourites.loadouts":"3"
                """, """
                "items.wardrobe.complete":false,"items.wardrobe.favourites.armor":"1,4","items.wardrobe.favourites.equipment":"2",
                "items.loadouts.favourites.loadouts":"3"
                """);
        moves("\"items.loadouts.numbers\":false", """
                "_moves":1,"items.loadouts.numbers":false,"items.wardrobe.numbers":false
                """);
    }

    @Test
    void theCraftPlanMovesIntoTheShoppingList() {
        moves("""
                "items.shopping_list.items":"WHEAT:3","items.supercraft_presets.targets":"HYPERION:1","items.supercraft_presets.amounts":"64",
                "items.supercraft_presets.bazaar_click":false,"items.supercraft_presets.lore_minutes":5,"items.supercraft_presets.depth":1,
                "items.supercraft_presets.hud_rows":3,"items.shopping_list.menu_panel":false
                """, """
                "items.shopping_list.items":"WHEAT:3","items.shopping_list.plans":"HYPERION:1","items.shopping_list.amounts":"64",
                "items.shopping_list.bazaar_click":false,"items.shopping_list.lore_minutes":5
                """);
        // Off, it brings nothing new, but what was typed is not lost.
        moves("""
                "items.supercraft_presets.enabled":false,"items.supercraft_presets.targets":"HYPERION","items.supercraft_presets.amounts":"64"
                """, """
                "items.shopping_list.tooltip":false,"items.shopping_list.plans":"HYPERION"
                """);
        moves("\"items.shopping_list.enabled\":false,\"items.supercraft_presets.panel\":false", "\"items.shopping_list.enabled\":false");
        moves("""
                "items.shopping_list.follow_plans":false,"items.supercraft_presets.targets":"HYPERION"
                """, """
                "items.shopping_list.plans":"HYPERION","items.shopping_list.make":"craft"
                """);
    }

    @Test
    void whoUsedOnlyTheCraftPlanKeepsWhatItDid() {
        moves("""
                "items.shopping_list.enabled":false,"items.supercraft_presets.targets":"HYPERION:2","items.supercraft_presets.cost":false,
                "items.supercraft_presets.hud_rows":3,"items.supercraft_presets.depth":1,"items.supercraft_presets.done_alert":false
                """, """
                "items.shopping_list.enabled":true,"items.shopping_list.plans":"HYPERION:2","items.shopping_list.cost":false,
                "items.shopping_list.rows":3,"items.shopping_list.depth":2,"items.shopping_list.done_line":false,
                "items.shopping_list.make":"craft","items.shopping_list.menu_panel":true,"items.shopping_list.bazaar_panel":false,
                "items.shopping_list.sign":false
                """);
    }

    @Test
    void aBackupTakesBackWhatAPackSaidAboutTheCraftPlan() {
        var now = new LinkedHashMap<Id, JsonElement>();
        now.put(Id.of("items.shopping_list.tooltip"), new JsonPrimitive(false));
        var back = SettingMoves.backup(Map.of("items.supercraft_presets.enabled", JsonNull.INSTANCE), now);
        assertEquals(JsonNull.INSTANCE, back.values().get("items.shopping_list.tooltip"));
    }

    @Test
    void whoTurnedLoadoutsOffGetsNoNumbersInTheWardrobe() {
        moves("\"items.loadouts.enabled\":false", """
                "_moves":1,"items.loadouts.enabled":false,"items.wardrobe.numbers":false,
                "items.wardrobe.highlight_equipped":false,"items.wardrobe.complete":false
                """);
        // Turned off in this version, it says nothing about the Wardrobe any more.
        moves("\"_moves\":1,\"items.loadouts.enabled\":false", "\"_moves\":1,\"items.loadouts.enabled\":false");
        moves("\"_moves\":1,\"items.wardrobe.enabled\":false", "\"_moves\":1,\"items.wardrobe.enabled\":false");
    }

    @Test
    void whoHadOnlyLoadoutsKeepsNumbersAndTheListInTheWardrobe() {
        moves("\"items.wardrobe.enabled\":false,\"items.loadouts.panel_rows\":20", """
                "_moves":1,"items.wardrobe.enabled":true,"items.loadouts.panel_rows":20,"items.wardrobe.panel_rows":20,
                "items.wardrobe.view":"all","items.wardrobe.panel":true,"items.wardrobe.hover":false,"items.wardrobe.model":false,
                "items.wardrobe.page_buttons":false,"items.wardrobe.worn_check":false,"items.wardrobe.hide_empty":false,
                "items.wardrobe.hide_locked":false
                """);
        moves("\"items.wardrobe.enabled\":false,\"items.loadouts.enabled\":false", """
                "_moves":1,"items.wardrobe.enabled":false,"items.loadouts.enabled":false,"items.wardrobe.numbers":false,
                "items.wardrobe.highlight_equipped":false,"items.wardrobe.complete":false
                """);
    }

    @Test
    void theInventoryThatWasACountStaysOne() {
        moves("\"everyday.inventory_hud.compact\":true", "\"everyday.inventory_hud.look\":\"count\"");
        moves("\"everyday.inventory_hud.compact\":false", "");
    }

    @Test
    void theAirWarningThatSpokeWhileLowAirWasOffIsLowAirNow() {
        moves("""
                "fishing.air.enabled":false,"everyday.extra_stats.air_alert_seconds":7,"everyday.extra_stats.air_sound":false
                """, """
                "fishing.air.enabled":true,"fishing.air.seconds":7,"fishing.air.sound":false
                """);
        moves("""
                "fishing.air.enabled":false,"everyday.extra_stats.air_alert":true
                """, """
                "fishing.air.enabled":true,"fishing.air.seconds":3
                """);
    }

    @Test
    void anAirWarningThatNeverSpokeGetsNoVoice() {
        moves("\"everyday.extra_stats.air_alert_seconds\":7", "");
        moves("\"fishing.air.seconds\":9,\"everyday.extra_stats.air_sound\":false", "\"fishing.air.seconds\":9");
        moves("\"fishing.air.enabled\":false,\"everyday.extra_stats.air_alert\":false", "\"fishing.air.enabled\":false");
        moves("""
                "fishing.air.enabled":false,"everyday.extra_stats.enabled":false,"everyday.extra_stats.air_alert":true
                """, """
                "fishing.air.enabled":false,"everyday.extra_stats.enabled":false
                """);
        moves("\"fishing.air.enabled\":false", "\"fishing.air.enabled\":false");
    }

    @Test
    void theNameTagDistanceMovesAndHidesNothingElse() {
        moves("""
                "performance.preset":"custom","performance.name_tag_distance":40,"performance.keep_names":"Alex"
                """, """
                "performance.preset":"custom","performance.keep_names":"Alex","performance.distance.enabled":true,
                "performance.distance.where":"everywhere","performance.distance.players":0,"performance.distance.mobs":0,
                "performance.distance.stands":0,"performance.distance.frames":0,"performance.distance.items":0,
                "performance.distance.name_tags":40,"performance.distance.keep_names":"[lv, slayer, Alex"
                """);
    }

    @Test
    void aNameTagDistanceForCrowdedIslandsStaysOnThem() {
        String busy = "\"performance.preset\":\"light\",\"performance.preset_busy\":\"custom\",";
        moves(busy + "\"performance.name_tag_distance\":40", busy + """
                "performance.distance.enabled":true,
                "performance.distance.where":"busy","performance.distance.players":0,"performance.distance.mobs":0,
                "performance.distance.stands":0,"performance.distance.frames":0,"performance.distance.items":0,
                "performance.distance.name_tags":40,"performance.distance.keep_names":"[lv, slayer"
                """);
        String far = busy + "\"performance.distance.enabled\":true,\"performance.distance.where\":\"everywhere\",";
        moves(far + "\"performance.name_tag_distance\":40", far + "\"performance.name_tag_distance\":40");
    }

    @Test
    void theStricterNameTagDistanceWins() {
        String on = "\"performance.preset\":\"custom\",\"performance.distance.enabled\":true,";
        String keep = ",\"performance.distance.keep_names\":\"[lv, slayer\"";
        moves(on + "\"performance.distance.name_tags\":24,\"performance.name_tag_distance\":40",
                on + "\"performance.distance.name_tags\":24" + keep);
        moves(on + "\"performance.distance.name_tags\":64,\"performance.name_tag_distance\":40",
                on + "\"performance.distance.name_tags\":40" + keep);
        moves(on + "\"performance.name_tag_distance\":40", on + "\"performance.distance.name_tags\":40" + keep);
    }

    @Test
    void aNameTagDistanceWithoutEffectWaits() {
        for (String same : new String[] {"\"performance.name_tag_distance\":40",
                "\"performance.preset\":\"light\",\"performance.name_tag_distance\":40",
                "\"performance.preset\":\"custom\",\"performance.limits.enabled\":false,\"performance.name_tag_distance\":40"}) {
            moves(same, same);
        }
        moves("\"performance.preset\":\"custom\",\"performance.name_tag_distance\":0", "\"performance.preset\":\"custom\"");
    }

    @Test
    void aNameTagDistanceForCrowdedIslandsStaysThere() {
        String busy = "\"performance.preset\":\"light\",\"performance.preset_busy\":\"custom\"";
        moves(busy + ",\"performance.name_tag_distance\":40", busy + """
                ,"performance.distance.enabled":true,"performance.distance.where":"busy","performance.distance.players":0,
                "performance.distance.mobs":0,"performance.distance.stands":0,"performance.distance.frames":0,
                "performance.distance.items":0,"performance.distance.name_tags":40,
                "performance.distance.keep_names":"[lv, slayer"
                """);
        String wide = busy + ",\"performance.distance.enabled\":true,\"performance.distance.where\":\"everywhere\"";
        moves(wide + ",\"performance.name_tag_distance\":40", wide + ",\"performance.name_tag_distance\":40");
    }

    @Test
    void theOtherMoves() {
        moves("\"dungeons.breaker.slot\":false", "\"dungeons.breaker_slots.enabled\":false");
        moves("\"dungeons.breaker.slot\":true,\"dungeons.breaker_slots.enabled\":false",
                "\"dungeons.breaker_slots.enabled\":false");
        moves("\"fishing.tracker.trophy_alerts\":false", "\"fishing.trophy_collection.catch_alert\":false");
        moves("\"fishing.tracker.gold_alerts\":true", "\"fishing.trophy_collection.gold_alert\":true");
        moves("\"fishing.tracker.gold_alerts\":true,\"fishing.trophy_collection.gold_alert\":false",
                "\"fishing.trophy_collection.gold_alert\":false");
        moves("\"fishing.tracker.enabled\":false,\"fishing.tracker.gold_alerts\":true", "\"fishing.tracker.enabled\":false");
        moves("\"combat.quest_cleanup.enabled\":true,\"combat.quest_cleanup.spawn_puffs\":false",
                "\"combat.quest_cleanup.enabled\":true,\"combat.spawn_effects.enabled\":false");
        moves("\"combat.quest_cleanup.spawn_puffs\":false", "");
        moves("\"everyday.dyes.magic_find\":240", "\"everyday.drop_odds.magic_find\":240");
        moves("\"everyday.dyes.magic_find\":240,\"everyday.drop_odds.magic_find\":300", "\"everyday.drop_odds.magic_find\":300");
        moves("\"items.sack_watch.alert\":\"title\"", "\"items.sack_watch.alert\":\"toast\"");
        moves("\"items.sack_watch.alert\":\"chat\"", "\"items.sack_watch.alert\":\"chat\"");
    }

    @Test
    void whoWoreLiteGetsItsNewSurfacesOnce() {
        String look = "\"appearance.look\":\"lite\"", done = ",\"appearance.look.pixels\":true";
        String old = ",\"appearance.style.vanilla_menus\":false,\"appearance.surface.containers\":false,\"appearance.style.card_opacity\":85";
        moves(look + old, look + ",\"appearance.style.card_opacity\":73" + done);
        // The player's own numbers stay, and so does whatever was chosen since.
        moves(look + ",\"appearance.surface.containers\":false,\"appearance.style.card_opacity\":60",
                look + ",\"appearance.style.card_opacity\":60" + done);
        moves(look + old + done, look + old + done);
        moves("\"appearance.look\":\"classic\"" + old, "\"appearance.look\":\"classic\"" + old);
        moves(old.substring(1), old.substring(1));
    }

    @Test
    void aPackKeepsTheLiteItWasMadeWith() {
        Map<String, JsonElement> pack = Map.of("appearance.look", new JsonPrimitive("lite"),
                "appearance.surface.containers", new JsonPrimitive(false));
        assertEquals(pack, SettingMoves.pack(pack));
    }

    @Test
    void twoSwitchesForTheTaskbarAreOne() {
        String on = "\"everyday.sounds.flash\":true";
        moves("\"everyday.party_full.flash\":true", on);
        moves("\"garden.contest.flash\":true,\"everyday.party_full.flash\":false", on);
        moves("\"garden.contest.flash\":false", "");
        moves("\"everyday.sounds.flash\":false,\"garden.contest.flash\":true", "\"everyday.sounds.flash\":false");
        // It flashed for nothing while its feature was off.
        moves("\"garden.contest.enabled\":false,\"garden.contest.flash\":true", "\"garden.contest.enabled\":false");
        moves("\"garden.contest.enabled\":false,\"garden.contest.flash\":true,\"everyday.party_full.flash\":true",
                "\"garden.contest.enabled\":false," + on);
    }

    @Test
    void aPackKeepsItsFlash() {
        JsonElement yes = new JsonPrimitive(true);
        assertEquals(Map.of("everyday.sounds.flash", yes), SettingMoves.pack(Map.of("garden.contest.flash", yes)));
    }

    @Test
    void aBackupTakesTheFlashOfAPackBackOnlyWhenItIsSure() {
        JsonElement yes = new JsonPrimitive(true);
        var now = Map.of(Id.of("everyday.sounds.flash"), yes);
        var party = new LinkedHashMap<String, JsonElement>();
        party.put("everyday.party_full.flash", JsonNull.INSTANCE);
        var one = SettingMoves.backup(party, now);
        assertEquals(List.of("everyday.party_full.flash"), one.lost());
        party.put("garden.contest.flash", JsonNull.INSTANCE);
        var both = SettingMoves.backup(party, now);
        assertEquals(List.of(), both.lost());
        assertEquals(JsonNull.INSTANCE, both.values().get("everyday.sounds.flash"));
        party.put("garden.contest.flash", yes);
        var kept = SettingMoves.backup(party, now);
        assertEquals(yes, kept.values().getOrDefault("everyday.sounds.flash", yes));
    }

    /** Off for whoever never touched them since 2026-12-28. A saved choice is a choice. */
    @Test
    void soundsAndAlertsThatWereChosenStay() {
        for (String own : List.of("combat.slayer_level.alert", "fishing.rare_highlight.others_sound", "world.diana_lobby.sound")) {
            moves("\"" + own + "\":true", "\"" + own + "\":true");
            moves("\"" + own + "\":false", "\"" + own + "\":false");
        }
    }

    private static final String SILENT = """
            "everyday.bits.enabled":true,"everyday.bits.warn_at":0,"everyday.bits.gain_line":false,"everyday.bits.empty_alert":false,
            "everyday.bits.drain_alert":false,"everyday.bits.no_cookie_alert":false,"everyday.bits.cookie_ending":false,
            "everyday.bits.cookie_tooltip":false""";

    /** Two features are one since 2026-12-28: nobody hears more than before, and nobody loses a card. */
    @Test
    void bitsAndTheCookieAreOneFeature() {
        moves("\"items.cookie_bits.enabled\":true", "");
        moves("\"items.cookie_bits.enabled\":false", "\"everyday.bits.shop_value\":false");
        moves("\"items.cookie_bits.enabled\":false,\"everyday.bits.enabled\":false", "\"everyday.bits.enabled\":false");
        moves("\"items.cookie_bits.enabled\":true,\"everyday.bits.enabled\":false", SILENT);
        moves("\"everyday.bits.enabled\":false,\"everyday.bits.warn_at\":900", SILENT);
        // Turned off after the two were one.
        moves("\"_defaults\":1,\"everyday.bits.enabled\":false", "\"everyday.bits.enabled\":false");
        moves("\"items.cookie_bits.enabled\":3", "");
    }

    /** Only Chat filter hides lines since 2026-12-28. */
    @Test
    void whatHidLinesElsewhereIsInChatFilter() {
        moves("""
                "everyday.chat_repeat.enabled":true,"everyday.chat_repeat.window":30,"everyday.chat_repeat.adjacent":true,
                "everyday.chat_compact.stash_repeats":false,"everyday.chat_compact.stash_min":50,"everyday.chat_compact.stash":true,
                "appearance.chat.fold_lobby":false,"appearance.chat.fold_sky_mall":true,"appearance.chat.tabs":true
                """, """
                "everyday.chat_filter.repeats":true,"everyday.chat_filter.repeats_window":30,"everyday.chat_filter.repeats_adjacent":true,
                "everyday.chat_filter.stash_repeats":false,"everyday.chat_filter.stash_min":50,"everyday.chat_compact.stash":true,
                "everyday.chat_filter.tab_lobby":false,"everyday.chat_filter.tab_sky_mall":true,"appearance.chat.tabs":true
                """);
    }

    @Test
    void whoHadChatFilterOffKeepsChatAsItWas() {
        moves("\"everyday.chat_filter.enabled\":false", "");
        moves("""
                "everyday.chat_filter.enabled":false,"everyday.chat_filter.logins":true,"everyday.chat_filter.preset":"quiet",
                "appearance.chat.fold_travel":false
                """, "\"everyday.chat_filter.tab_travel\":false");
        moves("\"_defaults\":1,\"everyday.chat_filter.enabled\":false,\"everyday.chat_filter.logins\":true",
                "\"everyday.chat_filter.enabled\":false,\"everyday.chat_filter.logins\":true");
        moves("\"everyday.chat_filter.enabled\":true,\"everyday.chat_filter.logins\":true",
                "\"everyday.chat_filter.enabled\":true,\"everyday.chat_filter.logins\":true");
    }

    @Test
    void aBackupTakesTheRepeatsOfAPackBack() {
        JsonElement no = new JsonPrimitive(false), yes = new JsonPrimitive(true);
        assertEquals(Map.of("everyday.chat_filter.repeats", yes), SettingMoves.pack(Map.of("everyday.chat_repeat.enabled", yes)));
        var before = new LinkedHashMap<String, JsonElement>();
        before.put("everyday.chat_repeat.enabled", JsonNull.INSTANCE);
        var now = Map.of(Id.of("everyday.chat_filter.repeats"), yes);
        assertEquals(JsonNull.INSTANCE, SettingMoves.backup(before, now).values().get("everyday.chat_filter.repeats"));
        before.put("everyday.chat_repeat.enabled", no);
        assertEquals(no, SettingMoves.backup(before, now).values().get("everyday.chat_filter.repeats"));
    }

    @Test
    void aPackAndItsBackupKnowTheOneBitsFeature() {
        JsonElement no = new JsonPrimitive(false), yes = new JsonPrimitive(true);
        assertEquals(Map.of("everyday.bits.shop_value", no), SettingMoves.pack(Map.of("items.cookie_bits.enabled", no)));
        // The pack had turned the cookie card off; the player had never touched it.
        var before = new LinkedHashMap<String, JsonElement>();
        before.put("items.cookie_bits.enabled", JsonNull.INSTANCE);
        var back = SettingMoves.backup(before, Map.of(Id.of("everyday.bits.shop_value"), no));
        assertEquals(List.of(), back.lost());
        assertEquals(JsonNull.INSTANCE, back.values().get("everyday.bits.shop_value"));
        before.put("items.cookie_bits.enabled", no);
        assertEquals(no, SettingMoves.backup(before, Map.of()).values().get("everyday.bits.shop_value"));
        assertEquals(yes, SettingMoves.backup(Map.of("items.cookie_bits.enabled", yes, "everyday.bits.enabled", no), Map.of())
                .values().get("everyday.bits.enabled"));
    }

    @Test
    void whoHidBobbersInCrowdsHidesExactlyThoseNow() {
        moves("\"performance.fishing.enabled\":true", """
                "fishing.clutter.enabled":true,"fishing.clutter.when":"crowd","fishing.clutter.particles":false,
                "fishing.clutter.sounds":false,"fishing.clutter.tadgang_tags":false,"fishing.clutter.crowd_fishing":1
                """);
        moves("""
                "performance.fishing.enabled":true,"performance.fishing.when":"always","performance.fishing.bobbers":false,
                "performance.fishing.keep_players":"Alex","performance.fishing.crowd":7,"performance.fishing.crowd_fishing":3,
                "fishing.clutter.enabled":false,"fishing.clutter.players":true,"fishing.clutter.particle_radius":9
                """, """
                "fishing.clutter.enabled":true,"fishing.clutter.when":"always","fishing.clutter.particles":false,
                "fishing.clutter.sounds":false,"fishing.clutter.tadgang_tags":false,"fishing.clutter.other_bobbers":false,
                "fishing.clutter.keep_players":"Alex","fishing.clutter.crowd":7,"fishing.clutter.crowd_fishing":3
                """);
    }

    @Test
    void whoHidThemTwiceKeepsBoth() {
        moves("""
                "performance.fishing.enabled":true,"performance.fishing.crowd_fishing":3,"performance.fishing.linger_seconds":60,
                "performance.fishing.chum":false,"performance.fishing.particle_ids":"splash",
                "fishing.clutter.enabled":true,"fishing.clutter.other_bobbers":false,"fishing.clutter.chum":false,
                "fishing.clutter.particle_ids":"bubble"
                """, """
                "fishing.clutter.enabled":true,"fishing.clutter.when":"crowd","fishing.clutter.linger_seconds":60,
                "fishing.clutter.chum":false,"fishing.clutter.particle_ids":"bubble,splash"
                """);
        moves("""
                "performance.fishing.enabled":true,"performance.fishing.linger_seconds":5,
                "fishing.clutter.enabled":true,"fishing.clutter.when":"always"
                """, "\"fishing.clutter.enabled\":true,\"fishing.clutter.when\":\"always\"");
    }

    @Test
    void aCrowdFilterThatWasOffTurnsNothingOnOrOver() {
        moves("\"performance.fishing.enabled\":false,\"performance.fishing.crowd\":9", "\"fishing.clutter.crowd\":9");
        moves("\"performance.fishing.when\":\"auto\",\"fishing.clutter.when\":\"always\"", "\"fishing.clutter.when\":\"always\"");
        moves("""
                "performance.fishing.keep_players":"Alex","fishing.clutter.enabled":true
                """, "\"fishing.clutter.enabled\":true");
    }

    @Test
    void aBackupTakesTheCrowdOfAPackBack() {
        var now = Map.<Id, JsonElement>of(Id.of("fishing.clutter.crowd"), new JsonPrimitive(9));
        var back = SettingMoves.backup(Map.of("performance.fishing.crowd", JsonNull.INSTANCE), now);
        assertEquals(JsonNull.INSTANCE, back.values().get("fishing.clutter.crowd"));
        assertEquals(List.of(), back.lost());
        now = Map.of(Id.of("fishing.clutter.enabled"), new JsonPrimitive(true));
        back = SettingMoves.backup(Map.of("performance.fishing.enabled", JsonNull.INSTANCE), now);
        assertEquals(List.of("performance.fishing.enabled"), back.lost());
    }

    /** Names and outlines through walls became one choice. Most things show an outline only since. */
    @Test
    void whoHadTurnedNamesOrWallsTheOtherWayKeepsThat() {
        // What was the default anyway asks for nothing.
        moves("\"foraging.floor_drops.label\":true,\"mining.tunnel_gems.through_walls\":false,\"garden.farm_start.through_walls\":true", "");
        // Off already, as it is for everybody now.
        moves("\"foraging.floor_drops.label\":false", "");
        moves("\"combat.vanquisher.labels\":false", "\"combat.vanquisher.mark\":\"outline\"");
        moves("\"combat.special_mobs.label\":true", "\"combat.special_mobs.mark\":\"name\"");
        moves("\"dungeons.door_keys.labels\":false", "\"dungeons.door_keys.mark\":\"walls\"");
        moves("\"garden.farm_start.through_walls\":false", "\"garden.farm_start.mark\":\"outline\"");
        moves("\"mining.mineshaft_marks.through_walls\":false", "\"mining.mineshaft_marks.mark\":\"name\"");
        moves("\"world.hoppity_eggs.through_walls\":true", "\"world.hoppity_eggs.mark\":\"walls\"");
        moves("\"world.diana_burrows.through_walls\":true", "\"world.diana_burrows.mark\":\"both\"");
        moves("\"mining.treasure_chests.label\":false,\"mining.treasure_chests.through_walls\":true",
                "\"mining.treasure_chests.mark\":\"walls\"");
    }

    @Test
    void namesStayOnceForWhoAskedForThem() {
        moves("\"_defaults\":3,\"foraging.plants.labels\":3", "\"foraging.plants.labels\":3");
        moves("\"_defaults\":3,\"foraging.plants.labels\":6", "\"foraging.plants.labels\":6,\"foraging.plants.mark\":\"name\"");
        moves("\"_defaults\":4,\"foraging.plants.labels\":6", "\"foraging.plants.labels\":6");
        // Without the outline the name was all there was.
        moves("\"_defaults\":3,\"dungeons.starred.outline\":false",
                "\"dungeons.starred.outline\":false,\"dungeons.starred.mark\":\"name\"");
        moves("\"_defaults\":3,\"dungeons.starred.outline\":false,\"dungeons.starred.labels\":false",
                "\"dungeons.starred.outline\":false");
        moves("\"_defaults\":4,\"everyday.jerry_marker.outline\":false", "\"everyday.jerry_marker.outline\":false");
    }

    @Test
    void aBackupTakesBackOnlyThePartOfAMarkThatThePackChanged() {
        JsonElement no = new JsonPrimitive(false), walls = new JsonPrimitive("walls"), both = new JsonPrimitive("both");
        assertEquals(Map.of("world.diana_burrows.mark", new JsonPrimitive("outline")),
                SettingMoves.pack(Map.of("world.diana_burrows.labels", no)));
        // The player shows burrows through walls, the pack took their names away.
        var now = Map.of(Id.of("world.diana_burrows.mark"), walls);
        var before = new LinkedHashMap<String, JsonElement>();
        before.put("world.diana_burrows.labels", JsonNull.INSTANCE);
        assertEquals(both, SettingMoves.backup(before, now).values().get("world.diana_burrows.mark"));
        before.put("world.diana_burrows.through_walls", JsonNull.INSTANCE);
        assertEquals(JsonNull.INSTANCE, SettingMoves.backup(before, now).values().get("world.diana_burrows.mark"));
    }

    @Test
    void aDamagedValueDoesNoHarm() {
        moves("""
                "performance.preset":3,"performance.name_tag_distance":"far","dungeons.breaker.slot":"no",
                "items.sack_watch.alert":[1]
                """, """
                "performance.preset":3,"performance.name_tag_distance":"far","items.sack_watch.alert":[1]
                """);
    }
}
