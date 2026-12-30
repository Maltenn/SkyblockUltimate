package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftKloon.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftKloonTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Vec3 feet = new Vec3(0, 70, 0);
    private ValuePublisher<SkyblockItem> helmet;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> turns = new ArrayList<>(), terminals = new ArrayList<>(), all = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_kloon"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules).showNotices();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        settings.set(RiftKloon.DONE_ALERT, true);
        game.services().triggers().listen(ALIGNED, turns::add);
        game.services().triggers().listen(TERMINAL, terminals::add);
        game.services().triggers().listen(ALL_DONE, all::add);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("rift");
        helmet = values.publish(SkyblockValues.ARMOR_HELMET);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void wear() {
        helmet.set(new SkyblockItem("RETRO_ENCABULATING_VISOR", Optional.empty(), "Visor", List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of()));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void finish(String color) {
        chat("You've set the color of this terminal to " + color + "!");
    }

    private SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:stone", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
    }

    private void contents(SlotItem... items) {
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private SlotDecoration mark(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu).orElse(null);
    }

    private String hud() {
        var canvas = new TextCanvas(200, 100);
        game.hud().setExpanded(true);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    @Test
    void freshTargetsAndFirstContentsBaseline() {
        open("Hacking");
        contents(item(2, "A"), item(11, "A"));
        assertTrue(turns.isEmpty());
        assertEquals(SlotDecoration.highlight(0x8055E07A), mark(11));
        assertEquals(1L, values.get(ROWS).orElseThrow());
        contents(item(2, "B"), item(9, "B"), item(11, "A"));
        assertNull(mark(11));
        assertEquals(SlotDecoration.highlight(0x606C8CFF), mark(9));
        assertEquals(0L, values.get(ROWS).orElseThrow());
        contents(item(2, "B"), item(11, "B"));
        contents(item(2, "B"), item(11, "B"));
        settings.set(SOLVER, false);
        assertNull(mark(11));
        assertTrue(values.get(ROWS).isEmpty());
        settings.set(SOLVER, true);
        assertEquals(KloonBoard.GREEN, mark(11));
        assertEquals(List.of(Map.of("row", 1L)), turns);
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(ROWS).isEmpty());
    }

    @Test
    void newOnlyAcrossProfilesAndWorlds() {
        finish("LIME");
        finish("RED");
        assertEquals("=RED", settings.get(DONE));
        assertEquals("RED@0.0,70.0,0.0", settings.get(LEARNED));
        assertEquals(List.of(Map.of("color", "Red", "done", 1L, "left", 7L)), terminals);
        game.ticks(65);
        finish("RED");
        location("hub");
        finish("BLUE");
        assertTrue(values.get(COUNT).isEmpty());
        assertTrue(values.get(VISOR).isEmpty());
        location("rift");
        assertEquals(1L, values.get(COUNT).orElseThrow());
        open("Hacking");
        contents(item(2, "A"), item(11, "A"));
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        assertTrue(values.get(COUNT).isEmpty());
        assertNull(mark(11));
        assertEquals(List.of("Red terminal done · 1/8"), lines);
        assertEquals(1, terminals.size());
        settings.set(DONE_ALERT, false);
        finish("RED");
        assertEquals(2, terminals.size());
        assertEquals(1, lines.size());
    }

    @Test
    void eighthOnce() {
        wear();
        for (var color : KloonColor.ALL) finish(color.name());
        finish("PINK");
        assertEquals(8, terminals.size());
        assertEquals(1, all.size());
        assertEquals(List.of("title All Kloon terminals done"), game.alerts());
        assertEquals(0L, values.get(LEFT).orElseThrow());
        assertTrue(shapes().isEmpty());
        game.ticks(100); // The completion notice itself contains the card title.
        assertFalse(hud().contains("Kloon terminals"));
    }

    @Test
    void pickerUsesKnownPointsEvenWithoutVisor() {
        open("Hacked Terminal Color Picker");
        contents(item(1, "Red"));
        assertNull(mark(1));
        assertTrue(lines.isEmpty());
        game.accept(new Facts.MenuClosed(1));
        finish("RED");
        game.readLines();
        open("Hacked Terminal Color Picker");
        contents(item(1, "Red"), item(2, "Credits"), item(3, "Item", "Click to select RED!"));
        assertEquals(KloonBoard.GREEN, mark(1));
        assertNull(mark(2));
        assertEquals(KloonBoard.GREEN, mark(3));
        settings.set(COLOR_GUIDE, false);
        assertNull(mark(1));
        settings.set(COLOR_GUIDE, true);
        assertEquals(KloonBoard.GREEN, mark(1));
        game.accept(new Facts.MenuClosed(1));
        game.ticks(80);
        feet = new Vec3(9, 70, 0);
        open("Hacked Terminal Color Picker");
        contents(item(1, "Red"));
        assertNull(mark(1));
        assertEquals(List.of("Red terminal done · 1/8", "Pick Red"), lines);
    }

    @Test
    void visorTracksOnlyUnfinishedAndDisableReleasesEverything() {
        settings.set(LEARNED, "RED@0,70,0;BLUE@20,70,0");
        assertTrue(shapes().isEmpty());
        assertFalse(hud().contains("Kloon terminals"));
        wear();
        assertEquals(4, shapes().size());
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.showDistance()
                && !l.throughWalls() && l.text().equals("Red")));
        assertTrue(shapes().stream().anyMatch(Shape.Beam.class::isInstance));
        assertEquals("Red", values.get(NEXT).orElseThrow());
        assertTrue(hud().contains("Place unknown"), hud());
        feet = new Vec3(.4, 70, 0);
        game.ticks(10);
        assertEquals(0., values.get(DISTANCE).orElseThrow());
        feet = new Vec3(.5, 70, 0);
        game.ticks(10);
        assertEquals(.5, values.get(DISTANCE).orElseThrow());
        feet = new Vec3(19, 70, 0);
        game.ticks(10);
        assertEquals("Blue", values.get(NEXT).orElseThrow());
        finish("BLUE");
        assertEquals(3, shapes().size());
        assertEquals("Red", values.get(NEXT).orElseThrow());
        settings.set(HUD, false);
        settings.set(MARKERS, false);
        assertFalse(hud().contains("Kloon terminals"));
        assertTrue(shapes().isEmpty());
        settings.set(MARKERS, true);
        settings.set(HUD, true);
        helmet.clear();
        assertFalse(hud().contains("Kloon terminals"));
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(LEFT).isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        wear();
        assertEquals(3, shapes().size());
        open("Hacking");
        contents(item(2, "A"), item(11, "A"));
        settings.set(Setting.toggle("world.rift_kloon.enabled", true), false);
        game.kernel().features().refresh();
        assertNull(mark(11));
        assertTrue(shapes().isEmpty());
        for (var key : List.of(COUNT, LEFT, NEXT, DISTANCE, VISOR, ROWS))
            assertTrue(values.get(key).isEmpty());
        assertEquals("=BLUE", settings.get(DONE));
    }
}
