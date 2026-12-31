package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.data.DataFetcher.Response;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalogService;
import java.io.IOException;
import java.net.URI;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;

/**
 * What the mod's own downloads bring in a game test: always the same. A live price, a new item or a server that is down
 * must never decide whether a pull request is green. The item list is a kept copy ({@code tools/gametest/items_fixture.py}
 * makes a new one); everything else is not there, as for a player who is offline. Every section starts with the prices of
 * {@link TooltipGameTest#prices}; one that needs others sets its own.
 */
public final class FixedDownloads {
    private static final Set<String> REFUSED = ConcurrentHashMap.newKeySet();

    private FixedDownloads() {
    }

    public static Response answer(URI uri) throws IOException {
        if (uri.equals(ItemCatalogService.ITEMS)) {
            try (var file = FixedDownloads.class.getResourceAsStream("/downloads/items.json.gz")) {
                if (file == null) {
                    throw new IOException("the game test's item list is missing");
                }
                try (var list = new GZIPInputStream(file)) {
                    return new Response(200, list.readAllBytes(), Optional.empty());
                }
            }
        }
        REFUSED.add(uri.getPath().replaceAll(".*/", ""));
        throw new IOException("no live downloads in a game test: " + uri);
    }

    static String status() {
        return "item list from the kept copy, not downloaded: " + new java.util.TreeSet<>(REFUSED);
    }
}
