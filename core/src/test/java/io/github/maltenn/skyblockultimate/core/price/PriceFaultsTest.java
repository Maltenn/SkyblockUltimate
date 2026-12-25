package io.github.maltenn.skyblockultimate.core.price;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import io.github.maltenn.skyblockultimate.core.data.HttpStatusException;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The price files as they are when something is wrong with them, the server or the PC. */
class PriceFaultsTest {
    private static final Instant START = Instant.parse("2026-12-24T12:00:00Z");
    private static final String LOWEST = "lowest_bin.json";
    private static final String CLEAN = "clean_bin.json";
    private static final String AVERAGES = "averages.json";
    private static final String BAZAAR = "bazaar";

    @TempDir
    Path folder;

    private Instant now = START;
    private final Clock clock = ((InstantSource) () -> now).withZone(ZoneOffset.UTC);
    /** What the server has, by file name; a missing one is a 404. */
    private final Map<String, String> server = new HashMap<>();
    private final Map<String, IOException> trouble = new HashMap<>();
    private final Map<String, Integer> asked = new HashMap<>();
    private final List<PricesUpdated> events = new ArrayList<>();
    /** Whether the server hands out ETags and answers 304. */
    private boolean etags;
    private int bodies;

    private PriceService service() {
        DataFetcher fetcher = (uri, etag, max) -> {
            String name = uri.getPath().substring(uri.getPath().lastIndexOf('/') + 1);
            asked.merge(name, 1, Integer::sum);
            if (trouble.containsKey(name)) throw trouble.get(name);
            String body = server.get(name);
            if (body == null) throw missing(uri);
            Optional<String> tag = etags ? Optional.of("\"" + body.hashCode() + "\"") : Optional.empty();
            if (tag.isPresent() && tag.equals(etag)) return new DataFetcher.Response(304, new byte[0], tag);
            bodies++;
            return new DataFetcher.Response(200, body.getBytes(UTF_8), tag);
        };
        var service = new PriceService(fetcher,
                Optional.of(new PriceService.Source(URI.create("https://github.com/x/" + LOWEST), fetcher)),
                folder, Runnable::run, clock, () -> ItemCatalog.EMPTY, events::add);
        service.tick(false);
        return service;
    }

    static IOException missing(URI uri) {
        return new HttpStatusException(404, Duration.ZERO, "HTTP 404 for " + uri);
    }

    private static String bin(Instant updated, int items, double coins) {
        var out = new StringBuilder("{\"updated\":" + updated.toEpochMilli() + ",\"auctions\":9,\"prices\":{");
        for (int i = 0; i < items; i++) out.append(i == 0 ? "" : ",").append("\"ITEM_" + i + "\":" + coins);
        return out + "}}";
    }

    private static String bazaar(long lastUpdated, int products) {
        var out = new StringBuilder("{\"success\":true,\"lastUpdated\":" + lastUpdated + ",\"products\":{");
        for (int i = 0; i < products; i++) {
            out.append(i == 0 ? "" : ",").append("\"P" + i + "\":{\"quick_status\":{\"buyPrice\":2,\"sellPrice\":1}}");
        }
        return out + "}}";
    }

    private void pass(Duration time) {
        now = now.plus(time);
    }

    private String line(PriceService prices, String start) {
        return prices.status().stream().filter(s -> s.startsWith(start)).findFirst().orElseThrow();
    }

    @Test
    void brokenFilesKeepTheLastGoodPricesAndTheirAge() {
        String good = bin(START, 300, 5);
        for (String bad : List.of("", "null", "[]", "<html>Unicorn!</html>", good.substring(0, good.length() / 2),
                "{}", "{\"updated\":1,\"prices\":{}}", "{\"prices\":[]}", "{\"updated\":1766577600000,\"prices\":\"soon\"}",
                "{\"message\":\"Not Found\"}", "{\"updated\":1766577600000}", bin(START.plusSeconds(60), 3, 5),
                "{\"prices\":{\"ITEM_0\":\"5\",\"ITEM_1\":-5,\"ITEM_2\":0,\"ITEM_3\":NaN,\"ITEM_4\":null}}")) {
            now = START;
            server.put(LOWEST, good);
            var prices = service();
            prices.tick(true);
            server.put(LOWEST, bad);
            pass(Duration.ofHours(2));
            prices.tick(true);
            assertEquals(5, prices.lowestBin("ITEM_0").orElse(-1), bad);
            assertEquals(Optional.of(START), prices.lowestBinUpdated(), bad);
            assertTrue(line(prices, "Lowest BIN").contains("failed") && line(prices, "Lowest BIN").contains("2h old"),
                    line(prices, "Lowest BIN"));
            assertEquals(5, service().lowestBin("ITEM_0").orElse(-1), "on disk too: " + bad);
        }
    }

