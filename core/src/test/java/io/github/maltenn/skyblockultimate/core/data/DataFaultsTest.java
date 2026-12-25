package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A data release that is signed but wrong, and a PC that is. */
class DataFaultsTest {
    @TempDir
    Path cache;

    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private int asked;

    private DataService service(DataFetcher fetcher) {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var client = new DataRepoClient(new DataRepoClient.Config(URI.create("https://github.com/x/releases"), cache, true),
                fetcher, new SignatureVerifier(List.of()));
        Clock clock = ((InstantSource) () -> now).withZone(ZoneOffset.UTC);
        return new DataService(client, thread, Runnable::run, clock, ModVersion.parse("0.1.0"), Duration.ofMinutes(10),
                ignored -> { });
    }

    @Test
    void anErrorDuringARefreshIsNotTheLastRefresh() {
        var service = service((uri, etag, max) -> {
            asked++;
            throw new StackOverflowError();
        });
        // In the game the download thread sees it.
        assertThrows(StackOverflowError.class, service::tick);
        service.tick();
        assertTrue(service.status().contains("failed"), service.status());
        now = now.plus(Duration.ofMinutes(10));
        assertThrows(StackOverflowError.class, service::tick);
        assertEquals(2, asked);
    }

    @Test
    void aClockSetBackDoesNotStopTheRefreshes() {
        var service = service((uri, etag, max) -> {
            asked++;
            throw new java.io.IOException("offline");
        });
        service.tick();
        now = now.minus(Duration.ofDays(400));
        service.tick();
        assertEquals(2, asked);
        service.tick();
        assertEquals(2, asked);
    }

    private static GameData parse(String dataset, String field, int count, IntFunction<String> entry, GameData previous) {
        String json = IntStream.range(0, count).mapToObj(entry)
                .collect(Collectors.joining(",", "{\"schema\":1,\"" + field + "\":[", "]}"));
        return GameDataParser.parse(Map.of("datasets/" + dataset + "/v1/a.json", JsonParser.parseString(json)), 7,
                GameData.Origin.DOWNLOAD, previous);
    }

    private static String notice(int i) {
        return "{\"id\":\"n" + i + "\",\"severity\":\"info\",\"title\":\"T\",\"text\":\"Text\"}";
    }

    private static String kill(int i) {
        return "{\"id\":\"k" + i + "\",\"kind\":\"pattern\",\"target\":\"garden.p" + i
                + (i % 2 == 0 ? ".*" : "") + "\",\"reason\":\"r\",\"issued\":\"2026-12-24\"}";
    }

    @Test
    void aFloodOfEntriesIsRefusedAsAWhole() {
        var one = parse("notices", "notices", 1, DataFaultsTest::notice, GameData.EMPTY);
        assertEquals(50, parse("notices", "notices", 50, DataFaultsTest::notice, one).notices().size());
        var flood = parse("notices", "notices", 51, DataFaultsTest::notice, one);
        assertEquals(one.notices(), flood.notices(), "each would be a line in chat");
        assertTrue(flood.problems().get("notices").contains("more than 50"), flood.problems()::toString);
        assertEquals(0, parse("killswitch", "entries", 2001, DataFaultsTest::kill, one).killSwitch().size());
        assertEquals(0, parse("islands", "islands", 501, i -> "{\"id\":\"i" + i + "\",\"name\":\"I\",\"modes\":[\"m" + i
                + "\"],\"confirmed\":true}", one).islands().size());
    }

    @Test
    void aLongKillSwitchCostsAPatternNothing() {
        var data = parse("killswitch", "entries", 2000, DataFaultsTest::kill, GameData.EMPTY);
        var killed = data.directivesFor(ModVersion.parse("0.1.0"), LocalDate.EPOCH).patternKillTest();
        assertTrue(killed.test(Id.of("garden.p1")));
        assertFalse(killed.test(Id.of("garden.p1.deeper")));
        assertTrue(killed.test(Id.of("garden.p2.a.b")));
        assertFalse(killed.test(Id.of("garden.p2")));
        assertFalse(killed.test(Id.of("garden.p20x.a")));
        Id other = Id.of("mining.commission.done");
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            for (int i = 0; i < 1_000_000; i++) killed.test(other); // every pattern asks each time it is used
        });
    }

    private static String override(String regex, String example) {
        return "{\"key\":\"chat.test\",\"regex\":\"" + regex + "\",\"groups\":[],\"examples\":[\"" + example
                + "\"],\"reason\":\"r\"}";
    }

    @Test
    void anExpressionThatWouldHangTheGameIsRefused() {
        assertTimeoutPreemptively(Duration.ofSeconds(30), () -> {
            for (String slow : List.of("(a+)+\\\\1?b", "([a-z]+)*\\\\1?b", ".*.*.*.*.*.*b")) {
                var data = parse("patterns", "overrides", 1, i -> override(slow, "aaab"), GameData.EMPTY);
                assertTrue(data.problems().getOrDefault("patterns", "").contains("too slow"), slow + data.problems());
            }
            for (String fine : List.of("a+b", "(a+)+b", ".*a.*b", "(?:\\\\[[A-Z]+] )?\\\\w{1,16} .*: [\\\\d,.]+ aaab|aaab")) {
                var data = parse("patterns", "overrides", 1, i -> override(fine, "aaab"), GameData.EMPTY);
                assertEquals(1, data.patternOverrides().size(), fine + data.problems());
            }
        });
    }
}
