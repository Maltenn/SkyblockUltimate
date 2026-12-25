package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.CommissionTargetsTest.mob;
import static io.github.maltenn.skyblockultimate.features.mining.Goblins.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GoblinsTest {
    private static final ValueKey<String> LINE_SHOWN = ValueKey.of("sbu.alert.line", String.class);
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                        m.features().stream().filter(f -> List.of("mining.goblins", "mining.events")
                                .contains(f.id().value())).toList())).toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 70, 0)); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island(MiningTab.DWARVEN_MINES);
        game.kernel().settings().set(SUMMARY, true);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String island) {
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, island, null));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void sidebar(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    private void tab(String duration) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("               Info"),
                GameText.of("Mining Event: Goblin Raid"), GameText.of(duration))));
    }

    private void read(Mob... mobs) {
        game.kernel().events().post(new MobsUpdated(List.of(mobs), "self"));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private List<Map<String, Object>> listen(String name) {
        List<Map<String, Object>> seen = new ArrayList<>();
        game.services().triggers().listen(Id.of("mining." + name), seen::add);
        return seen;
    }

    @Test
    void raidLifecycleAndOnceOnlyAlerts() {
        var states = listen("raid");
        var goals = listen("raid_goal");
        var endings = listen("raid_ending");
        chat("GOBLIN RAID STARTED!");
        assertTrue(game.session().mobs().wanted());
        sidebar("Event: GOBLIN RAID", "Zone: Goblin Burrows", "Remaining: 1,240 goblins", "Your kills: 17 ☠ (+1)");
        assertTrue(values.get(RAID_SHOW).orElseThrow());
        assertTrue(values.get(RAID_IN_ZONE).isEmpty());
        sidebar("⏣ Royal Mines", "Kill goblins!");
        assertFalse(values.get(RAID_IN_ZONE).orElseThrow());
        sidebar("⏣ GOBLIN BURROWS", "Kill goblins!");
        assertTrue(values.get(RAID_IN_ZONE).orElseThrow());
        assertEquals(1240L, values.get(RAID_REMAINING).orElseThrow());
        tab("Ends in: 30s");
        assertEquals(30L, values.get(RAID_LEFT_SECONDS).orElseThrow());
        assertEquals(8L, values.get(RAID_GOAL_LEFT).orElseThrow());
        tab(" Ends in: 29s");
        assertEquals(29L, values.get(RAID_LEFT_SECONDS).orElseThrow());
        now = now.plusSeconds(60);
        sidebar("Kill goblins!", "Your kills: 25 ☠", "Remaining: 620 goblins");
        assertEquals(0.5, values.get(RAID_PROGRESS).orElseThrow());
        sidebar("Kill goblins!", "Your kills: 26 ☠");
        chat("   GOBLIN RAID ENDED!");
        chat("GOBLIN RAID ENDED!");
        assertEquals(List.of("title Raid ends in 30s · 8 kills to bonus", "sound WARNING",
                "title Raid bonus reached · 25 kills", "sound BELL",
                "chat [SBU] Goblin Raid over · 26 kills · 26/min · bonus ✓"), game.alerts());
        assertEquals(2, states.size());
        assertEquals(1, goals.size());
        assertEquals(1, endings.size());
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(RAID_ACTIVE).isEmpty());
        assertTrue(values.get(RAID_KILLS).isEmpty());
        assertTrue(values.get(RAID_LEFT_SECONDS).isEmpty());
        assertEquals(1L, values.get(RAIDS_SESSION).orElseThrow());
        assertEquals(26L, values.get(RAID_LAST_KILLS).orElseThrow());
    }

    @Test
    void repeatedTagRespectsRemoteDisableAndRestore() {
        chat("GOBLIN RAID STARTED!");
        var body = mob(200, "Superprotectron", false, false, true);
        read(body);
        assertFalse(shapes().isEmpty());
        try {
            TextPattern.applyRemote(Map.of(), GoblinPatterns.SUPERPROTECTRON.key()::equals);
            read(body);
            assertTrue(shapes().isEmpty());
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
        read(body);
        assertFalse(shapes().isEmpty());
    }

    @Test
    void repeatedRaidNameUsesCurrentBodyAndHighlightSetting() {
        chat("GOBLIN RAID STARTED!");
        read(mob(200, "Superprotectron", false, false, true));
        var before = shapes().getFirst();
        read(mob(201, "Superprotectron", false, false, true));
        assertNotEquals(before, shapes().getFirst());
        game.kernel().settings().set(SUPERPROTECTRON, false);
        assertTrue(shapes().isEmpty());
        game.kernel().settings().set(SUPERPROTECTRON, true);
        read(mob(201, "Superprotectron", false, false, true));
        assertEquals(1L, values.get(RAID_SUPERPROTECTRONS).orElseThrow());
        island(MiningTab.CRYSTAL_HOLLOWS);
        read(mob(201, "Superprotectron", false, false, true));
        assertTrue(shapes().isEmpty());
    }

    @Test
    void midRaidCapsAndCleanup() {
        tab("Ends in: 3m");
        sidebar("Zone: Goblin Burrows");
        assertEquals("Goblin Raid · Goblin Burrows · 3m left", values.get(LINE_SHOWN).orElseThrow());
        assertEquals(List.of(), game.alerts());
        read(IntStream.rangeClosed(1, 23).mapToObj(i -> mob(i, "Superprotectron", false, false, true))
                .toArray(Mob[]::new));
        assertEquals(23L, values.get(RAID_SUPERPROTECTRONS).orElseThrow());
        assertEquals(20, shapes().stream().filter(s -> s instanceof Shape.Outline o && !o.throughWalls()).count());
        assertEquals(5, shapes().stream().filter(s -> s instanceof Shape.Label l && !l.throughWalls()
                && l.text().equals("Superprotectron · 10 kills")).count());
        chat("GOBLIN RAID ENDED!");
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void personalSpawnKeepsOneAlertAndReleasesOnDeath() {
        var picks = listen("goblin_own");
        var gone = listen("goblin_own_gone");
        chat("A Golden Goblin has spawned!");
        assertTrue(game.session().mobs().wanted());
        read(mob(4, "Golden Goblin", false, false, true));
        assertEquals(List.of("title Golden Goblin", "sound MOB"), game.alerts());
        assertEquals(1, picks.size());
        assertEquals(4L, values.get(GOBLIN_OWN_DISTANCE).orElseThrow());
        now = now.plusSeconds(6);
        game.ticks(20);
        assertEquals(24L, values.get(GOBLIN_OWN_SECONDS).orElseThrow());
        assertEquals(2, shapes().size());
        assertTrue(shapes().getFirst() instanceof Shape.Outline o && o.argb() == 0xFF4CAF50 && !o.throughWalls());
        assertTrue(shapes().getLast() instanceof Shape.Label l && l.text().equals("Golden Goblin · 24s"));
        game.kernel().settings().set(LINE, true);
        assertTrue(shapes().getLast() instanceof Shape.Line line && !line.throughWalls());
        read();
        read();
        assertEquals("killed", gone.getFirst().get("reason"));
        assertTrue(values.get(GOBLIN_OWN).isEmpty());
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void hollowsOnlyTracksPersonalSpawns() {
        sidebar("Event: GOBLIN RAID", "Your kills: 4 ☠");
        island(MiningTab.CRYSTAL_HOLLOWS);
        chat("GOBLIN RAID STARTED!");
        sidebar("Kill goblins!", "Zone: Goblin Burrows");
        tab("Ends in: 5m");
        assertTrue(values.get(RAID_ACTIVE).isEmpty());
        assertTrue(game.alerts().isEmpty());
        chat("A Diamond Goblin has spawned!");
        read(mob(3, "Diamond Goblin", false, false, true));
        assertTrue(shapes().getFirst() instanceof Shape.Outline o && o.argb() == 0xFF4DD0E1);
        island(MiningTab.MINESHAFT);
        assertTrue(values.get(GOBLIN_OWN).isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void serverChangeStartsFreshAndTimeoutReleases() {
        sidebar("12/18/26 m12A", "Event: GOBLIN RAID", "Zone: Goblin Burrows", "Your kills: 12 ☠");
        sidebar("12/18/26 m15B", "Event: GOBLIN RAID", "Zone: Royal Mines");
        assertTrue(values.get(RAID_KILLS).isEmpty());
        assertEquals(List.of(), game.alerts());
        assertEquals("Goblin Raid · Royal Mines", values.get(LINE_SHOWN).orElseThrow());
        now = now.plusSeconds(30);
        game.ticks(20);
        assertTrue(values.get(RAID_ACTIVE).isEmpty());
        assertFalse(game.session().mobs().wanted());
        chat("A Golden Goblin has spawned!");
        now = now.plusSeconds(10);
        game.ticks(20);
        assertTrue(values.get(GOBLIN_OWN).isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void countdownExpiresWhileRaidStillNeedsMobs() {
        var gone = listen("goblin_own_gone");
        chat("A Golden Goblin has spawned!");
        read(mob(8, "Golden Goblin", false, false, true));
        now = now.plusSeconds(29);
        chat("GOBLIN RAID STARTED!");
        now = now.plusSeconds(1);
        game.ticks(20);
        assertEquals("despawned", gone.getFirst().get("reason"));
        assertTrue(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        chat("GOBLIN RAID ENDED!");
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void independentSwitches() {
        for (var toggle : List.of(ALERTS, SUMMARY, HUD, SUPERPROTECTRON, OWN_GOBLIN)) {
            game.kernel().settings().set(toggle, false);
        }
        sidebar("Event: GOBLIN RAID", "Zone: Goblin Burrows", "Your kills: 30 ☠");
        assertFalse(values.get(RAID_SHOW).orElseThrow());
        assertFalse(game.session().mobs().wanted());
        chat("GOBLIN RAID ENDED!");
        assertTrue(game.alerts().isEmpty());
        chat("A Golden Goblin has spawned!");
        assertFalse(game.session().mobs().wanted());
        assertEquals(List.of("title Golden Goblin", "sound MOB"), game.alerts());
    }

    @Test void oneKillIsNotKills() {
        chat("GOBLIN RAID STARTED!");
        sidebar("Event: GOBLIN RAID", "Zone: Goblin Burrows", "Remaining: 1,240 goblins", "Your kills: 24 ☠ (+1)");
        tab("Ends in: 30s");
        assertTrue(game.alerts().contains("title Raid ends in 30s · 1 kill to bonus"), game.alerts().toString());
    }
}
