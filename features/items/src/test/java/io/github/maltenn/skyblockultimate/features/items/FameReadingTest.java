package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.util.Optional;

class FameReadingTest {
    @Test
    void recordedCookie() {
        var game = new ReplayHarness();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var recording = Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));
        recording.facts().stream().filter(f -> f.tick() == 13068).forEach(f -> game.accept(f.fact()));
        var r = FameReading.read(game.kernel().services().get(SkyblockState.class).menu().orElseThrow());
        assertEquals("Councilor", r.rank());
        assertEquals(86820000, r.total());
        assertEquals("Minister", r.next());
        assertEquals(100000000, r.need());
        assertEquals(2.592, r.mult());
        assertEquals(100, r.votes());
        assertEquals(12442, r.cookie());
    }

    static FameReading read(String type, String... lines) {
        return FameReading.read(new Menu(type, "", Optional.empty(), 54, List.of(
                new MenuItem(15, "helmet", Optional.empty(), 1, "Fame Rank", List.of(lines)),
                new MenuItem(11, "diamond", Optional.empty(), 1, "Bits", List.of("Bits Multiplier: 1x")))));
    }

    @Test
    void sourcesAndThresholds() {
        var shop = read("community_shop", "Fame Rank: Attaché", "Your total: 3 Fame");
        assertEquals(-1, shop.total());
        assertEquals("Ambassador", shop.next());
        var top = read("booster_cookie", "Your rank: Paragon", "Your total: 500,000,000 Fame");
        assertEquals("", top.next());
        var state = FameState.EMPTY.read(top, "a", 10);
        assertTrue(FameLines.build(state, state.rates("a"), true).isEmpty());
        var low = read("booster_cookie", "Your rank: New Player", "Next rank: Settler", "  12,000/20k");
        assertEquals(20000, low.need());
        assertEquals(1, low.mult());
        assertEquals(20000, threshold("12,000/20.2k"));
        assertEquals(21000, threshold("12,000/21k"));
        assertEquals(20000, threshold("unrelated", "12,000/21k"));
        assertEquals(1500000, read("booster_cookie", "Your rank: Unknown", "Next rank: Other", "900,000/1.5M").need());
    }

    private long threshold(String... bar) {
        return read("booster_cookie", "Your rank: New Player", "Next rank: Settler", bar[0],
                bar.length > 1 ? bar[1] : "").need();
    }
}
