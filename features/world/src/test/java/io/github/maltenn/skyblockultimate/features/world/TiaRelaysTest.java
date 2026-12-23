package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.TiaRelays.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class TiaRelaysTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String PEAR = "00000000-0000-0000-0000-000000000002";
    private ReplayHarness game;
    private Vec3 feet = new Vec3(10, 70, 20);
    private boolean quiet, watching;
    private final List<Map<String, Object>> events = new ArrayList<>();
    @TempDir Path folder;

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().equals(Id.of(ID))).toList()));
        game.services().triggers().listen(FINISHED, events::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setSounds(new Sounds() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) { throw new AssertionError(); }
            public Subscription watchAll() {
                watching = true;
                return () -> watching = false;
            }
            public Subscription quiet(Map<String, Integer> rules) {
                assertEquals(Map.of("minecraft:entity.wolf.whine", 0), rules);
                quiet = true;
                return () -> quiet = false;
            }
        });
        warp("hub");
    }

    @AfterEach void clean() { assertEquals(List.of(), game.errors()); }
    private void warp(String mode) { game.warp("mini2B", mode, "Apple", APPLE); }
    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private String job(int n) { return RelayPatterns.JOBS.get(n - 1).examples().getLast(); }
    private long step() { return game.session().values().get(NUMBER).orElse(0L); }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private void open() {
        game.accept(new Facts.MenuOpened(3, GameText.of("9f Network Relay"), 54));
        game.accept(new Facts.MenuContents(3, List.of(chip(0), chip(3), chip(7), chip(9))));
    }
    private SlotItem chip(int slot) {
        return new SlotItem(slot, "minecraft:paper", null, 1, GameText.of("Chip"), List.of(GameText.of("Right Click to Hear!")));
    }
    private Optional<SlotDecoration> mark(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }
    private void click(int slot, int button) {
        game.kernel().events().post(new MenuClick(slot, button, 1000));
    }
    private void sound(String name, float pitch) {
        game.kernel().events().post(new SoundHeard(name, pitch, 1, feet, false, 1100));
    }
    private void hear(int slot, float pitch) {
        click(slot, 1);
        sound("tone", pitch);
    }

    @Test void allAssignmentsRequireTiaAndAcceptGlyphChanges() {
        var destinations = List.of("hub", "hub", "dwarven_mines", "the_end", "crimson_isle",
                "crimson_isle", "hub", "dungeon_hub", "hub");
        for (int i = 1; i <= 9; i++) {
            String plain = job(i);
            chat("Stranger: " + plain);
            assertEquals(0, step());
            for (String glyph : List.of("", "✆ ", "\uE067 ", " ")) {
                chat(plain.replace(": ", ": " + glyph));
                assertEquals(i, step());
                assertEquals(destinations.get(i - 1), game.session().values().get(ISLAND).orElseThrow());
                chat("You completed the maintenance on the relay!");
                chat("You completed the maintenance on the relay!");
                assertEquals(0, step());
            }
            chat(RelayPatterns.JOBS.get(i - 1).examples().getFirst());
            assertEquals(i, step());
            chat("§aYou completed the maintenance on the relay!");
        }
        assertEquals(45, events.size());
        assertEquals(Map.of("number", 9L, "island", "hub"), events.getLast());
    }

    @Test void warpLearnRepeatSwitchAndMute() {
        open();
        assertTrue(mark(0).isEmpty());
        chat(job(3));
        warp("hub");
        open();
        assertEquals(3, step());
        assertTrue(shapes().isEmpty());
        warp("mining_3");
        assertTrue(shapes().isEmpty());
        open();
        assertFalse(quiet);
        game.kernel().settings().set(MUTE, true);
        assertTrue(quiet);
        feet = feet.add(10, 0, 0);
        game.ticks(6);
        assertFalse(quiet);
        chat("You completed the maintenance on the relay!");
        assertTrue(shapes().isEmpty());
        chat(job(3));
        warp("combat_3");
        assertTrue(shapes().isEmpty());
        warp("mining_3");
        var label = assertInstanceOf(Shape.Label.class, shapes().getFirst());
        assertEquals(new Vec3(10, 71.5, 20), label.position());
        assertFalse(label.throughWalls());
        game.warp("mini3C", "mining_3", "Pear", PEAR);
        assertEquals(0, step());
        assertTrue(shapes().isEmpty());
        chat(job(3));
        assertEquals(label, shapes().getFirst());
        chat(job(4));
        warp("mining_3");
        assertEquals(3, step());
        assertEquals(1, events.size());
    }

    @Test void restartAndDamagedSave() {
        chat(job(2));
        game.services().flush();
        clean();
        start();
        assertEquals(2, step());
        game.kernel().settings().set(LEARNED, "local/2=NaN,0,1;local/2=a,b,c;garbage");
        assertTrue(shapes().isEmpty());
        game.services().trackers().damageLabels();
        warp("hub");
        assertEquals(0, step());
        assertTrue(events.isEmpty());
    }

    @Test void everyListeningOrderAndRecurringBackgroundNoise() {
        chat(job(1));
        var slots = List.of(0, 3, 7, 9);
        for (int a : slots) for (int b : slots) for (int c : slots) {
            if (a == b || b == c || a == c) continue;
            int d = 19 - a - b - c;
            open();
            for (int slot : List.of(a, b, c, d)) {
                click(slot, 1);
                if (slot == a || slot == b) sound("background", 1);
                sound("tone", .5f + slot / 10f);
            }
            for (int i = 0; i < 4; i++)
                assertEquals("#" + (i + 1), mark(slots.get(i)).orElseThrow().text().orElseThrow());
            game.accept(new Facts.MenuClosed(3));
            assertFalse(watching);
        }
    }

    @Test void clicksNoiseAndProgress() {
        chat(job(1));
        open();
        assertTrue(mark(0).orElseThrow().highlight().isPresent());
        click(3, 0);
        assertFalse(watching);
        click(4, 1);
        assertFalse(watching);
        click(7, 1);
        assertTrue(watching);
        sound("noise", 1);
        sound("tone", 1.5f);
        hear(0, 1);
        assertEquals("#1", mark(0).orElseThrow().text().orElseThrow());
        assertEquals("#2", mark(7).orElseThrow().text().orElseThrow());
        click(3, 1);
        sound("noise", 2);
        game.kernel().events().post(new SoundHeard("tone", 2, 1, feet, true, 1030));
        game.kernel().events().post(new SoundHeard("tone", 2, 1, feet.add(2, 0, 0), false, 1050));
        game.kernel().events().post(new SoundHeard("tone", 2, 1, feet, false, 1501));
        assertEquals("Hear", mark(3).orElseThrow().text().orElseThrow());
        game.ticks(12);
        assertFalse(watching);
        hear(3, .5f);
        hear(9, 1);
        hear(7, .75f);
        for (int slot : List.of(3, 7, 0, 9)) {
            assertTrue(mark(slot).orElseThrow().highlight().isPresent());
            click(slot, 0);
        }
        game.accept(new Facts.MenuContents(3, List.of(chip(0), new SlotItem(3, "minecraft:paper", null,
                1, GameText.of("Chip"), List.of(GameText.of("Done!"))))));
        assertTrue(mark(0).isEmpty());
        click(0, 1);
        assertFalse(watching);
        assertEquals(1, step());
    }
}
