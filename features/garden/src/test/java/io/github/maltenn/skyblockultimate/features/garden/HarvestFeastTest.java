package io.github.maltenn.skyblockultimate.features.garden;

import java.util.Optional;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import static io.github.maltenn.skyblockultimate.features.garden.HarvestFeast.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

class HarvestFeastTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.harvest_feast.enabled", true);
    private Instant now = Instant.parse("2026-12-17T10:00:00Z");
    private ReplayHarness game;
    private Values values;

    @TempDir Path folder;

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("garden.harvest_feast"))).toList()));
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab1"), false));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden." + name), events::add);
        return events;
    }

    private static SlotItem crop(int slot, String name, String lore) {
        return new SlotItem(slot, "minecraft:head", null, 1, GameText.of(name), List.of(GameText.of(lore)));
    }

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test void menusSurviveReactivation() {
        var reads = listen("feast_read");
        open("Harvest Feast", crop(0, "Carrot", ""), crop(4, "Potato", ""),
                crop(8, "Melon", ""), crop(9, "Cactus", ""));
        open("All Crops", crop(47, "Wheat", "Will be in-season in 3h 20m!"),
                crop(5, "Mushroom", "Will be in-season in 20h!"));
        assertEquals(2, reads.size());
        assertEquals("Carrot, Potato, Melon, Cactus", reads.getLast().get("crops"));
        assertEquals("Wheat in 3h 20m", values.get(NEXT).orElseThrow());
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(values.get(CROPS).isEmpty());
        open("All Crops", crop(2, "Wheat", "Will be in-season in 13m!"));
        assertEquals(2, reads.size());
        game.kernel().settings().set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals(reads.getLast().get("crops"), values.get(CROPS).orElseThrow());
        assertEquals("Wheat in 3h 20m", values.get(NEXT).orElseThrow());
        now = now.plusSeconds(12000);
        game.ticks(20);
        assertTrue(values.get(OUTDATED).orElseThrow());
        assertEquals("", values.get(CROPS).orElseThrow());
        assertTrue(values.get(NEXT).isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test void persistedAcrossHarnesses() {
        open("Grand Feast", crop(0, "Carrot", ""), crop(4, "Potato", ""),
                crop(8, "Melon", ""), crop(9, "Cactus", ""));
        open("All Crops", crop(47, "Wheat", "Will be in-season in 3h 20m!"));
        game.services().flush();
        healthy();
        now = now.plusSeconds(1200);
        start();
        assertEquals("Carrot, Potato, Melon, Cactus", values.get(CROPS).orElseThrow());
        assertEquals("Wheat in 3h 00m", values.get(NEXT).orElseThrow());
    }

    @Test void offIslandAndAnywhere() {
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        open("All Crops", crop(7, "Wheat", "Will be in-season in 13m!"));
        assertTrue(values.get(NEXT).isPresent());
        assertTrue(values.get(PANEL).isEmpty());
        game.kernel().settings().set(ANYWHERE, true);
        assertTrue(values.get(PANEL).isPresent());
    }

    @Test void noCardBeforeAMenuIsRead() {
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        game.ticks(40);
        assertTrue(values.get(PANEL).isEmpty());
        open("All Crops", crop(7, "Wheat", "Will be in-season in 13m!"));
        assertTrue(values.get(PANEL).isPresent());
    }

    @Test void menuCropNamesLikeSkyHanni() {
        var reads = listen("feast_read");
        open("Harvest Feast", crop(0, "Carrot", ""), crop(4, "Potato", ""),
                crop(8, "Melon Slice", ""), crop(9, "Red Mushroom", ""));
        assertEquals("Carrot, Potato, Melon, Mushroom", reads.getLast().get("crops"));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private static Election.Snapshot mayor(String name, String perk) {
        return new Election.Snapshot(name, "farming", List.of(new Election.Perk(perk, "")), Optional.empty(), 500,
                Instant.EPOCH, List.of(), false);
    }

    @Test void theCalendarAndTheMayorSayWhetherAFeastIsOn() {
        assertFalse(values.get(ON).orElseThrow());
        game.election(Optional.of(mayor("Jerry", "Grand Feast")));
        assertFalse(values.get(ON).orElseThrow(), "Jerry never brings it");
        game.election(Optional.of(mayor("Finnegan", "Grand Feast")));
        assertTrue(values.get(GRAND).orElseThrow());
        game.election(Optional.empty());
        now = now.plusSeconds(10 * 3600);
        game.ticks(20);
        assertTrue(values.get(ON).orElseThrow());
        assertFalse(values.get(GRAND).orElseThrow());
        assertTrue(values.get(PANEL).isEmpty(), "nothing farmed, nothing dropped");
    }

    @Test void ownDropsNameTheCropsBeforeTed() {
        now = now.plusSeconds(10 * 3600);
        var steps = listen("feast_step");
        game.ticks(20);
        chat("RARE CROP! Cane Knot (+137.6)");
        for (int i = 0; i < 5; i++) chat("RARE CROP! Seasoning (+115) (automatically donated)");
        assertEquals(List.of(Map.of("seasoning", 5L)), steps);
        String card = String.valueOf(values.get(PANEL).orElseThrow());
        assertTrue(card.contains("known=false") && card.contains("Sugar Cane"), card);
        game.accept(new Facts.Location("mini9", "SKYBLOCK", null, "garden", null));
        assertEquals(5L, values.get(SEASONING).orElseThrow());
        assertTrue(String.valueOf(values.get(PANEL).orElseThrow()).contains("Sugar Cane"));
        now = now.plusSeconds(11 * 3600);
        game.ticks(20);
        assertTrue(values.get(PANEL).isEmpty(), "another month, other crops");
        now = now.plusSeconds(124 * 3600);
        game.ticks(20);
        assertEquals(0L, values.get(SEASONING).orElseThrow(), "the next year's feast");
    }
}
