package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.ReeledItem;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CatchNameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.catch_name.enabled", false);
    private ReplayHarness replay;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().getFirst());
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = replay.kernel().settings();
        assertFalse(settings.get(ENABLED));
        assertFalse(replay.services().reeledItems().wanted());
        settings.set(ENABLED, true);
        replay.kernel().features().refresh();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private static ReeledItem item(int entity, String id, String name, int count, Rarity rarity) {
        return new ReeledItem(entity, new SkyblockItem(id, Optional.empty(), name, List.of(), count,
                Optional.of(rarity), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of()));
    }

    private List<Shape> reel(ReeledItem... items) {
        replay.services().reeledItems().update(List.of(items));
        replay.ticks(1);
        return replay.services().worldShapes().shapes();
    }

    @Test
    void namesTheCatchInItsRarityAndAddsAWorthwhilePrice() {
        replay.prices().bazaar("RAW_FISH:1", 40, 30).bazaar("ENCHANTED_COD", 9_000, 8_000);
        assertEquals(List.of(new Shape.Tag(5, .7, "Raw Salmon ×3", 0xFFFFFFFF)),
                reel(item(5, "RAW_FISH:1", "Raw Salmon", 3, Rarity.COMMON)));
        var text = ((Shape.Tag) reel(item(6, "ENCHANTED_COD", "Enchanted Cod", 2, Rarity.UNCOMMON)).getFirst()).text();
        assertEquals("Enchanted Cod ×2 · 16k", text);
        settings.set(CatchName.SHOW_FROM, 20_000L);
        assertEquals(List.of(), replay.services().worldShapes().shapes());
    }

    @Test
    void unknownPriceStillShowsAndSpentBaitDoesNot() {
        settings.set(CatchName.SHOW_FROM, 20_000L);
        var tags = reel(item(1, "FISH_BAIT", "Fish Bait", 1, Rarity.COMMON),
                item(2, "NEW_THING", "New Thing", 1, Rarity.EPIC), item(3, "OTHER", "Other", 1, Rarity.RARE));
        assertEquals(List.of(new Shape.Tag(2, .7, "New Thing", 0xFF000000 | Rarity.EPIC.rgb()),
                new Shape.Tag(3, 1, "Other", 0xFF000000 | Rarity.RARE.rgb())), tags);
        assertEquals(List.of(), reel());
    }

    @Test
    void onlyNamedCatchesAreKeptFromGroundLoot() {
        reel(item(1, "FISH_BAIT", "Fish Bait", 1, Rarity.COMMON), item(2, "NEW_THING", "New Thing", 1, Rarity.EPIC));
        assertEquals(Set.of(2), replay.services().groundItems().labelled());
        reel();
        assertEquals(Set.of(), replay.services().groundItems().labelled());
    }

    @Test
    void switchingOffStopsReading() {
        reel(item(2, "NEW_THING", "New Thing", 1, Rarity.EPIC));
        assertEquals(Set.of(2), replay.services().groundItems().labelled());
        settings.set(ENABLED, false);
        replay.kernel().features().refresh();
        assertFalse(replay.services().reeledItems().wanted());
        assertEquals(Set.of(), replay.services().groundItems().labelled());
        assertEquals(List.of(), replay.services().worldShapes().shapes());
    }

    private static ReeledItem coins(int entity) {
        return new ReeledItem(entity, io.github.maltenn.skyblockultimate.core.world.CoinHeads.item(
                "16b90f4fa3ec106bfef21f3b75f541a18e4757674f7d58250fa7e74952f087dc").orElseThrow());
    }

    @Test
    void coinsSayHowManyOnceTheChatDoes() {
        assertEquals(List.of(new Shape.Tag(4, .7, "Coins", 0xFFFFAA00)), reel(coins(4)));
        replay.accept(new Facts.Chat(io.github.maltenn.skyblockultimate.domain.fact.GameText.of(
                "\uE025 GOOD CATCH! You caught 36,064 Coins!"), false));
        assertEquals(List.of(new Shape.Tag(4, .7, "Coins · 36.1k", 0xFFFFAA00)), replay.services().worldShapes().shapes());
        assertEquals(Set.of(4), replay.services().groundItems().labelled());
        settings.set(CatchName.SHOW_FROM, 50_000L);
        assertEquals(List.of(), replay.services().worldShapes().shapes());
    }
}
