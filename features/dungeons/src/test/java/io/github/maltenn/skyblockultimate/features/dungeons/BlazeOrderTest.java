package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BlazeOrder.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BlazeOrderTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private boolean chest;

    @BeforeEach
    void start(@TempDir Path folder) {
        // Isolate the subscription count from other dungeon features that also need mobs.
        var module = new GeneratedModule().modules().iterator().next();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.blaze"))).toList());
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    private void open() {
        game.accept(tab("10", 2, 1, 0, "Higher Or Lower: [✦]"));
        game.ticks(5);
        assertEquals("searching", values.get(STATE).orElseThrow());
    }

    private void scan(int playerY, int dead, int... ids) {
        var entities = new ArrayList<SeenEntity>();
        if (chest) entities.add(new SeenEntity(200, SeenEntity.BLOCK, "minecraft:chest", 2, 68, 0, 1, 1));
        for (int i : ids) {
            int y = 60 + 2 * i;
            entities.add(new SeenEntity(i, SeenEntity.MOB, null, i * 2, y, 0, 0.6, 1.8));
            String hp = "1," + i + "00";
            entities.add(new SeenEntity(100 + i, SeenEntity.NAME_TAG, "Blaze " + hp + "/" + hp + "❤",
                    i * 2, y + 2, 0, 0.5, 1.975));
        }
        if (dead > 0) entities.add(new SeenEntity(dead, SeenEntity.DEAD, null, 0, 64, 0, 0.6, 1.8));
        game.accept(new Facts.Entities("Me", 0, playerY, 0, entities));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Map<String, Object>> listen(String event) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("dungeon.blaze_" + event), events::add);
        return events;
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void row(String text, Tone tone) {
        assertTrue(DungeonRun.content(values).toString().contains(Ui.row("Blaze", text, tone).toString()));
    }

    private void stopped() {
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(LEFT).isEmpty());
        assertTrue(values.get(DIRECTION).isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
    }

    @Test
    void beforeTabAndChestMemory() {
        scan(64, 0, 1, 2);
        assertTrue(values.get(STATE).isEmpty());
        chest = true;
        settings.set(CHAT, true);
        scan(64, 0, 1, 2, 3);
        chest = false;
        scan(54, 0, 1, 2, 3);
        assertEquals("chest", values.get(SOURCE).orElseThrow());
        assertEquals(List.of("chat [SBU] Blaze: shoot the highest health first"), game.alerts());
        scan(54, 0);
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(KILLED).orElseThrow());
        scan(64, 0, 1, 2, 3);
        row("Highest first · 3/3 left", Tone.SUCCESS);
    }

    @Test
    void guessAndOverride() {
        var found = listen("found");
        settings.set(CHAT, true);
        open();
        scan(54, 0, 1, 2, 3);
        assertEquals("active", values.get(STATE).orElseThrow());
        assertEquals("height", values.get(SOURCE).orElseThrow());
        assertEquals(List.of("chat [SBU] Blaze: shoot the lowest health first (best guess)"), game.alerts(),
                "only the height says so, and the chat line admits it");
        assertEquals(1100L, values.get(NEXT_HEALTH).orElseThrow());
        assertEquals(3L, values.get(TOTAL).orElseThrow());
        assertEquals(4, shapes().size());
        assertEquals(2, shapes().stream().filter(Shape.Outline.class::isInstance).count());
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Line));
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Next?")));
        for (Shape shape : shapes()) {
            assertFalse(switch (shape) {
                case Shape.Outline o -> o.throughWalls() || o.filled();
                case Shape.Label l -> l.throughWalls();
                case Shape.Line l -> l.throughWalls();
                default -> true;
            });
        }
        row("Lowest first? · 3/3 left", Tone.WARNING);
        settings.set(ORDER, "highest_first");
        row("Highest first · 3/3 left", Tone.SUCCESS);
        assertEquals(1300L, values.get(NEXT_HEALTH).orElseThrow());
        settings.set(NUMBERS, true);
        assertEquals(7, shapes().size());
        settings.set(MARK_NEXT, false);
        assertEquals(3, shapes().size());
        settings.set(HUD, false);
        assertFalse(DungeonRun.content(values).toString().contains("Blaze"));
        scan(64, 0, 1, 2, 3);
        assertEquals(1, found.size());
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        stopped();
        assertTrue(values.get(STATE).isEmpty());
    }

    @Test
    void unknownThenAcceptedAndCompleted() {
        var changes = listen("direction");
        var kills = listen("killed");
        var done = listen("done");
        open();
        scan(64, 0, 1, 2, 3);
        assertEquals("unknown", values.get(DIRECTION).orElseThrow());
        assertTrue(values.get(NEXT_HEALTH).isEmpty());
        row("Order not known", Tone.WARNING);
        assertEquals(List.of("Lowest?", "Highest?"), shapes().stream().filter(Shape.Label.class::isInstance)
                .map(s -> ((Shape.Label) s).text()).toList());
        scan(64, 1, 2, 3);
        game.ticks(59);
        assertTrue(changes.isEmpty());
        game.ticks(1);
        assertEquals("kill", values.get(SOURCE).orElseThrow());
        assertEquals("lowest_first", values.get(DIRECTION).orElseThrow());
        assertEquals(1L, values.get(KILLED).orElseThrow());
        assertEquals(1, changes.size());
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Outline o && o.argb() == 0xFF55FF55
                && Math.abs(o.box().center().x() - 4) < 0.01));
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS);
        scan(64, 0, 3);
        scan(64, 3);
        assertEquals(3, kills.size());
        assertEquals("unknown", kills.getFirst().get("in_order"));
        assertEquals("true", kills.getLast().get("in_order"));
        assertEquals(1, done.size());
        assertFalse(DungeonRun.content(values).toString().contains("Blaze"), "a finished puzzle leaves the card");
        stopped();
    }

    @Test
    void correction() {
        open();
        scan(54, 0, 1, 2, 3);
        scan(54, 3, 1, 2);
        game.ticks(60);
        assertEquals("mismatch", values.get(STATE).orElseThrow());
        assertEquals("highest_first", values.get(DIRECTION).orElseThrow());
        assertEquals("kill_conflict", values.get(SOURCE).orElseThrow());
        row("Check order", Tone.WARNING);
    }

    @Test
    void middleKillSuspendsGuess() {
        open();
        scan(54, 0, 1, 2, 3);
        scan(54, 2, 1, 3);
        game.ticks(60);
        assertEquals("mismatch", values.get(STATE).orElseThrow());
        assertEquals("unknown", values.get(DIRECTION).orElseThrow());
    }

    @Test
    void namedFailureCancelsCorrection() {
        var failed = listen("failed");
        open();
        scan(54, 0, 1, 2, 3);
        scan(54, 3, 1, 2);
        game.accept(chat("PUZZLE FAIL! Player1 failed Tic Tac Toe!"));
        assertFalse(shapes().isEmpty());
        game.accept(chat("PUZZLE FAIL! Player1 killed a Blaze in the wrong order! Yikes!"));
        game.ticks(61);
        stopped();
        row("Failed", Tone.DANGER);
        assertEquals(1, failed.size());
    }

    @Test
    void tabReleaseAndCompletion() {
        open();
        scan(54, 0, 1);
        game.accept(tab("10", 2, 1, 0, "Water Board: [✦]"));
        game.ticks(5);
        stopped();
        open();
        game.accept(tab("10", 2, 1, 0, "Blaze: [✔]"));
        game.ticks(5);
        stopped();
        assertFalse(DungeonRun.content(values).toString().contains("Blaze"), "a finished puzzle leaves the card");
    }

    @Test
    void theRoomDecidesAtOnce() {
        var info = values.publish(DungeonRooms.INFO);
        open();
        info.set(RealRooms.info("Lower Blaze", null));
        scan(54, 0, 1, 2, 3);
        assertEquals("room_conflict", values.get(SOURCE).orElseThrow());
        assertEquals("highest_first", values.get(DIRECTION).orElseThrow());
        assertEquals(1300L, values.get(NEXT_HEALTH).orElseThrow());
        row("Highest first · 3/3 left", Tone.SUCCESS);
        info.clear();
        scan(54, 0, 1, 2, 3);
        assertEquals("highest_first", values.get(DIRECTION).orElseThrow(), "stays known outside the room");
        settings.set(ORDER, "lowest_first");
        assertEquals("lowest_first", values.get(DIRECTION).orElseThrow());
    }

    @Test
    void anArcherIsToldOnceThatArrowsBounce() {
        var role = values.publish(Teammates.MY_CLASS);
        role.set("mage");
        open();
        scan(54, 0, 1, 2, 3);
        assertTrue(values.get(WARNING).isEmpty());
        role.set("archer");
        scan(54, 0, 1, 2, 3);
        assertEquals("bouncy_arrows", values.get(WARNING).orElseThrow());
        assertEquals(1, game.said().stream().filter(s -> s.toString().contains("bounce")).count(),
                game.said().toString());
    }

    @Test
    void aDraftOpensTheFailedRoomAgain() {
        open();
        scan(54, 0, 1, 2, 3);
        game.accept(chat("PUZZLE FAIL! Player1 killed a Blaze in the wrong order! Yikes!"));
        // The tab still shows the room open for a moment: that is not a new try.
        game.accept(tab("11", 2, 1, 0, "Higher Or Lower: [✦]"));
        game.ticks(5);
        row("Failed", Tone.DANGER);
        game.accept(tab("11", 2, 1, 0, "Higher Or Lower: [✖] (Player1)"));
        game.ticks(5);
        stopped();
        open();
        scan(54, 0, 4, 5, 6);
        assertEquals(3L, values.get(TOTAL).orElseThrow());
        assertEquals("active", values.get(STATE).orElseThrow());
        assertFalse(shapes().isEmpty());
    }

    @Test
    void bowAndNewRun() {
        sidebar(20);
        open();
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(new SkyblockItem("RUNAANS_BOW", Optional.empty(), "Bow", List.of(), 1, Optional.empty(), "BOW",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
        scan(64, 0, 1, 2, 3);
        scan(64, 1, 2, 3);
        assertEquals("multi_arrow", values.get(WARNING).orElseThrow());
        assertEquals(List.of("title Use a bow with one arrow"), game.alerts());
        var changes = listen("direction");
        sidebar(1);
        game.ticks(61);
        stopped();
        assertTrue(changes.isEmpty());
        assertTrue(values.get(WARNING).isEmpty());
        assertTrue(values.get(STATE).isEmpty());
    }

    private void sidebar(int seconds) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
    }
}