    @Test
    void impossiblePricesAreLeftOutOneByOne() throws DataFormatException {
        String entries = "{\"GOOD\":5,\"HUGE\":1e999,\"SILLY\":1e200,\"MINUS\":-1,\"TEXT\":\"7\",\"NAN\":NaN}";
        assertEquals(Map.of("GOOD", 5.0), PriceTables.lowestBin(entries.getBytes(UTF_8)));
        var averages = PriceTables.averages(("{\"day\":" + entries + ",\"three_days\":{}}").getBytes(UTF_8));
        assertEquals(java.util.Set.of("GOOD"), averages.keySet());
        var clean = PriceTables.cleanBin(("{\"prices\":{\"GOOD\":5,\"ODD\":6,\"HUGE\":1e999},"
                + "\"listings\":{\"GOOD\":3,\"ODD\":1e99999,\"HUGE\":1}}").getBytes(UTF_8));
        assertEquals(java.util.Set.of("GOOD"), clean.keySet());
        var bazaar = PriceTables.bazaar(("{\"products\":{\"A\":{\"quick_status\":{\"buyPrice\":1e200,\"sellPrice\":3}}}}")
                .getBytes(UTF_8));
        assertEquals(0, bazaar.get("A")[0]);
        assertThrows(DataFormatException.class, () -> PriceTables.averages("{\"updated\":5}".getBytes(UTF_8)));
        assertThrows(DataFormatException.class, () -> PriceTables.bazaar("{\"products\":{}}".getBytes(UTF_8)));
        assertThrows(DataFormatException.class, () -> PriceTables.bazaar("{\"success\":null,\"products\":{}}".getBytes(UTF_8)));
    }

    @Test
    void averagesMayRunOutAfterALongBreakOfTheJob() {
        server.put(AVERAGES, "{\"updated\":" + START.toEpochMilli() + ",\"day\":{\"ITEM_0\":5},\"three_days\":{}}");
        var prices = service();
        prices.tick(true);
        assertEquals(5, prices.averageBin("ITEM_0", 1).orElseThrow());
        pass(Duration.ofHours(1));
        server.put(AVERAGES, "{\"updated\":" + now.toEpochMilli() + ",\"day\":{},\"three_days\":{}}");
        prices.tick(true);
        assertTrue(prices.averageBin("ITEM_0", 1).isEmpty());
    }

    @Test
    void anOlderOrMuchSmallerFileIsBelievedOnlyOnceOursIsADayOld() {
        server.put(LOWEST, bin(START, 1000, 5));
        var prices = service();
        prices.tick(true);
        server.put(LOWEST, bin(START.minus(Duration.ofHours(3)), 1000, 9));
        pass(Duration.ofHours(1));
        prices.tick(true);
        assertEquals(5, prices.lowestBin("ITEM_0").orElseThrow(), "an older file");
        assertEquals(Optional.of(START), prices.lowestBinUpdated());
        server.put(LOWEST, bin(START.plusSeconds(60), 100, 7));
        pass(Duration.ofHours(1));
        prices.tick(true);
        assertEquals(5, prices.lowestBin("ITEM_0").orElseThrow(), "most items gone");
        pass(Duration.ofHours(23));
        prices.tick(true);
        assertEquals(7, prices.lowestBin("ITEM_0").orElseThrow());
    }

    @Test
    void aBadStampFromTheFutureDoesNotShutOutTheNextFile() {
        server.put(LOWEST, bin(START.plus(Duration.ofDays(900)), 300, 5));
        var prices = service();
        prices.tick(true);
        assertEquals(Optional.of(START), prices.lowestBinUpdated());
        pass(Duration.ofMinutes(10));
        server.put(LOWEST, bin(START.minusSeconds(60), 300, 6));
        prices.tick(true);
        assertEquals(6, prices.lowestBin("ITEM_0").orElseThrow());
    }

    @Test
    void theSecondsWithoutACleanFileCostMinutesNotHours() {
        String clean = "{\"updated\":1,\"prices\":{\"ITEM_0\":5},\"listings\":{\"ITEM_0\":2}}";
        server.put(CLEAN, clean);
        var prices = service();
        prices.tick(true);
        assertEquals(1, asked.get(CLEAN));
        server.remove(CLEAN); // the job deletes the old file before it uploads the new one
        pass(Duration.ofMinutes(10));
        prices.tick(true);
        assertEquals(2, asked.get(CLEAN));
        assertEquals(5, prices.cleanBin("ITEM_0").orElseThrow().coins());
        server.put(CLEAN, clean.replace(":5", ":6"));
        pass(Duration.ofMinutes(5));
        prices.tick(true);
        assertEquals(6, prices.cleanBin("ITEM_0").orElseThrow().coins());
    }

