package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CarrolynTest {
    private static SkyblockItem flour(int count) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"FINE_FLOUR\"}"), "Fine Flour", List.of(), count).orElseThrow();
    }

    @Test void countsSacksAndSaysItOnce(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        // Without Sack contents, which owns the count of the sacks.
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().toString().equals("items.carrolyn")).toList());
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only);
        String profile = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1", "hub", "Apple", profile);
        var sacks = game.session().values().publish(SackStock.STOCK);
        sacks.set(new SackStock(List.of(new SackStock.Entry("Fine Flour", Optional.of("FINE_FLOUR"), 2900, true, 0))));
        game.kernel().events().post(new InventorySnapshot(Map.of(3, flour(40))));
        assertTrue(game.services().tooltips().lines(flour(40)).contains(
                new TooltipLine("Carrolyn: 2,940 of 3,000", TooltipLine.GRAY)));
        assertEquals(0, said(game));
        game.kernel().events().post(new InventorySnapshot(Map.of(3, flour(64), 4, flour(36))));
        assertEquals(1, said(game), game.said().toString());
        assertTrue(game.services().tooltips().lines(flour(1)).contains(
                new TooltipLine("Enough for Carrolyn", TooltipLine.GREEN)));
        game.warp("mini2", "garden", "Apple", profile);
        game.kernel().events().post(new InventorySnapshot(Map.of(3, flour(64), 4, flour(50))));
        assertEquals(1, said(game));
        assertEquals(List.of(), game.errors());
    }

    private static long said(ReplayHarness game) {
        return game.said().stream().filter(line -> line.contains("Enough Fine Flour for Carrolyn")).count();
    }
}
