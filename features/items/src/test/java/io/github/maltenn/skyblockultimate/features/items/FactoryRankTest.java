package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.FactoryRank.*;

class FactoryRankTest {
    static MenuItem item(int slot, String name, String... lore) {
        return new MenuItem(slot, "paper", Optional.empty(), 1, name, List.of(lore));
    }

    static Menu menu(MenuItem... items) {
        return new Menu("chocolate_factory", "Chocolate Factory", Optional.empty(), 54, List.of(items));
    }

    static MenuItem production(String... parts) {
        var lore = new ArrayList<>(List.of("400 Chocolate per second", "Base Chocolate: 100 per second",
                "Total Multiplier: 4x"));
        lore.addAll(List.of(parts));
        return new MenuItem(1, "paper", Optional.empty(), 1, "Chocolate Production", lore);
    }

    static MenuItem bro(int level, long cost) {
        return item(2, "Rabbit Bro - [" + level + "] Employee", "produce +" + level + " Chocolate per second!",
                "Cost", cost + " Chocolate");
    }

    private static Ranking rankAt(Menu m, long balance, long active, long age) {
        var plan = plan(FactoryRead.read(m, active).orElseThrow(), true, 8);
        var wallet = new ChocolateWallet(new ChocolateRead.Factory(balance, OptionalDouble.of(400)), Instant.EPOCH, 0);
        return rank(plan, wallet, Instant.EPOCH.plusSeconds(age), 60);
    }

    @Test void paybackAndSeparateBuy() {
        var m = menu(production(), bro(14, 1200),
                item(4, "Coach Jackrabbit XX", "by granting +0.2x Chocolate per second!",
                        "UPGRADE ➜ Coach Jackrabbit XXI", "+0.21x Chocolate per second", "Cost", "350 Chocolate"),
                item(8, "Time Tower I", "by +2x for 2h.", "Cost", "1,000 Chocolate"));
        var r = rankAt(m, 400, 0, 0);
        assertEquals(List.of("Rabbit Bro 15", "Coach Jackrabbit XXI", "Time Tower II"),
                r.plan().rows().stream().map(Row::target).toList());
        assertEquals(300, r.best().payback());
        assertEquals(1, r.buyNow().gain(), 1e-9);
        assertEquals(2, r.in(r.savingFor()));
        assertEquals(2.5, r.plan().rows().getLast().gain());
        assertEquals(2, plan(r.plan().reading(), false, 8).rows().size());
        assertEquals(5, plan(r.plan().reading(), true, 4).rows().getFirst().gain());
        assertEquals("Coach Jackrabbit XXI", rankAt(m, 400, 5, 0).best().target());
    }

    @Test void temporaryProductionEndsDuringWait() {
        for (var prod : List.of(production(), production("+2x (Time Tower I)"))) {
            var m = menu(prod, bro(1, 2400), item(9, "Time Tower I", "by +2x for 1h."));
            var r = rankAt(m, 0, 4, 0);
            assertEquals(2, r.best().gain());
            assertEquals(8, r.in(r.best()));
            assertEquals(1800L, rankAt(m, 0, 4, 5).balance());
            assertEquals(3, rankAt(m, 0, 4, 5).in(r.best()));
        }
    }

    @Test void previewsUnknownAndUnread() {
        for (String preview : List.of("+231", "+1", "+900")) {
            var m = menu(production(), item(3, "Rabbit Bro - [230] Board Member", "produce +230 Chocolate per second!",
                    "PROMOTE ➜ [231] Executive", preview + " Chocolate per second", "Cost", "100 Chocolate"),
                    item(5, "Rabbit Cat - [10] Employee", "produce +80 Chocolate per second!", "Cost", "100 Chocolate"),
                    item(6, "Rabbit Mystery - Unemployed", "Cost", "100 Chocolate"));
            var r = rankAt(m, 200, 0, 0);
            assertEquals(32, r.best().gain());
            assertEquals(4, r.plan().rows().getLast().gain());
            assertEquals(preview.equals("+900"), r.plan().rows().getLast().upgrade().mismatch());
            assertEquals(1, r.plan().unread());
            assertEquals(2, r.affordable());
            var encoded = encode(r.plan().reading());
            assertEquals(r.plan().reading(), decode(encoded).orElseThrow());
            for (var bad : List.of("garbage", "v1", encoded + "|", encoded.replace("4.0", "NaN")))
                assertTrue(decode(bad).isEmpty());
        }
    }

