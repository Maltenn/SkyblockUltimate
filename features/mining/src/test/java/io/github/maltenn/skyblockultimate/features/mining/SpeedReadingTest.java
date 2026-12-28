package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SpeedReadingTest {
    static SkyblockItem drill(int power, int lapidary) {
        return new SkyblockItem("DRILL", Optional.empty(), "Drill", List.of("Breaking Power " + power), 1,
                Optional.empty(), "DRILL", false, Optional.empty(), 0, 0, false, Map.of("lapidary", lapidary),
                Map.of(), List.of(), Optional.empty(), Map.of());
    }

    static Hotm.Tree tree(HotmPerk.State state) {
        return new Hotm.Tree(Map.of("Professional", new HotmPerk("Professional", 140, 140, state, false, null),
                "Strong Arm", new HotmPerk("Strong Arm", 50, 100, state, false, null)));
    }

    @Test
    void bonusesByCategory() {
        var tool = Optional.of(drill(9, 5));
        assertEquals(9, SpeedReading.power(tool.orElseThrow()));
        int lapidary = SpeedReading.lapidary(tool, true);
        assertEquals(5, lapidary);
        assertEquals(0, SpeedReading.lapidary(tool, false));
        for (var row : BlockTable.ROWS) {
            long expected = row.gem().isPresent() ? 1855 :
                    List.of(BlockTable.Category.MITHRIL, BlockTable.Category.TITANIUM, BlockTable.Category.GLACITE_METAL)
                            .contains(row.category()) ? 1250 : 1000;
            assertEquals(expected, SpeedReading.effective(1000, row, 141, lapidary, 50).total(), row.name());
        }
    }

    @Test
    void perkSwitches() {
        for (String name : List.of("Professional", "Strong Arm")) {
            assertEquals(0, SpeedReading.perk(Optional.of(tree(HotmPerk.State.DISABLED)), name, true));
            assertEquals(0, SpeedReading.perk(Optional.of(tree(HotmPerk.State.ENABLED)), name, false));
            assertEquals(-1, SpeedReading.perk(Optional.empty(), name, true));
        }
    }
}
