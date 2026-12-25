package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.features.garden.Fortune.*;

class FortuneTest {
    private Instant now = Instant.parse("2026-12-14T17:00:00Z");
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> changes = new ArrayList<>(), cuts = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        profile(1);
        values = game.session().values();
        game.services().triggers().listen(Id.of("garden.fortune_changed"), changes::add);
        game.services().triggers().listen(Id.of("garden.fortune_penalty"), cuts::add);
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab" + id), false));
    }

    private void menu() {
        game.kernel().events().post(new MenuChanged(Optional.of(FortuneReadTest.SCREEN), Optional.empty()));
    }

    private void tab(String name, String... lines) {
        game.kernel().events().post(new TabWidgetChanged(name, Optional.of(new TabWidget(name, name + ":", List.of(lines), true))));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    @Test void liveTabAndFallback() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 1));
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(PENALTY).isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        menu();
        assertEquals(564.1, values.get(CROPS.get("Wheat")).orElseThrow());
        assertEquals(564L, values.get(TOTAL).orElseThrow());
        assertEquals("menu", values.get(SOURCE).orElseThrow());
        assertEquals(506.6, values.get(UNIVERSAL).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(changes.isEmpty());
        tab("Stats", " Farming Fortune: \uE051297");
        assertEquals(297, values.get(UNIVERSAL).orElseThrow());
        assertEquals("menu", values.get(SOURCE).orElseThrow());
        assertTrue(changes.isEmpty());
        tab("Stats", " Farming Fortune: \uE051297", " Wheat Fortune: \uE051123");
        assertEquals("tab", values.get(SOURCE).orElseThrow());
        assertEquals(420L, values.get(TOTAL).orElseThrow());
        assertEquals(1, changes.size());
        tab("Stats", "Farming Fortune: 298", "Wheat Fortune: 123");
        assertEquals(1, changes.size());
        now = now.plusSeconds(3);
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 20));
        game.ticks(25);
        assertTrue(values.get(CARD).isPresent());
        tab("Stats", "Farming Fortune: 298");
        assertEquals("menu", values.get(SOURCE).orElseThrow());
        assertEquals(3L, values.get(AGE).orElseThrow());
        location("hub");
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test void unchangedTabStaysLive() {
        values.publish(SkyblockValues.HELD_ITEM).set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 1));
        menu();
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Stats:"), GameText.of(" Farming Fortune: \uE051297"), GameText.of(" Wheat Fortune: \uE051123"))));
        assertEquals("tab", values.get(SOURCE).orElseThrow());
        changes.clear();
        // The tab list posts changes only. Farming on with the same fortune is not a change.
        for (int i = 0; i < 90; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
        menu();
        assertEquals("tab", values.get(SOURCE).orElseThrow());
        assertEquals(420L, values.get(TOTAL).orElseThrow());
        assertEquals(List.of(), changes);
    }

    @Test void profileIsolationAndAnywhereMenu() {
        location("hub");
        menu();
        assertEquals(13, CROPS.size());
        for (var key : CROPS.values()) assertTrue(values.get(key).isPresent());
        profile(2);
        assertTrue(values.get(UNIVERSAL).isEmpty());
        profile(1);
        assertEquals(506.6, values.get(UNIVERSAL).orElseThrow());
        assertTrue(changes.isEmpty());
    }

    @Test void noJoinWarning() {
        tab("Pests", "Alive: 6");
        assertTrue(cuts.isEmpty());
        tab("Pests", "Alive: 3");
        assertTrue(values.get(PENALTY).isEmpty());
        tab("Pests", "Alive: 6");
        assertEquals(1, cuts.size());
        assertEquals(30L, values.get(PENALTY).orElseThrow());
        // The same pests at 118% Bonus Pest Chance, as the tab list says it.
        tab("Stats", " Farming Fortune: \uE051297", " Bonus Pest Chance: \uE019118");
        assertEquals(15L, values.get(PENALTY).orElseThrow());
        game.kernel().events().post(new ServerChanged());
        tab("Pests", "Alive: 7");
        assertEquals(1, cuts.size());
    }

    @Test void aHarvestKeepsTheReadingAndItsAge() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 1));
        menu();
        assertEquals("Wheat", values.get(CROP).orElseThrow());
        assertEquals(0L, values.get(AGE).orElseThrow());
        // The same tool counting on, first within the second and then after it.
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 2));
        assertEquals(0L, values.get(AGE).orElseThrow());
        now = now.plusSeconds(5);
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 3));
        assertEquals(5L, values.get(AGE).orElseThrow());
        // Another tool within the same second.
        held.set(ToolCheckTest.tool("CACTUS_KNIFE", 3));
        assertNotEquals("Wheat", values.get(CROP).orElse(""));
    }

    @Test void aMenuReadBeforeTheProfileIdIsKept() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        assertTrue(values.get(SkyblockValues.PROFILE_ID).isEmpty());
        menu();
        assertEquals(506.6, values.get(UNIVERSAL).orElseThrow());
        profile(1);
        assertEquals(506.6, values.get(UNIVERSAL).orElseThrow());
        profile(2);
        assertTrue(values.get(UNIVERSAL).isEmpty());
        profile(1);
        assertEquals(506.6, values.get(UNIVERSAL).orElseThrow());
    }

    @Test void aTabListBeforeTheProfileIdStaysLive() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, java.util.stream.Stream.of(
                "Info", "Stats:", " Farming Fortune: \uE051297", " Wheat Fortune: \uE051123").map(GameText::of).toList()));
        assertEquals(297, values.get(UNIVERSAL).orElseThrow());
        profile(2);
        assertEquals(297, values.get(UNIVERSAL).orElseThrow());
        assertEquals(420, values.get(CROPS.get("Wheat")).orElseThrow());
    }
}
