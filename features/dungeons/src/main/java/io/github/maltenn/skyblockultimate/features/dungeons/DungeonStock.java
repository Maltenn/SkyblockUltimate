package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.Optional;

/** Only trust dated, exact sack readings through the next day. */
final class DungeonStock {
    static final String KEY = "DUNGEON_CHEST_KEY";
    static final String DRAFT = "ARCHITECT_FIRST_DRAFT";
    static final long MAX_AGE = Duration.ofDays(1).toMillis();

    private DungeonStock() {}

    static Optional<SackStock.Entry> reading(Values values, String id, String name, long now) {
        return values.get(SackStock.STOCK)
                .flatMap(stock -> stock.forItem(id).or(() -> stock.forName(name).filter(e -> e.itemId().isEmpty())))
                .filter(e -> e.exact() && e.amount() >= 0 && e.readMillis() >= 0
                        && e.readMillis() <= now && now - e.readMillis() <= MAX_AGE);
    }
}
