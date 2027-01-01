package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.ShopReadTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class GreenhouseArmorTest {
    private static final String ID = "garden.greenhouse_armor";
    private static final String APPLE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final Vec3 BED = new Vec3(91, 74, -5);
    private static final String LINE = ID + " line: Farming armor is off";
    private long now = 1_800_000_000_000L;
    private ReplayHarness game;
    private Trackers trackers;
    private int triggers;

    @BeforeEach void start(@TempDir Path folder) {
        // The reminder alone must read Configure Plots with garden.plots and the layout feature off.
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), f -> f.id().value().equals(ID),
                new GeneratedModule().modules().getFirst()).showNotices();
        trackers = game.kernel().services().get(Trackers.class);
        game.services().triggers().listen(Id.of(ID + "_off"), ignored -> triggers++);
        game.warp("mini1", "garden", "Apple", APPLE).ticks(2);
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
        assertEquals(game.said().size(), triggers);
    }

    private void configure() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Configure Plots"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(23, "minecraft:grass_block", null, 1, GameText.of("Plot - 3"), List.of(GameText.of("Greenhouse Plot"))),
                new SlotItem(21, "minecraft:grass_block", null, 1, GameText.of("Plot - 2"), List.of()))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void wear(String id) {
        game.kernel().events().post(new WornSnapshot(id.isEmpty() ? Map.of() : Map.of(39, item(id))));
    }

    private void carry(String id) {
        game.kernel().events().post(new InventorySnapshot(Map.of(9, item(id))));
    }

    private void cut(Vec3 pos) {
        game.kernel().events().post(new BlockBroken("minecraft:wheat", pos, now));
    }

    private void pair() {
        cut(BED);
        cut(BED.add(1, 0, 0));
    }

    @Test void carriedAndCombatArmorOnceEvenAfterChangingBack() {
        configure();
        carry("MELON_BOOTS");
        wear("NECRON_HELMET");
        cut(BED);
        assertTrue(game.said().isEmpty());
        now += 10_000;
        cut(BED.add(9, 0, 9));
        assertEquals(List.of(LINE), game.said());
        wear("SQUASH_HELMET");
        now += 3_600_000;
        wear("");
        pair();
        assertEquals(List.of(LINE), game.said());
    }

    @Test void unreadThenOnePieceThenBare() {
        configure();
        carry("CROPIE_LEGGINGS");
        pair();
        wear("HELIANTHUS_HELMET");
        pair();
        assertTrue(game.said().isEmpty());
        wear("");
        pair();
        assertEquals(List.of(LINE), game.said());
    }

    @Test void noKnownPieceAndSimilarIdsStayQuiet() {
        configure();
        wear("");
        pair();
        carry("ENCHANTED_MELON");
        wear("SUPER_MELON_HELMET");
        pair();
        assertTrue(game.said().isEmpty());
    }

    @Test void outsideBedsOrdinaryPlotAndSlowCorrectionsDoNotCount() {
        configure();
        carry("FERMENTO_CHESTPLATE");
        wear("");
        cut(BED.add(-192, 0, 0));
        cut(BED.add(-191, 0, 0));
        cut(BED.add(10, 0, 0));
        cut(BED.add(0, 0, -1));
        cut(BED.add(0, 1, 0));
        game.kernel().events().post(new BlockBroken("minecraft:dirt", BED, now));
        cut(BED);
        now += 11_000;
        cut(BED.add(2, 0, 0));
        assertTrue(game.said().isEmpty());
        cut(BED.add(3, 0, 0));
        assertEquals(List.of(LINE), game.said());
    }

    @Test void guest() {
        configure();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of(GameText.of("8:50am")))).ticks(4);
        carry("MELON_BOOTS");
        wear("");
        pair();
        assertTrue(game.said().isEmpty());
    }

    @Test void wornHistorySurvivesWarpButNotAnotherProfile() {
        configure();
        wear("CROPIE_HELMET");
        game.warp("mini2", "hub", "Apple", APPLE);
        game.warp("mini3", "garden", "Apple", APPLE);
        pair();
        assertTrue(game.said().isEmpty());
        wear("");
        pair();
        assertEquals(List.of(LINE), game.said());
        now += 60_000;
        game.warp("mini4", "garden", "Apple", APPLE);
        wear("");
        pair();
        assertEquals(List.of(LINE), game.said());
        now += 30 * 60_000L;
        pair();
        assertEquals(List.of(LINE, LINE), game.said());
        now += 31 * 60_000L;
        game.warp("mini5", "garden", "Pear", "791d6a3b-23ea-4541-80b5-771facc73b16");
        configure();
        wear("");
        pair();
        assertEquals(List.of(LINE, LINE), game.said());
    }

    @Test void storageAndValidLayoutAloneAfterDamagedSave() {
        var layouts = trackers.tracker(Id.of(GreenhouseLayout.ID));
        layouts.setLabel("plot_3", "damaged");
        trackers.tracker(Id.of(ID)).setLabel("worn", "damaged");
        wear("");
        pair();
        layouts.setLabel("plot_3", new GreenhousePlan(List.of(
                new GreenhousePlan.Spot(0, 0, GreenhouseCrop.ALL.getFirst(), false))).save());
        pair();
        assertTrue(game.said().isEmpty());
        var entry = new StorageStock.Entry("SQUASH_BOOTS", Optional.empty(), "Boots", 1, false);
        try (var stock = game.session().values().publish(StorageStock.STOCK)) {
            stock.set(new StorageStock(List.of(new StorageStock.Page("ender_chest", 1, now, List.of(entry)))));
            pair();
            assertEquals(List.of(LINE), game.said());
        }
    }
}
