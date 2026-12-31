package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlayerMinibossesTest {
    private static final String QUEST = "Voidgloom Seraph IV";
    private static final String MINI = "Voidcrazed Maniac";
    private final List<Map<String, Object>> spawns = new ArrayList<>();
    private final List<Map<String, Object>> kills = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness harness;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        var combat = new GeneratedModule().modules().getFirst();
        var features = combat.features().stream().filter(f -> f.id().equals(Id.of("combat.slayer"))
                || f.id().equals(Id.of("combat.slayer_minibosses"))).toList();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new ModuleDescriptor(combat.id(), combat.dependsOn(), features));
        values = harness.kernel().services().get(Values.class);
        settings = harness.kernel().services().get(Settings.class);
        settings.set(SlayerMinibosses.TITLE, true);
        settings.set(SlayerMinibosses.BOX, true);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        harness.services().triggers().listen(Id.of("slayer.miniboss"), spawns::add);
        harness.services().triggers().listen(Id.of("slayer.miniboss_killed"), kills::add);
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), harness.errors());
    }

    private void quest(String boss) {
        var lines = new ArrayList<>(List.of(GameText.of("Purse: 1,000")));
        if (!boss.isEmpty()) {
            lines.add(GameText.of("Slayer Quest"));
            lines.add(GameText.of(boss));
            lines.add(GameText.of("(100/5,000) Combat XP"));
        }
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines));
    }

    private void spawn(String name) {
        // As the live server writes it (recording 2026-12-17).
        String article = "AEIOU".indexOf(name.charAt(0)) >= 0 ? "An " : "A ";
        harness.accept(new Facts.Chat(GameText.of("MINIBOSS! " + article + name + " spawned!"), false));
    }

    private void read(String name, int... positions) {
        var entities = new ArrayList<Facts.SeenEntity>();
        for (int x : positions) {
            entities.add(new Facts.SeenEntity(x, Facts.SeenEntity.MOB, null, x, 64, 0, 0.6, 2.9));
            entities.add(new Facts.SeenEntity(x + 100, Facts.SeenEntity.NAME_TAG,
                    "[Lv420] " + name + " 1.2M❤", x, 67, 0, 0.5, 1.975));
        }
        harness.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private List<Shape.Outline> boxes() {
        return harness.services().worldShapes().shapes().stream().map(Shape.Outline.class::cast).toList();
    }

    @Test
    void demandFollowsRosterIndependentlyOfSlayerTrackersXpReads() {
        settings.set(SlayerTracker.KILLS_BY_MOB, false);
        var mobs = harness.session().mobs();
        assertFalse(mobs.wanted());
        quest(QUEST);
        assertTrue(mobs.wanted());
        quest("Riftstalker Bloodfiend III");
        assertFalse(mobs.wanted());
        quest("Voidgloom Seraph II");
        assertFalse(mobs.wanted());
        quest(QUEST);
        assertTrue(mobs.wanted());
        quest("");
        assertFalse(mobs.wanted());
    }

    @Test
    void bothSignalsRespectTypeAndTier() {
        settings.set(SlayerMinibosses.OTHERS, true);
        for (String boss : List.of("", "Riftstalker Bloodfiend III", "Voidgloom Seraph II")) {
            quest(boss);
            spawn(MINI);
            read(MINI, 3);
        }
        quest("Voidgloom Seraph III");
        read(MINI, 3);
        spawn(MINI);
        quest(QUEST);
        read("Revenant Champion", 4);
        spawn("Revenant Champion");
        assertTrue(boxes().isEmpty());
        assertTrue(harness.alerts().isEmpty());
        assertTrue(spawns.isEmpty());
        read(MINI, 4);
        var box = boxes().getFirst();
        assertEquals(0xFF55FFFF, box.argb());
        assertFalse(box.throughWalls());
        assertFalse(box.filled());
        assertEquals(0.8, box.box().max().x() - box.box().min().x(), 0.001);
        assertEquals(false, spawns.getFirst().get("own"));
        quest("Voidgloom Seraph III");
        assertTrue(boxes().isEmpty());
        assertTrue(values.get(SlayerMinibosses.NEAR).isEmpty());
        quest(QUEST);
        read(MINI, 4);
        assertEquals(2, spawns.size());
        quest("");
        assertTrue(boxes().isEmpty());
        assertTrue(values.get(SlayerMinibosses.NEAR).isEmpty());
        assertTrue(values.get(SlayerMinibosses.NEAREST).isEmpty());
        assertTrue(values.get(SlayerMinibosses.DISTANCE).isEmpty());
        assertTrue(values.get(SlayerMinibosses.OWN).isEmpty());
    }

    /** Recording 2026-12-17, Revenant Horror V in the Hub: the line has no "SLAYER" and says "An". */
    @Test
    void theLiveSpawnLineIsTheOwnMiniboss() {
        quest("Revenant Horror V");
        harness.accept(new Facts.Chat(GameText.of("MINIBOSS! An Atoned Champion spawned!"), false));
        assertEquals(List.of("title Atoned Champion"), harness.alerts().stream().filter(a -> !a.startsWith("sound")).toList());
        assertEquals(true, spawns.getFirst().get("own"));
        harness.accept(new Facts.Chat(GameText.of("SLAYER BOSS! The Atoned Horror spawned!"), false));
        assertEquals(1, spawns.size(), "the boss is no miniboss");
    }

    @Test
    void packmasterSoulQuestKnowsItsTwoMinibosses() {
        quest("Sven Packmaster III");
        spawn("Primal Soul");
        read("Primal Soul", 3);
        assertTrue(boxes().isEmpty());
        quest("Packmaster Soul V");
        for (String name : List.of("Follower Soul", "Primal Soul")) {
            spawn(name);
            read(name, name.length());
            assertEquals(1, boxes().size(), name);
            assertEquals(name, values.get(SlayerMinibosses.NEAREST).orElseThrow());
        }
        assertEquals(2, spawns.size());
    }

    @Test
    void lateChatClaimsOnlyNearestRecentBodyAndTimesDeathFromFirstRead() {
        quest(QUEST);
        read(MINI, 7, 3);
        assertTrue(boxes().isEmpty());
        assertTrue(harness.alerts().isEmpty());
        now = now.plusSeconds(3);
        spawn(MINI);
        assertEquals(1, boxes().size());
        assertEquals(3, boxes().getFirst().box().center().x(), 0.001);
        assertEquals(0xFF5599FF, boxes().getFirst().argb());
        assertEquals(true, values.get(SlayerMinibosses.OWN).orElseThrow());
        assertEquals(List.of(Map.of("name", MINI, "type", "voidgloom", "tier", 4L, "own", true)), spawns);
        read(MINI, 3, 7);
        assertEquals(List.of("title " + MINI, "sound PING"), harness.alerts());
        settings.set(SlayerMinibosses.OTHERS, true);
        read(MINI, 3, 7);
        assertEquals(2, boxes().size());
        // The harness observes title changes, so two identical titles yield one entry.
        assertEquals(List.of("title " + MINI, "sound PING", "sound PING"), harness.alerts());
        assertEquals(2, spawns.size());
        assertEquals(false, spawns.getLast().get("own"));
        now = now.plusMillis(2200);
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(3, Facts.SeenEntity.DEAD, null, 3, 64, 0, 0.6, 2.9))));
        assertEquals(List.of(Map.of("name", MINI, "type", "voidgloom", "own", true, "seconds_alive", 5L)), kills);
        assertEquals(0L, values.get(SlayerMinibosses.NEAR).orElseThrow());
        assertEquals(false, values.get(SlayerMinibosses.OWN).orElseThrow());
    }

    @Test
    void standaloneTagThenChatThenBodyProducesOneAlertAndOneOwnTrigger() {
        quest(QUEST);
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(101, Facts.SeenEntity.NAME_TAG, "[Lv420] " + MINI + " 1.2M❤",
                        4, 67, 0, 0.5, 1.975))));
        assertTrue(boxes().isEmpty());
        assertTrue(spawns.isEmpty());
        spawn(MINI);
        read(MINI, 4);
        assertEquals(1, boxes().size());
        assertEquals(List.of("title " + MINI, "sound PING"), harness.alerts());
        assertEquals(1, spawns.size());
        assertEquals(true, spawns.getFirst().get("own"));
    }

    /** Recording 2026-12-30: the tag stays for 16 ticks at 0 health, and 167 of 184 minibosses were announced twice. */
    @Test
    void theTagOfADeadMinibossIsNoNewOne() {
        quest("Revenant Horror V");
        spawn("Atoned Champion");
        read("Atoned Champion", 4);
        int before = harness.alerts().size();
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(104, Facts.SeenEntity.NAME_TAG, "[Lv271] Atoned Champion 0/1M❤",
                        4, 67, 0, 0.5, 1.975))));
        assertEquals(before, harness.alerts().size());
        assertEquals(1, spawns.size());
    }

    /** Live capture 2026-12-31: once the body is gone the tag shows its old health for up to 4 ticks more. */
    @Test
    void theTagKeepsItsOldHealthForAMoment() {
        quest("Revenant Horror V");
        spawn("Atoned Champion");
        read("Atoned Champion", 4);
        int before = harness.alerts().size();
        var tag = new Facts.SeenEntity(104, Facts.SeenEntity.NAME_TAG, "[Lv271] Atoned Champion 1M/1M❤",
                4, 67, 0, 0.5, 1.975);
        now = now.plusMillis(100);
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of(tag)));
        assertEquals(before, harness.alerts().size());
        assertEquals(1, spawns.size());
        now = now.plusSeconds(1);
        spawn("Atoned Champion");
        assertEquals(2, spawns.size(), "a new one is still announced");
    }

    @Test
    void chatAloneAlertsOnceAndLaterBodyDoesNotRepeatIt() {
        quest(QUEST);
        spawn(MINI);
        assertEquals(List.of("title " + MINI, "sound PING"), harness.alerts());
        assertEquals(1, spawns.size());
        assertTrue(boxes().isEmpty());
        now = now.plusSeconds(3);
        read(MINI, 5, 3);
        read(MINI, 5, 3);
        assertEquals(1, boxes().size());
        assertEquals(3L, values.get(SlayerMinibosses.DISTANCE).orElseThrow());
        assertEquals(1, spawns.size());
        assertEquals(2, harness.alerts().size());
    }

    @Test
    void excludesStaleMatchesInBothDirectionsAndClearsPendingOnQuestChange() {
        quest(QUEST);
        read(MINI, 3);
        now = now.plusMillis(3001);
        spawn(MINI);
        assertTrue(boxes().isEmpty());
        now = now.plusMillis(3001);
        read(MINI, 3, 6);
        assertTrue(boxes().isEmpty());
        spawn("Voidling Radical");
        quest("Voidgloom Seraph V");
        read("Voidling Radical", 9);
        assertTrue(boxes().isEmpty());
    }

    @Test
    void ownTakesPriorityAtCapButCountAndNearestUseAllInRange() {
        quest(QUEST);
        settings.set(SlayerMinibosses.OTHERS, true);
        spawn(MINI);
        read(MINI, 24);
        read(MINI, 24, 18, 16, 14, 12, 10, 8, 6, 4, 2, 26);
        assertEquals(8, boxes().size());
        assertEquals(24, boxes().getFirst().box().center().x(), 0.001);
        assertEquals(14, boxes().getLast().box().center().x(), 0.001);
        assertEquals(10, spawns.size());
        assertEquals(10L, values.get(SlayerMinibosses.NEAR).orElseThrow());
        assertEquals(2L, values.get(SlayerMinibosses.DISTANCE).orElseThrow());
        assertEquals(MINI, values.get(SlayerMinibosses.NEAREST).orElseThrow());
    }

    @Test
    void independentSettingsLeaveValuesAndRulesActive() {
        quest(QUEST);
        settings.set(SlayerMinibosses.OTHERS, true);
        settings.set(SlayerMinibosses.RANGE, 5L);
        settings.set(SlayerMinibosses.BOX, false);
        settings.set(SlayerMinibosses.TITLE, false);
        read(MINI, 5, 6);
        assertEquals(List.of("sound PING"), harness.alerts());
        assertTrue(boxes().isEmpty());
        assertEquals(1L, values.get(SlayerMinibosses.NEAR).orElseThrow());
        settings.set(SlayerMinibosses.SOUND, false);
        settings.set(SlayerMinibosses.TITLE, true);
        read(MINI, 4, 5, 6);
        assertEquals(List.of("sound PING", "title " + MINI), harness.alerts());
        assertEquals(2, spawns.size());
    }

    @Test
    void lineLeadsToYourMinibossWhenAsked() {
        var view = new OpenView();
        harness.services().setVisibleBlocks(view);
        settings.set(SlayerMinibosses.LINE, true);
        quest(QUEST);
        spawn(MINI);
        read(MINI, 3);
        assertEquals(1, harness.services().worldShapes().shapes().stream()
                .filter(Shape.Lead.class::isInstance).count());
        view.wall = true;
        read(MINI, 3);
        assertEquals(0, harness.services().worldShapes().shapes().stream()
                .filter(Shape.Lead.class::isInstance).count(), "not to one behind a wall");
        settings.set(SlayerMinibosses.LINE, false);
        read(MINI, 3);
        assertEquals(1, boxes().size());
    }
}
