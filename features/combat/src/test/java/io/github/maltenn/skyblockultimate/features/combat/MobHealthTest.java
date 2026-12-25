package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MobHealthTest {
    /** The tag stands just above the body, so the label is lifted clear of it. */
    private static final double CLEAR = 64 + 2.9 + 0.25;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
        settings.set(MobHealth.STYLE, "percent");
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private List<Map<String, Object>> listen(String trigger) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("combat.target_" + trigger), events::add);
        return events;
    }

    private void entities(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(entities)));
    }

    private SeenEntity body(int x) {
        return new SeenEntity(x, SeenEntity.MOB, null, x, 64, 0, 0.6, 2.9);
    }

    private SeenEntity tag(int x, String hp) {
        return new SeenEntity(x + 100, SeenEntity.NAME_TAG, "[Lv90] Zombie " + hp + "❤", x, 67, 0, 0.5, 2);
    }

    private void read(String hp) {
        entities(body(3), tag(3, hp));
    }

    private List<Shape.Label> labels() {
        return game.services().worldShapes().shapes().stream()
                .filter(Shape.Label.class::isInstance).map(Shape.Label.class::cast).toList();
    }

    @Test
    void drawsABarByDefault() {
        settings.set(MobHealth.STYLE, MobHealth.STYLE.defaultValue());
        entities(body(3), tag(3, "2k/2k"), body(6), tag(6, "500/2k"));
        assertTrue(labels().isEmpty());
        var bar = bars().getFirst();
        assertEquals(1, bars().size());
        assertEquals(0.25, bar.fill());
        assertEquals("25%", bar.text());
        SafeMarks.check(game, 0xFFFF55, Tone.WARNING);
        assertEquals(6, bar.position().x());
        assertFalse(bar.marked());
        settings.set(MobHealth.NUMBER, "health");
        entities(body(3), tag(3, "2k/2k"), body(6), tag(6, "400/2k"));
        assertEquals("400/2k", bars().getFirst().text());
        assertTrue(bars().getFirst().marked());
        assertEquals(1L, values.get(MobHealth.HEALTH_BARS).orElseThrow());
    }

    private List<Shape.Bar> bars() {
        return game.services().worldShapes().shapes().stream()
                .filter(Shape.Bar.class::isInstance).map(Shape.Bar.class::cast).toList();
    }

    @Test
    void visibleDamagedOnlyAndTargetWinsCap() {
        entities(body(3), tag(3, "2k/2k"), body(6), tag(6, "1k/2k"), tag(10, "1k/2k"));
        assertEquals(1, labels().size());
        var label = labels().getFirst();
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        assertEquals(new Vec3(6, CLEAR, 0), label.position());
        settings.set(MobHealth.FULL, true);
        entities(body(3), tag(3, "2k/2k"), body(6), tag(6, "1k/2k"), body(20), tag(20, "1k/2k"));
        assertEquals(2L, values.get(MobHealth.HEALTH_BARS).orElseThrow());
        settings.set(MobHealth.MAX, 1L);
        entities(body(3), tag(3, "2k/2k"), body(6), tag(6, "900/2k"));
        assertEquals(1, labels().size());
        assertTrue(labels().getFirst().text().startsWith("▶ "));
        assertEquals(6, labels().getFirst().position().x());
        settings.set(MobHealth.RANGE, 4L);
        entities(body(3), tag(3, "2k/2k"), body(6), tag(6, "800/2k"));
        assertEquals(3, labels().getFirst().position().x());
        assertTrue(values.get(MobHealth.TARGET_NAME).isEmpty());
    }

    @Test
    void hangsUnderAHighTagAndNeverInsideTheBody() {
        entities(body(3), new SeenEntity(103, SeenEntity.NAME_TAG, "[Lv90] Zombie 1k/2k❤", 3, 67.6, 0, 0.5, 2));
        assertEquals(67.3, labels().getFirst().position().y(), 1e-9);
        entities(body(3), new SeenEntity(103, SeenEntity.NAME_TAG, "[Lv90] Zombie 1k/2k❤", 3, 67, 0, 0.5, 2));
        assertEquals(CLEAR, labels().getFirst().position().y(), 1e-9);
    }

    @Test
    void identicalTagsUseNearestBodyAndFollowNewPositionsAndStyle() {
        entities(body(3), body(6), tag(6, "1k/2k"), tag(3, "1k/2k"));
        assertEquals(List.of(new Vec3(3, CLEAR, 0), new Vec3(6, CLEAR, 0)),
                labels().stream().map(Shape.Label::position).toList());
        settings.set(MobHealth.STYLE, "bar");
        settings.set(MobHealth.COLOR_HIGH, "FF123456");
        entities(body(4), tag(4, "1k/2k"));
        assertEquals(1, labels().size());
        var label = labels().getFirst();
        assertEquals(new Vec3(4, CLEAR, 0), label.position());
        assertEquals(10, label.text().length());
        assertEquals(0xff123456, label.argb());
    }

    @Test
    void sharedMaximumAndIslandReset() {
        settings.set(MobHealth.STYLE, "numbers");
        read("500");
        assertTrue(labels().isEmpty());
        read("1k");
        read("600");
        assertTrue(labels().getFirst().text().endsWith("600/~1k"));
        assertFalse(values.get(MobHealth.TARGET_MAX_EXACT).orElseThrow());
        entities(body(3), tag(3, "600"), body(6), tag(6, "2k/2k"));
        assertTrue(labels().getFirst().text().endsWith("600/2k"));
        assertTrue(values.get(MobHealth.TARGET_MAX_EXACT).orElseThrow());
        location("combat_3");
        assertTrue(values.get(MobHealth.TARGET_NAME).isEmpty());
        assertTrue(labels().isEmpty());
        read("500");
        assertTrue(labels().isEmpty());
        assertTrue(values.get(MobHealth.TARGET_NAME).isEmpty());
    }

    private void boss(String owner) {
        entities(body(3), new SeenEntity(40, SeenEntity.NAME_TAG, "☠ Voidgloom Seraph 1M/2M❤", 3, 67.4, 0, 0.5, 2),
                new SeenEntity(41, SeenEntity.NAME_TAG, "Spawned by: " + owner, 3, 66.8, 0, 0.5, 2));
    }

    @Test
    void ownershipSwitchesAreIndependent() {
        boss("Me");
        assertTrue(labels().isEmpty());
        settings.set(MobHealth.OWN_BOSS, true);
        boss("Me");
        assertEquals(1, labels().size());
        boss("Other");
        assertTrue(labels().isEmpty());
        settings.set(MobHealth.OTHERS, true);
        boss("Other");
        assertEquals(1, labels().size());
    }

    @Test
    void cardAndRulesWithoutLabels() {
        settings.set(MobHealth.LABELS, false);
        settings.set(MobHealth.LOW_PERCENT, 50L);
        var changed = listen("changed");
        var low = listen("low");
        var killed = listen("killed");
        read("2k/2k");
        assertEquals(Ui.hint("Hit a mob to see its health"), MobHealth.content(values));
        now = now.plusMillis(200);
        read("1.8k/2k");
        assertEquals("Zombie", values.get(MobHealth.TARGET_NAME).orElseThrow());
        assertEquals(90L, values.get(MobHealth.TARGET_LEVEL).orElseThrow());
        assertEquals(1800L, values.get(MobHealth.TARGET_HEALTH).orElseThrow());
        assertEquals(2000L, values.get(MobHealth.TARGET_MAX_HEALTH).orElseThrow());
        assertEquals(90.0, values.get(MobHealth.TARGET_PERCENT).orElseThrow());
        assertEquals(3L, values.get(MobHealth.TARGET_DISTANCE).orElseThrow());
        assertTrue(values.get(MobHealth.TARGET_DPS).isEmpty());
        now = now.plusSeconds(5);
        read("1.2k/2k");
        assertEquals(120L, values.get(MobHealth.TARGET_DPS).orElseThrow());
        assertEquals(10L, values.get(MobHealth.TARGET_TIME_TO_KILL).orElseThrow());
        assertEquals(Ui.card(Ui.header("Lv90 Zombie", Ui.value("60% HP", Tone.SUCCESS)),
                List.of(Ui.meter(0.6f, Tone.SUCCESS), Ui.row("Health", "1.2k/2k", Tone.SUCCESS),
                        Ui.row("Damage/s", "120"), Ui.row("Dies in", "~10s"))), MobHealth.content(values));
        assertTrue(labels().isEmpty());
        read("1k/2k");
        assertTrue(low.isEmpty());
        read("500/2k");
        read("400/2k");
        assertEquals(List.of(Map.of("name", "Zombie", "level", 90L, "max_health", 2000L, "exact", true)), changed);
        assertEquals(List.of(Map.of("name", "Zombie", "percent", 25.0)), low);
        entities(new SeenEntity(3, SeenEntity.DEAD, null, 3, 64, 0, 0, 0));
        entities();
        assertEquals(List.of(Map.of("name", "Zombie", "seconds", 5L, "max_health", 2000L)), killed);
        assertTrue(values.get(MobHealth.TARGET_NAME).isEmpty());
        assertTrue(values.get(MobHealth.TARGET_DPS).isEmpty());
    }

    @Test
    void switchUsesFirstDropAndZeroThenDeathCountsOnce() {
        var kills = listen("killed");
        entities(body(3), tag(3, "1k"), body(6), tag(6, "1k"));
        now = now.plusMillis(200);
        entities(body(3), tag(3, "900"), body(6), tag(6, "900"));
        now = now.plusSeconds(2);
        entities(body(3), tag(3, "900"), body(6), tag(6, "400"));
        assertEquals(6L, values.get(MobHealth.TARGET_DISTANCE).orElseThrow());
        assertEquals(Ui.card(Ui.header("Lv90 Zombie", Ui.value("40% HP", Tone.WARNING)),
                List.of(Ui.meter(0.4f, Tone.WARNING), Ui.row("Health", "400/~1k", Tone.WARNING))),
                MobHealth.content(values));
        now = now.plusSeconds(1);
        entities(body(6), tag(6, "0"));
        assertTrue(kills.isEmpty());
        assertTrue(values.get(MobHealth.TARGET_NAME).isEmpty());
        entities(new SeenEntity(6, SeenEntity.DEAD, null, 6, 64, 0, 0, 0));
        assertEquals(List.of(Map.of("name", "Zombie", "seconds", 3L, "max_health", 1000L)), kills);
    }

    @Test
    void inferredDeathThenLateEventOnlyCountsOnce() {
        var kills = listen("killed");
        read("1k");
        read("20");
        entities();
        assertTrue(kills.isEmpty());
        now = now.plusSeconds(1);
        entities();
        assertEquals(1, kills.size());
        game.kernel().events().post(new MobDied(3, "Zombie", OptionalLong.empty(), List.of(), false));
        assertEquals(1, kills.size());
    }
}
