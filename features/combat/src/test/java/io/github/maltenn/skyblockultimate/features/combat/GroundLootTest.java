package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.GroundItem;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GroundLootTest {
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        var combat = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.EPOCH, new ModuleDescriptor(combat.id(),
                combat.dependsOn(), combat.features().stream().filter(f -> f.id().equals(Id.of("combat.ground_loot"))).toList()));
        settings = game.kernel().services().get(Settings.class);
        game.prices().bazaar("REVENANT_FLESH", 30_000, 20_000).bazaar("SCYTHE_BLADE", 20_000_000, 18_200_000);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private static GroundItem drop(int id, String item, String name, Rarity rarity, int count, double x) {
        return new GroundItem(id, new SkyblockItem(item, Optional.empty(), name, List.of(), count, Optional.of(rarity), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()),
                new Vec3(x, 64, 0));
    }

    private static GroundItem flesh(int id, int count, double x) {
        return drop(id, "REVENANT_FLESH", "Revenant Flesh", Rarity.UNCOMMON, count, x);
    }

    private List<Shape.Label> show(GroundItem... items) {
        game.services().groundItems().update(List.of(items));
        game.ticks(2);
        return game.services().worldShapes().shapes().stream().map(Shape.Label.class::cast).toList();
    }

    private static List<String> texts(List<Shape.Label> labels) {
        return labels.stream().map(Shape.Label::text).toList();
    }

    @Test
    void equalDropsShareOneLabelAndCountTogether() {
        assertTrue(show(flesh(1, 1, 0)).isEmpty());
        assertEquals(List.of("3x Revenant Flesh · 60k"), texts(show(flesh(1, 1, 0), flesh(2, 2, 2))));
        assertTrue(show(flesh(1, 1, 0), flesh(2, 2, 9)).isEmpty());
        assertTrue(show().isEmpty());
    }

    @Test
    void bestFirstWithoutOverlap() {
        var labels = show(flesh(1, 5, 0), drop(2, "SCYTHE_BLADE", "Scythe Blade", Rarity.LEGENDARY, 1, 0.4));
        assertEquals(List.of("Scythe Blade · 18.2M", "5x Revenant Flesh · 100k"), texts(labels));
        assertEquals(0xFFFFAA00, labels.getFirst().argb());
        assertEquals(0.3, labels.get(1).position().y() - labels.getFirst().position().y(), 0.001);
        assertFalse(labels.getFirst().throughWalls());
        settings.set(GroundLoot.MAX, 1L);
        assertEquals(List.of("Scythe Blade · 18.2M"),
                texts(show(flesh(1, 5, 0), drop(2, "SCYTHE_BLADE", "Scythe Blade", Rarity.LEGENDARY, 1, 0.4))));
    }

    @Test
    void unknownPricesShowFromEpicOn() {
        assertEquals(List.of("New Relic"), texts(show(drop(1, "NEW_RELIC", "New Relic", Rarity.EPIC, 1, 0),
                drop(2, "ODD_BONE", "Odd Bone", Rarity.RARE, 1, 5))));
    }

    @Test
    void aDropAnotherFeatureNamesGetsNoSecondLabel() {
        var other = game.services().groundItems().label();
        other.set(Set.of(1));
        assertEquals(List.of("5x Revenant Flesh · 100k"), texts(show(flesh(1, 5, 0), flesh(2, 5, 1))));
        other.close();
        game.ticks(1);
        assertEquals(List.of("10x Revenant Flesh · 200k"), texts(game.services().worldShapes().shapes().stream()
                .map(Shape.Label.class::cast).toList()));
    }

    @Test
    void ironmanSeesNpcPricesAndRareDrops() {
        game.prices().valuation(Valuation.NPC).npc("SCYTHE_BLADE", 100).npc("REVENANT_FLESH", 1);
        assertEquals(List.of("Scythe Blade · 100 NPC"),
                texts(show(flesh(1, 64, 0), drop(2, "SCYTHE_BLADE", "Scythe Blade", Rarity.LEGENDARY, 1, 0.4))));
    }

    @Test
    void readsNothingWhereDropsAreNoMobLoot() {
        var ground = game.services().groundItems();
        assertTrue(ground.wanted());
        for (String mode : List.of("dynamic", "garden", "dungeon", "dungeon_hub")) {
            island(mode);
            assertFalse(ground.wanted(), mode);
        }
        island("combat_1");
        assertTrue(ground.wanted());
        assertEquals(1, show(flesh(1, 5, 0)).size());
        island("dynamic");
        game.ticks(2);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }
}
