package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;

class BestiaryRankTest {
    private List<String> names(String order) {
        var page = BestiaryPageTest.page("Bestiary",
                BestiaryPageTest.item(1, "B", "Kills: 10", "Progress to Tier 2: 50%", "10/20",
                        "Overall Progress: 10%", "10/100"),
                BestiaryPageTest.item(2, "A", "Kills: 5", "Progress to Tier 2: 33%", "5/15"),
                BestiaryPageTest.item(3, "C", "Kills: 100", "Progress to Tier 2: 80%", "100/125",
                        "Overall Progress: 80%", "100/125"),
                BestiaryPageTest.item(4, "Done", "Overall Progress: 100% (MAX!)"),
                BestiaryPageTest.item(5, "Locked", "You haven't unlocked this Family yet!")).orElseThrow();
        return BestiaryRank.sorted(page.families(), order, Map.of("a", 10d, "b", 20d), true)
                .stream().map(Family::name).toList();
    }

    @Test
    void orders() {
        assertEquals(List.of("A","B","C"), names("next"));
        assertEquals(List.of("C","B","A"), names("max"));
        assertEquals(List.of("C","B","A"), names("share"));
        assertEquals(List.of("B","A","C"), names("time"));
    }
}
