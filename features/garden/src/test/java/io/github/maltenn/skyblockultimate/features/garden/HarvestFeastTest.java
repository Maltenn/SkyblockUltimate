package io.github.maltenn.skyblockultimate.features.garden;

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
}
