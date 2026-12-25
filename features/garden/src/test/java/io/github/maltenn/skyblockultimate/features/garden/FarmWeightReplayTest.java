package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.io.TempDir;

class FarmWeightReplayTest {
    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.parse("2026-12-21T12:00:00Z");

    private void warp(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab" + id), false));
    }

    private SlotItem item(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, "minecraft:paper", id, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private double weight(String suffix) {
        return values.get(ValueKey.of("garden.weight" + suffix, Double.class)).orElseThrow();
    }

    private void quiet() {
        assertTrue(values.get(FarmWeightCard.KEY).isEmpty());
        for (String key : List.of("", "_bonus", "_crops", "_session", "_today", "_per_hour"))
            assertTrue(values.get(ValueKey.of("garden.weight" + key, Double.class)).isEmpty(), key);
        assertTrue(values.get(ValueKey.of("garden.weight_missing", String.class)).isEmpty());
    }

    @Test void todayStartsOverAtMidnightWhileNobodyFarms(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("garden");
        profile(1);
        open("Farming Collections", item(10, "WHEAT", "Wheat", "Total Collected: 8,865,000"));
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 100));
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 20100));
        assertEquals(.2, weight("_today"), 1e-9);
        now = now.plus(java.time.Duration.ofDays(1));
        game.ticks(1200);
        assertTrue(values.get(ValueKey.of("garden.weight_today", Double.class)).isEmpty());
        assertEquals(.2, weight("_session"), 1e-9);
    }

    @Test void personalWeightAcrossWarps(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("garden");
        profile(1);
        quiet();
        var done = new ArrayList<Map<String, Object>>();
        var steps = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.weight_complete"), done::add);
        game.services().triggers().listen(Id.of("garden.weight_milestone"), steps::add);
        warp("hub");
        var crops = new ArrayList<SlotItem>();
        for (var crop : FarmWeightTable.DEFAULT.crops().entrySet())
            crops.add(item(10 + crops.size(), crop.getKey(), crop.getValue(),
                    crop.getKey().equals("WHEAT") ? "Total Collected: 8,865,000" : "0/50k"));
        open("Farming Collections", crops.toArray(SlotItem[]::new));
        open("Your Skills", item(20, null, "Farming I"));
        assertEquals(88.65, weight(""));
        assertTrue(values.get(FarmWeightCard.KEY).isEmpty());
        warp("garden");
        var card = values.get(FarmWeightCard.KEY).orElseThrow();
        assertEquals("~88.65", card.score());
        assertTrue(card.details().contains("Open Anita's shop"));
        open("Anita", item(10, null, "Extra Farming Fortune", "You have: +12 Farming Fortune"));
        open("(1/2) Crafted Minions", item(10, null, "Wheat Minion", "✔ Tier XII"));
        open("(2/2) Crafted Minions", item(10, null, "Cactus Minion", "✖ Tier XII"));
        var pests = new ArrayList<SlotItem>();
        for (String name : FarmWeightTable.DEFAULT.pests().values())
            pests.add(item(10 + pests.size(), null, name, "Kills: 0"));
        open("Bestiary ➜ The Garden", pests.toArray(SlotItem[]::new));
        open("(1/2) Your Contests", item(10, null, "Early Spring 17th, Year 473", "Melon Slice Contest",
                "Your score: 1,240,000", "You placed in the GOLD bracket!"));
        assertTrue(done.isEmpty());
        open("(2/2) Your Contests", item(12, null, "Spring 1st, Year 471", "Carrot Contest",
                "You placed in the BRONZE bracket!"));
        assertEquals(List.of(), game.errors());
        assertEquals(1, done.size(), () -> values.get(FarmWeightCard.KEY).toString());
        assertEquals("99.90", values.get(FarmWeightCard.KEY).orElseThrow().score());
        var held = values.publish(SkyblockValues.HELD_ITEM);
        String hoe = "THEORETICAL_HOE_WHEAT_3";
        held.set(ToolCheckTest.tool(hoe, 100));
        assertTrue(steps.isEmpty());
        // Everything so far came from menus. That is what the weight always was, not a gain of today.
        assertTrue(values.get(ValueKey.of("garden.weight_session", Double.class)).isEmpty());
        assertTrue(values.get(ValueKey.of("garden.weight_today", Double.class)).isEmpty());
        now = now.plusSeconds(30);
        held.set(ToolCheckTest.tool(hoe, 20100));
        assertEquals(100.10, weight(""));
        assertEquals(.2, weight("_session"), 1e-9);
        assertEquals(weight("_session"), weight("_today"));
        assertEquals(24, weight("_per_hour"));
        assertEquals(1, steps.size());
        for (String mode : List.of("hub", "dynamic", "farming_1", "mining_3")) {
            warp(mode);
            assertTrue(values.get(FarmWeightCard.KEY).isEmpty(), mode);
        }
        warp("garden");
        held.set(ToolCheckTest.tool(hoe, 40100));
        open("Your Skills", item(20, null, "Farming I"));
        assertEquals(100.10, weight(""));
        assertEquals(1, done.size());
        assertEquals(1, steps.size());
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("garden_weight"));
        assertEquals(.2, tracker.session("live"), 1e-9);
        assertEquals(.2, weight("_today"), 1e-9);
        // The next collection reading absorbs the same gain instead of stacking on top.
        open("Farming Collections", item(10, "WHEAT", "Wheat", "Total Collected: 8,885,000"));
        assertEquals(100.10, weight(""));
        assertEquals(.2, weight("_today"), 1e-9);
        // A collection far above the estimate passes a step, but nothing was farmed for it now.
        open("Farming Collections", item(10, "CARROT_ITEM", "Carrot", "Total Collected: 30,000,000"));
        assertTrue(weight("") > 110, () -> "" + weight(""));
        assertEquals(.2, weight("_today"), 1e-9);
        assertEquals(1, steps.size());
        open("Farming Collections", item(10, "CARROT_ITEM", "Carrot", "Total Collected: 0"));
        assertEquals(100.10, weight(""));
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_CARROT_3", 1000000));
        held.set(ToolCheckTest.tool(hoe, 70000));
        assertEquals(.2, tracker.session("live"), 1e-9);
        profile(2);
        quiet();
        profile(1);
        assertEquals(100.10, weight(""));
        assertTrue(values.get(FarmWeightCard.KEY).isPresent());
        assertEquals(1, done.size());
        assertEquals(1, steps.size());
        assertTrue(game.alerts().isEmpty());
        assertEquals(List.of(), game.errors());
    }

    @Test void farmingBeforeTheProfileIdKeepsTheWeight(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("garden");
        profile(1);
        var held = values.publish(SkyblockValues.HELD_ITEM);
        String hoe = "THEORETICAL_HOE_WHEAT_3";
        // Collections never opened: the weight is what the hoe counted.
        held.set(ToolCheckTest.tool(hoe, 0));
        held.set(ToolCheckTest.tool(hoe, 5_000_000));
        assertEquals(50, weight(""));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("garden");
        assertTrue(values.get(SkyblockValues.PROFILE_ID).isEmpty());
        held.set(ToolCheckTest.tool(hoe, 5_000_100));
        held.set(ToolCheckTest.tool(hoe, 5_010_100));
        profile(1);
        assertEquals(50.1, weight(""));
        assertEquals(List.of(), game.errors());
    }
}
