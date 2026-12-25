package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class RiftTimeTest {
    private final List<Id> events = new ArrayList<>();
    private final List<Map<String, Object>> warnings = new ArrayList<>();
    private ReplayHarness harness;
    private long now;

    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);

    @BeforeEach
    void enter(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.services().triggers().listenAll((id, fields) -> events.add(id));
        harness.services().triggers().listen(Id.of("world.rift_warning"), warnings::add);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("rift");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), harness.errors());
    }

    private void location(String island) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void bar(int seconds) {
        now += 1000;
        harness.ticks(20);
        harness.accept(new Facts.Chat(GameText.of("1,000/1,000\uE010     " + seconds / 60 + "m"
                + seconds % 60 + "s\uE020 Left     22/100\uE003"), true));
    }

    private <T> T get(ValueKey<T> key) {
        return harness.session().values().get(key).orElseThrow();
    }

    @Test
    void onlyTheLastWarningIsLoud() {
        bar(452);
        bar(61);
        assertEquals(List.of(), warnings);
        bar(60);
        assertEquals(1, warnings.size());
        assertEquals("Rift 1m 0s left", get(LINE));
        assertEquals(List.of(), harness.alerts());
        bar(20);
        assertEquals(List.of("title Rift 20s left", "sound WARNING"), harness.alerts());
    }

    @Test
    void crossingAndOrbDoNotRepeatWarning() {
        harness.kernel().services().get(Settings.class).set(RiftTime.THRESHOLDS, "300, 120, 60");
        bar(452);
        assertEquals(452L, get(RiftTime.SECONDS));
        bar(61);
        assertEquals(2, warnings.size());
        assertEquals("Rift 1m 1s left", get(LINE));
        assertEquals(List.of(), harness.alerts());
        assertEquals(390L, get(RiftTime.LOST_SESSION));
        bar(60);
        assertEquals(Map.of("seconds", 60L, "threshold", 60L, "real_seconds", 60L), warnings.getLast());
        assertEquals(List.of("title Rift 1m 0s left", "sound WARNING"), harness.alerts());
        bar(61);
        assertEquals(2L, get(RiftTime.LAST_CHANGE));
        assertEquals(2L, get(RiftTime.GAINED_SESSION));
        bar(60);
        assertEquals(3, warnings.size());
        assertEquals(2, harness.alerts().size());
        bar(70);
        bar(60);
        assertEquals(4, warnings.size());
    }

    @Test
    void slowWarningUsesMeasuredRealTimeAndInvalidSettingsFallBack() {
        harness.kernel().services().get(Settings.class).set(RiftTime.THRESHOLDS, "45, bad");
        for (int i = 0; i <= 4; i++) bar(62 - i / 2);
        assertEquals("slow", get(RiftTime.STATE));
        assertEquals(120L, get(RiftTime.REAL_SECONDS));
        assertEquals(60L, warnings.getLast().get("threshold"));
        assertEquals("Rift 1m 0s left · 2m 0s real", get(LINE));
    }

    @Test
    void pausedThenResumedAndStale() {
        for (int i = 0; i <= 5; i++) bar(452);
        assertEquals("paused", get(RiftTime.STATE));
        assertTrue(events.contains(Id.of("world.rift_paused")));
        assertTrue(harness.session().values().get(RiftTime.REAL_SECONDS).isEmpty());
        for (int i = 1; i <= 3; i++) bar(452 - i);
        assertTrue(events.contains(Id.of("world.rift_resumed")));
        now += 5000;
        harness.ticks(100);
        assertEquals("stale", get(RiftTime.STATE));
        assertEquals(449L, get(RiftTime.SECONDS));
        assertTrue(harness.session().values().get(RiftTime.REAL_SECONDS).isEmpty());
    }

    @Test
    void maxSurvivesVisitAndCanBeReset() {
        bar(760);
        Id card = Id.of("world.rift_time");
        assertTrue(harness.hud().widgets().contains(card));
        location("hub");
        assertFalse(harness.hud().widgets().contains(card));
        assertTrue(harness.session().values().get(RiftTime.SECONDS).isEmpty());
        location("rift");
        bar(380);
        assertEquals(760L, get(RiftTime.MAX_SECONDS));
        assertEquals(50.0, get(RiftTime.PERCENT));
        harness.services().triggers().fire(Id.of("world.rift_reset"), Map.of());
        assertEquals(380L, get(RiftTime.MAX_SECONDS));
        assertEquals(100.0, get(RiftTime.PERCENT));
    }

    @Test
    void collapseOncePerVisit() {
        bar(18);
        assertEquals(2, harness.alerts().size());
        Facts.Chat line = new Facts.Chat(GameText.of("THE RIFT IS COLLAPSING!"), false);
        harness.accept(line).accept(line);
        assertEquals(1, events.stream().filter(Id.of("world.rift_collapsing")::equals).count());
        assertEquals(List.of("title Rift collapsing", "sound WARNING"), harness.alerts().subList(2, 4));
    }

    @Test
    void mutedWarningsStillReachRules() {
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(RiftTime.TITLE, false);
        settings.set(RiftTime.SOUND, false);
        settings.set(RiftTime.THRESHOLDS, "90, 45");
        bar(100);
        bar(44);
        assertEquals(2, warnings.size());
        assertTrue(events.contains(Id.of("world.rift_change")));
        assertTrue(harness.alerts().isEmpty());
        now += 4000;
        harness.ticks(80);
        assertTrue(harness.session().values().get(RiftTime.LAST_CHANGE).isEmpty());
    }

    /** From the Wizard Tower with a line asked for. The first answer names the gate, whatever is said later. */
    @Test
    void anAskedWayNamesTheZoneThatNeedsMore() {
        var feet = new io.github.maltenn.skyblockultimate.api.world.Vec3(-44.5, 122, 69.5);
        harness.services().setPlayerPosition(new io.github.maltenn.skyblockultimate.api.world.PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public java.util.Optional<io.github.maltenn.skyblockultimate.api.world.Vec3> feet() { return java.util.Optional.of(feet); }
        });
        bar(170);
        harness.services().modCommands().run("area West Village");
        for (int i = 0; i < 5; i++) bar(169 - i);
        assertEquals(1, harness.said().stream().filter(line -> line.contains(" needs about ")).count(), harness.said().toString());
        harness.services().modCommands().run("area off");
        bar(1500);
        harness.services().modCommands().run("area West Village");
        for (int i = 0; i < 5; i++) bar(1499 - i);
        assertEquals(1, harness.said().stream().filter(line -> line.contains(" needs about ")).count(), harness.said().toString());
    }
}
