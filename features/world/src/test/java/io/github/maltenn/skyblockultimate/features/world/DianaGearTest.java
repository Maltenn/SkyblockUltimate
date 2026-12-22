package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaGear.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaGearTest {
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> upgrades = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_gear"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(1750000000000L), only);
        game.services().triggers().listen(UPGRADED, upgrades::add);
        warp("hub", 1);
        values = game.session().values();
        values.publish(DianaRates.FIND).set(300d);
        values.publish(DianaRates.TOTAL).set(30d);
        values.publish(DianaRates.TIER).set("mythic");
    }

    private void warp(String mode, int id) {
        game.warp("mini" + id + mode, mode, id == 1 ? "Apple" : "Banana",
                "00000000-0000-0000-0000-00000000000" + id);
    }

    private String draw(String cloak) {
        var menu = new Menu("equipment_and_stats", "Stats & Equipment", Optional.empty(), 54, List.of());
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(Optional.of(menu), List.of(DianaGearReadTest.item(cloak, "CLOAK"))),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(180, 80);
        panels.drawList().replay(canvas);
        game.ticks(2);
        return canvas.toString();
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    @Test void baselineAndProfile() {
        draw("MYTHOS_CLOAK");
        long count = values.get(UNKNOWN).orElseThrow();
        warp("garden", 1);
        draw("GOLDEN_FLEECE");
        assertTrue(upgrades.isEmpty());
        draw("MYTHOS_CLOAK");
        draw("GOLDEN_FLEECE");
        assertEquals(1, upgrades.size());
        warp("hub", 2);
        assertTrue(values.get(UNKNOWN).orElseThrow() > count);
        draw("GOLDEN_FLEECE");
        assertEquals(1, upgrades.size());
    }

    @Test void activationAndPartialLevels() {
        var active = values.publish(ACTIVE);
        active.set(true);
        values.publish(DianaCreatures.SPADE).set(true);
        assertTrue(draw("MYTHOS_CLOAK").contains("Diana gear"));
        long missing = values.get(UNKNOWN).orElseThrow();
        var levels = values.publish(ATTR);
        var map = Map.of("SHARD_SPHINX", new AttributeLevels.Level("Tracking", 8, 1, 4, true));
        levels.set(new AttributeLevels(map, false, 12));
        assertEquals(missing, values.get(UNKNOWN).orElseThrow());
        assertTrue(values.get(NEXT).isPresent());
        assertTrue(values.get(CARD).isEmpty());
        game.kernel().settings().set(HUD, true);
        assertTrue(values.get(CARD).isPresent());
        levels.set(new AttributeLevels(map, true, 14));
        assertEquals(missing - 1, values.get(UNKNOWN).orElseThrow());
        active.set(false);
        assertTrue(values.get(CARD).isEmpty());
        assertFalse(draw("GOLDEN_FLEECE").contains("Diana gear"));
        levels.clear();
        assertTrue(values.get(NEXT).isEmpty());
    }
}
