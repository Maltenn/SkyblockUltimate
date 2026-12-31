package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BarnTimerTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> alarms = new ArrayList<>();
    private final List<Map<String, Object>> clears = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("fishing.barn_alarm"), alarms::add);
        game.services().triggers().listen(Id.of("fishing.barn_cleared"), clears::add);
        game.kernel().settings().set(SeaCreatureAlerts.TITLE, false);
        game.kernel().settings().set(BarnTimer.SHOW_FROM, 2L);
        game.kernel().settings().set(BarnTimer.NEAR_CAP_ALERT, true);
        game.kernel().settings().set(BarnTimer.DESPAWN_ALERT, true);
        game.kernel().settings().set(SeaCreatureAlerts.SOUND, false);
        game.kernel().settings().set(SeaCreatureSpecies.FIRST_ALERT, false);
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void catchOne() {
        chat("You caught a Sea Walker.");
    }

    private void read(int count, boolean dead) {
        List<Facts.SeenEntity> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int x = 2 + 4 * i;
            rows.add(new Facts.SeenEntity(x, dead ? Facts.SeenEntity.DEAD : Facts.SeenEntity.MOB,
                    null, x, 64, 0, .6, 2.9));
            if (!dead) rows.add(new Facts.SeenEntity(x + 1, Facts.SeenEntity.NAME_TAG,
                    "[Lv4] Sea Walker 1500/1500❤", x, 67.4, 0, .5, 1.975));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void independentReadsAfterCast() {
        for (String feature : List.of("rare_highlight", "fights", "lootshare", "totem")) {
            game.kernel().settings().set(Setting.toggle("fishing." + feature + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        assertEquals(false, game.session().mobs().wanted());
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        advance(1);
        assertTrue(game.session().mobs().wanted());
        read(1, false);
        assertEquals(0L, values.get(BarnTimer.OWN).orElseThrow());
        assertEquals(1L, values.get(BarnTimer.NEARBY).orElseThrow());
        assertTrue(values.get(BarnTimer.SECONDS).isEmpty());
        game.kernel().settings().set(BarnTimer.SHOW, "always");
        assertNotEquals(Element.EMPTY, BarnTimer.content(values));
        game.kernel().settings().set(Setting.toggle("fishing.barn_timer.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(false, game.session().mobs().wanted());
    }

    @Test
    void timeAndVisibleCounts() {
        game.kernel().settings().set(BarnTimer.ALERT_SECONDS, 30L);
        catchOne();
        read(1, false);
        assertEquals(1L, values.get(BarnTimer.OWN).orElseThrow());
        assertEquals(0L, values.get(BarnTimer.SECONDS).orElseThrow());
        assertEquals(Element.EMPTY, BarnTimer.content(values));
        read(2, false);
        assertEquals(1L, values.get(BarnTimer.OWN).orElseThrow());
        assertEquals(2L, values.get(BarnTimer.NEARBY).orElseThrow());
        assertNotEquals(Element.EMPTY, BarnTimer.content(values));
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        advance(30);
        advance(1);
        assertEquals(List.of("title Kill your creatures · 30s", "sound WARNING"), game.alerts());
        assertEquals(1, alarms.size());
        assertEquals("time", alarms.getFirst().get("kind"));
        assertEquals(30L, alarms.getFirst().get("seconds"));
        assertEquals(329L, values.get(BarnTimer.DESPAWN_SECONDS).orElseThrow());
        game.kernel().settings().set(BarnTimer.SHOW, "off");
        assertEquals(Element.EMPTY, BarnTimer.content(values));
        assertEquals(31L, values.get(BarnTimer.SECONDS).orElseThrow());
        game.kernel().settings().set(BarnTimer.FORGET_MINUTES, 1L);
        assertEquals("despawn", alarms.getLast().get("kind"));
    }

    @Test
    void capAndClear() {
        game.kernel().settings().set(BarnTimer.OWN_CAP, 3L);
        catchOne();
        read(1, false);
        chat("Double Hook!");
        catchOne();
        read(3, false);
        advance(9);
        read(3, false);
        assertEquals(true, values.get(BarnTimer.AT_CAP).orElseThrow());
        assertEquals(1, alarms.size());
        assertEquals("cap", alarms.getFirst().get("kind"));
        read(3, true);
        read(0, false);
        advance(2);
        assertTrue(clears.isEmpty());
        advance(1);
        assertEquals(1, clears.size());
        assertEquals(3L, clears.getFirst().get("cleared"));
        assertEquals(3L, clears.getFirst().get("peak"));
        assertEquals(0L, clears.getFirst().get("lost"));
        assertEquals(9L, values.get(BarnTimer.LAST_CYCLE_SECONDS).orElseThrow());
        assertEquals(3L, values.get(BarnTimer.LAST_CLEARED).orElseThrow());
        assertEquals(1L, values.get(BarnTimer.CYCLES).orElseThrow());
        assertTrue(values.get(BarnTimer.SECONDS).isEmpty());
        assertNotEquals(Element.EMPTY, BarnTimer.content(values));
        advance(57);
        assertEquals(Element.EMPTY, BarnTimer.content(values));
    }

    @Test
    void galateaHoldsHalfAsMany() {
        game.kernel().settings().set(BarnTimer.TOTAL_ALERT, true);
        game.kernel().settings().set(BarnTimer.TIME_ALERT, false);
        catchOne();
        read(30, false);
        assertTrue(alarms.stream().noneMatch(a -> a.get("kind").equals("total")), alarms.toString());
        island("foraging_2");
        catchOne();
        read(30, false);
        assertTrue(alarms.stream().anyMatch(a -> a.get("kind").equals("total")), alarms.toString());
        alarms.clear();
        game.kernel().settings().set(BarnTimer.TOTAL_CAP, 0L);
        read(0, false);
        read(30, false);
        assertTrue(alarms.stream().noneMatch(a -> a.get("kind").equals("total")), "0 leaves it out there too");
    }

    @Test
    void learnsAHigherLimitFromTheMessage() {
        game.kernel().settings().set(BarnTimer.OWN_CAP, 1L);
        for (int i = 0; i < 2; i++) catchOne();
        read(2, false);
        BarnPatterns.CAP.examples().forEach(this::chat);
        assertEquals(2L, values.get(BarnTimer.CAP).orElseThrow());
    }

    @Test
    void noticeResetAndDisable() {
        catchOne();
        read(1, false);
        BarnPatterns.CAP.examples().forEach(this::chat);
        assertEquals(10L, values.get(BarnTimer.CAP).orElseThrow(), "one in sight is a full lobby, not a limit of one");
        assertEquals(1, alarms.size());
        assertEquals("cap", alarms.getFirst().get("kind"));
        island("dungeon");
        assertTrue(values.get(BarnTimer.SECONDS).isEmpty());
        catchOne();
        read(1, false);
        assertEquals(0L, values.get(BarnTimer.OWN).orElse(0L));
        island("hub");
        catchOne();
        read(1, false);
        assertEquals(10L, values.get(BarnTimer.CAP).orElseThrow());
        game.kernel().settings().set(Setting.toggle("fishing.barn_timer.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(BarnTimer.OWN).isEmpty());
        assertTrue(values.get(BarnTimer.CAP).isEmpty());
        assertTrue(values.get(BarnTimer.SECONDS).isEmpty());
        assertEquals(Element.EMPTY, BarnTimer.content(values));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
