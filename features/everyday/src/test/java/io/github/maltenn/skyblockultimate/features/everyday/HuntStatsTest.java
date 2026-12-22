package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Outcome;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Source;
import java.time.Instant;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.util.List;
import org.junit.jupiter.api.Test;

class HuntStatsTest {
    @Test
    void separatesYearsAndOutside() {
        var stats = new HuntStats();
        Instant spring = SkyblockCalendar.startOfDay(400L * 372);
        var year = stats.year(spring);
        year.eggs.merge(Source.LUNCH, 1L, Long::sum);
        year.add(new RabbitFind("Test", Rarity.RARE, Source.LUNCH, Outcome.NEW, 2, 0.003, spring));
        year.add(new RabbitFind("Test", Rarity.RARE, Source.HITMAN, Outcome.DUPLICATE, 500, 0, spring));
        year.add(new RabbitFind("Test", Rarity.RARE, Source.FACTORY, Outcome.CRUSHED, 42, 0, spring));
        var winter = spring.plusSeconds(SkyblockCalendar.YEAR_SECONDS - 1);
        stats.year(winter).add(new RabbitFind("Test", Rarity.RARE, Source.BOUGHT, Outcome.NEW, 0, 0, winter));
        assertEquals(1L, year.eggs.get(Source.LUNCH));
        assertEquals(1L, year.sources.get(Source.HITMAN));
        assertEquals(1L, year.outside.get(Source.BOUGHT));
        assertEquals(1L, year.outcomes.get("RARE/NEW"));
        assertEquals(500, year.duplicateChocolate);
        assertEquals(42, year.crushedChocolate);
        assertEquals(0.003, year.multiplier);
        stats.year(winter.plusSeconds(1));
        assertEquals(List.of(401, 402), List.copyOf(stats.years.keySet()));
        assertEquals(stats.encode(), HuntStats.decode(stats.encode()).encode());
        stats.prune(1);
        assertEquals(402, stats.years.firstKey());
    }
}
