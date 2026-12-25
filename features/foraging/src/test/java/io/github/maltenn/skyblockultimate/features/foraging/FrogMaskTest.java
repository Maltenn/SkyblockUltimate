package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class FrogMaskTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final Instant MIDNIGHT = SkyblockCalendar.startOfDay(190000);
    private Instant now = MIDNIGHT.minusSeconds(720);
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> helmet;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        helmet = values.publish(SkyblockValues.ARMOR_HELMET);
        game.services().triggers().listen(Id.of("foraging.frog_mask_wrong"), events::add);
        game.warp("mini1", "foraging_1", "Apple", ONE);
        area("Birch Park");
        wear("Dark Thicket");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + name))));
        assertEquals(name, values.get(SkyblockValues.AREA).orElseThrow());
    }

    private SkyblockItem mask(String id, String line) {
        return ItemReader.read(Map.of("id", id), id, List.of("Every SkyBlock day, a random region",
                "in The Park is selected. While in that", "region, gain:", "+20 Foraging Fortune",
                "+5☯ Foraging Wisdom", "", line, "", "Ribbit, ribbit!", "EPIC CARNIVAL MASK"), 1).orElseThrow();
    }

    private void wear(String name) { helmet.set(mask("FROG_MASK", "Today's region: " + name)); }
    private int cuts;
    private void cut(String block) {
        game.kernel().events().post(new BlockBroken("minecraft:" + block, new Vec3(++cuts, 64, 2), now.toEpochMilli()));
    }
    private void log() { cut("oak_log"); }
    private void pair() { log(); cut("birch_wood"); }
    private void advance(int seconds) { now = now.plusSeconds(seconds); game.ticks(20); }
    private void absent() {
        assertTrue(values.get(FrogMask.REGION).isEmpty());
        assertTrue(values.get(FrogMask.ACTIVE).isEmpty());
        assertTrue(values.get(FrogMask.LEFT).isEmpty());
    }

    @Test void wornLoreAndSidebar() {
        var entry = game.session().patterns().entries().stream()
                .filter(e -> e.declared().equals(FrogMaskPatterns.REGION)).findFirst().orElseThrow();
        assertEquals(Confidence.OBSERVED, entry.confidence());
        assertEquals("Dark Thicket", values.get(FrogMask.REGION).orElseThrow());
        assertEquals(720L, values.get(FrogMask.LEFT).orElseThrow());
        assertFalse(values.get(FrogMask.ACTIVE).orElseThrow());
        wear("Jungle Island");
        assertEquals("Jungle Island", values.get(FrogMask.REGION).orElseThrow());
        area("Jungle Island");
        assertTrue(values.get(FrogMask.ACTIVE).orElseThrow());
        pair();
        assertTrue(events.isEmpty());
    }

    @Test void twoBreaksAndNoNagging() {
        assertTrue(events.isEmpty());
        log();
        assertTrue(events.isEmpty());
        advance(10);
        cut("spruce_wood");
        assertEquals(List.of(Map.of("region", "Dark Thicket", "area", "Birch Park")), events);
        for (int i = 0; i < 60; i++) { advance(10); log(); }
        assertEquals(1, events.size());
        assertEquals(1, game.said().stream().filter(s -> s.endsWith("line: Frog Mask · Dark Thicket today")).count());
        assertTrue(game.alerts().isEmpty());
    }

    @Test void repeatNeedsMoreChopping() {
        game.kernel().settings().set(FrogMask.REPEAT_MINUTES, 5L);
        pair();
        advance(299);
        pair();
        assertEquals(1, events.size());
        advance(1);
        assertEquals(1, events.size());
        log();
        assertEquals(2, events.size());
    }

    @Test void unrelatedBreaksAndLongGap() {
        log();
        cut("oak_leaves");
        cut("birch_planks");
        cut("wheat");
        advance(11);
        log();
        assertTrue(events.isEmpty());
    }

    @Test void onlyWornAndReadable() {
        helmet.clear();
        game.kernel().events().post(new InventorySnapshot(Map.of(2, mask("FROG_MASK", "Today's region: Dark Thicket"))));
        absent();
        pair();
        for (var item : List.of(mask("BEE_MASK", "Today's region: Dark Thicket"), mask("FROG_MASK", ""),
                mask("FROG_MASK", "Today's region: ???"))) {
            helmet.set(item);
            absent();
            pair();
        }
        wear("Dark Thicket");
        log();
        helmet.clear();
        wear("Dark Thicket");
        log();
        assertTrue(events.isEmpty());
        log();
        assertEquals(1, events.size());
    }

    @Test void smallPlacesAndUnknownRegion() {
        for (String place : List.of("Howling Cave", "Melody's Plateau", "Viking Longhouse", "Trials of Fire",
                "Soul Cave", "Spirit Cave", "New Place")) {
            area(place);
            pair();
        }
        area("Spruce Woods");
        wear("New Grove");
        pair();
        assertEquals("New Grove", values.get(FrogMask.REGION).orElseThrow());
        assertTrue(game.session().unparsed().entries().stream().anyMatch(e -> e.text().contains("New Grove")));
        assertTrue(events.isEmpty());
    }

    @Test void separateAreasAndMutedTrigger() {
        game.kernel().settings().set(FrogMask.ALERT, false);
        log();
        area("Savanna Woodland");
        log();
        assertTrue(events.isEmpty());
        log();
        area("Birch Park");
        pair();
        area("Savanna Woodland");
        pair();
        assertEquals(2, events.size());
        assertTrue(game.said().isEmpty());
    }

    @Test void soundIsOptInAndSharesTheCooldown() {
        game.kernel().settings().set(FrogMask.SOUND, true);
        pair();
        pair();
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test void damagedSaveAndWarpDuringMidnightGrace() {
        pair();
        game.services().trackers().damageLabels();
        advance(721);
        game.warp("mini2", "foraging_1", "Apple", ONE);
        area("Birch Park");
        pair();
        assertEquals(1, events.size());
        assertTrue(values.get(FrogMask.REGION).isEmpty());
        advance(14);
        pair();
        assertEquals(2, events.size());
    }

    @Test void midnightWaitsForNewLoreAndFreshBreaks() {
        pair();
        advance(720);
        pair();
        assertTrue(values.get(FrogMask.REGION).isEmpty());
        wear("Jungle Island");
        log();
        assertEquals(1, events.size());
        log();
        assertEquals("Jungle Island", events.getLast().get("region"));
    }

    @Test void repeatedRegionAfterGrace() {
        pair();
        advance(734);
        pair();
        advance(1);
        log();
        assertEquals(1, events.size());
        log();
        assertEquals(2, events.size());
    }

    @Test void travelAndProfile() {
        pair();
        area("Spruce Woods");
        log();
        for (String island : List.of("hub", "galatea")) {
            game.warp("mini2", island, "Apple", ONE);
            area("Birch Park");
            absent();
            pair();
        }
        game.warp("mini3", "the_park", "Apple", ONE);
        area("Spruce Woods");
        log();
        area("Birch Park");
        pair();
        assertEquals(1, events.size());
        game.warp("mini4", "foraging_1", "Pear", "00000000-0000-0000-0000-000000000002");
        area("Birch Park");
        pair();
        assertEquals(2, events.size());
    }

    @Test void disableAndEnable() {
        pair();
        var enabled = Setting.toggle("foraging.frog_mask.enabled", true);
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        absent();
        pair();
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        log();
        assertEquals(1, events.size());
        log();
        assertEquals(2, events.size());
    }

    @Test void expandedWoodOnly() {
        var expanded = values.publish(HudWidget.EXPANDED);
        expanded.set(true);
        assertEquals(Element.EMPTY, WoodCard.render(values));
        area("Dark Thicket");
        var empty = OptionalDouble.empty();
        game.kernel().events().post(new SkillXpGained("Foraging", 15, empty, empty, empty));
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        game.kernel().events().post(new InventorySnapshot(Map.of(0, WoodsTest.stack("LOG", 3))));
        var card = (Element.Box) WoodCard.render(values);
        assertTrue(((Element.Flow) card.child()).children().contains(
                Ui.value("Frog Mask · Dark Thicket · 12m left", Tone.SUCCESS)));
        expanded.set(false);
        assertFalse(WoodCard.render(values).toString().contains("Frog Mask"));
        expanded.set(true);
        game.kernel().settings().set(FrogMask.ROW, false);
        assertFalse(WoodCard.render(values).toString().contains("Frog Mask"));
    }

    @Test void countsWhenOnlyTheServerTakesTheLog() {
        for (int x = 1; x <= 2; x++) {
            var at = new Vec3(x, 64, 9);
            game.session().minedBlocks().digging(at, now.toEpochMilli());
            game.session().minedBlocks().changed("minecraft:oak_log", "minecraft:air", at, now.toEpochMilli());
        }
        assertEquals(1, events.size());
    }
}
