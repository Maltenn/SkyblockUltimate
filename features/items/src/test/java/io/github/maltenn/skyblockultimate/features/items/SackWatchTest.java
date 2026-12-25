package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SackWatch.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventoryShifted;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SackWatchTest {
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private final List<Map<String, Object>> goals = new ArrayList<>();
    private final List<Map<String, Object>> stalls = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now = 10000;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.prices().name("COAL", "Coal").bazaar("COAL", 6, 4).npc("COAL", 2);
        values = game.session().values();
        settings = game.kernel().settings();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("items.sack_watch_gain"), changes::add);
        game.services().triggers().listen(Id.of("items.sack_watch_total"), goals::add);
        game.services().triggers().listen(Id.of("items.sack_watch_stall"), stalls::add);
        profile(1);
        settings.set(ITEMS, "Coal");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text, String... hover) {
        game.accept(new Facts.Chat(GameText.of(text), false, List.of(hover)));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Pear"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void mining(int amount) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Mining Sack"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(11, "minecraft:coal", "COAL", 1,
                GameText.of("Coal"), List.of(GameText.of("Stored: " + amount + "/40,320"))))));
        game.accept(new Facts.MenuOpened(2, GameText.of("Sacks"), 54));
        game.accept(new Facts.MenuClosed(2));
        // The next summary reports nothing from before this reading.
        now += 33_000;
    }

    private void move(String delta) {
        chat("[Sacks] " + delta + " items. (Last 30s.)", delta + " Coal (Mining Sack)");
    }

    private void enabled(String feature, boolean on) {
        settings.set(Setting.toggle(feature + ".enabled", true), on);
        game.kernel().features().refresh();
    }


    @Test
    void independentToastAndNetGain() {
        enabled("items.sack_changes", false);
        chat("[Sacks] +12 items, -3 items. (Last 30s.)",
                "Added items:\n +12 Coal (Mining Sack)", "Removed items:\n -3 Coal (Mining Sack, Large Mining Sack)");
        assertEquals(List.of(Map.of("item", "Coal", "item_id", "COAL", "session", 9L,
                "delta", 9L, "certain", false, "stored", 9L)), changes);
        game.ticks(1);
        assertEquals("+9 Coal", values.get(LAST).orElseThrow());
        assertEquals(List.of("title +9 Coal", "sound PING"), game.alerts());
    }

    @Test
    void whatYouPutInIsNoDrop() {
        settings.set(ITEMS, "Coal =100");
        mining(50);
        game.accept(new Facts.MenuOpened(3, GameText.of("Mining Sack"), 54));
        move("+64");
        game.ticks(3);
        assertTrue(changes.isEmpty(), "waits for the sack to close");
        game.accept(new Facts.MenuClosed(3));
        game.kernel().events().post(new InventoryShifted(Map.of("COAL", -60)));
        game.ticks(3);
        assertEquals(4L, changes.getFirst().get("delta"));
        assertEquals(1, goals.size(), "the stored total counts both");

        // Known before the summary, and used up once.
        game.accept(new Facts.MenuOpened(4, GameText.of("Sacks"), 54));
        game.accept(new Facts.MenuClosed(4));
        game.kernel().events().post(new InventoryShifted(Map.of("COAL", -10)));
        move("+10");
        move("+10");
        assertEquals(2, changes.size());

        // Items left in a chest are not on their way to the sacks.
        game.accept(new Facts.MenuOpened(5, GameText.of("Large Chest"), 54));
        game.accept(new Facts.MenuClosed(5));
        game.kernel().events().post(new InventoryShifted(Map.of("COAL", -10)));
        move("+10");
        assertEquals(3, changes.size());
    }

    @Test
    void incompleteAndUnknown() {
        settings.set(ITEMS, "");
        chat("[Sacks] +4 items. (Last 30s.)");
        assertEquals(0L, values.get(UNSEEN).orElseThrow());
        settings.set(ITEMS, "Coal, Cropie");
        move("-4");
        chat("[Sacks] +4 items. (Last 30s.)", "+4 Enchanted Coal (Mining Sack)");
        chat("[Sacks] +4 items. (Last 30s.)");
        game.ticks(1);
        assertTrue(changes.isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        assertEquals(1L, values.get(UNSEEN).orElseThrow());
        chat("[Sacks] +4 items. (Last 30s.)", "Added items:\n +2 Cropie (Agronomy Sack)\nand 2 other items");
        game.ticks(1);
        assertEquals(2L, values.get(UNSEEN).orElseThrow());
        assertEquals("", changes.getFirst().get("item_id"));
        assertEquals("+2 Cropie", values.get(LAST).orElseThrow());
    }

    @Test
    void silentRulesSettingsAndLifecycle() {
        settings.set(SackChanges.CHAT, "off");
        settings.set(ALERT, "off");
        settings.set(ITEMS, "Coal +4; Tin +bad");
        var every = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.sack_watch_every"), every::add);
        move("+4");
        move("+4");
        game.ticks(1);
        assertEquals(2, changes.size());
        assertEquals(2, every.size());
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(Id.of("sbu.alert.toast_0")).isEmpty());
        assertEquals(1L, values.get(ERRORS).orElseThrow());
        settings.set(ITEMS, "coal quiet");
        assertEquals(8L, values.get(SESSION).orElseThrow());
        assertEquals(1L, values.get(COUNT).orElseThrow());
        settings.set(ITEMS, "Iron");
        assertEquals(0L, values.get(SESSION).orElseThrow());
        settings.set(ITEMS, "Coal");
        move("+4");
        profile(2);
        game.ticks(20);
        assertEquals(0L, values.get(SESSION).orElseThrow());
        assertTrue(values.get(LAST).isEmpty());
        enabled("items.sack_watch", false);
        for (var key : List.of(LAST, SESSION, COUNT, TEXT, ERRORS, UNSEEN)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void storedThresholdFromMenuAndLowerBound() {
        settings.set(ITEMS, "Coal quiet =10");
        assertTrue(values.get(TEXT).orElseThrow().contains("open its sack once"));
        mining(6);
        move("+4");
        game.ticks(1);
        assertEquals(List.of(Map.of("item", "Coal", "item_id", "COAL", "goal", 10L,
                "amount", 10L, "certain", true)), goals);
        assertEquals("Coal · 10 stored", values.get(LAST).orElseThrow());
        assertTrue(game.alerts().contains("sound LEVEL_UP"));
        game.services().triggers().fire(Id.of("items.sacks_forget"), Map.of());
        move("+12");
        game.ticks(1);
        assertEquals("Coal · 12+ stored", values.get(LAST).orElseThrow());
        assertEquals(false, goals.getLast().get("certain"));
    }

    @Test
    void aGoalThatPinnedItemsSaidIsNotSaidAgain() {
        settings.set(ITEMS, "Coal quiet =10");
        settings.set(SackPins.ITEMS, "Coal:10");
        enabled("items.sack_changes", false);
        var lines = new ArrayList<String>();
        game.services().alerts().log().listen(entry -> {
            if (entry.kind().equals("line")) lines.add(entry.text());
        });
        mining(6);
        move("+4");
        game.ticks(1);
        assertEquals(1, goals.size(), "own rules still hear it");
        assertEquals("Coal · 10 stored", values.get(LAST).orElseThrow());
        assertEquals(1, lines.stream().filter(line -> line.startsWith("Coal goal reached")).count(), lines::toString);
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void aGoalIsSaidWhenPinnedItemsKeepQuiet() {
        settings.set(ITEMS, "Coal quiet =10");
        settings.set(SackPins.ITEMS, "Coal:10");
        settings.set(SackPins.GOAL_ALERT, false);
        enabled("items.sack_changes", false);
        mining(6);
        move("+4");
        game.ticks(1);
        assertEquals(List.of("title Coal · 10 stored", "sound LEVEL_UP"), game.alerts());
    }

    @Test
    void mirrorNeverWritesEvenWhileOwnerIsOff() {
        mining(42);
        enabled("items.sack_contents", false);
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("items.sack_contents"));
        String slug = tracker.label("sacks").orElseThrow();
        var keys = List.of("sacks", "meta", "sack." + slug);
        var before = keys.stream().map(tracker::label).toList();
        enabled("items.sack_watch", false);
        enabled("items.sack_watch", true);
        move("+4");
        assertEquals(46L, changes.getLast().get("stored"));
        mining(120);
        move("+4");
        assertEquals(124L, changes.getLast().get("stored"));
        game.services().triggers().fire(Id.of("items.sacks_forget"), Map.of());
        assertEquals(before, keys.stream().map(tracker::label).toList());
    }

    @Test
    void chatMergesSplitMessagesAndListsAllDetails() {
        settings.set(SackChanges.CHAT, "off");
        settings.set(ITEMS, "*");
        settings.set(ALERT, "chat");
        settings.set(SOUND, "off");
        move("+4");
        chat("[Sacks] +12 items. (Last 30s.)", "+2 Tin (Mining Sack)\n+7 Iron (Mining Sack)\n+3 Gold (Mining Sack)");
        game.ticks(1);
        assertEquals("+7 Iron · +4 Coal · +3 Gold · +1 more", values.get(LAST).orElseThrow());
        assertEquals(1, game.hovers().size());
        assertTrue(game.hovers().getFirst().contains("Tin · +2 this session · 2+ stored"));
        now += 30000;
        move("+4");
        game.ticks(1);
        assertEquals(1, game.hovers().size());
        now += 30000;
        move("+4");
        game.ticks(1);
        assertEquals("+8 since last Coal", values.get(LAST).orElseThrow());
        assertEquals(6, changes.size());
    }

    @Test
    void globalFloorDefersAndSumsWithoutAnotherSummary() {
        settings.set(SackChanges.CHAT, "off");
        settings.set(COOLDOWN, 0L);
        settings.set(ALERT, "chat");
        move("+4");
        game.ticks(1);
        now += 1000;
        move("+3");
        game.ticks(1);
        now += 1000;
        move("+2");
        game.ticks(1);
        assertEquals(1, game.hovers().size());
        now += 3000;
        game.ticks(20);
        assertEquals(2, game.hovers().size());
        assertEquals("+5 Coal", values.get(LAST).orElseThrow());
        assertEquals(9L, values.get(SESSION).orElseThrow());
    }

    @Test
    void stallOnTimerAndIslandReset() {
        settings.set(ITEMS, "Coal quiet <480/h");
        move("+4");
        now += 60000;
        move("+4");
        now += 600001;
        game.ticks(21);
        assertEquals(1, stalls.size());
        assertTrue(game.alerts().contains("sound WARNING"));
        move("+4");
        now += 60000;
        move("+4");
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        now += 600001;
        game.ticks(21);
        assertEquals(1, stalls.size());
    }
}
