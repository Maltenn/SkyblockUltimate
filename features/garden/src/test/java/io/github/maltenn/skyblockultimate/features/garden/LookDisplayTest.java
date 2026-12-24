package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.LookDisplay.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LookDisplayTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Settings settings;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private Look rotation = new Look(88.1234f, -58.5f);

    @BeforeEach
    void start(@TempDir Path folder) {
        var garden = new GeneratedModule().modules().iterator().next();
        var onlyLook = garden.features().stream().filter(f -> f.id().equals(Id.of("garden.look"))).toList();
        replay = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(garden.id(), garden.dependsOn(), onlyLook));
        replay.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public Optional<Look> look() { return Optional.ofNullable(rotation); }
        });
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        island("garden");
        settings = replay.kernel().services().get(Settings.class);
        values = replay.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        advance(1);
    }

    private void island(String name) {
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null));
    }

    private void advance(int ticks) {
        for (int i = 0; i < ticks; i++) {
            now = now.plusMillis(50);
            replay.ticks(1);
        }
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void equip() {
        held.set(ToolCheckTest.tool("MELON_DICER", 10));
    }

    @Test
    void gardenCard() {
        equip();
        assertEquals((double) rotation.yaw(), values.get(YAW).orElseThrow());
        assertEquals((double) rotation.pitch(), values.get(PITCH).orElseThrow());
        assertEquals("88.12", values.get(YAW_TEXT).orElseThrow());
        assertEquals("-58.50", values.get(PITCH_TEXT).orElseThrow());
        assertEquals("west", values.get(FACING).orElseThrow());
        assertEquals((double) (rotation.yaw() - 90), values.get(AXIS_OFFSET).orElseThrow());
        assertTrue(values.get(SHOWN).orElseThrow());
        String card = content(values).toString();
        for (String row : List.of(Ui.row("Yaw", "88.12°").toString(), Ui.row("Pitch", "-58.50°").toString(),
                Ui.chip("W", Tone.INFO).toString(), Ui.row("Off straight by", "-1.88°").toString())) {
            assertTrue(card.contains(row), row);
        }
    }

    @Test
    void precisionUpdatesImmediately() {
        equip();
        settings.set(DECIMALS, 4L);
        assertEquals("88.1234", values.get(YAW_TEXT).orElseThrow());
        assertEquals("-58.5000", values.get(PITCH_TEXT).orElseThrow());
        settings.set(DECIMALS, 0L);
        assertEquals("88", values.get(YAW_TEXT).orElseThrow());
        assertEquals("-59", values.get(PITCH_TEXT).orElseThrow());
        assertTrue(content(values).toString().contains(Ui.row("Off straight by", "-2°").toString()));
    }

    @Test
    void idle() {
        equip();
        advance(99);
        assertTrue(values.get(SHOWN).orElseThrow());
        advance(1);
        assertFalse(values.get(SHOWN).orElseThrow());
        assertEquals(5L, values.get(STILL_SECONDS).orElseThrow());
        rotation = new Look(rotation.yaw(), rotation.pitch() + .01f);
        advance(1);
        assertTrue(values.get(SHOWN).orElseThrow());
        assertEquals(0L, values.get(STILL_SECONDS).orElseThrow());
        settings.set(IDLE_SECONDS, 0L);
        advance(1300);
        assertTrue(values.get(SHOWN).orElseThrow());
    }

    @Test
    void toolPickupWakesCard() {
        advance(120);
        assertFalse(values.get(SHOWN).orElseThrow());
        assertTrue(values.get(YAW).isPresent());
        equip();
        assertTrue(values.get(SHOWN).orElseThrow());
        assertEquals(0L, values.get(STILL_SECONDS).orElseThrow());
        held.clear();
        assertFalse(values.get(SHOWN).orElseThrow());
        settings.set(TOOL_ONLY, false);
        assertTrue(values.get(SHOWN).orElseThrow());
    }

    @Test
    void hub() {
        equip();
        advance(120);
        island("hub");
        assertFalse(values.get(SHOWN).orElseThrow());
        assertTrue(values.get(PITCH).isPresent());
        settings.set(OUTSIDE_GARDEN, true);
        assertTrue(values.get(SHOWN).orElseThrow());
    }

    @Test
    void noPlayer() {
        equip();
        rotation = null;
        advance(2);
        for (var key : List.of(YAW, PITCH, YAW_TEXT, PITCH_TEXT, FACING, AXIS_OFFSET, STILL_SECONDS)) {
            assertTrue(values.get(key).isEmpty());
        }
        assertFalse(values.get(SHOWN).orElseThrow());
        rotation = new Look(88.1234f, -58.5f);
        advance(1);
        assertTrue(values.get(SHOWN).orElseThrow());
        assertEquals("88.12", values.get(YAW_TEXT).orElseThrow());
    }

    @Test
    void tinyTurnDoesNotShowNegativeZero() {
        equip();
        rotation = new Look(-.004f, 0);
        advance(1);
        assertTrue(content(values).toString().contains(Ui.row("Off straight by", "+0.00°").toString()));
    }

    @Test
    void unchangedRotation() {
        int[] changes = {0};
        values.observe(YAW, ignored -> changes[0]++);
        advance(20);
        assertEquals(0, changes[0]);
        rotation = new Look(90, -55);
        advance(1);
        assertEquals(1, changes[0]);
    }

    @Test
    void preview() {
        String card = content(widget().previewReader()).toString();
        assertTrue(card.contains(Ui.row("Yaw", "90.00°").toString()));
        assertTrue(card.contains(Ui.row("Pitch", "-58.50°").toString()));
    }
}
