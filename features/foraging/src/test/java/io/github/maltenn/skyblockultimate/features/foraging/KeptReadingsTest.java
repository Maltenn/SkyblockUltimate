package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What the features keep between two readings of the same thing follows every change that matters. */
class KeptReadingsTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String PEAR = "00000000-0000-0000-0000-000000000002";
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.EPOCH;

    private void open(String... features) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> Set.of(features).contains(f.id().value())).toList()));
        values = game.session().values();
        game.prices().bazaar("SHARD_CINDER_BAT", 20, 10).bazaar("SHARD_BIRRIES", 30, 25);
    }

    @AfterEach void healthy() {
        TextPattern.applyRemote(Map.of(), ignored -> false);
        assertEquals(List.of(), game == null ? List.of() : game.errors());
    }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private void menu(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        paint(items);
    }

    private void paint(SlotItem... items) {
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var canvas = new TextCanvas(160, 90);
        panels.update(new MenuContents(Optional.of(menu()), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private String hover(int slot) {
        var panels = game.services().menuPanels();
        var canvas = new TextCanvas(160, 90);
        panels.hover(menu(), menu().item(slot).orElseThrow(), false, Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    private static SlotItem bat(int owned) {
        return icon(10, "Cinderbat Shard", "Agility X (Combat)", "Owned: " + owned + " Shards", "R2");
    }

    private static final SlotItem BIRRIES = icon(11, "Birries", "Wisdom X [Foraging]", "Owned: 4 Shards", "C1");

    private static SlotItem clock(int seconds) {
        return icon(49, "Close", "Ends in " + seconds + "s");
    }

    @Test void huntingBoxRepaints() {
        open("foraging.hunting_box", "foraging.fusion");
        game.warp("mini1", "hub", "Apple", APPLE);
        menu("Hunting Box", bat(2), BIRRIES, clock(3));
        assertEquals(120L, values.get(HuntingBox.VALUE).orElseThrow());
        assertTrue(hover(10).contains("Cinderbat"));
        paint(bat(2), BIRRIES, clock(2));
        assertTrue(panel().contains("Hunting Box"));
        assertTrue(hover(11).contains("Birries"));
        assertTrue(game.services().slotOverlays().menuSlotDecoration(menu().item(10).orElseThrow(), menu()).isPresent());
        // One more shard, then the same page with other prices.
        paint(bat(3), BIRRIES, clock(1));
        assertEquals(130L, values.get(HuntingBox.VALUE).orElseThrow());
        game.prices().bazaar("SHARD_CINDER_BAT", 90, 70);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        paint(bat(3), BIRRIES, clock(0));
        assertEquals(310L, values.get(HuntingBox.VALUE).orElseThrow());
        assertTrue(hover(10).contains("210"), hover(10));
        // A shard that left the page, and the age of an old reading.
        paint(BIRRIES);
        assertEquals(1L, values.get(HuntingBox.KINDS).orElseThrow());
        now = now.plusSeconds(600);
        game.ticks(1200);
        assertEquals(10L, values.get(HuntingBox.READ_AGE_MINUTES).orElseThrow());
        paint(BIRRIES, clock(9));
        assertEquals(0L, values.get(HuntingBox.READ_AGE_MINUTES).orElseThrow());
        // The other profile has its own box, even with the same icons in the menu.
        game.warp("mini2", "hub", "Pear", PEAR);
        menu("Hunting Box", BIRRIES);
        assertEquals(100L, values.get(HuntingBox.VALUE).orElseThrow());
        game.warp("mini3", "hub", "Apple", APPLE);
        assertEquals(1L, values.get(HuntingBox.KINDS).orElseThrow());
    }

    @Test void correctedPatternReadsTheIconsAgain() {
        var reader = new BoxReading(TextPattern::compiled);
        var title = new Menu("unknown", "Hunting Box", Optional.empty(), 54, List.of(
                BeaconBoardTest.item(10, "player_head", "Birries", false, "Stored: 4", "Owned: 2 Shards")));
        assertEquals(2, reader.read(title).orElseThrow().shards().getFirst().owned());
        TextPattern.applyRemote(Map.of(BoxPatterns.OWNED.key(),
                new PatternOverride("Stored: (?<count>\\d+)", List.of("Stored: 4"))), ignored -> false);
        var corrected = reader.read(title).orElseThrow();
        assertTrue(corrected.shards().isEmpty() || corrected.shards().getFirst().owned() == 4);
        assertNotEquals(2, corrected.shards().stream().mapToLong(BoxShard::owned).sum());
        TextPattern.applyRemote(Map.of(), BoxPatterns.TITLE.key()::equals);
        assertTrue(reader.read(title).isEmpty());
        TextPattern.applyRemote(Map.of(), ignored -> false);
        assertEquals(2, reader.read(title).orElseThrow().shards().getFirst().owned());
    }

    @Test void forestTreeRepaints() {
        open("foraging.hotf");
        game.warp("mini1", "hub", "Apple", APPLE);
        var heart = icon(1, "Heart of the Forest", "Tokens of the Forest: 3", "Forest Whispers: 5,000");
        menu("Heart of the Forest", heart, icon(2, "Sweep", "Level 2/50", "ENABLED"), clock(3));
        assertEquals("Sweep: 2/50 enabled", values.get(Hotf.PERKS).orElseThrow());
        String before = panel();
        paint(heart, icon(2, "Sweep", "Level 2/50", "ENABLED"), clock(2));
        assertEquals(before, panel());
        paint(heart, icon(2, "Sweep", "Level 3/50", "ENABLED"), clock(1));
        assertEquals("Sweep: 3/50 enabled", values.get(Hotf.PERKS).orElseThrow());
        assertNotEquals(before, panel());
        String level3 = panel();
        paint(icon(1, "Heart of the Forest", "Tokens of the Forest: 3", "Forest Whispers: 100"),
                icon(2, "Sweep", "Level 3/50", "ENABLED"));
        assertEquals(100L, values.get(Hotf.WHISPERS).orElseThrow());
        assertNotEquals(level3, panel());
        String poor = hover(2);
        game.kernel().settings().set(Hotf.LEVELS, 3L);
        paint(icon(1, "Heart of the Forest", "Tokens of the Forest: 3", "Forest Whispers: 100"),
                icon(2, "Sweep", "Level 3/50", "ENABLED"), clock(0));
        hover(1); // The pointer goes away and comes back.
        assertNotEquals(poor, hover(2));
        assertEquals("3", game.services().slotOverlays().iconDecoration("Sweep", List.of("Level 3/50", "ENABLED"),
                Optional.of(menu())).orElseThrow().text().orElseThrow());
        assertEquals("4", game.services().slotOverlays().iconDecoration("Sweep", List.of("Level 4/50", "ENABLED"),
                Optional.of(menu())).orElseThrow().text().orElseThrow());
    }

    @Test void logsAreCountedOncePerVisit() {
        open("foraging.wood_rate");
        game.kernel().settings().set(WoodRate.GUARD_SECONDS, 0L);
        game.warp("mini1", "foraging_1", "Apple", APPLE);
        SkyblockItem four = WoodsTest.stack("LOG", 4), other = WoodsTest.stack("ENCHANTED_FIG_LOG", 1);
        hold(Map.of(0, four));
        hold(Map.of(0, four, 35, other));
        assertEquals(160L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        hold(Map.of(35, four, 0, other));
        assertEquals(160L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        // The first look of another island is a baseline, also when it equals the last one.
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "galatea", null));
        hold(Map.of(35, four, 0, other));
        hold(Map.of(35, four, 0, other));
        assertEquals(160L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
        hold(Map.of(35, WoodsTest.stack("LOG", 5), 0, other));
        assertEquals(161L, values.get(WoodRate.LOGS_SESSION).orElseThrow());
    }

    private void hold(Map<Integer, SkyblockItem> slots) {
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    @Test void sweepEstimatesComeBackAfterAProfileChange() {
        open("foraging.sweep");
        game.warp("mini1", "foraging_2", "Apple", APPLE);
        stats(100);
        double first = values.get(SweepStats.EXPECTED_FIG).orElseThrow();
        stats(200);
        assertNotEquals(first, values.get(SweepStats.EXPECTED_FIG).orElseThrow());
        game.warp("mini2", "foraging_2", "Pear", PEAR);
        stats(100);
        assertEquals(first, values.get(SweepStats.EXPECTED_FIG).orElseThrow());
        for (String line : List.of("Sweep Details: 100 Sweep", "  Fig Tree Toughness: 7 6 Logs")) {
            game.accept(new Facts.Chat(GameText.of(line), false));
        }
        now = now.plusSeconds(2);
        game.ticks(1);
        assertEquals(6, values.get(SweepStats.EXPECTED_FIG).orElseThrow());
    }

    private void stats(int sweep) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), List.of(GameText.of("Info"),
                GameText.of("Stats:"), GameText.of(" Sweep: ∮" + sweep))));
    }

    @Test void blocksOfTheAxeAreThoseOfItsFlight() {
        for (int yaw = -180; yaw < 180; yaw += 13) {
            for (int pitch = -90; pitch <= 90; pitch += 7) {
                var eye = new Vec3(3.3 + yaw, 70.62, -8.1);
                var look = AxeFlight.direction(new Look(yaw, pitch));
                assertEquals(AxeFlight.trace(eye, look, 50).blocks(), AxeFlight.blocks(eye, look, 50), yaw + " " + pitch);
            }
        }
    }
}