    @Test void tiesUseNamesAndTowerStepUsesPreview() {
        var m = menu(production(), bro(14, 1200),
                item(3, "Coach Jackrabbit", "Cost", "300 Chocolate"),
                item(5, "Time Tower I", "by +2x for 1h.", "UPGRADE ➜ Time Tower II",
                        "by +2.2x for 1h.", "Cost", "750 Chocolate"));
        var r = rankAt(m, 0, 0, 0);
        assertEquals(List.of("Coach Jackrabbit I", "Rabbit Bro 15", "Time Tower II"),
                r.plan().rows().stream().map(Row::target).toList());
        assertEquals(2.5, r.plan().rows().getLast().gain());
    }

    /** 1.2M chocolate to go at 400/s is 50 minutes. Bro pays back in 30 minutes, the coach in 4 hours. */
    @Test void nothingThatPaysBackAfterThePrestigeIsBest() {
        String state = "Chocolate this Prestige: 148,800,000";
        var coach = item(4, "Coach Jackrabbit I", "by granting +0.01x Chocolate per second!", "Cost", "14,400 Chocolate");
        var m = menu(production(), bro(1, 7200), coach,
                item(3, "Chocolate Factory", state, "Requires 150M Chocolate this Prestige!"));
        var r = rankAt(m, 100_000, 0, 0);
        assertEquals(3000, r.prestigeIn());
        assertEquals("Rabbit Bro 2", r.best().target());
        assertEquals("Rabbit Bro 2", r.buyNow().target());
        assertTrue(r.late(r.plan().rows().getLast()));
        // Ready: every upgrade is gone with the click, so none is best, however many are affordable.
        var ready = rankAt(menu(production(), bro(1, 7200), coach, item(3, "Chocolate Factory III", "Click to prestige!")),
                100_000, 0, 0);
        assertTrue(ready.ready());
        assertNull(ready.best());
        assertNull(ready.buyNow());
        // Without a prestige ahead the same upgrades are ranked as before.
        assertEquals("Rabbit Bro 2", rankAt(menu(production(), bro(1, 7200), coach), 100_000, 0, 0).best().target());
    }

    @Test void capAndPrestige() {
        var m = menu(production(), bro(1, 60_000_000_001L), item(3, "Chocolate Factory",
                "Max Chocolate: 60B", "Chocolate this Prestige: 149,999,200", "Requires 150M Chocolate this Prestige!"));
        var r = rankAt(m, 59_999_999_600L, 0, 0);
        assertEquals(0, r.plan().reading().prestige().level());
        assertEquals(2, r.prestigeIn());
        assertEquals(1, r.fullIn());
        assertTrue(r.soon());
        assertFalse(rankAt(m, 0, 0, 0).soon());
        var bro = r.plan().rows().getFirst();
        assertTrue(bro.overCap());
        assertNull(r.in(bro));
        assertNull(r.best(), "it would pay back long after the prestige");
        assertEquals(60_000_000_000L, rankAt(m, 59_999_999_600L, 0, 5).balance());
        assertTrue(rankAt(menu(item(3, "Chocolate Factory III", "Click to prestige!")), 0, 0, 0).ready());
        assertFalse(FactoryRead.read(menu(item(1, "Chocolate Production", "Base Chocolate: 7,174 per second",
                "Total Multiplier: 1.399x", "20 Chocolate per second")), 0).orElseThrow().checked());
    }
}
