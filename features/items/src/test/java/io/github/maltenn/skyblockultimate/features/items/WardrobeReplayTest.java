package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import static io.github.maltenn.skyblockultimate.features.items.WardrobeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.*;

class WardrobeReplayTest extends WardrobeSession {
    @Test void crossPageAndDuplicateSnapshots() {
        game.kernel().settings().set(Wardrobe.PANEL_ROWS, 27L);
        var first = page(1, 3);
        open(first);
        var snapshot = fact(first);
        for (int i = 0; i < 100; i++) game.accept(snapshot);
        assertEquals(1, feature.reads());
        var second = page(2, 3);
        open(second);
        assertEquals(18L, values.get(Wardrobe.SETS).orElseThrow());
        var panel = feature.panel(contents(second)).toString();
        for (int i = 1; i <= 18; i++) assertTrue(panel.contains("GEAR_" + i + "_0"));
    }

    @Test void profileSwitchRestoresOnlyTheRightBook() {
        open(page(1, 3));
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Banana"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        assertTrue(values.get(Wardrobe.SETS).isEmpty());
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertEquals(9L, values.get(Wardrobe.SETS).orElseThrow());
    }

    @Test void wornBaselineSurvivesIslandAndMixedTransition() {
        var changes = new ArrayList<Map<String, Object>>();
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("wardrobe.worn_changed")) changes.add(fields);
        });
        var menu = page(1, 3);
        open(menu);
        feature.panel(contents(menu));
        game.accept(new Facts.MenuClosed(1));
        var keys = List.of(ARMOR_HELMET, ARMOR_CHESTPLATE, ARMOR_LEGGINGS, ARMOR_BOOTS);
        var ports = keys.stream().map(values::publish).toList();
        var items = contents(menu).items();
        for (int i = 0; i < 4; i++) ports.get(i).set(items.get(9 * i + 2));
        assertEquals(3L, values.get(Wardrobe.WORN).orElseThrow());
        location("dynamic");
        location("hub");
        assertEquals(3L, values.get(Wardrobe.WORN).orElseThrow());
        assertTrue(changes.isEmpty());
        ports.getFirst().set(items.get(4));
        assertTrue(values.get(Wardrobe.WORN_MIXED).orElseThrow());
        assertTrue(values.get(Wardrobe.WORN).isEmpty());
        assertTrue(changes.isEmpty());
        for (int i = 1; i < 4; i++) ports.get(i).set(items.get(9 * i + 4));
        assertEquals(5L, values.get(Wardrobe.WORN).orElseThrow());
        assertTrue(values.get(Wardrobe.WORN_MIXED).isEmpty());
        assertEquals(List.of(Map.of("from", 3L, "to", 5L, "label", "Gear 5 / 0")), changes);
    }

    @Test void theStorageSearchKnowsEachPiecePageAndAge() {
        open(WardrobeFixtures.page(2, 11));
        game.accept(new Facts.MenuClosed(1));
        for (int round = 0; round < 2; round++) {
            var kept = values.get(KeptItems.WARDROBE).orElseThrow().items();
            assertEquals(36, kept.size());
            var worn = kept.stream().filter(KeptItems.Item::worn).toList();
            assertEquals(4, worn.size());
            assertEquals("Set 11", worn.getFirst().spot());
            assertEquals(2, worn.getFirst().page());
            assertEquals(0, worn.getFirst().seenMillis(), "read at the test's clock, not unknown");
            game.warp("mini9", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        }
        game.warp("mini10", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        assertTrue(values.get(KeptItems.WARDROBE).map(all -> all.items().isEmpty()).orElse(true));
    }
}
