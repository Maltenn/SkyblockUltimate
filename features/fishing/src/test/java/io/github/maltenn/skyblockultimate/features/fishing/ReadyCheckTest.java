package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.*;
import static io.github.maltenn.skyblockultimate.features.fishing.RodKindTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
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

class ReadyCheckTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private ValuePublisher<Long> hook;
    private ValuePublisher<String> liquid;
    private List<Map<String, Object>> warnings;
    private List<Map<String, Object>> tools;
    private List<Map<String, Object>> changes;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        settings.set(ReadyCheck.BAIT, true);
        settings.set(ReadyCheck.ARMOR, true);
        held = values.publish(HELD_ITEM);
        hook = values.publish(BOBBER_TENTHS);
        liquid = values.publish(BOBBER_LIQUID);
        warnings = listen("not_ready");
        tools = listen("wrong_tool");
        changes = listen("bait_sack_changed");
        held.set(item("ROD_OF_THE_SEA", "FISHING ROD", "Bait: Fish Bait", "Bait Remaining: 500"));
    }

    private List<Map<String, Object>> listen(String event) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("fishing." + event), events::add);
        return events;
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void cast(String water) {
        hook.clear();
        liquid.clear();
        hook.set(0L);
        liquid.set(water);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void off() {
        chat("Use Baits From Sacks are now disabled!");
    }

    @Test
    void oneWarningWithBothFixesUntilIdle() {
        game.kernel().settings().set(ReadyCheck.CHAT, true);
        game.kernel().settings().set(AlertCenter.CARDS, true);
        off();
        values.publish(ARMOR_HELMET).set(item("OTHER", "", "Health: +100"));
        cast("water");
        assertEquals(1, warnings.size());
        assertEquals("bait_sack,armor", warnings.getFirst().get("issues"));
        assertFalse(values.get(ReadyCheck.READY).orElseThrow());
        var toast = values.get(Id.of("sbu.alert.toast_0")).orElseThrow().toString();
        assertTrue(toast.contains("Bait Sack off · inventory bait only · Fishing armor 0/4"), toast);
        assertTrue(values.get(Id.of("sbu.alert.toast_1")).isEmpty());
        assertTrue(game.hovers().contains("/baitsack → Use Baits From Sacks\nWear at least 3 fishing pieces"));
        cast("water");
        assertEquals(1, warnings.size());
        assertEquals("bait_sack,armor", values.get(ReadyCheck.ISSUES).orElseThrow());
        now = now.plusSeconds(601);
        cast("water");
        assertEquals(2, warnings.size());
    }

    @Test
    void menuByNameAndArmor() {
        menu("Bait Bag");
        assertTrue(changes.isEmpty());
        menu("Bait Sack");
        menu("Bait Sack");
        assertEquals(List.of(Map.of("on", true, "source", "menu")), changes);
        assertTrue(values.get(ReadyCheck.SACK_ON).orElseThrow());
        values.publish(ARMOR_HELMET).set(item("MAGMA_LORD_HELMET", ""));
        values.publish(ARMOR_CHESTPLATE).set(item("MAGMA_LORD_CHESTPLATE", ""));
        values.publish(ARMOR_LEGGINGS).set(item("MAGMA_LORD_LEGGINGS", ""));
        values.publish(ARMOR_BOOTS).set(item("MAGMA_LORD_BOOTS", ""));
        assertEquals(4L, values.get(ReadyCheck.PIECES).orElseThrow());
        cast("water");
        assertTrue(values.get(ReadyCheck.READY).orElseThrow());
        assertTrue(values.get(Id.of("sbu.alert.toast_0")).isEmpty());
    }

    private void menu(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(7, "minecraft:lever", "TOGGLE", 1,
                GameText.of("Use Baits From Sacks"), List.of(GameText.of("Click to disable!"))))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void recentBaitRemovalOnly() {
        var summary = new Facts.Chat(GameText.of("[Sacks] -1 item. (Last 30s.)"), false,
                List.of(" -1 Fish Bait (Bait Sack)"));
        game.accept(summary);
        cast("water");
        now = now.plusSeconds(41);
        game.accept(summary);
        assertTrue(changes.isEmpty());
        cast("water");
        game.accept(summary);
        assertEquals(List.of(Map.of("on", true, "source", "sack")), changes);
        assertTrue(values.get(ReadyCheck.SACK_ON).orElseThrow());
    }

    @Test
    void toolMustStayInHandAndInLiquid() {
        held.set(item("GRAPPLING_HOOK", ""));
        cast("water");
        hook.set(10L);
        assertTrue(tools.isEmpty());
        held.set(item("OTHER", ""));
        held.set(item("GRAPPLING_HOOK", ""));
        hook.set(20L);
        assertTrue(tools.isEmpty());
        cast("water");
        hook.set(20L);
        assertEquals(List.of(Map.of("item", "GRAPPLING_HOOK", "liquid", "water")), tools);
        cast("water");
        hook.set(25L);
        assertEquals(1, tools.size());
        assertTrue(values.get(ReadyCheck.READY).isEmpty());
    }

    @Test
    void lavaAndImmediateContact() {
        location("crimson_isle");
        liquid.set("lava");
        hook.set(0L);
        assertEquals("rod_liquid", warnings.getFirst().get("issues"));
        held.set(item("MAGMA_ROD", "FISHING ROD", "Bait: Fish Bait", "Bait Remaining: 500"));
        cast("lava");
        assertEquals("lava_rod", values.get(ReadyCheck.KIND).orElseThrow());
        assertEquals("", values.get(ReadyCheck.ISSUES).orElseThrow());
    }

    @Test
    void excludedIslands() {
        for (String island : List.of("dungeon", "kuudra", "garden", "rift", "combat_3")) {
            location(island);
            for (String id : List.of("GRAPPLING_HOOK", "SOUL_WHIP", "WINTER_ROD")) {
                held.set(item(id, ""));
                cast("lava");
                hook.set(40L);
            }
        }
        assertTrue(warnings.isEmpty());
        assertTrue(tools.isEmpty());
        assertTrue(values.get(ReadyCheck.READY).isEmpty());
        assertTrue(values.get(ReadyCheck.PIECES).isEmpty());
    }

    @Test
    void noBaitDependsOnBaitFeature() {
        held.set(item("WINTER_ROD", ""));
        cast("water");
        assertEquals("no_bait", warnings.getFirst().get("issues"));
        settings.set(Setting.toggle("fishing.bait.enabled", true), false);
        game.kernel().features().refresh();
        cast("water");
        assertTrue(values.get(FishingBait.TYPE).isEmpty());
        assertTrue(values.get(ReadyCheck.READY).orElseThrow());
    }

    @Test
    void switchesAndSilentToast() {
        for (var setting : List.of(ReadyCheck.BAIT, ReadyCheck.BAIT_SACK, ReadyCheck.ARMOR,
                ReadyCheck.ROD_LIQUID, ReadyCheck.WRONG_TOOL, ReadyCheck.CHAT)) settings.set(setting, false);
        settings.set(ReadyCheck.SOUND, "none");
        settings.set(FishingBait.EMPTY, false);
        values.publish(ARMOR_BOOTS).set(item("OTHER", "", "Health: +100"));
        off();
        held.set(item("GRAPPLING_HOOK", ""));
        cast("water");
        hook.set(30L);
        assertTrue(tools.isEmpty());
        held.set(item("WINTER_ROD", ""));
        cast("lava");
        assertTrue(values.get(ReadyCheck.READY).orElseThrow());
        assertTrue(warnings.isEmpty());
        settings.set(ReadyCheck.ARMOR, true);
        cast("water");
        assertEquals("armor", warnings.getFirst().get("issues"));
        game.ticks(1);
        assertTrue(values.get(Id.of("sbu.alert.toast_0")).isEmpty(), "small notices are off");
        assertEquals(1, game.newsInChat().size(), game.newsInChat().toString());
        assertTrue(game.newsInChat().getFirst().contains("Fishing armor"), game.newsInChat().toString());
        assertTrue(game.hovers().isEmpty());
        assertTrue(game.alerts().stream().noneMatch(s -> s.startsWith("sound ")), game.alerts().toString());
    }

    @Test
    void profileSwitchRestoresSackAndRearmsSession() {
        String profile = "Profile ID: 791d6a3b-23ea-4541-80b5-771facc73b16";
        chat(profile);
        off();
        cast("water");
        chat("Profile ID: 891d6a3b-23ea-4541-80b5-771facc73b16");
        assertTrue(values.get(ReadyCheck.SACK_ON).isEmpty());
        assertTrue(values.get(ReadyCheck.READY).isEmpty());
        menu("Bait Sack");
        chat(profile);
        assertFalse(values.get(ReadyCheck.SACK_ON).orElseThrow());
        hook.clear();
        liquid.clear();
        hook.set(0L);
        liquid.set("water");
        assertEquals(2, warnings.size());
    }

    @Test
    void newDisableWhileFishingWaitsForNextSettle() {
        off();
        cast("water");
        menu("Bait Sack");
        off();
        assertEquals(1, warnings.size());
        cast("water");
        assertEquals(2, warnings.size());
    }
}
