package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.Away.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class AwayTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String PEAR = "00000000-0000-0000-0000-000000000002";
    private static final Facts.Location LIMBO = new Facts.Location("limbo", null, null, null, null);
    private static final Facts.Location LOBBY = new Facts.Location("lobby1", null, null, null, null);
    private static final Facts.Location HUB = new Facts.Location("mini1", "SKYBLOCK", null, "hub", null);
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> starts = new ArrayList<>(), ends = new ArrayList<>();

    @BeforeEach void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(line -> lines.add(line.toString())));
        game.services().triggers().listen(Id.of("everyday.away_started"), starts::add);
        game.services().triggers().listen(Id.of("everyday.away_ended"), ends::add);
        back();
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void back() { game.warp("mini1", "hub", "Apple", APPLE); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void limbo() {
        game.accept(new Facts.Connection(true)).accept(new Facts.HypixelHello("PRODUCTION")).accept(LIMBO);
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void enable(boolean enabled) {
        game.kernel().settings().set(ENABLED, enabled);
        game.kernel().features().refresh();
    }

    @Test void oncePerStayAcrossWarps() {
        limbo();
        advance(65);
        assertEquals("limbo", values.get(KIND).orElseThrow());
        assertEquals(65L, values.get(SECONDS).orElseThrow());
        assertTrue(values.get(LIMBOS).isEmpty());
        assertTrue(lines.isEmpty());
        back();
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().contains("In Limbo 1m 5s"));
        assertFalse(lines.getFirst().contains("session"));
        game.warp("mini2", "garden", "Apple", APPLE);
        assertEquals(1, lines.size());
        assertEquals(1L, values.get(LIMBOS).orElseThrow());
        assertEquals(65L, values.get(LIMBO_TIME).orElseThrow());
        assertEquals(65L, values.get(LAST).orElseThrow());
        assertEquals(65L, values.get(BEST).orElseThrow());
        assertTrue(values.get(KIND).isEmpty());
        assertTrue(values.get(SECONDS).isEmpty());
        assertEquals(List.of(Map.of("kind", "limbo")), starts);
        assertEquals(List.of(Map.of("kind", "limbo", "seconds", 65L, "count", 1L)), ends);
        limbo();
        advance(60);
        back();
        game.readLines();
        assertTrue(lines.getLast().contains("In Limbo 1m · 2 times this session"));
    }

    @Test void lobbyWarpsAndDisconnectAreQuiet() {
        game.accept(LOBBY);
        advance(90);
        back();
        game.warp("mini2", "garden", "Apple", APPLE);
        game.accept(new Facts.Connection(false));
        advance(120);
        back();
        assertEquals(0L, values.get(LIMBOS).orElseThrow());
        assertEquals(0L, values.get(KICKS).orElseThrow());
        assertTrue(starts.isEmpty() && ends.isEmpty() && lines.isEmpty());
    }

    @Test void lateProfileGetsBothShortStays() {
        game.accept(LIMBO);
        advance(15);
        game.accept(LOBBY).accept(LIMBO);
        advance(17);
        game.accept(new Facts.Connection(true)).accept(new Facts.HypixelHello("PRODUCTION")).accept(HUB);
        advance(50);
        assertTrue(values.get(LIMBOS).isEmpty());
        assertTrue(lines.isEmpty());
        chat("Profile ID: " + PEAR);
        assertEquals(2L, values.get(LIMBOS).orElseThrow());
        assertEquals(32L, values.get(LIMBO_TIME).orElseThrow());
        assertEquals(17L, values.get(BEST).orElseThrow());
        assertEquals(1, lines.size());
        back();
        assertEquals(0L, values.get(LIMBOS).orElseThrow());
        game.warp("mini3", "hub", "Pear", PEAR);
        assertEquals(2L, values.get(LIMBOS).orElseThrow());
        assertEquals(1, lines.size());
    }

    @Test void disableForgetsPendingAndActivationChecksLocation() {
        limbo();
        advance(60);
        game.accept(LOBBY);
        enable(false);
        game.accept(LIMBO);
        advance(30);
        enable(true);
        advance(8);
        back();
        assertEquals(1L, values.get(LIMBOS).orElseThrow());
        assertEquals(8L, values.get(LIMBO_TIME).orElseThrow());
        assertTrue(lines.isEmpty());
    }

    @Test void earlyKickAndDuplicatesDuringTransfer() {
        String plain = AwayPatterns.KICKED.examples().getFirst();
        game.accept(new Facts.Chat(new GameText(plain, "§c" + plain), false));
        advance(3);
        assertTrue(starts.isEmpty());
        game.accept(new Facts.Connection(true)).accept(new Facts.HypixelHello("PRODUCTION")).accept(LOBBY);
        advance(40);
        chat(AwayPatterns.JOIN_PROBLEM.examples().getFirst());
        chat(AwayPatterns.KICKED.examples().getLast());
        advance(27);
        assertTrue(lines.isEmpty());
        back();
        back();
        assertEquals(1L, values.get(KICKS).orElseThrow());
        assertEquals(70L, values.get(KICK_TIME).orElseThrow());
        assertEquals(1, starts.size());
        assertEquals(1, ends.size());
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().contains("Kicked out for 1m 10s"));
    }

    @Test void lateKickCapsWithoutALineAndBooksOnce() {
        game.accept(LOBBY);
        chat(AwayPatterns.KICKED.examples().getLast());
        advance(1799);
        assertEquals("kicked", values.get(KIND).orElseThrow());
        advance(2);
        assertTrue(values.get(KIND).isEmpty());
        assertEquals(1800L, values.get(LAST).orElseThrow());
        back();
        back();
        assertEquals(1800L, values.get(KICK_TIME).orElseThrow());
        assertEquals(1L, values.get(KICKS).orElseThrow());
        assertEquals(1, ends.size());
        assertTrue(lines.isEmpty());
    }

    @Test void quickLimboReconnectSkipsDisconnectedTime() {
        limbo();
        advance(20);
        game.accept(new Facts.Connection(false));
        advance(8);
        limbo();
        advance(10);
        back();
        assertEquals(30L, values.get(LIMBO_TIME).orElseThrow());
        assertEquals(1, starts.size());
        assertEquals(1, ends.size());
        assertEquals(1, lines.size());
    }

    @Test void joinProblemRetryOnceWithoutReturnLine() {
        game.kernel().settings().set(RETRY, true);
        game.kernel().settings().set(LINE, false);
        game.accept(LOBBY);
        chat(AwayPatterns.JOIN_PROBLEM.examples().getFirst());
        advance(59);
        assertTrue(lines.isEmpty());
        advance(1);
        assertTrue(lines.getFirst().contains("Try SkyBlock again"));
        limbo();
        advance(60);
        back();
        assertEquals(1, lines.size());
        assertEquals(120L, values.get(KICK_TIME).orElseThrow());
        assertEquals(60L, values.get(LIMBO_TIME).orElseThrow());
        assertEquals(2, starts.size());
        assertEquals(2, ends.size());
    }

    @Test void aRetryThatWorksIsNoKick() {
        chat(AwayPatterns.KICKED.examples().getFirst());
        advance(3);
        game.warp("mini2", "garden", "Apple", APPLE);
        advance(20);
        back();
        assertEquals(0L, values.get(KICKS).orElseThrow());
        assertTrue(starts.isEmpty() && ends.isEmpty());
    }

    @Test void aKickMessageLongBeforeLeavingHypixelIsForgotten() {
        chat(AwayPatterns.KICKED.examples().getFirst());
        game.accept(new Facts.Connection(false));
        advance(600);
        game.accept(new Facts.HypixelHello("PRODUCTION")).accept(LOBBY);
        advance(60);
        back();
        assertEquals(0L, values.get(KICKS).orElseThrow());
    }
}
