package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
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

class SeaCreatureFightsTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Tracker tracker;
    private final List<Map<String, Object>> kills = new ArrayList<>();
    private final List<Map<String, Object>> losses = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        values = game.kernel().services().get(Values.class);
        tracker = game.services().trackers().tracker(Id.of("sea_creature_fights"));
        game.services().triggers().listen(Id.of("fishing.creature_killed"), kills::add);
        game.services().triggers().listen(Id.of("fishing.creature_lost"), losses::add);
        game.kernel().settings().set(SeaCreatureAlerts.TITLE, false);
        game.kernel().settings().set(SeaCreatureAlerts.SOUND, false);
        game.kernel().settings().set(SeaCreatureFights.LINE, true);
        game.kernel().settings().set(SeaCreatureFights.RECORD_ALERT, true);
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void caught(String prefix) {
        game.accept(new Facts.Chat(GameText.of(prefix + "You caught a Sea Walker."), false));
    }

    private void read(int... health) {
        List<Facts.SeenEntity> entities = new ArrayList<>();
        int x = 2;
        for (int hp : health) {
            entities.add(new Facts.SeenEntity(x, hp < 0 ? Facts.SeenEntity.DEAD : Facts.SeenEntity.MOB,
                    null, x, 64, 0, .6, 2.9));
            if (hp >= 0) entities.add(new Facts.SeenEntity(x + 1, Facts.SeenEntity.NAME_TAG,
                    "[Lv4] Sea Walker " + hp + "/1500❤", x, 67.4, 0, .5, 1.975));
            x += 4;
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private void kill(int millis) {
        caught("");
        read(1500);
        now = now.plusSeconds(2);
        read(600);
        now = now.plusMillis(millis);
        read(-1);
        read();
    }

    @Test
    void aDamagedSavedTimeIsReplaced() {
        tracker.setLabel("best.sea_walker", "fast");
        tracker.setLabel("last_tenths", "fast");
        kill(400);
        game.ticks(20);
        assertEquals(List.of(), game.errors());
        assertEquals("400", tracker.label("best.sea_walker").orElseThrow());
    }

    @Test
    void catchDamageAndConfirmedDeath() {
        assertEquals(Element.EMPTY, SeaCreatureFights.content(values));
        caught("");
        read(1500);
        assertEquals(1L, values.get(SeaCreatureFights.OWN).orElseThrow());
        assertEquals("Sea Walker", values.get(SeaCreatureFights.TARGET).orElseThrow());
        assertEquals(1500L, values.get(SeaCreatureFights.MAX_HEALTH).orElseThrow());
        assertEquals(100.0, values.get(SeaCreatureFights.PERCENT).orElseThrow());
        now = now.plusSeconds(5);
        read(600);
        now = now.plusSeconds(2);
        game.ticks(20);
        assertEquals(600L, values.get(SeaCreatureFights.HEALTH).orElseThrow());
        assertEquals(2L, values.get(SeaCreatureFights.SECONDS).orElseThrow());
        assertEquals(Ui.card(Ui.row("Sea Walker", "600/1.5k HP · 2s in"),
                Ui.meter(.4f)), SeaCreatureFights.content(values));
        now = now.plusMillis(900);
        read(-1);
        assertTrue(values.get(SeaCreatureFights.TARGET).isEmpty());
        assertTrue(values.get(SeaCreatureFights.PERCENT).isEmpty());
        assertEquals(1, kills.size());
        var kill = kills.getFirst();
        assertEquals(true, kill.get("own"));
        assertEquals(true, kill.get("clean"));
        assertEquals(false, kill.get("record"));
        assertEquals(29L, kill.get("tenths"));
        assertEquals(79L, kill.get("alive_tenths"));
        assertEquals(1L, kill.get("count"));
        assertEquals(1, tracker.total("kills.sea_walker"));
        assertEquals(2900, tracker.total("fight_ms.sea_walker"));
        assertEquals(1, tracker.total("clean.sea_walker"));
        assertEquals(29L, values.get(SeaCreatureFights.KILL_AVG_TENTHS).orElseThrow());
        assertEquals(29L, values.get(SeaCreatureFights.KILL_BEST_TENTHS).orElseThrow());
        assertEquals("Sea Walker 2.9s · avg 2.9s", values.get(LINE).orElseThrow());
        assertEquals(Ui.card("Kill times", Ui.row("Sea Walker ×1", "avg 2.9s · best 2.9s"),
                Ui.hint("Last Sea Walker 2.9s")), SeaCreatureFights.content(values));
    }

    @Test
    void recordsRequireHistoryAndDamagedArrivalsOnlyCount() {
        kill(3600);
        kill(3200);
        kill(3000);
        assertTrue(game.alerts().isEmpty());
        kill(3400);
        kill(2400);
        assertEquals(true, kills.getLast().get("record"));
        assertEquals(24L, kills.getLast().get("best_tenths"));
        assertEquals(31L, kills.getLast().get("avg_tenths"));
        assertEquals(List.of("title Sea Walker record 2.4s", "sound LEVEL_UP"), game.alerts());
        caught("");
        read(500);
        read(0);
        assertEquals(false, kills.getLast().get("clean"));
        assertEquals(-1L, kills.getLast().get("tenths"));
        assertEquals(6, tracker.total("kills"));
        assertEquals(5, tracker.total("clean.sea_walker"));
        assertEquals(31L, values.get(SeaCreatureFights.KILL_AVG_TENTHS).orElseThrow());
        assertEquals("Sea Walker killed", values.get(LINE).orElseThrow());
        tracker.resetSession();
        game.ticks(20);
        assertEquals(0L, values.get(SeaCreatureFights.KILLS_SESSION).orElseThrow());
        assertEquals(Element.EMPTY, SeaCreatureFights.content(values));
        assertEquals("2400", tracker.label("best.sea_walker").orElseThrow());
    }

    @Test
    void doubleHookPoolAndOneHitBound() {
        caught("Double Hook! ");
        read(1500, 1500);
        now = now.plusSeconds(5);
        read(1500, 1200);
        assertEquals(2700L, values.get(SeaCreatureFights.POOL_HEALTH).orElseThrow());
        assertEquals(1200L, values.get(SeaCreatureFights.HEALTH).orElseThrow());
        now = now.plusMillis(400);
        read(0, 1200);
        assertEquals(true, kills.getFirst().get("one_hit"));
        assertEquals(4L, kills.getFirst().get("tenths"));
        assertEquals("Sea Walker one hit · avg 0.4s", values.get(LINE).orElseThrow());
    }

    @Test
    void otherCreaturesAreOptionalAndNeverCount() {
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        read(1500);
        assertEquals(1L, values.get(SeaCreatureFights.NEARBY).orElseThrow());
        assertEquals(Element.EMPTY, SeaCreatureFights.content(values));
        game.kernel().settings().set(SeaCreatureFights.OTHERS, true);
        assertEquals(Ui.card(Ui.row("Sea Walker", "Other · 1.5k/1.5k HP")),
                SeaCreatureFights.content(values));
        read(0);
        assertEquals(false, kills.getFirst().get("own"));
        assertEquals(0, tracker.total("kills"));
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void aTagWithoutANumberKeepsTheCard() {
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        game.kernel().settings().set(SeaCreatureFights.OTHERS, true);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(2, Facts.SeenEntity.MOB, null, 2, 64, 0, .6, 2.9),
                new Facts.SeenEntity(3, Facts.SeenEntity.NAME_TAG, "[Lv4] Sea Walker 20 Hits", 2, 67.4, 0, .5, 1.975))));
        assertEquals(1L, values.get(SeaCreatureFights.NEARBY).orElseThrow());
        assertEquals(Ui.card(Ui.row("Sea Walker", "Other · HP unknown")), SeaCreatureFights.content(values));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void missingAndExpiredAreNeverTimed() {
        caught("");
        read(1500);
        read();
        now = now.plusSeconds(5);
        game.ticks(20);
        assertEquals("gone", losses.getFirst().get("reason"));
        assertEquals(1L, values.get(SeaCreatureFights.FIGHTS_UNSURE).orElseThrow());
        caught("");
        read(1500);
        game.kernel().settings().set(SeaCreatureFights.FORGET_MINUTES, 1L);
        now = now.plusSeconds(60);
        game.ticks(20);
        assertEquals("despawned", losses.getLast().get("reason"));
        assertEquals(1L, values.get(SeaCreatureFights.FIGHTS_UNSURE).orElseThrow());
        assertTrue(kills.isEmpty());
        tracker.resetSession();
        game.ticks(20);
        assertEquals(0L, values.get(SeaCreatureFights.FIGHTS_UNSURE).orElseThrow());
    }

    @Test
    void rarityAndIslandChangesDropTracksOnly() {
        kill(2100);
        caught("");
        read(1500);
        island("crimson_isle");
        assertEquals(0L, values.get(SeaCreatureFights.NEARBY).orElseThrow());
        assertEquals(1, tracker.total("kills"));
        game.kernel().settings().set(SeaCreatureFights.MIN_RARITY, "legendary");
        caught("");
        read(1500);
        assertEquals(0L, values.get(SeaCreatureFights.NEARBY).orElseThrow());
        game.kernel().settings().set(SeaCreatureFights.MIN_RARITY, "common");
        island("dungeon");
        caught("");
        read(1500);
        assertEquals(0L, values.get(SeaCreatureFights.NEARBY).orElseThrow());
        assertEquals(Element.EMPTY, SeaCreatureFights.content(values));
    }

    @Test
    void feedbackCanBeMuted() {
        game.kernel().settings().set(SeaCreatureFights.LINE, false);
        game.kernel().settings().set(SeaCreatureFights.RECORD_ALERT, false);
        for (int i = 4; i > 0; i--) kill(i * 1000);
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void disablingReleasesDemand() {
        // A catch also starts FishingProfit's independent loot watch. A cast alone isolates Fights.
        game.kernel().settings().set(Setting.toggle("fishing.rare_highlight.enabled", true), false);
        game.kernel().features().refresh();
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        read(1500);
        assertTrue(game.session().mobs().wanted());
        game.kernel().settings().set(Setting.toggle("fishing.fights.enabled", true), false);
        game.kernel().features().refresh();
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
