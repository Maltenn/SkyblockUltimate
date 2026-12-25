package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.MouseLock.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.CameraInput.Lock;
import io.github.maltenn.skyblockultimate.api.world.CameraLockToggled;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.world.CameraLockRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class MouseLockTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.mouse_lock.enabled", false);
    private static final Lock BOTH = new Lock(true, true, true);
    private final List<String> events = new ArrayList<>();
    private ReplayHarness game;
    private CameraLockRegistry input;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private Vec3 feet = new Vec3(96, 70, 0);
    private int reads;
    private boolean ground = true;

    @BeforeEach
    void start(@TempDir Path folder) {
        var garden = new GeneratedModule().modules().iterator().next();
        var only = garden.features().stream().filter(f -> f.id().equals(Id.of("garden.mouse_lock"))).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(garden.id(), garden.dependsOn(), only));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public boolean onGround() { return ground; }
            public Optional<Vec3> feet() { reads++; return Optional.ofNullable(feet); }
        });
        input = game.services().cameraInput();
        input.report(true, false);
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.services().triggers().listen(Id.of("garden.mouse_lock_on"),
                fields -> events.add(fields.get("source") + "/" + fields.get("axes")));
        game.services().triggers().listen(Id.of("garden.mouse_lock_off"),
                fields -> events.add(fields.get("reason").toString()));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("garden");
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        game.ticks(1);
    }

    private void enable() {
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        game.ticks(1);
    }

    private void press() {
        game.kernel().events().post(new CameraLockToggled("key"));
    }

    private void report(boolean applied) {
        input.report(true, applied);
        game.ticks(1);
        assertEquals(applied, values.get(LOCKED).orElseThrow());
    }

    private void equip() {
        held.set(ToolCheckTest.tool("MELON_DICER", 10));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    @Test
    void offByDefaultAndUnavailable() {
        press();
        assertEquals(Lock.NONE, input.current());
        assertTrue(values.get(LOCKED).isEmpty());
        enable();
        input.report(false, false);
        game.ticks(1);
        press();
        assertFalse(values.get(AVAILABLE).orElseThrow());
        assertEquals(Lock.NONE, input.current());
        assertEquals(List.of("chat [SBU] Mouse lock does not work right now. See /sbu diagnostics."),
                game.alerts());
    }

    @Test
    void indicatorFollowsHookSettingAndReportedAxes() {
        enable();
        var id = Id.of("garden.mouse_lock");
        var widget = game.hud().widget(id);
        assertEquals(Ui.card(Ui.line("Mouse locked")), widget.content().apply(widget.previewReader()));
        settings.set(AXES, "yaw");
        press();
        report(true);
        assertEquals(Ui.card(Ui.line("Left and right locked")), widget.content().apply(values));
        report(false);
        report(true);
        assertEquals(List.of("key/yaw"), events);
        settings.set(INDICATOR, false);
        assertFalse(game.hud().widgets().contains(id));
        settings.set(INDICATOR, true);
        assertTrue(game.hud().widgets().contains(id));
        input.report(false, false);
        game.ticks(1);
        assertFalse(game.hud().widgets().contains(id));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void arrivalWithToolDoesNotAnnounceAutoBaseline() {
        settings.set(AUTO, true);
        equip();
        enable();
        assertEquals(BOTH, input.current());
        report(true);
        assertTrue(events.isEmpty());
        held.clear();
        report(false);
        assertEquals(List.of("tool"), events);
    }

    @Test
    void axesReportsCostAndStop() {
        enable();
        press();
        assertEquals(BOTH, input.current());
        assertFalse(values.get(LOCKED).orElseThrow());
        report(true);
        assertTrue(values.get(AVAILABLE).orElseThrow());
        settings.set(AXES, "yaw");
        assertEquals(new Lock(true, false, true), input.current());
        settings.set(AXES, "pitch");
        settings.set(MENU, false);
        assertEquals(new Lock(false, true, false), input.current());
        var stable = input.current();
        reads = 0;
        game.ticks(20);
        assertEquals(20, reads);
        assertSame(stable, input.current());
        assertEquals("pitch", values.get(LOCK_AXES).orElseThrow());
        press();
        assertEquals(Lock.NONE, input.current());
        report(false);
        assertTrue(values.get(LOCK_AXES).isEmpty());
        assertEquals(List.of("key/both", "key"), events);
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        game.ticks(1);
        for (var key : List.of(LOCKED, AVAILABLE, LOCK_AXES)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void scopeAndBaseline() {
        enable();
        press();
        report(true);
        island("hub");
        assertEquals(Lock.NONE, input.current());
        input.report(true, false);
        feet = new Vec3(-110, 70, 0);
        island("garden");
        assertEquals(Lock.NONE, input.current());
        assertEquals(List.of("key/both", "island"), events);
        press();
        report(true);
        assertEquals(BOTH, input.current());
    }

    @Test
    void consecutivePositionJumpsOnly() {
        enable();
        game.kernel().events().post(new CameraLockToggled("command"));
        report(true);
        feet = new Vec3(98, 70, 0);
        game.ticks(1);
        assertEquals(BOTH, input.current());
        feet = null;
        game.ticks(1);
        feet = new Vec3(-96, 70, 0);
        game.ticks(1);
        assertEquals(BOTH, input.current());
        feet = new Vec3(-96, 90, 0);
        game.ticks(1);
        assertEquals(Lock.NONE, input.current());
        report(false);
        assertEquals(List.of("command/both", "teleport"), events);
    }

    @Test
    void autoRequiresPlotAndReequipAfterRelease() {
        feet = new Vec3(0, 70, 0);
        enable();
        settings.set(AUTO, true);
        equip();
        assertEquals(Lock.NONE, input.current());
        feet = new Vec3(96, 70, 0);
        game.ticks(1);
        assertEquals(BOTH, input.current());
        report(true);
        press();
        report(false);
        game.ticks(3);
        assertEquals(Lock.NONE, input.current());
        held.clear();
        equip();
        report(true);
        input.released("menu");
        report(false);
        assertEquals(Lock.NONE, input.current());
        held.clear();
        equip();
        assertEquals(BOTH, input.current());
        report(true);
        feet = new Vec3(116, 70, 0);
        game.ticks(2);
        assertEquals(Lock.NONE, input.current());
        report(false);
        assertEquals(List.of("auto/both", "key", "auto/both", "menu", "auto/both", "teleport"), events);
    }

    @Test
    void slowedInsteadOfStill() {
        settings.set(KEPT, 20L);
        enable();
        press();
        assertEquals(new Lock(true, true, true, 0.2), input.current());
        report(true);
        assertEquals(20L, values.get(LEFT).orElseThrow());
        assertEquals(Ui.card(Ui.line("Mouse at 20%")),
                game.hud().widget(Id.of("garden.mouse_lock")).content().apply(values));
        settings.set(KEPT, 0L);
        game.ticks(1);
        assertEquals(BOTH, input.current());
        assertTrue(values.get(LEFT).isEmpty());
        press();
        report(false);
        assertEquals(List.of("key/both", "key"), events);
    }

    @Test
    void groundPestToolsAndMousemat() {
        settings.set(AUTO, true);
        settings.set(GROUND, true);
        enable();
        equip();
        assertEquals(BOTH, input.current());
        ground = false;
        game.ticks(1);
        assertEquals(Lock.NONE, input.current());
        ground = true;
        game.ticks(1);
        assertEquals(BOTH, input.current());
        held.set(ToolCheckTest.tool("INFINI_VACUUM", 10));
        assertEquals(Lock.NONE, input.current());
        settings.set(TOOLS, true);
        assertEquals(BOTH, input.current());
        held.clear();
        assertEquals(Lock.NONE, input.current());
        game.accept(new Facts.Chat(GameText.of("Snapped to squeaky mousemat!"), false));
        assertEquals(Lock.NONE, input.current());
        settings.set(MOUSEMAT, true);
        game.accept(new Facts.Chat(GameText.of("Snapped to squeaky mousemat!"), false));
        assertEquals(BOTH, input.current());
        report(true);
        press();
        assertEquals(Lock.NONE, input.current());
        report(false);
        assertEquals("key", events.getLast());
    }

    @Test
    void manualMenuAndToolRelease() {
        enable();
        press();
        input.released("menu");
        assertEquals(Lock.NONE, input.current());
        press();
        assertEquals(BOTH, input.current());
        equip();
        settings.set(TOOL_RELEASE, false);
        held.clear();
        assertEquals(BOTH, input.current());
        settings.set(TOOL_RELEASE, true);
        equip();
        held.clear();
        assertEquals(Lock.NONE, input.current());
    }

    @Test
    void autoLocksWithSunsGraspAndAnEmptyHand() {
        settings.set(AUTO, true);
        var worn = values.publish(EquipmentSnapshot.KEY);
        enable();
        assertEquals(Lock.NONE, input.current());
        worn.set(new EquipmentSnapshot(Map.of("gloves", "SUNS_GRASP"), false));
        assertEquals(BOTH, input.current());
        held.set(ToolCheckTest.tool("ASPECT_OF_THE_END", 0));
        assertEquals(Lock.NONE, input.current());
        held.clear();
        assertEquals(BOTH, input.current());
    }
}
