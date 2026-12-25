package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class GardenLevelTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    private ReplayHarness game;
    private Values values;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "garden", "Apple", ONE);
        values = game.session().values();
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private SlotItem slot(int index, String id, String name, String... lore) {
        return new SlotItem(index, "minecraft:clay", id, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private static final String FIRST = "Earn Garden experience by";
    private static final String MAX = "Max level reached!";

    private void icon(String title, int index, String name, String line, String amount) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(index, null, name, FIRST, line, amount))));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    @Test void maxIconsAndMovedSlot() {
        icon("Farming Skill", 39, "Garden Level XV", MAX, "                     62,438");
        assertEquals("Garden XV · 2,318 past max", values.get(GardenLevel.ROW).orElseThrow());
        icon("Desk", 4, "Garden Level XV", MAX, "60,120");
        assertEquals(0L, values.get(GardenLevel.PAST).orElseThrow());
        assertEquals("Garden XV", values.get(GardenLevel.ROW).orElseThrow());
        icon("Garden Levels", 0, "Garden Levels", MAX, "                     325,396");
        assertEquals(325396L, values.get(GardenLevel.TOTAL).orElseThrow());
        icon("SkyBlock Menu", 31, "Garden Desk", MAX, "2,318");
        assertEquals("Garden XV · 2,318 XP", values.get(GardenLevel.ROW).orElseThrow());
        assertTrue(values.get(GardenLevel.PAST).isEmpty());
        assertTrue(values.get(GardenLevel.TOTAL).isEmpty());
        assertTrue(values.get(GardenLevel.LEFT).isEmpty());
        assertEquals(0L, values.get(GardenLevel.SESSION).orElseThrow());
    }

    @Test void gainsAndMenuCorrection() {
        chat("    +15 Garden Experience");
        assertTrue(values.get(GardenLevel.TOTAL).isEmpty());
        assertEquals(15L, values.get(GardenLevel.SESSION).orElseThrow());
        icon("Desk", 5, "Garden Level 1", "Progress to Level II: 0%", "0/70");
        assertEquals(1L, values.get(GardenLevel.LEVEL).orElseThrow());
        assertEquals(70L, values.get(GardenLevel.LEFT).orElseThrow());
        icon("Desk", 8, "Garden Level X", "Progress to Level XI: 99%", "9,970/10k");
        chat("Player:     +15 Garden Experience");
        chat("    +15 Garden Experience");
        chat("    +15 Garden Experience");
        assertEquals(11L, values.get(GardenLevel.LEVEL).orElseThrow());
        assertEquals(10000L, values.get(GardenLevel.LEFT).orElseThrow());
        chat("    +1,200 Garden Experience");
        chat("    +1.2k Garden Experience");
        assertEquals(22520L, values.get(GardenLevel.TOTAL).orElseThrow());
        icon("Desk", 4, "Garden Level XIV", "Progress to Level 15: 78.9%", "                     7,891/10k");
        assertEquals(58011L, values.get(GardenLevel.TOTAL).orElseThrow());
        var tips = game.services().tooltips().iconLines(List.of(FIRST), false);
        assertEquals(List.of("2,109 Garden XP left", "+2,445 Garden XP this session"),
                tips.stream().map(TooltipLine::text).toList());
        icon("Desk", 4, "Garden Level XIV", "Progress to Level XV: 78.9%", "7,891/12k");
        assertEquals("Garden XIV · 7,891/12k XP", values.get(GardenLevel.ROW).orElseThrow());
        assertTrue(game.session().unparsed().entries().stream().anyMatch(e -> e.source().equals("garden.level")));
        assertTrue(values.get(GardenLevel.LEFT).isEmpty());
        assertTrue(values.get(GardenLevel.TOTAL).isEmpty());
    }

    @Test void tabDoesNotReplaceMenuOrWakeCard() {
        icon("Desk", 8, "Garden Level X", "Progress to Level XI: 10%", "1,000/10k");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("               Info",
                "Garden Level: 15").stream().map(GameText::of).toList()));
        assertEquals(10L, values.get(GardenLevel.LEVEL).orElseThrow());
        assertFalse(GardenHud.happening(values));
        var expanded = values.publish(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED);
        expanded.set(false);
        assertFalse(GardenHud.content(values).toString().contains("Garden X"));
        expanded.set(true);
        assertTrue(GardenHud.content(values).toString().contains("Garden X · 9,000 XP left"));
    }

    @Test void visitorLogDoesNotAddTheOfferAgain() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Sam"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(12, null, "Accept Offer", "ITEMS REQUIRED",
                "Enchanted Hay Bale x2", "Rewards:", "+20 Garden Experience", "Click to accept!"))));
        chat("  OFFER ACCEPTED with Sam (RARE)");
        chat("    +20 Garden Experience");
        assertEquals(1L, values.get(VisitorLog.counter("accepted")).orElseThrow());
        assertEquals(20L, values.get(GardenLevel.SESSION).orElseThrow());
    }

    @Test void tabReadBeforeTheProfileIdStays() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("               Info",
                "Area: Garden", " Server: mini2", " Garden Level: XII").stream().map(GameText::of).toList()));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ONE), false));
        assertEquals("Garden XII", values.get(GardenLevel.ROW).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + TWO), false));
        assertTrue(values.get(GardenLevel.ROW).isEmpty());
    }

    @Test void tabThenProfileSavedMenuAndDamagedLabel() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("               Info",
                "Area: Garden", " Server: mini1", " Garden Level: XV").stream().map(GameText::of).toList()));
        assertEquals("Garden XV", values.get(GardenLevel.ROW).orElseThrow());
        assertTrue(values.get(GardenLevel.TOTAL).isEmpty());
        game.warp("mini2", "garden", "Apple", ONE);
        assertTrue(values.get(GardenLevel.LEVEL).isEmpty());
        icon("Desk", 12, "Garden Level XII", "Progress to Level XIII: 66%", "6,585/10k");
        chat("    +15 Garden Experience");
        game.warp("mini3", "garden", "Apple", ONE);
        assertEquals("Garden XII · 3,400 XP left", values.get(GardenLevel.ROW).orElseThrow());
        assertEquals(15L, values.get(GardenLevel.SESSION).orElseThrow());
        game.warp("mini4", "garden", "Pear", TWO);
        assertTrue(values.get(GardenLevel.LEVEL).isEmpty());
        assertTrue(values.get(GardenLevel.SESSION).isEmpty());
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("garden_level")).setLabel("total", "v1:damaged");
        game.warp("mini5", "garden", "Pear", TWO);
        assertTrue(values.get(GardenLevel.TOTAL).isEmpty());
    }

    @Test void aDeskOpenedBeforeTheProfileIdStays() {
        icon("Desk", 8, "Garden Level X", "Progress to Level XI: 10%", "1,000/10k");
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        icon("Desk", 8, "Garden Level X", "Progress to Level XI: 50%", "5,000/10k");
        chat("Profile ID: " + ONE);
        assertEquals("Garden X · 5,000 XP left", values.get(GardenLevel.ROW).orElseThrow());
        game.warp("mini3", "garden", "Apple", ONE);
        assertEquals("Garden X · 5,000 XP left", values.get(GardenLevel.ROW).orElseThrow());
        chat("Profile ID: " + TWO);
        assertTrue(values.get(GardenLevel.ROW).isEmpty());
    }
}
