package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaHistory.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaHistoryTest {
    private static final Id ID = Id.of("world.diana_history");
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String PEAR = "00000000-0000-0000-0000-000000000002";
    private ReplayHarness game;
    private Values values;
    private Tracker loot;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path path) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(path, () -> DianaArchiveTest.NOW,
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().equals(ID)).toList()));
        values = game.kernel().services().get(Values.class);
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(x -> lines.add(x.toString())));
        game.warp("mini1A", "hub", "Apple", APPLE);
        loot = game.kernel().services().get(Trackers.class).tracker(DianaLoot.TRACKER);
    }

    @AfterEach
    void quiet() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
        assertTrue(lines.isEmpty());
    }

    private void seed() {
        game.prices().lowestBin("GRIFFIN_FEATHER", 100);
        loot.setLabel("t421.loot", "v1,4,900,0,600000");
        loot.setLabel("t420.loot", "v1,3,100,20,600000,GRIFFIN_FEATHER,2");
        loot.setLabel("t420.worth", "v1,120,market,0");
        loot.setLabel("t415.loot", "v1,2,200,0,600000");
        game.kernel().services().get(Trackers.class).tracker(DianaCreatures.TRACKER).add("t415.all", 5);
        update();
    }

    private void update() {
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
    }

    private long value(String key) {
        return values.get(ValueKey.of("diana.history_" + key, Long.class)).orElse(-1L);
    }

    private String run(String input) {
        var reply = game.services().modCommands().run("diana " + input);
        assertTrue(reply.done(), reply.text());
        return reply.text();
    }

    private DianaEvent selected() {
        return values.get(CARD).orElseThrow().chosen();
    }

    @Test
    void aYearCanBeLeftOutAndComeBack() {
        seed();
        run("");
        assertEquals("No Diana event saved for year 400", run("hide 400"));
        run("hide 420");
        assertEquals("No Diana event saved for year 420. Saved: 421, 415", run("420"));
        assertEquals(1, value("events"));
        assertTrue(game.services().modCommands().suggest("diana show").contains("diana show 420"));
        run("show 420");
        assertEquals(2, value("events"));
        assertEquals("Year 420 is not hidden", run("show 420"));
        assertFalse(game.services().modCommands().run("diana hide x").done());
    }

    @Test
    void chimerasForInquisitors() {
        seed();
        loot.setLabel("t420.loot", "v1,3,100,20,600000," + DianaDrops.CHIMERA + ",3");
        game.kernel().services().get(Trackers.class).tracker(DianaCreatures.TRACKER).add("t420.minos_inquisitor", 20);
        update();
        run("chimeras");
        run("420");
        assertEquals(OptionalLong.of(15), selected().chimeraRate());
        assertTrue(values.get(CARD).orElseThrow().render(true).toString().contains("15% of them"));
        assertTrue(values.get(CARD).orElseThrow().render(false).toString().contains("15% Chimera"));
    }

    @Test
    void commandsAndClicks() {
        assertEquals("No Diana events saved yet. The first dig starts one", run(""));
        assertTrue(values.get(CARD).isEmpty());
        seed();
        assertTrue(values.get(CARD).isEmpty());
        var commands = game.services().modCommands();
        assertFalse(commands.run("diana abc").done());
        assertTrue(commands.suggest("diana ").containsAll(List.of("diana 421", "diana 420", "diana 415",
                "diana profit", "diana rate", "diana burrow", "diana creatures", "diana copy", "diana close")));
        assertEquals("No Diana event saved for year 400. Saved: 421, 420, 415", run("400"));
        assertTrue(values.get(CARD).isEmpty());
        var copied = new ArrayList<String>();
        commands.installClipboard(() -> "", copied::add);
        run("copy");
        assertTrue(copied.getFirst().startsWith("Diana 421"));
        assertTrue(values.get(CARD).isEmpty());
        run("");
        assertEquals(421, selected().year());
        for (int year : List.of(420, 415, 421)) {
            assertTrue(game.hud().click(ID));
            assertEquals(year, selected().year());
        }
        run("415");
        assertEquals(5, selected().creatures());
        run("copy");
        assertTrue(copied.getLast().startsWith("Diana 415"));
        assertEquals(1, copied.getLast().lines().count());
        run("");
        assertTrue(values.get(CARD).isEmpty());
        for (String metric : List.of("rate", "burrow", "creatures", "profit")) {
            run(metric);
            assertEquals(metric, values.get(CARD).orElseThrow().metric());
            assertEquals(metric, game.kernel().settings().get(METRIC));
            run("close");
            assertTrue(values.get(CARD).isEmpty());
        }
    }

    @Test
    void refreshAndTimeout() {
        seed();
        game.kernel().settings().set(SECONDS, 10L);
        run("");
        loot.setLabel("t421.loot", "v1,5,999,0,600000");
        game.ticks(20);
        assertEquals(5, selected().burrows());
        game.ticks(170);
        game.hud().click(ID);
        game.ticks(190);
        assertEquals(420, selected().year());
        run("415");
        game.ticks(190);
        run("rate");
        game.ticks(199);
        assertEquals(415, selected().year());
        game.ticks(1);
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void finishedValuesAndRevaluation() {
        seed();
        assertEquals(2, value("events"));
        assertEquals(420, value("best_year"));
        assertEquals(300, value("best_profit"));
        assertEquals(250, value("average_profit"));
        assertEquals(1500, value("average_per_hour"));
        assertEquals(300, value("last_profit"));
        assertEquals(1800, value("last_per_hour"));
        run("420");
        game.prices().lowestBin("GRIFFIN_FEATHER", 200);
        update();
        assertEquals(500, selected().today().orElseThrow());
        assertEquals(120, selected().then().orElseThrow().profit());
        game.kernel().settings().set(PRICES, "then");
        assertEquals(415, value("best_year"));
        assertEquals(160, value("average_profit"));
        game.kernel().settings().set(DianaLoot.CROWN, true);
        assertEquals(140, value("last_profit"));
        game.kernel().settings().set(MINUTES, 11L);
        assertEquals(-1, value("best_year"));
        assertEquals(140, value("last_profit"));
    }

    @Test
    void warpAndProfileSwitch() {
        seed();
        run("");
        game.warp("mini2A", "mining_3", "Apple", APPLE);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(2, value("events"));
        run("");
        assertEquals(421, selected().year());
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Pear"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PEAR), false));
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(-1, value("events"));
        assertEquals("No Diana events saved yet. The first dig starts one", run(""));
        loot.setLabel("t417.loot", "v1,2,77,0,600000");
        run("");
        assertEquals(417, selected().year());
        game.warp("mini3A", "dynamic", "Apple", APPLE);
        assertTrue(values.get(CARD).isEmpty());
        run("420");
        assertEquals(300, selected().today().orElseThrow());
    }
}
