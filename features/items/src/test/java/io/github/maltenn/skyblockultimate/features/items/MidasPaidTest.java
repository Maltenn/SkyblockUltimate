package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class MidasPaidTest {
    static SkyblockItem weapon(String id, double bid, double extra, String... lore) {
        var data = new HashMap<String, Object>();
        data.put("id", id);
        data.put("winning_bid", bid);
        if (extra != 0) data.put("additional_coins", extra);
        return ItemReader.read(data, "", List.of(lore), 1).orElseThrow();
    }

    @Test
    void eachCapWithBidOnly() {
        Map.of("MIDAS_SWORD", "10M", "MIDAS_STAFF", "60M", "STARRED_MIDAS_SWORD", "210M",
                "STARRED_MIDAS_STAFF", "460M").forEach((id, left) -> {
            var edit = MidasPaid.read(weapon(id, 40e6, 0, "Price paid: 40,000,000 Coins")).edit().orElseThrow();
            assertEquals(1, edit.from());
            assertEquals(1, edit.to());
            assertEquals(left + " to full bonus", edit.lines().getFirst().plain());
        });
    }

    @Test
    void onlyProvenTotalsGetAGoal() {
        for (String amount : List.of("52,000,000", "40,000,000", "", "52M", "52,000,000.5")) {
            var item = weapon("STARRED_MIDAS_SWORD", 40e6, 12e6, "Price paid: " + amount);
            var lines = MidasPaid.read(item).edit().orElseThrow().lines();
            assertEquals("Bid 40M + 12M added", lines.getFirst().plain());
            if (amount.equals("52,000,000")) assertEquals("198M to full bonus", lines.getLast().plain());
            else assertEquals(1, lines.size());
        }
    }

    @Test
    void largeBidAndFallback() {
        var large = weapon("MIDAS_STAFF", 3e9, 0, "Price paid: 3,000,000,000");
        assertEquals("Full bonus", MidasPaid.read(large).edit().orElseThrow().lines().getFirst().plain());
        var split = MidasPaid.read(weapon("MIDAS_SWORD", 40e6, 12e6));
        assertEquals("Bid 40M + 12M added", split.footer().getFirst().text());
        assertTrue(split.edit().isEmpty());
        assertTrue(MidasPaid.read(weapon("MIDAS_SWORD", 40e6, -1, "Price paid: 40,000,000")).edit().isEmpty());
    }
}