    @Test
    void failuresAreRetriedLessAndLessOften() {
        var prices = service();
        trouble.put(LOWEST, new IOException("HTTP 503"));
        var tries = new ArrayList<Long>();
        for (int minute = 0; minute < 120; minute++) {
            int before = asked.getOrDefault(LOWEST, 0);
            prices.tick(true);
            if (asked.getOrDefault(LOWEST, 0) > before) tries.add((long) minute);
            pass(Duration.ofMinutes(1));
        }
        assertEquals(List.of(0L, 5L, 15L, 35L, 65L, 95L), tries);
        trouble.clear();
        server.put(LOWEST, bin(now, 300, 5));
        pass(Duration.ofMinutes(30));
        prices.tick(true);
        int before = asked.get(LOWEST);
        trouble.put(LOWEST, new IOException("HTTP 503"));
        pass(Duration.ofMinutes(10));
        prices.tick(true);
        pass(Duration.ofMinutes(5));
        prices.tick(true);
        assertEquals(before + 2, asked.get(LOWEST), "one success starts the waits over");
    }

    @Test
    void anUnchangedFileIsNotDownloadedAgain() {
        etags = true;
        server.put(LOWEST, bin(START, 300, 5));
        server.put(BAZAAR, bazaar(0, 300));
        var prices = service();
        prices.tick(true);
        assertEquals(2, bodies);
        events.clear();
        pass(Duration.ofMinutes(10));
        prices.tick(true);
        assertEquals(2, bodies);
        assertEquals(2, asked.get(LOWEST));
        assertEquals(5, prices.lowestBin("ITEM_0").orElseThrow());
        assertEquals(Optional.of(START), prices.lowestBinUpdated(), "the age goes on");
        assertEquals(Optional.of(now), prices.bazaarUpdated(), "still the current Bazaar prices");
        assertEquals(List.of(PricesUpdated.Source.BAZAAR), events.stream().map(PricesUpdated::source).toList());
        assertEquals(2, prices.bazaarHistory("P1", Duration.ofHours(1)).size(), "and one more sample of them");
        server.put(LOWEST, bin(now, 300, 6));
        pass(Duration.ofMinutes(10));
        prices.tick(true);
        assertEquals(6, prices.lowestBin("ITEM_0").orElseThrow());
    }

    @Test
    void aBazaarThatStoodStillSaysSo() {
        server.put(BAZAAR, bazaar(START.minus(Duration.ofHours(5)).toEpochMilli(), 300));
        var prices = service();
        prices.tick(true);
        assertEquals(Optional.of(START.minus(Duration.ofHours(5))), prices.bazaarUpdated());
        assertTrue(line(prices, "Bazaar").contains("5h old"), line(prices, "Bazaar"));
        pass(Duration.ofMinutes(5));
        server.put(BAZAAR, bazaar(now.minusSeconds(40).toEpochMilli(), 300));
        prices.tick(true);
        assertEquals(Optional.of(now), prices.bazaarUpdated(), "a normal lag counts as now");
    }

    @Test
    void aClockSetBackDoesNotStopTheDownloads() {
        now = START.plus(Duration.ofDays(30));
        server.put(LOWEST, bin(START, 300, 5));
        var prices = service();
        prices.tick(true);
        assertEquals(1, asked.get(LOWEST));
        now = START;
        prices.tick(true);
        assertEquals(2, asked.get(LOWEST));
        prices.tick(true);
        assertEquals(2, asked.get(LOWEST));
    }

    @Test
    void anErrorDuringADownloadIsNotTheLastDownload() {
        server.put(LOWEST, bin(START, 300, 5));
        boolean[] full = {true};
        DataFetcher fetcher = (uri, etag, max) -> {
            asked.merge(LOWEST, 1, Integer::sum);
            if (full[0]) throw new OutOfMemoryError("test");
            return new DataFetcher.Response(200, server.get(LOWEST).getBytes(UTF_8), Optional.empty());
        };
        var feed = new PriceFeed<>("test", URI.create("https://example.com"), fetcher, PriceTables::lowestBin,
                Map.<String, Double>of(), folder.resolve("x.json"), Runnable::run, clock, Duration.ofMinutes(10),
                Duration.ofMinutes(5), 1000);
        feed.tick(true);
        try {
            feed.tick(true);
        } catch (OutOfMemoryError e) {
            // the executor's thread may see it; the feed must go on
        }
        full[0] = false;
        pass(Duration.ofMinutes(5));
        feed.tick(true);
        assertEquals(2, asked.get(LOWEST));
        assertEquals(300, feed.table().size());
    }

