package io.github.maltenn.skyblockultimate.core.price;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MotesPriceTest {
    @Test
    void onlyPositiveNumbersAndIndependentOfCoins(@TempDir Path folder) throws Exception {
        String json = """
                {"items":[
                  {"id":"A","material":"STONE","npc_sell_price":2,"motes_sell_price":12.5},
                  {"id":"B","material":"STONE","npc_sell_price":5},
                  {"id":"C","material":"STONE","motes_sell_price":0},
                  {"id":"D","material":"STONE","motes_sell_price":"10"},
                  {"id":"E","material":"STONE","motes_sell_price":-2}]}
                """;
        ItemCatalog catalog = ItemCatalog.parse(json.getBytes(StandardCharsets.UTF_8));
        PriceService prices = new PriceService((uri, tag, limit) -> { throw new AssertionError(); },
                Optional.empty(), folder, Runnable::run, Clock.systemUTC(), () -> catalog, event -> {});
        assertTrue(ItemCatalog.EMPTY.motesSellPrice("A").isEmpty());
        assertEquals(12.5, prices.motesSell("a").orElseThrow());
        assertEquals(2, prices.npcSell("A").orElseThrow());
        assertEquals(5, prices.npcSell("B").orElseThrow());
        for (String id : List.of("B", "C", "D", "E", "UNKNOWN")) {
            assertTrue(prices.motesSell(id).isEmpty(), id);
        }
    }
}
