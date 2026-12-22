package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.HoppityCollection.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HoppityCollectionTest {
    private static final String OPEN = "HOPPITY'S HUNT You found Test (LEGENDARY)!";
    @TempDir Path folder;
    private Instant now = SkyblockCalendar.startOfDay(400L * 372);
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> finds = new ArrayList<>();
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        warp("hub");
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("everyday.rabbit_")) events.add(id.value());
            if (id.value().equals("everyday.rabbit_found")) finds.add(fields);
        });
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String mode) {
        game.accept(new Facts.Location("mini" + mode, "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void factory() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Chocolate Factory"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(50, "minecraft:player_head", null, 1,
                GameText.of("Hoppity's Collection"), RabbitMenuReadTest.LORE.stream().map(GameText::of).toList()))));
    }

    private Element card() {
        return HoppityCollectionCard.content(values);
    }

    @Test
    void quietUntilFindAndAcrossIslands() {
        factory();
        assertEquals(386L, values.get(RABBITS_FOUND).orElseThrow());
        assertEquals(Element.EMPTY, card());
        assertTrue(events.isEmpty());
        chat(HoppityCollectionPatterns.EGG.examples().getFirst());
        chat(OPEN);
        chat(HoppityCollectionPatterns.NEW.examples().getFirst());
        assertEquals("lunch", finds.getFirst().get("source"));
        assertEquals(0.003, finds.getFirst().get("multiplier"));
        assertEquals(387L, values.get(RABBITS_FOUND).orElseThrow());
        assertTrue(card().toString().contains("1 new"));
        for (String mode : List.of("dynamic", "hub", "farming_1", "mining_3", "dungeon", "kuudra", "hub")) {
            warp(mode);
            assertEquals(mode.equals("dungeon") || mode.equals("kuudra"), Element.EMPTY.equals(card()), mode);
        }
        factory();
        assertEquals(386L, values.get(RABBITS_FOUND).orElseThrow());
        assertEquals(1L, values.get(HUNT_RABBITS_NEW).orElseThrow());
        assertEquals(List.of("everyday.rabbit_found", "everyday.rabbit_new"), events);
    }

    @Test
    void profilesAndRestart() {
        factory();
        chat(OPEN);
        chat("DUPLICATE RABBIT! +6,759,912 Chocolate");
        assertEquals("factory", finds.getFirst().get("source"));
        assertEquals(1L, finds.getFirst().get("duplicate_number"));
        profile("Pear", 2);
        assertTrue(values.get(RABBITS_FOUND).isEmpty());
        assertEquals(Element.EMPTY, card());
        profile("Apple", 1);
        assertEquals(6759912L, values.get(HUNT_DUPLICATE_CHOCOLATE).orElseThrow());
        chat(OPEN);
        warp("dynamic");
        chat("DUPLICATE RABBIT! +512 Chocolate");
        assertEquals(1, finds.size());
    }

    @Test
    void onlyLiveCompletionAndCapAreReported() {
        game.accept(new Facts.MenuOpened(2, GameText.of("(1/17) Hoppity's Collection"), 54));
        game.accept(new Facts.MenuContents(2, List.of(
                new SlotItem(50, "minecraft:player_head", null, 1, GameText.of("Hoppity's Collection"),
                        List.of(GameText.of("1/2"))),
                new SlotItem(1, "minecraft:player_head", null, 1, GameText.of("Test"),
                        List.of(GameText.of("Duplicates Found: 9"))))));
        assertTrue(events.isEmpty());
        chat(OPEN);
        chat("DUPLICATE RABBIT! +512 Chocolate");
        assertEquals(true, finds.getFirst().get("capped"));
        assertEquals(10L, finds.getFirst().get("duplicate_number"));
        assertEquals(1L, values.get(RABBITS_CAPPED).orElseThrow());
        chat(OPEN.replace("Test", "Second"));
        chat(HoppityCollectionPatterns.NEW.examples().getFirst());
        assertEquals("everyday.rabbit_collection_complete", events.getLast());
        warp("dynamic");
        chat(OPEN.replace("Test", "Third"));
        chat(HoppityCollectionPatterns.NEW.examples().getFirst());
        assertEquals(1, events.stream().filter("everyday.rabbit_collection_complete"::equals).count());
    }

    @Test
    void perksAndTimeout() {
        chat(OPEN);
        chat(HoppityCollectionPatterns.NEW.examples().get(1));
        assertEquals(0.02, finds.getFirst().get("multiplier"));
        chat(OPEN);
        chat(HoppityCollectionPatterns.NEW.examples().getLast());
        assertEquals(0.0, finds.getLast().get("multiplier"));
        chat(OPEN);
        now = now.plusSeconds(4);
        game.ticks(21);
        assertEquals("unknown", finds.getLast().get("outcome"));
        now = now.plusSeconds(120000);
        game.ticks(21);
        chat(OPEN);
        chat("DUPLICATE RABBIT! +512 Chocolate");
        assertEquals(Element.EMPTY, card());
        assertTrue(values.get(HUNT_YEAR).isEmpty());
        assertTrue(values.get(HUNT_RABBITS_DUPLICATE).isEmpty());
    }
}
