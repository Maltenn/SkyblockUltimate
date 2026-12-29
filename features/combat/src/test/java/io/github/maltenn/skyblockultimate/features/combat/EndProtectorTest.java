package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.EndProtector.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EndProtectorTest {
    private static final String PROFILE = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private final Set<String> watched = new HashSet<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                watched.addAll(ids);
                return watched::clear;
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("combat_3");
        chat(PROFILE);
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void tab(String line) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"), GameText.of(line))));
    }

    private void head() {
        game.kernel().events().post(new BlockChanged("minecraft:air", "minecraft:player_head",
                new Vec3(-639, 8, -328), 0));
    }

    private void summary() {
        chat("1st Damager - [VIP] Jarre07 - 9,659,033");
        chat("Your Damage: 88,966 (Position #5)");
        chat("Zealots Contributed: 27/100");
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("protector." + suffix), events::add);
        return events;
    }

    private int markers() { return game.services().waypoints().on("combat_3").size(); }

    @Test
    void areaBossesSayItWhenThisLineDoesNot() {
        var lines = Lines.of(game);
        settings.set(EndProtector.RISE_ALERT, false);
        tab("Protector: Stage: 3");
        head();
        chat(ProtectorPatterns.RISING.examples().getFirst());
        now = now.plusSeconds(5);
        tab("Protector: Imminent");
        game.ticks(20);
        assertEquals(1, lines.stream().filter(s -> s.startsWith("End Stone Protector soon")).count(), lines::toString);
    }

    @Test
    void fromLateJoinThroughResult() {
        var lines = Lines.of(game);
        var stages = listen("stage");
        var rising = listen("rising");
        var spawned = listen("spawned");
        var down = listen("down");
        tab("Protector: Stage: 3");
        assertEquals(3L, values.get(STAGE).orElseThrow());
        assertEquals(Element.EMPTY, content(values));
        head();
        head();
        assertEquals(4L, values.get(STAGE).orElseThrow());
        assertEquals("North-east", values.get(LOCATION).orElseThrow());
        assertEquals(2, stages.size());
        assertEquals("head", stages.getLast().get("source"));
        chat(ProtectorPatterns.RISING.examples().getFirst());
        chat(ProtectorPatterns.RISING.examples().getFirst());
        assertEquals(1, rising.size());
        assertEquals(-639L, rising.getFirst().get("x"));
        assertEquals(1, markers());
        assertEquals(1, game.alerts().stream().filter(s -> s.contains("End Stone Protector rising · North-east")).count());
        tab("Protector: Imminent");
        game.ticks(20);
        assertTrue(lines.stream().noneMatch(s -> s.startsWith("End Stone Protector soon")), lines::toString);
        assertNotEquals(Element.EMPTY, content(values));
        chat("BEWARE - An End Stone Protector has risen!");
        assertEquals(1, spawned.size());
        assertEquals(1, markers());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Protector HP: 4,600,000 ❤"), GameText.of("Your Damage: 439,753.6"))));
        assertEquals(4600000L, values.get(HP).orElseThrow());
        assertEquals(439753.6, values.get(DAMAGE).orElseThrow());
        assertTrue(content(values).toString().contains("Zealot kills"));
        assertFalse(content(values).toString().contains("HP"), "the scoreboard has its health");
        now = now.plusSeconds(9);
        chat("ENDSTONE PROTECTOR DOWN!");
        assertEquals(0, markers());
        summary();
        summary();
        assertEquals(1, down.size());
        assertEquals(5L, down.getFirst().get("place"));
        assertEquals(9L, down.getFirst().get("seconds_alive"));
        assertEquals(ProtectorWeight.of(5, 88966, 9659033, 27), down.getFirst().get("weight"));
        assertEquals(1L, values.get(FIGHTS_TOTAL).orElseThrow());
        assertEquals(1, game.alerts().stream().filter(s -> s.contains("End Stone Protector · #5 · 88,966 damage (0.9% of #1)")).count());
        now = now.plusSeconds(15);
        game.ticks(21);
        assertEquals("resting", values.get(PHASE).orElseThrow());
        assertTrue(values.get(LOCATION).isEmpty());
        assertNotEquals(Element.EMPTY, content(values));
        now = now.plusSeconds(45);
        game.ticks(21);
        assertEquals(Element.EMPTY, content(values));
        assertEquals(137L, values.get(LAST_WEIGHT).orElseThrow());
    }

    @Test
    void scopeAndExpiry() {
        summary();
        assertEquals(0L, values.get(FIGHTS_TOTAL).orElseThrow());
        chat("ENDSTONE PROTECTOR DOWN!");
        chat("Zealots Contributed: 27/100");
        now = now.plusSeconds(16);
        summary();
        assertEquals(0L, values.get(FIGHTS_TOTAL).orElseThrow());
        location("combat_1");
        assertTrue(watched.isEmpty());
        head();
        chat("ENDSTONE PROTECTOR DOWN!");
        summary();
        assertTrue(values.get(STAGE).isEmpty());
        assertTrue(values.get(FIGHTS_TOTAL).isEmpty());
        location("combat_3");
        assertEquals(0L, values.get(FIGHTS_TOTAL).orElseThrow());
    }

    @Test
    void switchesAndProfileIsolation() {
        assertEquals(ProtectorSpots.HEADS, watched);
        head();
        settings.set(SHOW_LOCATION, false);
        assertTrue(watched.isEmpty());
        assertTrue(game.session().mobs().wideReach().isEmpty());
        head();
        assertTrue(values.get(LOCATION).isEmpty());
        settings.set(RISE_ALERT, false);
        settings.set(WAYPOINT, false);
        settings.set(RESULT, false);
        settings.set(SHOW_LOCATION, true);
        head();
        chat(ProtectorPatterns.RISING.examples().getFirst());
        assertEquals(0, markers());
        settings.set(WAYPOINT, true);
        assertEquals(1, markers());
        settings.set(WAYPOINT, false);
        assertEquals(0, markers());
        chat("BEWARE - An Endstone Protector has risen!");
        summary();
        chat("ENDSTONE PROTECTOR DOWN!");
        assertEquals(1L, values.get(FIGHTS_TOTAL).orElseThrow());
        assertTrue(game.alerts().stream().noneMatch(s -> s.contains("Protector")));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        assertEquals(0L, values.get(FIGHTS_TOTAL).orElseThrow());
        assertTrue(values.get(LAST_PLACE).isEmpty());
        chat(PROFILE);
        assertEquals(1L, values.get(FIGHTS_TOTAL).orElseThrow());
    }

    @Test
    void nearbyScanDistanceAndKills() {
        game.session().mobs().blocksAvailable(true);
        game.accept(new Facts.Entities("Me", -642, 9, -332, List.of(
                new SeenEntity(0, SeenEntity.BLOCK, "minecraft:player_wall_head", -639, 7, -328, 1, 1))));
        game.ticks(21);
        assertEquals(3L, values.get(STAGE).orElseThrow());
        assertEquals(5L, values.get(DISTANCE).orElseThrow());
        chat("You feel a tremor from beneath the earth!");
        game.ticks(21);
        assertEquals(4L, values.get(STAGE).orElseThrow());
        game.kernel().events().post(new KillCredited(
                new MobDied(7, "Zealot", OptionalLong.empty(), List.of(), true), KillCredited.Proof.HIT));
        assertEquals(1L, values.get(ZEALOTS).orElseThrow());
        chat("ENDSTONE PROTECTOR DOWN!");
        assertEquals(0L, values.get(ZEALOTS).orElseThrow());
    }

    @Test
    void bodyStartsFightAndBacksUpSidebar() {
        var spawned = listen("spawned");
        game.accept(new Facts.Entities("Me", -678, 9, -332, List.of(
                new SeenEntity(3, SeenEntity.NAME_TAG, "﴾ [Lv100] Endstone Protector 4.6M/5M\uE010 ﴿",
                        -677, 10, -332, 0.5, 1.975))));
        game.ticks(21);
        assertEquals("North", values.get(LOCATION).orElseThrow());
        assertEquals(4600000L, values.get(HP).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Protector HP: 4,000,000"))));
        game.ticks(21);
        assertEquals(4000000L, values.get(HP).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        assertEquals(4600000L, values.get(HP).orElseThrow());
        assertEquals(1, spawned.size());
    }

    /** Live the stage stands under the Area line (recording 2026-12-17). */
    @Test
    void stageUnderTheArea() {
        var lines = List.of(GameText.of("Info"), GameText.of("Area: The End"), GameText.of(" Protector: Disturbed"));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines));
        assertEquals(3L, values.get(STAGE).orElseThrow());
    }

    @Test
    void countsZealotsWithTheirCardOff() {
        settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("combat.zealots.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(game.session().mobs().wanted());
        for (String name : List.of("Zealot", "Zealot Bruiser", "Enderman")) {
            game.kernel().events().post(new KillCredited(
                    new MobDied(7, name, OptionalLong.empty(), List.of(), true), KillCredited.Proof.HIT));
        }
        assertEquals(2L, values.get(ZEALOTS).orElseThrow());
        assertTrue(values.get(Zealots.KILLS).isEmpty());
        assertEquals(0, game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("zealots")).total("kills"));
    }
}
