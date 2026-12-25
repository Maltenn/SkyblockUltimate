package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShurikensTest {
    private static final String JAWBUS = "[Lv600] ♆⚙♣ Lord Jawbus 6.3M/100M❤";
    private final List<Map<String, Object>> applied = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var combat = new GeneratedModule().modules().getFirst();
        var features = combat.features().stream().filter(f -> f.id().equals(Id.of("combat.shuriken"))).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(combat.id(), combat.dependsOn(), features));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("combat.shuriken_applied"), applied::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("crimson_isle");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private static SkyblockItem stack(int size) {
        return new SkyblockItem("FAKE_SHURIKEN", Optional.empty(), "Extremely Real Shuriken", List.of(), size,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
    }

    private void carry(boolean yes) {
        game.kernel().events().post(new InventorySnapshot(yes ? Map.of(0, stack(1), 35, stack(4)) : Map.of()));
    }

    private void read(String line) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, line.isEmpty() ? List.of() : List.of(
                new SeenEntity(1, SeenEntity.MOB, null, 6, 64, 0, 1, 2),
                new SeenEntity(2, SeenEntity.NAME_TAG, line, 6, 66, 0, 0, 0))));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private Shape.Label label() {
        assertEquals(1, shapes().size());
        var icon = assertInstanceOf(Shape.Icon.class, shapes().getFirst());
        assertEquals("FAKE_SHURIKEN", icon.itemId());
        var label = icon.plain();
        assertEquals(label.text().equals("✯") ? "✔" : "✖", icon.mark());
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        return label;
    }

    private void idle() {
        assertFalse(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(Shurikens.COUNT).isEmpty());
        assertTrue(values.get(Shurikens.NEAREST).isEmpty());
    }

    @AfterEach
    void quiet() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void inventoryGateSettingsAndSingleTransition() {
        read(JAWBUS);
        idle();
        carry(true);
        assertTrue(game.session().mobs().wanted());
        assertEquals(5L, values.get(Shurikens.COUNT).orElseThrow());
        read(JAWBUS);
        assertTrue(shapes().isEmpty());
        assertFalse(values.get(Shurikens.NEAREST).orElseThrow());
        now = 1000;
        read(JAWBUS);
        assertEquals("No shuriken", label().text());
        var previous = shapes();
        read(JAWBUS);
        assertSame(previous, shapes());
        settings.set(Shurikens.MISSING, false);
        assertTrue(shapes().isEmpty());
        settings.set(Shurikens.MISSING, true);
        settings.set(Shurikens.COLOR_MISSING, "xyz");
        assertEquals(0xFFFF5555, label().argb());
        SafeMarks.check(game, 0xFF5555, Tone.DANGER);
        read(JAWBUS + " ✯✯Ж");
        read(JAWBUS);
        read(JAWBUS + " \uE01A");
        assertEquals(List.of(Map.of("name", "Lord Jawbus")), applied);
        assertEquals("✯", label().text());
        settings.set(Shurikens.COLOR_TAGGED, "bad");
        assertEquals(0xFF55FF55, label().argb());
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS);
        settings.set(Shurikens.COLOR_TAGGED, "FF12AB34");
        SafeMarks.words(game);
        assertEquals(0xFF12AB34, label().argb(), "a color the player picked stays");
        settings.set(Shurikens.COLOR_TAGGED, "bad");
        settings.set(Shurikens.RANGE, 4L);
        assertTrue(shapes().isEmpty());
        settings.set(Shurikens.RANGE, 24L);
        assertTrue(values.get(Shurikens.NEAREST).orElseThrow());
        carry(false);
        assertTrue(values.get(Shurikens.COUNT).isEmpty());
        assertEquals("✯", label().text());
        now += 2000;
        read("");
        idle();
    }

    @Test
    void heldItemAndEditedListRedrawWithoutAnotherMobRead() {
        carry(true);
        read("[Lv1] Zombie 10❤ ✯");
        assertTrue(shapes().isEmpty());
        try (var held = values.publish(SkyblockValues.HELD_ITEM)) {
            held.set(stack(1));
            assertEquals("✯", label().text());
            held.clear();
            assertTrue(shapes().isEmpty());
        }
        settings.set(Shurikens.NAMES, "zombie");
        assertEquals("✯", label().text());
        settings.set(Shurikens.TAGGED, false);
        assertTrue(shapes().isEmpty());
        assertTrue(applied.isEmpty());
    }

    @Test
    void firstStarAndWarpAreSilent() {
        carry(true);
        read(JAWBUS + " ✯");
        assertEquals("✯", label().text());
        game.warp("mini2B", "combat_3", "Apple", "0123456789abcdef0123456789abcdef");
        idle();
        carry(true);
        read("☠ Voidgloom Seraph IV 94 Hits \uE01A");
        assertEquals("✯", label().text());
        assertTrue(applied.isEmpty());
        game.warp("mini3C", "crimson_isle", "Apple", "0123456789abcdef0123456789abcdef");
        idle();
        carry(true);
        read(JAWBUS);
        assertFalse(values.get(Shurikens.NEAREST).orElseThrow());
        assertTrue(shapes().isEmpty());
        read(JAWBUS + " ✯");
        assertEquals(1, applied.size());
        settings.set(Setting.toggle("combat.shuriken.enabled", true), false);
        game.kernel().features().refresh();
        idle();
    }

    @Test
    void reenableReadsCurrentStacksAndDungeonReleasesEverything() {
        var enabled = Setting.toggle("combat.shuriken.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        game.services().setInventory(match -> match.test(stack(2)) || match.test(stack(3)));
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(5L, values.get(Shurikens.COUNT).orElseThrow());
        read(JAWBUS);
        now = 1000;
        read(JAWBUS);
        assertEquals("No shuriken", label().text());
        carry(false);
        idle();
        carry(true);
        location("dungeon");
        read(JAWBUS);
        read(JAWBUS + " ✯");
        idle();
        assertTrue(applied.isEmpty());
    }

    @Test
    void theItemsPictureCanBeTurnedOff() {
        carry(true);
        read(JAWBUS);
        now = 1000;
        read(JAWBUS);
        assertEquals("No shuriken", label().text());
        settings.set(Shurikens.ICON, false);
        assertEquals("No shuriken", assertInstanceOf(Shape.Label.class, shapes().getFirst()).text());
        settings.set(Shurikens.ICON, true);
        label();
        settings.set(Shurikens.MISSING, false);
        assertTrue(shapes().isEmpty(), "Gone at once");
    }
}
