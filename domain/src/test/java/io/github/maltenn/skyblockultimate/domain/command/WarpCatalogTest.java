package io.github.maltenn.skyblockultimate.domain.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.data.IslandInfo;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class WarpCatalogTest {
    private static IslandInfo island(String id, String name, String warp) {
        return new IslandInfo(Id.of(id), name, List.of(id), List.of(), Optional.ofNullable(warp), true);
    }

    /** The islands whose warp or name changed on 2026-12-24, as the data repository has them. */
    private static final List<IslandInfo> NEW = List.of(island("gold_mine", "Golemforge", "golem"),
            island("galatea", "Galatea", "moonglade"), island("torrhus_canyon", "Torrhus Canyon", "torrhus"),
            island("crimson_isle", "Crimson Isle", "nether"), island("lotus_atoll", "Lotus Atoll", "lotus"),
            island("dark_auction", "Dark Auction", null));
    private static final List<IslandInfo> OLD = List.of(island("gold_mine", "Gold Mine", "gold"),
            island("galatea", "Galatea", "galatea"), island("crimson_isle", "Crimson Isle", "isle"));

    private static WarpCatalog find(List<WarpCatalog> rows, String word) {
        var found = rows.stream().filter(row -> row.warp().equals(word) || row.aliases().contains(word)).toList();
        assertEquals(1, found.size(), word + " in " + found);
        return found.getFirst();
    }

    @Test
    void theWordsOfTheFastTravelMenuAreKnown() {
        for (var data : List.of(List.<IslandInfo>of(), OLD, NEW)) {
            var rows = WarpCatalog.merge(data);
            assertEquals("gold_mine", find(rows, "golem").island());
            assertEquals(find(rows, "golem"), find(rows, "gold"));
            assertEquals("Coal 6", find(rows, "golem").requirement());
            assertEquals(data == OLD ? "Gold Mine" : "Golemforge", find(rows, "golem").name());
            assertEquals("galatea", find(rows, "moonglade").island());
            assertEquals(find(rows, "moonglade"), find(rows, "galatea"));
            assertEquals("crimson_isle", find(rows, "nether").island());
            assertEquals("hub", find(rows, "da").island());
            assertEquals("Hub", find(rows, "da").name());
            assertTrue(find(rows, "da").epic());
        }
        assertEquals(WarpCatalog.merge(List.of()), WarpCatalog.merge(NEW), "the mod and the data agree");
    }

    @Test
    void noWordLeadsToTwoPlaces() {
        var seen = new HashSet<String>();
        for (var row : WarpCatalog.merge(NEW)) {
            Stream.concat(Stream.of(row.warp()), row.aliases().stream()).forEach(word -> assertTrue(seen.add(word), word));
        }
        assertFalse(seen.contains(""));
    }
}
