package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.StarlynPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.features.foraging.Contest.*;
import static org.junit.jupiter.api.Assertions.*;

class ContestTest {
    private static final String A = "00000000-0000-0000-0000-000000000001";
    private static final String B = "00000000-0000-0000-0000-000000000002";
    private static final String RANK = "[NPC] Agatha: You reached the SPECIAL Bracket in my contest!";
    private static final String SCORE = "[NPC] Agatha: You earned a total of 2,506 points!";
    private static final String NEW = "[NPC] Agatha: You earned a total of 123,700 points! That's a new PERSONAL BEST!";
    private static final String OLD = "[NPC] Agatha: Your previous Personal Best was 6,487.";
    private static final String PLACE = "[NPC] Agatha: Come see me at Murkwater Loch to claim your rewards!";
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.EPOCH;

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.contest"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.services().triggers().listen(Id.of("foraging.contest_result"), events::add);
        game.warp("mini1", "foraging_2", "Apple", A);
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    private Decision line(String line) {
        var decision = game.services().chatFilter().decide(line);
        game.accept(new Facts.Chat(GameText.of(line), false));
        return decision;
    }

    private String block(String sister, String... lines) {
        var sent = Arrays.stream(lines).map(l -> l.replace("Agatha", sister)).toList();
        for (String text : sent.subList(0, sent.size() - 1)) assertTrue(line(text).keeps());
        var result = line(sent.getLast());
        assertEquals(sent, result.block());
        return result.replacement().orElseThrow();
    }

    @Test void independentResultsAndBests() {
        for (String sister : List.of("Agatha", "Miria")) {
            boolean miria = sister.equals("Miria");
            if (miria) game.warp("mini2", "foraging_3", "Apple", A);
            assertTrue(values.get(BEST).isEmpty());
            String text = block(sister, RANK, NEW, OLD, PLACE);
            assertTrue(text.contains("personal best, +117213") && text.contains("Murkwater Loch"), text);
            assertTrue(text.contains("45 coupons + " + (miria ? 90 : 80)), text);
            assertEquals(Map.of("sister", sister, "points", 123700L, "bracket", "SPECIAL", "personal_best", true),
                    events.getLast());
            assertTrue(block(sister, RANK, SCORE, PLACE).contains(" · 121194 below your best seen · "));
            assertEquals(123700L, values.get(BEST).orElseThrow());
            assertEquals(2506L, values.get(POINTS).orElseThrow());
            assertFalse(values.get(PB).orElseThrow());
            assertEquals("2506 SPECIAL · 123700 SPECIAL · personal best", values.get(HISTORY).orElseThrow());
        }
        game.warp("mini3", "foraging_2", "Pear", B);
        assertTrue(values.get(BEST).isEmpty());
        assertTrue(values.get(HISTORY).isEmpty());
        game.warp("mini4", "foraging_2", "Apple", A);
        assertEquals(123700L, values.get(BEST).orElseThrow());
        assertEquals(4, events.size());
    }

    @Test void damagedAndBounded() {
        for (String rank : io.github.maltenn.skyblockultimate.api.skyblock.StarlynPatterns.BRACKETS)
            block("Agatha", RANK.replace("SPECIAL", rank), SCORE.replace("2,506", "2.5k"), PLACE);
        assertEquals(2500L, values.get(BEST).orElseThrow());
        assertEquals(5, values.get(HISTORY).orElseThrow().split(" · ").length);
        var store = game.kernel().services().get(Trackers.class).tracker(Id.of("foraging.contest"));
        store.setLabel("agatha_0", "broken EPIC PB");
        store.setLabel("agatha_1", "1 Bogus -");
        game.warp("mini2", "foraging_2", "Apple", A);
        assertEquals("MYTHIC", values.get(BRACKET).orElseThrow());
        assertEquals(8, events.size());
    }

