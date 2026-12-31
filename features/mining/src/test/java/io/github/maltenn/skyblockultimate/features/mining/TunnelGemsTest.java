package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.TunnelGems.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPersistence;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TunnelGemsTest {
    private static final String BLACK = "minecraft:black_stained_glass";
    private static final String RED = "minecraft:red_stained_glass_pane";
    private static final String MINES = MiningTab.DWARVEN_MINES;
    private static final String AREA = "Glacite Tunnels";
    @TempDir Path folder;
    private ReplayHarness game;
    private SettingsPersistence disk;
    private Settings settings;
    private Values values;
    private Vec3 feet = pos(0);
    private TargetBlock target;
    private int learned, arrived, reads;
    private long now;
    private Look look = new Look(0, 0);

    @BeforeEach
    void start() {
        // Keep commission completion and daily king alerts out of the silent-feature check.
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of("mining.tunnel_gems")))
                .findFirst().orElseThrow();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(feature)));
        // Everything the marks can say. The defaults are in SettingsWordsTest.
        game.kernel().settings().set(TunnelGems.MARK, "name");
        settings = game.kernel().settings();
        settings.set(TunnelGems.SHOW, "all");
        disk = new SettingsPersistence(game.kernel().settings(), folder.resolve("settings.json"),
                Runnable::run, message -> fail(message));
        disk.load();
        values = game.session().values();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
            @Override public Optional<Look> look() { return Optional.ofNullable(look); }
            @Override public boolean targetAvailable() { return target != null; }
            @Override public Optional<TargetBlock> target() { reads++; return Optional.ofNullable(target); }
        });
        game.services().triggers().listen(Id.of("mining.tunnel_gem_learned"), data -> learned++);
        game.services().triggers().listen(Id.of("mining.tunnel_gem_arrived"), data -> arrived++);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enter("mini12B", MINES, AREA);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    private void enter(String server, String island, String area) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server.replace("mini", "m")), GameText.of("⏣ " + area))));
    }

    private void commission(String job) {
        var lines = List.of("               Info", "Area: Dwarven Mines", "Commissions:", " " + job);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private static Vec3 pos(int x) { return new Vec3(x, 100, 0); }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private VeinCard card() { return values.get(CARD).orElseThrow(); }
    private String first() { return values.get(NEXT).orElseThrow(); }

    private void mine(String block, int x) {
        game.kernel().events().post(new BlockBroken(block, pos(x), now));
    }

    private void aim() {
        for (int x = 1; x <= 3; x++) {
            target = new TargetBlock(BLACK, pos(x));
            game.ticks(4);
        }
        game.ticks(10);
    }

    @Test
    void aimDepthAndArrivalHysteresis() {
        aim();
        aim();
        assertEquals(11, reads);
        assertEquals(1, learned);
        assertEquals(1, arrived);
        assertEquals("Onyx", first());
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        for (boolean walls : List.of(false, true, false)) {
            settings.set(MARK, walls ? "both" : "name");
            assertEquals(2, shapes().size());
            assertEquals(walls, assertInstanceOf(Shape.Outline.class, shapes().getFirst()).throughWalls());
            assertEquals(walls, assertInstanceOf(Shape.Label.class, shapes().getLast()).throughWalls());
        }
        feet = pos(10);
        game.ticks(10);
        feet = pos(0);
        game.ticks(10);
        assertEquals(1, arrived);
        feet = pos(20);
        game.ticks(10);
        feet = pos(0);
        game.ticks(10);
        assertEquals(2, arrived);
    }

    @Test
    void aGemToFarmNeedsNoFirstOreButOtherVeinsDo() {
        aim();
        aim();
        assertFalse(shapes().isEmpty());
        var doing = game.kernel().services().get(Doing.class);
        doing.follow();
        game.ticks(10);
        assertTrue(shapes().isEmpty());
        settings.set(TunnelGems.GEM, "onyx");
        assertFalse(shapes().isEmpty());
        settings.set(TunnelGems.GEM, "none");
        assertTrue(shapes().isEmpty());
        doing.did(Activity.MINING, Doing.LIKELY);
        assertFalse(shapes().isEmpty());
    }

    @Test
    void outsideAndUnavailable() {
        for (String island : List.of(MINES, MiningTab.MINESHAFT, MiningTab.CRYSTAL_HOLLOWS)) {
            enter("mini13A", island, island.equals(MINES) ? "Royal Mines" : AREA);
            aim();
            mine(BLACK, 2);
            assertTrue(values.get(KNOWN).isEmpty());
            assertTrue(shapes().isEmpty());
        }
        enter("mini14A", MINES, "Great Glacite Lake");
        target = null;
        assertEquals(0, learned);
        mine(BLACK, 2);
        game.ticks(10);
        assertEquals("Onyx", first());
        enter("mini14A", MINES, "Royal Mines");
        assertTrue(shapes().isEmpty());
        for (var key : List.of(CARD, KNOWN, NEXT, DISTANCE, WANTED, MISSING)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void openCollectorAndUnknown() {
        mine(RED, 2);
        game.ticks(10);
        settings.set(SHOW, "commission");
        assertTrue(shapes().isEmpty());
        for (String ore : List.of("Glacite", "Umber", "Tungsten")) {
            commission(ore + " Collector: 40%");
            assertEquals("", values.get(WANTED).orElseThrow());
        }
        commission("Onyx Gemstone Collector: 40%");
        assertEquals("", values.get(MISSING).orElseThrow());
        assertEquals(new VeinCard.Row("Onyx", "310 m ↑ · not seen yet", Tone.ACCENT), card().rows().getFirst());
        assertTrue(shapes().isEmpty(), "out of range");
        mine(BLACK, 25);
        game.ticks(10);
        assertEquals("", values.get(MISSING).orElseThrow());
        assertEquals("Onyx", first());
        settings.set(SHOW, "all");
        assertEquals("Onyx", first());
        commission("Onyx Gemstone Collector: DONE");
        assertEquals("Ruby", first());
        assertEquals("", values.get(WANTED).orElseThrow());
    }

    @Test
    void noPositionAndDayOneGuidance() {
        feet = null;
        aim();
        mine(BLACK, 1);
        assertEquals(0, reads);
        assertEquals(0, learned);
        feet = pos(0);
        target = null;
        commission("Onyx Gemstone Collector: 40%");
        assertEquals(0, card().known());
        assertTrue(card().rows().getFirst().detail().endsWith("↑ · not seen yet"));
        assertTrue(shapes().isEmpty());
        mine(BLACK, 25);
        game.ticks(10);
        assertTrue(card().rows().getFirst().detail().endsWith("←"));
        look = new Look(-90, 0);
        game.ticks(10);
        assertTrue(card().rows().getFirst().detail().endsWith("↑"));
        settings.set(RANGE, 16L);
        assertTrue(shapes().isEmpty());
        assertEquals("", values.get(MISSING).orElseThrow());
    }

    private static final Vec3 ONYX_PLACE = new Vec3(5.5, 128, 308.5);

    private void mineAt(Vec3 block) {
        for (int i = 0; i < 5; i++) {
            game.kernel().events().post(new BlockBroken(BLACK, block.add(0, i, 0), now));
        }
    }

    private void go(Vec3 to) {
        feet = to;
        game.ticks(10);
    }

    @Test
    void anEmptyListStaysQuietWithoutACommission() {
        settings.set(SHOW, "commission");
        go(ONYX_PLACE.add(20, 0, 0));
        assertTrue(shapes().isEmpty());
        for (var key : List.of(CARD, NEXT, DISTANCE)) assertTrue(values.get(key).isEmpty(), key.id().value());
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        enter("mini12B", MINES, "Royal Mines");
        commission("Onyx Gemstone Collector: 40%");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(CARD).isEmpty(), "the Dwarven Mines proper");
    }

    @Test
    void aCommissionKnowsAPlaceOnTheFirstVisit() {
        settings.set(SHOW, "commission");
        feet = ONYX_PLACE.add(20, 0, 0);
        commission("Onyx Gemstone Collector: 40%");
        assertEquals("Onyx", first());
        assertEquals(20L, values.get(DISTANCE).orElseThrow());
        assertEquals("20 m → · not seen yet", card().rows().getFirst().detail());
        assertEquals(1, card().rows().size());
        assertEquals(0, card().known());
        assertEquals(2, shapes().size());
        assertInstanceOf(Shape.Round.class, shapes().getFirst());
        assertEquals("Onyx spot", assertInstanceOf(Shape.Label.class, shapes().getLast()).text());
        // The player's own vein takes its place, and only that is saved.
        go(ONYX_PLACE.add(3, 0, 0));
        mineAt(ONYX_PLACE.add(-4, 0, 0));
        game.ticks(10);
        assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertEquals(2, shapes().size());
        assertEquals(1, card().known());
        enter("mini12B", MiningTab.CRYSTAL_HOLLOWS, "Jungle");
        assertEquals(1, settings.get(LEARNED).split(";").length);
        assertTrue(settings.get(LEARNED).startsWith("onyx|1|128|308|1|132|308|"), settings.get(LEARNED));
    }

    @Test
    void aChosenGemLeadsFromVeinToVein() {
        settings.set(SHOW, "commission");
        go(ONYX_PLACE.add(20, 0, 0));
        settings.set(GEM, "onyx");
        assertEquals("Onyx", values.get(WANTED).orElseThrow());
        assertEquals(20L, values.get(DISTANCE).orElseThrow());
        go(ONYX_PLACE);
        mineAt(ONYX_PLACE.add(-4, 0, 0));
        go(ONYX_PLACE.add(10, 0, 0));
        // 125 blocks to the next one, beyond the range for marks.
        long next = values.get(DISTANCE).orElseThrow();
        assertTrue(next > 100, "" + next);
        assertEquals(2, shapes().stream().filter(s -> !(s instanceof Shape.Outline)).count() - 1, "disc and label");
        now = 200_000;
        game.ticks(10);
        assertEquals(next, values.get(DISTANCE).orElseThrow(), "no turning round when the first vein is back");
        // Nothing there: the way goes on, back to the vein that is there again.
        Vec3 other = new Vec3(77.5, 119, 410.5);
        go(other);
        assertEquals(0L, values.get(DISTANCE).orElseThrow());
        go(other.add(0, 0, -10));
        long back = values.get(DISTANCE).orElseThrow();
        assertTrue(back > 80, "not to the place that had none: " + back);
        settings.set(GEM, "none");
        assertTrue(shapes().isEmpty());
        assertEquals("", values.get(WANTED).orElseThrow());
    }

    @Test
    void withoutLearningAMinedPlaceComesLast() {
        settings.set(SHOW, "commission");
        settings.set(LEARN, false);
        settings.set(GEM, "onyx");
        go(ONYX_PLACE);
        mineAt(ONYX_PLACE.add(-4, 0, 0));
        go(ONYX_PLACE.add(10, 0, 0));
        assertTrue(values.get(DISTANCE).orElseThrow() > 100);
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        assertEquals("", settings.get(LEARNED));
    }

    @Test
    void aFullListStillKnowsThePlaces() {
        var rows = new StringBuilder();
        for (int i = 0; i < VeinBook.LIMIT; i++) {
            int x = 1000 + 30 * i;
            rows.append("onyx|").append(x).append("|100|0|").append(x).append("|100|0|").append(x).append(".0|100.0|0.0|3;");
        }
        settings.set(LEARNED, rows.toString());
        go(ONYX_PLACE.add(20, 0, 0));
        commission("Onyx Gemstone Collector: 40%");
        assertEquals(20L, values.get(DISTANCE).orElseThrow());
        assertEquals(VeinBook.LIMIT, card().known());
        assertEquals(rows.toString(), settings.get(LEARNED));
    }

    @Test
    void placesAreThereAgainAfterAWarp() {
        settings.set(SHOW, "commission");
        settings.set(GEM, "onyx");
        feet = ONYX_PLACE.add(20, 0, 0);
        game.warp("mini77C", MINES, "Apple", "11111111-2222-3333-4444-555555555555");
        enter("mini77C", MINES, AREA);
        game.ticks(10);
        assertEquals(20L, values.get(DISTANCE).orElseThrow());
        assertEquals("", settings.get(LEARNED));
    }

    @Test
    void waypointAndSwitches() {
        mine(BLACK, 2);
        game.ticks(10);
        assertEquals(2, shapes().size());
        var handle = game.services().waypoints().temporary(MINES, new Waypoint("Other", 3, 100, 0, -1));
        game.ticks(10);
        assertTrue(shapes().isEmpty());
        assertEquals("Onyx", card().rows().getFirst().name());
        handle.close();
        settings.set(MARK, "outline");
        assertEquals(1, shapes().size());
        settings.set(MARKERS, false);
        assertTrue(shapes().isEmpty());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(LEARN, false);
        mine(RED, 15);
        game.ticks(10);
        assertEquals(1L, values.get(KNOWN).orElseThrow());
    }

    @Test
    void minedThenLeftAndServerReset() {
        mine(RED, 40);
        for (int i = 0; i < 5; i++) mine(BLACK, i);
        game.ticks(10);
        assertEquals("Onyx", first());
        feet = pos(12);
        now = 20_000;
        game.ticks(10);
        assertEquals("Ruby", first());
        assertTrue(card().rows().getLast().detail().contains("mined 20s ago"));
        settings.set(RECENT_SECONDS, 0L);
        assertEquals("Onyx", first());
        settings.set(RECENT_SECONDS, 120L);
        now = 65_000;
        game.ticks(10);
        assertTrue(card().rows().getLast().detail().contains("mined 1m ago"));
        enter("mini88B", MINES, AREA);
        game.ticks(10);
        assertEquals("Onyx", first());
    }

    /** Tunnel gems come back after 3 minutes (glacite-tunnels.md): until then the mined vein is no place to go back to. */
    @Test
    void aMinedVeinStaysLastUntilItsGemsAreBack() {
        mine(RED, 40);
        for (int i = 0; i < 5; i++) mine(BLACK, i);
        game.ticks(10);
        feet = pos(12);
        now = 150_000;
        game.ticks(10);
        assertEquals("Ruby", first());
        now = 185_000;
        game.ticks(10);
        assertEquals("Onyx", first());
    }

    @Test
    void saveThrottleFlushRestartReplaceAndClear() {
        mine(BLACK, 2);
        game.ticks(10);
        String one = settings.get(LEARNED);
        assertFalse(one.isBlank());
        mine(RED, 12);
        game.ticks(10);
        assertEquals(one, settings.get(LEARNED));
        enter("mini17C", MiningTab.CRYSTAL_HOLLOWS, "Jungle");
        disk.flush();
        clean();
        start();
        game.ticks(10);
        assertEquals(2, card().known());
        settings.set(LEARNED, one);
        assertEquals(1, card().known());
        look = null;
        game.ticks(10);
        assertTrue(card().rows().getFirst().detail().endsWith("m"));
        settings.set(LEARNED, "");
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    /** A vein mined out goes to the end of the list, whoever took the last block of the other one. */
    @Test
    void veinsTheServerBreaksCountAsMined() {
        ServerMining.gone(game, BLACK, pos(1), now);
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        for (int x = 1; x <= 5; x++) ServerMining.own(game, BLACK, pos(x), now);
        game.ticks(10);
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        feet = pos(20);
        game.ticks(20);
        assertTrue(card().rows().getFirst().toString().contains("0s"), card().toString());
    }
}