    @Test
    void theBackupIsUsedWhenTheCacheIsGone() throws IOException {
        Path backup = Files.writeString(folder.resolve(LOWEST + ".bak"), bin(START.minusSeconds(7200), 300, 5));
        Files.setLastModifiedTime(backup, FileTime.from(START.minusSeconds(3600)));
        var prices = service();
        assertEquals(5, prices.lowestBin("ITEM_0").orElseThrow());
        assertEquals(Optional.of(START.minusSeconds(7200)), prices.lowestBinUpdated());
    }

    @Test
    void aCacheWithNothingInItIsNoCache() throws IOException {
        for (String old : List.of("{}", "\0\0\0\0", "{\"prices\":{}}", "{\"version\":0,\"items\":[]}")) {
            Files.writeString(folder.resolve(LOWEST), old);
            var prices = service();
            assertEquals(Optional.empty(), prices.lowestBinUpdated(), old);
        }
    }

    @Test
    void aBodyThatCouldFillTheMemoryIsNotAskedFor() {
        var limits = new HashMap<String, Integer>();
        DataFetcher fetcher = (uri, etag, max) -> {
            limits.put(uri.getPath().substring(uri.getPath().lastIndexOf('/') + 1), max);
            throw new IOException("offline");
        };
        var prices = new PriceService(fetcher,
                Optional.of(new PriceService.Source(URI.create("https://github.com/x/" + LOWEST), fetcher)),
                folder, Runnable::run, clock, () -> ItemCatalog.EMPTY, events::add);
        prices.tick(true);
        prices.tick(true);
        for (String file : List.of(LOWEST, CLEAN, AVERAGES)) assertTrue(limits.get(file) <= 8 * 1024 * 1024, file);
    }

    /** The PC's clock is wrong by {@code off}, the server's is right. */
    private PriceService withClockOff(Duration off) {
        DataFetcher fetcher = (uri, etag, max) -> {
            String body = server.get(uri.getPath().substring(uri.getPath().lastIndexOf('/') + 1));
            if (body == null) throw missing(uri);
            Optional<String> tag = Optional.of("\"" + body.hashCode() + "\"");
            boolean same = tag.equals(etag);
            return new DataFetcher.Response(same ? 304 : 200, same ? new byte[0] : body.getBytes(UTF_8), tag,
                    Optional.of(now.minus(off).plusMillis(400)));
        };
        var service = new PriceService(fetcher,
                Optional.of(new PriceService.Source(URI.create("https://github.com/x/" + LOWEST), fetcher)),
                folder, Runnable::run, clock, () -> ItemCatalog.EMPTY, events::add);
        service.tick(false);
        return service;
    }

    @Test
    void agesAreRightWhereThePcsClockIsNot() {
        for (var off : List.of(Duration.ofHours(3), Duration.ofHours(-3), Duration.ofDays(900), Duration.ofDays(-900))) {
            Instant right = START.minus(off);
            server.put(LOWEST, bin(right.minus(Duration.ofMinutes(20)), 300, 5));
            server.put(BAZAAR, bazaar(right.minusSeconds(40).toEpochMilli(), 300));
            now = START;
            var prices = withClockOff(off);
            pass(Duration.ofDays(1)); // whatever an earlier round left on disk is due again
            server.put(LOWEST, bin(right.plus(Duration.ofDays(1)).minus(Duration.ofMinutes(20)), 300, 5));
            server.put(BAZAAR, bazaar(right.plus(Duration.ofDays(1)).minusSeconds(40).toEpochMilli(), 300));
            prices.tick(true);
            assertEquals(Optional.of(now.minus(Duration.ofMinutes(20))), prices.lowestBinUpdated(), off::toString);
            assertEquals(Optional.of(now), prices.bazaarUpdated(), off::toString);
            assertTrue(!line(prices, "Bazaar").contains("old"), line(prices, "Bazaar"));
            events.clear();
            Instant made = prices.lowestBinUpdated().orElseThrow();
            pass(Duration.ofMinutes(10));
            prices.tick(true);
            assertEquals(Optional.of(made), prices.lowestBinUpdated(), "an unchanged file goes on ageing");
            assertEquals(List.of(PricesUpdated.Source.BAZAAR), events.stream().map(PricesUpdated::source).toList());
        }
    }

    @Test
    void aFileMadeMomentsAheadOfThePcsClockStillAges() {
        etags = true;
        server.put(LOWEST, bin(START.plusSeconds(90), 300, 5)); // this PC is a minute or two behind
        var prices = service();
        prices.tick(true);
        assertEquals(Optional.of(START), prices.lowestBinUpdated());
        for (int i = 0; i < 18; i++) {
            pass(Duration.ofMinutes(10));
            prices.tick(true);
        }
        assertEquals(Optional.of(START.plusSeconds(90)), prices.lowestBinUpdated(), "the job stood still for three hours");
        assertTrue(line(prices, "Lowest BIN").contains("2h old"), line(prices, "Lowest BIN"));
    }
}
