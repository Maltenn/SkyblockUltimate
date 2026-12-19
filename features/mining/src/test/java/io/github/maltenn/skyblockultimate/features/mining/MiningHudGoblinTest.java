package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.Goblins.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MiningHudGoblinTest {
    @Test
    void raidAndPersonalRows() {
        Map<ValueKey<?>, Object> data = new HashMap<>();
        ValueReader reader = new ValueReader() {
            @Override public <T> Optional<T> get(ValueKey<T> key) {
                return Optional.ofNullable(key.type().cast(data.get(key)));
            }
        };
        data.put(RAID_SHOW, true);
        data.put(RAID_ZONE, "Goblin Burrows");
        data.put(RAID_IN_ZONE, false);
        data.put(RAID_LEFT_SECONDS, 190L);
        data.put(RAID_KILLS, 85L);
        data.put(RAID_KILLS_PER_MINUTE, 12.1);
        data.put(RAID_GOAL_LEFT, 0L);
        data.put(RAID_REMAINING, 1240L);
        data.put(RAID_PROGRESS, 0.5);
        data.put(GOBLIN_OWN_SHOW, true);
        data.put(GOBLIN_OWN, "Golden Goblin");
        data.put(GOBLIN_OWN_SECONDS, 24L);
        data.put(GOBLIN_OWN_DISTANCE, 18L);
        assertEquals(Ui.card(Element.EMPTY, List.of(
                Ui.row("Goblin Raid", "Goblin Burrows · go there", Tone.WARNING),
                Ui.row("Raid kills", "85 · 12/min · bonus ✓", Tone.SUCCESS),
                Ui.row("Goblins left", "1,240", Tone.INFO), Ui.meter(0.5f, Tone.INFO),
                Ui.row("Golden Goblin", "24s left · 18 m", Tone.ACCENT))), MiningHud.content(reader));
        data.put(RAID_IN_ZONE, true);
        assertEquals("Goblin Raid Goblin Burrows · 3m 10s left", MiningTest.plain(MiningHud.content(reader)).lines().findFirst().orElseThrow());
    }
}
