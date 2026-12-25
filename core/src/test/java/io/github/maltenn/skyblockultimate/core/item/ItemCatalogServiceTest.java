package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ItemCatalogServiceTest {
    @TempDir
    Path dir;

    private final List<Optional<String>> requests = new ArrayList<>();
    private final List<Object> answers = new ArrayList<>();
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");

    private final DataFetcher fetcher = (uri, etag, maxBytes) -> {
        assertEquals(ItemCatalogService.ITEMS, uri);
        requests.add(etag);
        Object answer = answers.removeFirst();
        if (answer instanceof IOException e) {
            throw e;
        }
        return (DataFetcher.Response) answer;
    };

    private ItemCatalogService service() {
        Clock clock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        };
        // Runs background work at once, so the test sees the result.
        return new ItemCatalogService(fetcher, dir, Runnable::run, clock, ItemCatalogService.DEFAULT_INTERVAL);
    }

    private static DataFetcher.Response ok(String etag) {
        return new DataFetcher.Response(200, ItemCatalogTest.SAMPLE.getBytes(StandardCharsets.UTF_8), Optional.of(etag));
    }

    @Test
    void downloadsCachesAndAsksWithTheEtagNextDay() throws IOException {
        ItemCatalogService service = service();
        service.start();
        assertEquals(0, service.catalog().size());
        answers.add(ok("\"v1\""));
        service.tick();
        assertEquals(5, service.catalog().size());
        assertEquals(1, service.revision());
        assertTrue(Files.exists(dir.resolve(ItemCatalogService.CACHE)));

        service.tick(); // not due yet
        assertEquals(1, requests.size());

        now = now.plusSeconds(25 * 3600);
        answers.add(new DataFetcher.Response(304, new byte[0], Optional.of("\"v1\"")));
        service.tick();
        assertEquals(List.of(Optional.empty(), Optional.of("\"v1\"")), requests);
        assertEquals(1, service.revision());
        assertTrue(service.status().contains("up to date"), service.status());
    }

    @Test
    void startsFromAFreshCacheWithoutDownloading() throws IOException {
        Files.write(dir.resolve(ItemCatalogService.CACHE), ItemCatalogTest.SAMPLE.getBytes(StandardCharsets.UTF_8));
        Files.setLastModifiedTime(dir.resolve(ItemCatalogService.CACHE),
                java.nio.file.attribute.FileTime.from(now.minusSeconds(3600)));
        ItemCatalogService service = service();
        service.start();
        service.tick();
        assertEquals(5, service.catalog().size());
        assertTrue(requests.isEmpty());
        now = now.plusSeconds(23 * 3600 + 1);
        answers.add(ok("\"v2\""));
        service.tick();
        assertEquals(1, requests.size());
    }

    @Test
    void aFailureKeepsTheOldCatalogAndRetriesInAnHour() {
        ItemCatalogService service = service();
        service.start();
        answers.add(new IOException("offline"));
        service.tick();
        assertEquals(0, service.catalog().size());
        assertTrue(service.status().contains("offline"), service.status());
        now = now.plusSeconds(30 * 60);
        service.tick();
        assertEquals(1, requests.size());
        now = now.plusSeconds(31 * 60);
        answers.add(new DataFetcher.Response(200, "{\"success\":true,\"items\":[]}".getBytes(StandardCharsets.UTF_8),
                Optional.empty()));
        service.tick();
        assertEquals(2, requests.size());
        assertEquals(0, service.revision());
    }

    @Test
    void aFullDiskDoesNotCostTheDownload() throws IOException {
        dir = Files.writeString(dir.resolve("a-file"), "x").resolve("below"); // no folder can be made here
        ItemCatalogService service = service();
        service.start();
        answers.add(ok("\"v1\""));
        service.tick();
        assertEquals(5, service.catalog().size());
        service.tick();
        assertEquals(1, requests.size(), "the next download is due tomorrow, not in a retry");
    }

    @Test
    void anOddUpdateTimeDoesNotStopTheList() throws IOException {
        String odd = ItemCatalogTest.SAMPLE.replaceFirst("\\{", "{\"lastUpdated\":\"soon\",")
                .replaceAll("\"lastUpdated\"\\s*:\\s*\\d+\\s*,", "");
        Files.writeString(dir.resolve(ItemCatalogService.CACHE), odd);
        ItemCatalogService service = service();
        service.start();
        assertEquals(5, service.catalog().size());
        assertEquals(0, service.catalog().lastUpdated());
    }

    /** The saved copy is Hypixel's answer as it came, so one from before a field existed just says nothing. */
    @Test
    void anOlderSavedListKnowsNoFlagsUntilTheNextDownload() throws IOException {
        Files.writeString(dir.resolve(ItemCatalogService.CACHE),
                "{\"items\":[{\"id\":\"PRISMAPUMP\",\"material\":\"PRISMARINE_CRYSTALS\",\"name\":\"Prismapump\"}]}");
        ItemCatalogService service = service();
        var upgrades = new CatalogItemUpgrades(service::catalog);
        assertEquals(Optional.empty(), upgrades.auctionable("PRISMAPUMP"));
        service.start();
        assertEquals(1, service.catalog().size());
        assertEquals(Optional.empty(), upgrades.auctionable("PRISMAPUMP"));
        now = Instant.now().plusSeconds(25 * 3600);
        answers.add(new DataFetcher.Response(200, CatalogItemUpgradesTest.FLAGS.getBytes(StandardCharsets.UTF_8),
                Optional.empty()));
        service.tick();
        assertEquals(Optional.of(false), upgrades.auctionable("PRISMAPUMP"));
        // The next start reads the flags from the new copy.
        ItemCatalogService restarted = service();
        restarted.start();
        assertEquals(Optional.of(false), new CatalogItemUpgrades(restarted::catalog).auctionable("PRISMAPUMP"));
    }

    private static DataFetcher.Response list(int items) {
        var out = new StringBuilder("{\"success\":true,\"items\":[");
        for (int i = 0; i < items; i++) {
            out.append(i == 0 ? "" : ",").append("{\"id\":\"ITEM_" + i + "\",\"material\":\"STONE\"}");
        }
        return new DataFetcher.Response(200, (out + "]}").getBytes(StandardCharsets.UTF_8), Optional.of("\"" + items + "\""));
    }

    @Test
    void aListThatLostMostOfItsItemsWaitsUntilOursIsOld() {
        ItemCatalogService service = service();
        service.start();
        answers.add(list(1000));
        service.tick();
        now = now.plusSeconds(24 * 3600);
        answers.add(list(100));
        service.tick();
        assertEquals(1000, service.catalog().size());
        assertTrue(service.status().contains("only 100 items"), service.status());

        // The same after a restart: the saved copy is still the good one.
        ItemCatalogService restarted = service();
        restarted.start();
        assertEquals(1000, restarted.catalog().size());

        int hours = 0;
        while (service.catalog().size() == 1000 && hours < 100) {
            now = now.plusSeconds(3600);
            hours++;
            answers.add(list(100));
            service.tick();
        }
        assertEquals(48, hours, "three days after the last good answer it is Hypixel's list, not damage");
        assertEquals(100, service.catalog().size());
    }

    @Test
    void anErrorInTheJobIsNotTheLastDownload() {
        boolean[] full = {true};
        var service = new ItemCatalogService((uri, etag, max) -> {
            requests.add(etag);
            if (full[0]) throw new OutOfMemoryError("test");
            return ok("\"v1\"");
        }, dir, Runnable::run, new Clock() {
            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        }, ItemCatalogService.DEFAULT_INTERVAL);
        service.start();
        try {
            service.tick();
        } catch (OutOfMemoryError e) {
            // the executor's thread may see it; the list must go on
        }
        full[0] = false;
        service.tick();
        assertEquals(1, requests.size());
        now = now.plusSeconds(3600);
        service.tick();
        assertEquals(5, service.catalog().size());
    }

    @Test
    void aClockSetBackDoesNotStopTheDownloads() {
        ItemCatalogService service = service();
        service.start();
        now = now.plusSeconds(400L * 24 * 3600);
        answers.add(ok("\"v1\""));
        service.tick();
        now = now.minusSeconds(400L * 24 * 3600);
        answers.add(ok("\"v1\""));
        service.tick();
        assertEquals(2, requests.size());
        service.tick();
        assertEquals(2, requests.size());
    }

    @Test
    void theBackupIsNotTakenForTheListOfTheSavedEtag() throws IOException {
        ItemCatalogService service = service();
        service.start();
        answers.add(list(300));
        service.tick();
        now = now.plusSeconds(24 * 3600);
        answers.add(list(400));
        service.tick();
        Files.writeString(dir.resolve(ItemCatalogService.CACHE), "{\"items\":[{");
        now = Instant.now().plusSeconds(25 * 3600);
        ItemCatalogService restarted = service();
        restarted.start();
        assertEquals(300, restarted.catalog().size());
        answers.add(list(400));
        restarted.tick();
        assertEquals(Optional.empty(), requests.getLast(), "its ETag would have answered: nothing new");
        assertEquals(400, restarted.catalog().size());
    }
}
