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
}
