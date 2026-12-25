package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmGuide.*;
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
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FarmGuideTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Settings settings;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private Look rotation = new Look(90, -55);
    private OptionalDouble stat = OptionalDouble.of(170);
    private int looks, speeds;
    private final List<Map<String, Object>> wrong = new ArrayList<>();
    private final List<Map<String, Object>> off = new ArrayList<>();
    private final List<Map<String, Object>> tuned = new ArrayList<>();
    private final List<Map<String, Object>> saved = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var garden = new GeneratedModule().modules().iterator().next();
        var onlyGuide = garden.features().stream().filter(f -> f.id().equals(Id.of("garden.farm_guide"))).toList();
        replay = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(garden.id(), garden.dependsOn(), onlyGuide));
        replay.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public Optional<Look> look() { looks++; return Optional.ofNullable(rotation); }
            public OptionalDouble walkSpeed() { speeds++; return stat; }
        });
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        island("garden");
        profile(1);
        settings = replay.kernel().services().get(Settings.class);
        values = replay.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ToolCheckTest.tool("MELON_DICER", 10));
        var events = replay.services().triggers();
        events.listen(Id.of("garden.speed_wrong"), wrong::add);
        events.listen(Id.of("garden.look_off"), off::add);
        events.listen(Id.of("garden.speed_tuned"), tuned::add);
        events.listen(Id.of("garden.look_saved"), saved::add);
    }

    private void island(String name) {
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null));
    }

    private void profile(int n) {
        replay.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + n), false));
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

    @Test
    void comparisonsAndPolling() {
        assertEquals(155L, values.get(SPEED_TARGET).orElseThrow());
        assertEquals("fast", values.get(SPEED_STATE).orElseThrow());
        assertEquals("on", values.get(LOOK_STATE).orElseThrow());
        assertTrue(content(values).toString().contains(Ui.row("Speed", "170, aim for 155 · too fast", Tone.WARNING).toString()));
        stat = OptionalDouble.of(157);
        advance(10);
        assertEquals(6, looks);
        assertEquals(2, speeds);
        assertEquals("ok", values.get(SPEED_STATE).orElseThrow());
        assertTrue(content(values).toString().contains(Ui.row("Speed", "157, aim for 155", Tone.SUCCESS).toString()));
        stat = OptionalDouble.empty();
        rotation = null;
        advance(10);
        assertEquals("unknown", values.get(SPEED_STATE).orElseThrow());
        assertEquals("unknown", values.get(LOOK_STATE).orElseThrow());
        assertTrue(values.get(SPEED_DELTA).isEmpty());
        assertTrue(content(values).toString().contains("Your Speed is not readable"));
        settings.set(LAYOUT_MELON, 5.0);
        assertEquals(93L, values.get(SPEED_TARGET).orElseThrow());
        held.clear();
        advance(198);
        assertTrue(values.get(GUIDE_CROP).isPresent());
        advance(2);
        assertTrue(values.get(GUIDE_CROP).isEmpty());
        assertEquals(11, looks);
        assertEquals(3, speeds);
    }

    @Test
    void roundingDoesNotHideToleranceChanges() {
        var changes = new ArrayList<Double>();
        values.observe(YAW, next -> next.ifPresent(changes::add));
        rotation = new Look(90.99f, -55);
        advance(2);
        assertEquals("on", values.get(LOOK_STATE).orElseThrow());
        rotation = new Look(91.01f, -55);
        advance(2);
        assertEquals("close", values.get(LOOK_STATE).orElseThrow());
        assertEquals(List.of(91.0), changes);
        settings.set(YAW_TOLERANCE, 2.0);
        advance(2);
        assertEquals("on", values.get(LOOK_STATE).orElseThrow());
    }

    @Test
    void runWarnings() {
        rotation = new Look(100, -55);
        advance(24);
        assertTrue(wrong.isEmpty());
        assertTrue(off.isEmpty());
        assertEquals("off", values.get(LOOK_STATE).orElseThrow());
        var rate = values.publish(BlocksPerSecond.BPS);
        rate.set(17.0);
        advance(20);
        assertEquals(1, wrong.size());
        assertTrue(off.isEmpty());
        advance(2);
        assertEquals(1, off.size());
        stat = OptionalDouble.of(140);
        advance(10);
        assertEquals(1, wrong.size());
        rate.clear();
        advance(610);
        rate.set(16.0);
        advance(2);
        assertEquals(2, wrong.size());
    }

    @Test
    void saveAcrossVisitsAndProfiles() {
        rotation = new Look(102, -20);
        settings.set(SAVE_LOOK, true);
        assertFalse(settings.get(SAVE_LOOK));
        assertEquals(12.0, saved.getFirst().get("yaw_offset"));
        assertTrue(content(values).toString().contains("Your saved angles"));
        island("hub");
        assertTrue(values.get(SPEED).isEmpty());
        rotation = new Look(-78, -20);
        island("garden");
        held.set(ToolCheckTest.tool("MELON_DICER", 11));
        assertEquals("saved", values.get(LOOK_SOURCE).orElseThrow());
        assertEquals("on", values.get(LOOK_STATE).orElseThrow());
        profile(2);
        assertTrue(values.get(GUIDE_CROP).isEmpty());
        held.set(ToolCheckTest.tool("MELON_DICER", 12));
        assertEquals("default", values.get(LOOK_SOURCE).orElseThrow());
        profile(1);
        held.set(ToolCheckTest.tool("MELON_DICER", 13));
        assertEquals("saved", values.get(LOOK_SOURCE).orElseThrow());
        settings.set(RESET_LOOK, true);
        advance(2);
        assertEquals("off", values.get(LOOK_STATE).orElseThrow());
    }

    @Test
    void runEndAndTab() {
        stat = OptionalDouble.of(155);
        advance(10);
        values.publish(BlocksPerSecond.RUN).set(17.0);
        values.publish(BlocksPerSecond.RUN_SECONDS).set(30L);
        for (int i = 0; i < 2; i++) replay.services().triggers().fire(Id.of("garden.bps_run_end"), Map.of("crop", "Melon"));
        assertEquals(182L, values.get(SPEED_TUNED).orElseThrow());
        assertEquals(List.of(Map.of("crop", "Melon", "speed", 182L, "previous", 155L)), tuned);
        held.clear();
        advance(202);
        var signs = replay.services().signSuggestions();
        assertEquals("182", signs.suggest(List.of("Set your speed cap")).orElseThrow().text());
        settings.set(SIGN_SUGGEST, false);
        assertTrue(signs.suggest(List.of("Set your speed cap")).isEmpty());
    }

    @Test
    void actualBreakMeterFeedsGuide(@TempDir Path folder) {
        var full = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        full.services().setPlayerPosition(replay.kernel().services().get(PlayerPosition.class));
        stat = OptionalDouble.of(155);
        full.accept(new Facts.HypixelHello("PRODUCTION"));
        full.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "garden", null));
        var live = full.kernel().services().get(Values.class);
        live.publish(SkyblockValues.HELD_ITEM).set(ToolCheckTest.tool("MELON_DICER", 10));
        for (int i = 0; i <= 340; i++) {
            now = Instant.ofEpochMilli(Math.round(i * 1000.0 / 17));
            full.kernel().events().post(new io.github.maltenn.skyblockultimate.api.world.BlockBroken(
                    "minecraft:melon", new Vec3(i, 70, 0), now.toEpochMilli()));
        }
        now = now.plusSeconds(6);
        full.ticks(10);
        assertEquals(List.of(), full.errors());
        assertEquals(182L, live.get(SPEED_TUNED).orElseThrow());
    }

    @Test
    void mousematSignTakesBothAngles() {
        advance(2);
        var lines = List.of("", "Set Yaw Above!", "Set Pitch Below!", "");
        var signs = replay.services().signSuggestions();
        rotation = new Look(88, -20);
        settings.set(SAVE_LOOK, true);
        rotation = new Look(-93.26f, 3);
        var all = signs.suggestAll(lines);
        assertEquals("-92", all.getFirst().text());
        assertEquals("-20", all.getFirst().last().orElseThrow());
        assertTrue(all.getFirst().label().startsWith("Melon"), all.toString());
        assertEquals("-93.3", all.get(1).text());
        assertEquals("3", all.get(1).last().orElseThrow());
        assertTrue(all.stream().anyMatch(s -> s.label().contains("Carrot, Nether Wart, Potato, Wheat")), all.toString());
        assertTrue(all.stream().allMatch(s -> s.last().isPresent()));
        assertTrue(signs.suggest(List.of("1", "^^^^", "Set Pitch Below!", "")).isEmpty());
        settings.set(SIGN_SUGGEST, false);
        assertTrue(signs.suggest(lines).isEmpty());
        assertEquals("0", MousematSign.number(-0.04f));
    }

    @Test
    void preview() {
        String card = content(widget().previewReader()).toString();
        for (String row : List.of("Melon", "160, aim for 155 · too fast", "152", "90.2° · off by +0.2°", "-57.9° · ok",
                Ui.chip("Angle right", Tone.SUCCESS).toString())) assertTrue(card.contains(row), row);
    }
}
