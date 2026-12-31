package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DoorKeys.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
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
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DoorKeysTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void setup(@TempDir Path folder) {
        // Keep callouts in the replay, isolate scan ownership from puzzles and personal secrets.
        var module = new GeneratedModule().modules().getFirst();
        var ids = Set.of(Id.of("dungeons.door_keys"), Id.of("dungeons.callouts"));
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> ids.contains(f.id())).toList());
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void start(int seconds) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
        game.ticks(5);
    }

    private List<Map<String, Object>> listen(String id) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of(id), events::add);
        return events;
    }

    private void scan(int z, boolean wall, boolean drop) {
        var rows = new ArrayList<SeenEntity>();
        if (wall) {
            for (int x = -1; x <= 1; x++) {
                for (int y = 64; y < 68; y++) {
                    rows.add(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:coal_block", x, y, 3, 0, 0));
                }
            }
        }
        if (drop) rows.add(new SeenEntity(7, SeenEntity.NAME_TAG, "Blood Key", 1, 64, 1, .5, 1));
        game.accept(new Facts.Entities("Me", 0, 64, z, rows));
        game.ticks(5);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void stopped() {
        assertTrue(shapes().isEmpty());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(DOORS_KNOWN).isEmpty());
        assertTrue(values.get(NEAREST_DOOR).isEmpty());
        assertTrue(values.get(NEAREST_DOOR_DISTANCE).isEmpty());
    }

    private void board(int seconds, String keys) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (F7)"),
                GameText.of(keys), GameText.of("Time Elapsed: " + seconds + "s"))));
        game.ticks(5);
    }

    @Test
    void theSidebarKnowsTheKeysAfterARejoin() {
        board(50, "Keys: ■ ✗ ■ 0x");
        game.accept(chat("[VIP] Player1 has obtained Wither Key!"));
        board(51, "Keys: ■ ✗ ■ 0x");
        assertEquals(1L, values.get(WITHER_KEYS).orElseThrow(), "the sidebar is a moment behind chat");
        board(52, "Keys: ■ ✗ ■ 1x");
        assertEquals(1L, values.get(WITHER_KEYS).orElseThrow());

        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        board(70, "Keys: ■ ✗ ■ 1x");
        scan(0, true, false);
        assertEquals(1L, values.get(WITHER_KEYS).orElseThrow());
        assertEquals("open_wither_door", values.get(KEY_STEP).orElseThrow());

        // Opened out of hearing, and the Blood Key picked up there.
        board(80, "Keys: ■ ✓ ■ 0x");
        assertEquals(0L, values.get(WITHER_KEYS).orElseThrow());
        assertTrue(values.get(BLOOD_KEY).orElseThrow());
    }

    @Test
    void pickupsDoorAndBloodEnd() {
        var opened = listen("dungeon.door_opened");
        var keys = listen("dungeon.key");
        var near = listen("dungeon.door_near");
        start(10);
        assertEquals(Set.of(DoorScan.COAL, DoorScan.RED), game.session().mobs().watchedBlocks());
        scan(0, true, false);
        assertEquals(3, shapes().size());
        assertEquals(0xffffb347, assertInstanceOf(Shape.Outline.class, shapes().get(1)).argb());
        assertEquals("find_key", values.get(KEY_STEP).orElseThrow());
        assertEquals("wither", values.get(NEAREST_DOOR).orElseThrow());
        assertEquals(4.1, values.get(NEAREST_DOOR_DISTANCE).orElseThrow());
        game.accept(chat("[VIP] Player1 has obtained Wither Key!"));
        game.accept(chat("A Wither Key was picked up!"));
        game.ticks(5);
        assertEquals(2, keys.size());
        assertEquals(1L, values.get(WITHER_KEYS).orElseThrow());
        assertEquals(0xff5b8cff, assertInstanceOf(Shape.Outline.class, shapes().get(1)).argb());
        assertEquals("open_wither_door", values.get(KEY_STEP).orElseThrow());
        assertEquals(List.of(Map.of("door", "wither", "has_key", "false")), near);
        assertTrue(values.get(LINE_SHOWN).orElseThrow(), "the way to a secret waits");
        game.accept(chat("[MVP+] Player2 opened a WITHER door!"));
        assertEquals(Map.of("door", "wither", "player", "Player2"), opened.getFirst());
        assertEquals(0L, values.get(WITHER_KEYS).orElseThrow());
        game.ticks(5);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(LINE_SHOWN).isEmpty());
        scan(0, false, true);
        assertEquals(2, shapes().size());
        assertEquals("pick_up_key", values.get(KEY_STEP).orElseThrow());
        game.accept(chat("Player1 has obtained Blood Key!"));
        assertTrue(values.get(BLOOD_KEY).orElseThrow());
        game.accept(chat("The BLOOD DOOR has been opened!"));
        game.accept(chat("[BOSS] The Watcher: Ah, we meet again..."));
        start(11);
        stopped();
        assertEquals(2, opened.size());
        assertEquals(Map.of("door", "blood", "player", ""), opened.getLast());
        assertFalse(values.get(BLOOD_KEY).orElseThrow());
        assertEquals("done", values.get(KEY_STEP).orElseThrow());
        start(1);
        assertEquals("explore", values.get(KEY_STEP).orElseThrow());
        scan(0, true, false);
        assertEquals(2, near.size());
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        stopped();
        assertTrue(values.get(WITHER_KEYS).isEmpty());
        assertTrue(values.get(BLOOD_KEY).isEmpty());
        assertTrue(values.get(KEY_STEP).isEmpty());
    }

    @Test
    void missedOpeningAndSettings() {
        var near = listen("dungeon.door_near");
        start(5);
        game.accept(chat("A Wither Key was picked up!"));
        scan(0, true, false);
        scan(40, false, false);
        assertEquals(1L, values.get(DOORS_KNOWN).orElseThrow());
        settings.set(MARK, "outline");
        settings.set(GUIDE_LINE, false);
        game.ticks(5);
        assertEquals(2, shapes().size());
        scan(0, true, false);
        assertEquals(List.of(Map.of("door", "wither", "has_key", "true")), near);
        scan(0, false, false);
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(DOORS_KNOWN).orElseThrow());
        assertTrue(values.get(NEAREST_DOOR).isEmpty());
        assertTrue(values.get(NEAREST_DOOR_DISTANCE).isEmpty());
        game.accept(chat("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!"));
        stopped();
        assertEquals("done", values.get(KEY_STEP).orElseThrow());
        assertEquals(1L, values.get(WITHER_KEYS).orElseThrow());
        start(1);
        assertEquals(0L, values.get(WITHER_KEYS).orElseThrow());
    }

    @Test
    void unavailableBlocksAndProfileChange() {
        start(7);
        scan(0, true, true);
        game.session().mobs().blocksAvailable(false);
        game.accept(chat("A Wither Key was picked up!"));
        scan(0, true, true);
        assertEquals(2, shapes().size());
        assertTrue(values.get(DOORS_KNOWN).isEmpty());
        assertEquals("pick_up_key", values.get(KEY_STEP).orElseThrow());
        assertEquals(1L, values.get(WITHER_KEYS).orElseThrow());
        game.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Pear"));
        stopped();
        assertTrue(values.get(KEY_STEP).isEmpty());
        assertTrue(values.get(WITHER_KEYS).isEmpty());
    }

    @Test
    void offAndBeforeStart() {
        start(0);
        stopped();
        settings.set(Setting.toggle("dungeons.door_keys.enabled", true), false);
        game.kernel().features().refresh();
        start(3);
        scan(0, true, true);
        stopped();
        assertTrue(values.get(KEY_STEP).isEmpty());
    }
}
