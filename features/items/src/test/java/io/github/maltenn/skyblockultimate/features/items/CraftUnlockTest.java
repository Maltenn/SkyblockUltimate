package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.util.*;
import org.junit.jupiter.api.Test;

class CraftUnlockTest {
    static final String APPLE = "00000000-0000-0000-0000-000000000001";
    static final String OTHER = "00000000-0000-0000-0000-000000000002";

    static void mining(ReplayHarness game, String... names) {
        category(game, "Mining", names);
    }

    static void category(ReplayHarness game, String category, String... names) {
        game.accept(new Facts.MenuOpened(2, GameText.of(category + " Collections"), 54));
        var slots = new ArrayList<SlotItem>();
        slots.add(new SlotItem(49, "minecraft:barrier", null, 1, GameText.of("Back"), List.of()));
        for (String name : names) {
            slots.add(new SlotItem(10 + slots.size(), "minecraft:stone", name.split(" ")[0].toUpperCase(Locale.ROOT),
                    1, GameText.of(name), List.of()));
        }
        game.accept(new Facts.MenuContents(2, slots));
        game.accept(new Facts.MenuClosed(2));
    }

    static void withoutRecipeBook(ReplayHarness game) {
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(
                "items.recipe_book.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
    }

    static void page(ReplayHarness game, String key, boolean locked) {
        var plans = new CraftPlanBook();
        var part = new CraftPlanBook.Item("Gem", Optional.of("GEM"));
        plans.save(new CraftPlanBook.Saved(new CraftPlanBook.Recipe(new CraftPlanBook.Item(key, Optional.of(key)),
                1, List.of(new CraftPlanBook.Material(part, 1, false)), locked), 1, Map.of()));
        var saved = game.kernel().services().get(Trackers.class).tracker(CraftSteps.RECIPES);
        plans.encode().forEach(saved::setLabel);
    }

    static void carry(ReplayHarness game, String key) {
        var item = ItemReader.read(Map.of("id", key), key, List.of(), 1).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(1, item)));
    }

    static void wolf(ReplayHarness game, int level) {
        game.accept(new Facts.Chat(GameText.of("Wolf Slayer LVL " + level + " - Next LVL in 123,456 XP!"), false));
    }

    @Test void amountCanReachTheThresholdBeforeTheTierUpdates() {
        for (int amount : List.of(99, 100, 101)) {
            var access = new CraftAccess(new PlayerProgress(Map.of("Cactus", new PlayerProgress.Collection(0, amount)),
                    Set.of(), Map.of()));
            assertEquals(amount < 100, access.locked("CACTUS_GENERATOR_1"));
            assertEquals("", access.check("CACTUS_GENERATOR_1"));
        }
    }
}