    @Test void disabledCompactionKeepsHistoryAndExpiredBlocksStayVisible() {
        line(RANK);
        now = now.plusSeconds(11);
        assertTrue(line(SCORE).keeps());
        assertTrue(line(PLACE).keeps());
        assertTrue(events.isEmpty());
        game.kernel().settings().set(COMPACT, false);
        for (String text : List.of(RANK, SCORE, PLACE)) assertTrue(line(text).keeps());
        assertEquals(1, events.size());
        assertEquals(2506L, values.get(BEST).orElseThrow());
    }

    @Test void failOpen() {
        for (String text : List.of(RANK, SCORE, "unknown", PLACE, RANK, NEW, PLACE, RANK, PLACE,
                RANK, SCORE.replace("Agatha", "Miria"), PLACE, "Party > Alex: " + RANK, SCORE, PLACE,
                "Alex: " + RANK, SCORE, PLACE, RANK, SCORE.replace("2,506", "999999999999"), PLACE, RANK, SCORE))
            assertTrue(line(text).keeps(), text);
        game.warp("mini2", "foraging_2", "Apple", A);
        assertTrue(line(PLACE).keeps());
        assertTrue(events.isEmpty());
        assertTrue(values.get(BEST).isEmpty());
    }

    private void board(String timer) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(timer))));
    }

    @Test void timerNeedsFreshLogsAndExpires() {
        var log = CouponReadTest.item("FIG_LOG", "Fig Log", 2);
        game.kernel().events().post(new InventorySnapshot(Map.of(0, log)));
        board("Agatha's Contest 5m28s");
        assertTrue(values.get(LEFT).isEmpty());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, log, 1, log)));
        assertEquals(328L, values.get(LEFT).orElseThrow());
        now = now.plusSeconds(329);
        game.ticks(20);
        assertTrue(values.get(LEFT).isEmpty());
        game.warp("mini2", "foraging_3", "Apple", A);
        board("Miria's Contest 0m35s");
        assertTrue(values.get(LEFT).isEmpty());
        game.accept(new Facts.Chat(GameText.of("[Sacks] +1 item. (Last 20s.)"), false,
                List.of("+1 Helix Log (Foraging Sack)")));
        assertEquals(35L, values.get(LEFT).orElseThrow());
        block("Miria", RANK, SCORE, PLACE);
        assertTrue(values.get(LEFT).isEmpty());
    }

    private boolean bonus() {
        var log = CouponReadTest.item("FIG_LOG", "Fig Log", 2);
        // The game counts down. The same line twice is not a change.
        board("Fig Trees");
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        board("Agatha's Contest 5m28s");
        game.kernel().events().post(new InventorySnapshot(Map.of(0, log)));
        assertTrue(values.get(LEFT).isPresent());
        boolean open = values.get(BONUS).orElse(false);
        block("Agatha", RANK, SCORE, PLACE);
        assertTrue(values.get(BONUS).isEmpty());
        return open;
    }

    @Test void theDailyBonusIsNamedOnlyWhileItIsSure() {
        assertFalse(bonus(), "contests before the mod was installed are not known");
        now = now.plusSeconds(86_401);
        assertTrue(bonus());
        now = now.plusSeconds(1200);
        assertTrue(bonus());
        game.warp("mini2", "foraging_3", "Apple", A);
        block("Miria", RANK, SCORE, PLACE);
        game.warp("mini3", "foraging_2", "Apple", A);
        now = now.plusSeconds(1200);
        assertFalse(bonus(), "three in a day, one of them with the other host");
        now = now.plusSeconds(86_401);
        assertTrue(bonus());
    }

    @Test void pairedCollectionAndEncouragement() {
        board("Agatha's Contest 5m28s");
        String keep = StarlynPatterns.KEEP.examples().getFirst();
        assertTrue(line(keep).keeps());
        assertTrue(block("Agatha", StarlynPatterns.RECORD.examples().getFirst(), keep).contains("5129 Fig"));
        assertEquals(328L, values.get(LEFT).orElseThrow());
        for (var sweep : StarlynPatterns.SWEEP.examples())
            assertTrue(block("Agatha", StarlynPatterns.COLLECTION.examples().getFirst(), sweep).contains("Sweep"));
        assertTrue(events.isEmpty());
    }
}
