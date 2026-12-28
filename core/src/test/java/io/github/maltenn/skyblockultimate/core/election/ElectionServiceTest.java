package io.github.maltenn.skyblockultimate.core.election;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ElectionServiceTest {
    private static final Instant CLOSE = SkyblockCalendar.startOfDay(256L * 372 + 88);
    private static final String NORMAL = """
            {"success":true,"lastUpdated":%d,
             "mayor":{"key":"mining","name":"Cole","perks":[{"name":"Mining Fiesta","description":"Mine!"}],
                      "minister":{"name":"Paul","perk":{"name":"EZPZ","description":"Score"}}},
             "current":{"year":256,"candidates":[{"name":"Jerry","key":"jerry","votes":43,
                         "perks":[{"name":"Surprise!","description":"New"}]},
                         {"name":"Marina","key":"fishing","votes":7,"perks":[{"name":"Luck of the Sea 2.0","description":"Fish","minister":false},
                         {"name":"Double Trouble","description":"Two","minister":true}]}]}}
            """;
    private static final String SPECIAL = """
            {"success":true,"lastUpdated":%d,"mayor":{"name":"%s","perks":[]},"current":{}}
            """;
    @TempDir Path folder;
    private Instant now = CLOSE.minusSeconds(10);
    private final List<ElectionUpdated> updates = new ArrayList<>();
    private final List<Optional<String>> tags = new ArrayList<>();
    private DataFetcher.Response response;

    private ElectionService service() {
        return new ElectionService((url, tag, limit) -> {
            tags.add(tag);
            if (response == null) {
                throw new IOException("offline");
            }
            return response;
        }, folder.resolve("election.json"), Runnable::run, () -> now, updates::add);
    }

    private static byte[] normal(Instant timestamp) {
        return NORMAL.formatted(timestamp.toEpochMilli()).getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] special(String name, Instant timestamp) {
        return SPECIAL.formatted(timestamp.toEpochMilli(), name).getBytes(StandardCharsets.UTF_8);
    }

    private static void poll(ElectionService service) {
        for (int i = 0; i < 3; i++) {
            service.tick(true);
        }
    }

    @Test
    void readsCurrentBallotAndOptionalMinister() {
        var snapshot = ElectionJson.parse(normal(now));
        assertEquals("mining", snapshot.key());
        assertEquals("Mine!", snapshot.perks().getFirst().description());
        assertEquals("EZPZ", snapshot.minister().orElseThrow().perk().name());
        assertTrue(snapshot.open());
        var candidate = snapshot.candidates().getFirst();
        assertEquals(43, candidate.votes());
        assertEquals("Surprise!", candidate.perks().getFirst().name());
        assertTrue(candidate.asMinister().isEmpty());
        assertEquals("Double Trouble", snapshot.candidates().get(1).asMinister().orElseThrow().name());
        assertThrows(UnsupportedOperationException.class, () -> candidate.perks().clear());
        for (String name : List.of("Derpy", "Jerry")) {
            var result = ElectionJson.parse(special(name, CLOSE.plusSeconds(1)));
            assertEquals(name, result.name());
            assertTrue(result.minister().isEmpty());
            assertTrue(result.candidates().isEmpty());
            assertFalse(result.open());
        }
    }

    @Test
    void yearChangesAtMidnightNotAtEndOfOneMinuteEvent() {
        assertEquals(256, Term.at(CLOSE.minusNanos(1)).year());
        var term = Term.at(CLOSE);
        assertEquals(257, term.year());
        assertEquals(CLOSE, term.start());
        assertEquals(CLOSE.plusSeconds(446400), term.end());
        assertEquals(term, Term.at(CLOSE.plusSeconds(60)));
        assertFalse(term.open(term.opens().minusNanos(1)));
        assertTrue(term.open(term.opens()));
    }

    @Test
    void expiresImmediatelyAndRetriesStaleAndUnchangedResponsesEveryMinute() {
        var service = service();
        response = new DataFetcher.Response(200, normal(now), Optional.of("old"));
        service.tick(false);
        assertTrue(tags.isEmpty());
        poll(service);
        assertEquals("Cole", service.snapshot().orElseThrow().name());
        now = CLOSE;
        service.tick(true);
        assertTrue(service.snapshot().isEmpty());
        poll(service);
        assertEquals(Optional.of("old"), tags.getLast());
        now = CLOSE.plusSeconds(59);
        poll(service);
        assertEquals(2, tags.size());
        now = CLOSE.plusSeconds(60);
        response = new DataFetcher.Response(304, new byte[0], Optional.empty());
        poll(service);
        assertTrue(service.snapshot().isEmpty());
        now = CLOSE.plusSeconds(120);
        response = new DataFetcher.Response(200, special("Jerry", now), Optional.of("new"));
        poll(service);
        assertEquals("Jerry", service.snapshot().orElseThrow().name());
        assertEquals(3, updates.size());
        assertTrue(updates.get(1).snapshot().isEmpty());
        now = now.plusSeconds(1199);
        poll(service);
        assertEquals(4, tags.size());
        now = now.plusSeconds(1);
        poll(service);
        assertEquals(Optional.of("new"), tags.getLast());
        assertEquals(5, tags.size());
    }

    @Test
    void offlineRestartKeepsCacheAndBacksOff() throws IOException {
        now = CLOSE.minusSeconds(900);
        Files.write(folder.resolve("election.json"), normal(now));
        var service = service();
        poll(service);
        assertEquals("Cole", service.snapshot().orElseThrow().name());
        now = now.plusSeconds(60);
        poll(service);
        now = now.plusSeconds(119);
        poll(service);
        assertEquals(2, tags.size());
        assertEquals("Cole", service.snapshot().orElseThrow().name());
        now = CLOSE;
        poll(service);
        assertTrue(service.snapshot().isEmpty());
    }

    @Test
    void aClockSetBackDoesNotStopTheRefreshes() {
        var service = service();
        now = CLOSE.minusSeconds(3600);
        response = new DataFetcher.Response(200, normal(now), Optional.empty());
        poll(service);
        assertEquals(1, tags.size());
        now = now.minusSeconds(3600);
        poll(service);
        assertEquals(2, tags.size(), "the same term, but the next refresh was an hour and more away");
        poll(service);
        assertEquals(2, tags.size());
    }

    @Test
    void badAnswersKeepTheMayorWeHave() throws IOException {
        var service = service();
        response = new DataFetcher.Response(200, normal(now), Optional.of("one"));
        poll(service);
        for (String bad : List.of("", "null", "{}", "{\"success\":false}", "{\"success\":true,\"lastUpdated\":1}",
                "{\"success\":true,\"lastUpdated\":" + now.toEpochMilli() + ",\"mayor\":{\"name\":\" \"}}")) {
            response = new DataFetcher.Response(200, bad.getBytes(StandardCharsets.UTF_8), Optional.of("bad"));
            now = now.plusMillis(1);
            var next = service();
            poll(next);
            poll(service);
            assertEquals("Cole", next.snapshot().orElseThrow().name(), "the cached copy counts");
        }
        assertEquals("Cole", service.snapshot().orElseThrow().name());
        response = new DataFetcher.Response(200, special("Jerry", now.minusSeconds(9)), Optional.empty());
        poll(service);
        assertEquals("Cole", service.snapshot().orElseThrow().name(), "an older answer does not replace a newer one");
        Files.writeString(folder.resolve("election.json"), "{\"success\":tr");
        response = null;
        var next = service();
        poll(next);
        assertEquals(Optional.empty(), next.snapshot(), "nothing readable and offline");
    }
}
