package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.*;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FactoryReadTest {
    static Menu live(ReplayHarness game) {
        Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"))
                .facts().stream().filter(f -> f.tick() >= 10322 && f.tick() <= 10323)
                .forEach(f -> game.accept(f.fact()));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    @Test void recordedFactory() {
        var game = new ReplayHarness();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var r = FactoryRead.read(live(game), 0).orElseThrow();
        assertEquals(7174, r.base());
        assertEquals(4.424, r.multiplier());
        assertTrue(r.checked() && r.cookie());
        assertEquals(100_000_000_000L, r.cap());
        assertEquals(6, r.prestige().level());
        assertTrue(r.prestige().maxed());
        assertEquals(12, r.upgrades().size());
        int k = 0;
        for (var u : r.upgrades()) {
            assertEquals(!u.name().equals("Rabbit Barn"), u.maxed());
            switch (u.kind()) {
                case EMPLOYEE -> {
                    assertEquals(++k, u.step());
                    assertEquals(k * u.level(), u.current());
                }
                case COACH -> {
                    assertEquals(20, u.level());
                    assertEquals(.2, u.current());
                }
                case TOWER -> {
                    assertEquals(15, u.level());
                    assertEquals(2.2, u.current());
                    assertEquals(1, u.hours());
                }
                case OTHER -> {
                    if (!u.maxed()) {
                        assertEquals(190, u.level());
                        assertEquals(53_080_722, u.cost());
                    }
                }
            }
        }
        assertEquals(7, k);
        var plan = FactoryRank.plan(r, true, 8);
        assertTrue(plan.rows().isEmpty());
        var now = java.time.Instant.EPOCH;
        var wallet = new ChocolateWallet(new ChocolateRead.Factory(0, java.util.OptionalDouble.empty()), now, 0);
        var rank = FactoryRank.rank(plan, wallet, now, 60);
        var tower = FactoryCards.tooltip(rank, 38, true);
        assertTrue(tower.getFirst().text().contains("One charge: +56,818,080 chocolate"));
        assertTrue(tower.get(1).text().contains("with Cookie Buff"));
        assertEquals(r, FactoryRank.decode(FactoryRank.encode(r)).orElseThrow());
    }
}
