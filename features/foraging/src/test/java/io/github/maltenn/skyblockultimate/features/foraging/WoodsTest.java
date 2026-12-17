package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.price.PriceService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WoodsTest {
    static SkyblockItem stack(String id, int count) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void idsAndAliases() {
        var spruce = Woods.byId("LOG:1").orElseThrow();
        assertEquals("spruce", spruce.wood().type());
        assertEquals(spruce, Woods.byId(PriceService.key(stack("log:1", 1))).orElseThrow());
        var fig = Woods.byId("ENCHANTED_FIG_LOG").orElseThrow();
        assertEquals("fig", fig.wood().type());
        assertTrue(fig.enchanted());
        assertEquals("oak", Woods.byName("Oak Log").orElseThrow().wood().type());
        assertEquals(Woods.byName("Oak Log"), Woods.byName("Oak Wood"));
        assertEquals(Woods.byId("ENCHANTED_MANGROVE_LOG"), Woods.byName("Enchanted Mangrove Log"));
        assertTrue(Woods.byId("LOG:9").isEmpty());
    }
}
