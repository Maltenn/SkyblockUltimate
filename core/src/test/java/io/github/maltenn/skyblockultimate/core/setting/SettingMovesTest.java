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
        var wanted = JsonParser.parseString("{\"_version\":1" + (expected.isEmpty() ? "" : "," + expected) + "}");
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
        moves("\"items.sack_watch.alert\":\"title\"", "\"items.sack_watch.alert\":\"toast\"");
        moves("\"items.sack_watch.alert\":\"chat\"", "\"items.sack_watch.alert\":\"chat\"");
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

    @Test
    void whoHidBobbersInCrowdsHidesExactlyThoseNow() {
        moves("\"performance.fishing.enabled\":true", """
                "fishing.clutter.enabled":true,"fishing.clutter.when":"crowd","fishing.clutter.particles":false,
                "fishing.clutter.sounds":false,"fishing.clutter.tadgang_tags":false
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
