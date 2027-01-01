package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DoingNowTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private Instant now = Instant.parse("2026-12-30T12:00:00Z");
    private ReplayHarness game;
    private Doing doing;
    private boolean line;
    private int opened;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 70, 0)); }
            @Override public Optional<Vec3> bobber() { return line ? Optional.of(new Vec3(5, 70, 5)) : Optional.empty(); }
        });
        game.services().installActivityMenu(() -> {
            opened++;
            return true;
        });
        doing = game.kernel().services().get(Doing.class);
        go("foraging_1");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void go(String mode) { game.warp("mini" + mode, mode, "Apple", APPLE); }

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
    }

    private void xp(String skill) { game.kernel().events().post(new SkillXpGained(skill, 50, OptionalDouble.empty(), OptionalDouble.empty(), OptionalDouble.empty())); }

    private void log() { game.kernel().events().post(new BlockMined("minecraft:spruce_log", new Vec3(1, 70, 1), now.toEpochMilli())); }

    private Optional<DoingNow.Card> card() { return game.session().values().get(DoingNow.CARD); }

    private void is(Activity activity) { assertEquals(Optional.ofNullable(activity), doing.now()); }

    @Test void standingInAnAreaSaysNothing() {
        seconds(60);
        is(null);
        go("mining_3");
        seconds(60);
        is(null);
    }

    @Test void aFewLogsAreTreesWithATinyProfit() {
        log();
        is(null);
        for (int i = 0; i < 4; i++) {
            log();
            seconds(2);
        }
        is(Activity.TREES);
        assertTrue(card().isEmpty());
        var wood = game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_wood"));
        wood.add("coins", 100_000);
        for (int i = 0; i < 12; i++) {
            log();
            seconds(10);
        }
        var shown = card().orElseThrow();
        assertEquals(Activity.TREES, shown.activity());
        assertEquals(100_000, shown.coins());
        assertEquals(100_000 * 60 / shown.minutes(), shown.hourly());
        // The sum goes on after a warp on the same island.
        go("foraging_1");
        seconds(1);
        assertEquals(100_000, card().orElseThrow().coins());
        game.kernel().settings().set(DoingNow.PROFIT, false);
        assertTrue(card().isEmpty());
    }

    @Test void costsAheadOfTheCatchDoNotStartTheHourAnew() {
        var source = Earnings.SOURCES.stream().filter(s -> s.name().equals("Fishing")).findFirst().orElseThrow();
        var fishing = game.kernel().services().get(Trackers.class).tracker(Id.of(source.tracker()));
        go("hub");
        doing.pick(Optional.of(Activity.FISHING));
        fishing.add(source.costs(), 5_000);
        seconds(600);
        assertTrue(card().isEmpty());
        fishing.add(source.counter(), 25_000);
        seconds(1);
        assertEquals(new DoingNow.Card(Activity.FISHING, 20_000, 10), card().orElseThrow());
        fishing.resetSession();
        assertTrue(card().isEmpty());
        fishing.add(source.counter(), 3_000);
        seconds(120);
        assertEquals(new DoingNow.Card(Activity.FISHING, 3_000, 2), card().orElseThrow());
    }

    /** Live capture 2026-12-31: one drop of 4.7M in the first minute read "281.4M/h". */
    @Test void oneDropAtTheStartMakesNoHourlyRate() {
        assertTrue(new DoingNow.Card(Activity.COMBAT, 4_690_000, 1).draw(false).toString().contains("+4.7M"));
        assertTrue(new DoingNow.Card(Activity.COMBAT, 4_690_000, 10).draw(false).toString().contains("28.1M/h"));
    }

    /** Live capture 2026-12-31: standing still, the card came back for 10 seconds every minute. */
    @Test void aMinuteAloneDoesNotWakeTheCard() {
        var values = game.kernel().services().get(Values.class);
        go("hub");
        doing.pick(Optional.of(Activity.DIANA));
        game.kernel().services().get(Trackers.class).tracker(Id.of("diana_loot")).add("value", 30_000);
        seconds(70);
        var woken = new java.util.concurrent.atomic.AtomicInteger();
        values.observe(DoingNow.EARNED, ignored -> woken.incrementAndGet());
        long before = card().orElseThrow().minutes();
        seconds(180);
        assertEquals(before + 3, card().orElseThrow().minutes());
        assertEquals(0, woken.get());
    }

    @Test void oreBetweenTwoCommissionsKeepsTheSum() {
        go("mining_3");
        var gems = Earnings.SOURCES.stream().filter(s -> s.name().equals("Gemstones")).findFirst().orElseThrow();
        doing.pick(Optional.of(Activity.COMMISSIONS));
        game.kernel().services().get(Trackers.class).tracker(Id.of(gems.tracker())).add(gems.counter(), 60_000);
        seconds(300);
        doing.pick(Optional.of(Activity.MINING));
        seconds(1);
        assertEquals(new DoingNow.Card(Activity.MINING, 60_000, 5), card().orElseThrow());
    }

    @Test void theOwnIslandIsBuilding() {
        go("dynamic");
        for (int i = 0; i < 20; i++) {
            log();
            xp("Foraging");
            seconds(1);
        }
        is(null);
    }

    @Test void aLineInTheWaterIsFishing() {
        go("hub");
        line = true;
        seconds(15);
        is(Activity.FISHING);
    }

    @Test void pestsAreFarming() {
        go("garden");
        for (int i = 0; i < 5; i++) {
            xp("Combat");
            seconds(1);
        }
        is(Activity.FARMING);
    }

    @Test void aDungeonIsADungeon() {
        go("dungeon");
        seconds(2);
        is(Activity.DUNGEONS);
        go("dungeon_hub");
        seconds(2);
        is(null);
    }

    @Test void theKeyAndTheCommandOpenTheMenu() {
        game.kernel().events().post(new FeatureKeyPressed(Id.of("everyday.activity")));
        assertEquals(1, opened);
        game.services().modCommands().run("doing");
        assertEquals(2, opened);
    }

    @Test void aPickInWordsAndTheWayThere() {
        assertTrue(game.services().modCommands().run("doing hives").done());
        is(Activity.HIVES);
        assertEquals(Optional.of(Activity.HIVES), doing.picked());
        assertTrue(game.services().modCommands().run("doing auto").done());
        is(null);
        assertFalse(game.services().modCommands().run("doing dancing").done());
        assertTrue(game.services().modCommands().run("doing commissions").done());
        go("mining_3");
        is(Activity.COMMISSIONS);
    }

    @Test void offTheOldWayIsBack() {
        assertFalse(doing.begun(Activity.HIVES));
        game.kernel().settings().set(DoingNow.REST, false);
        assertTrue(doing.begun(Activity.HIVES));
        game.kernel().settings().set(DoingNow.REST, true);
        game.kernel().settings().set(DoingNow.DETECT, false);
        for (int i = 0; i < 9; i++) log();
        is(null);
    }
}
