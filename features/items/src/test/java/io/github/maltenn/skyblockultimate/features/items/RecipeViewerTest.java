package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecipeViewerTest {
    @Test
    void quoteIncludesCoinsAndUsesTheCurrentProfile() {
        var prices = new FixedPrices().lowestBin("GEM", 600000).npc("GEM", 100);
        var parts = java.util.List.of(new RecipeStack("GEM", 2, 0));
        assertEquals("1.2M", RecipeViewer.value(prices, parts, 5));
        prices.valuation(Valuation.NPC);
        assertEquals("205", RecipeViewer.value(prices, parts, 5));
        assertEquals("?", RecipeViewer.value(new FixedPrices(), parts, 5));
    }

    @Test
    void viewerPreferencesPreserveCatalogue(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("items.recipes"))).toList());
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only);
        var registry = game.services().recipes();
        var settings = game.kernel().settings();
        var enabled = Setting.toggle("items.recipes.enabled", true);
        assertEquals(1, registry.version());
        assertFalse(registry.available());
        settings.set(enabled, false);
        game.kernel().features().refresh();
        registry.setAvailable(true);
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(4242, registry.size());
        assertTrue(registry.using("ENCHANTED_DIAMOND").containsAll(registry.producing("ASPECT_OF_THE_END")));
        assertFalse(registry.producing("ASPECT_OF_THE_END").isEmpty());
        settings.set(RecipeViewer.KINDS, "forge");
        assertEquals(4242, registry.size());
        assertFalse(registry.visible(RecipeKind.CRAFTING));
        assertTrue(registry.visible(RecipeKind.FORGE));
        assertFalse(registry.producing("ASPECT_OF_THE_END").isEmpty());
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertFalse(registry.visible(RecipeKind.FORGE));
        assertEquals(4242, registry.size());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
