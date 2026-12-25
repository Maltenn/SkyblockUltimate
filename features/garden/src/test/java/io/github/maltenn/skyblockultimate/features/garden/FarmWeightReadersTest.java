package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightInputs.State.*;

class FarmWeightReadersTest {
    private Menu menu(String type, String detail, String id, String name, String... lore) {
        var item = new MenuItem(4, "paper", Optional.of(id), 1, name, List.of(lore));
        return new Menu(type, detail, Optional.of(detail), 54, List.of(item));
    }

    private Map<String, FarmWeightInputs.Reading> read(Menu menu) {
        return FarmWeightReaders.menu(menu, "steve", 1);
    }

    @Test void soloAndShared() {
        assertEquals(3511280, GardenTab.number("3,511,280.1").orElseThrow());
        var solo = menu("collection_category", "Farming", "WHEAT", "Wheat", "43,649/50k");
        assertEquals(43649, read(solo).get("WHEAT").value());
        var shared = menu("collection_category", "Farming", "CACTUS", "Cactus", "Total Collected: 1,371,960",
                "Co-op Contributions:", "[MVP+] Steve: 1.4M", "[MVP+] Alex: 2.7k");
        assertEquals(APPROX, read(shared).get("CACTUS").state());
        assertEquals(1400000, read(shared).get("CACTUS").value());
        assertEquals(MISSING, FarmWeightReaders.menu(shared, "", 1).get("CACTUS").state());
        var page = menu("collection", "Cactus", "CACTUS", "Cactus", "Total Collected: 1,371,960",
                "Co-op Contributions:", "Steve: 1.4M", "[YOUTUBE] Notch: 0");
        assertEquals(KNOWN, read(page).get("CACTUS").state());
        assertEquals(1371960, read(page).get("CACTUS").value());
        assertEquals(1371960, read(page).get("profile.CACTUS").value());
        assertTrue(read(menu("collection", "Cactus", "CACTUS", "", "Total Collected: ")).isEmpty());
        for (String id : List.of("SEEDS", "FEATHER"))
            assertTrue(read(menu("collection_category", "Farming", id, "", "43,649/50k")).isEmpty());
    }

    @Test void levelAnitaAndPests() {
        assertEquals(54, read(menu("your_skills", "", "", "Farming LIV", "3,511,280.1/5.5M")).get("farming_level").value());
        assertEquals(3, read(menu("unknown", "Anita", "", "Extra Farming Fortune",
                "Permanently gain +4 Farming Fortune per tier.", "You have: +12 Farming Fortune")).get("anita_tier").value());
        assertTrue(read(menu("unknown", "Anita", "", "Extra Farming Fortune")).isEmpty());
        assertEquals(86, read(menu("bestiary", "Garden", "", "Beetle VII", "Kills: 86")).get("pest.Beetle").value());
        assertFalse(read(menu("bestiary", "The Garden", "", "Beetle VII", "Kills: 86")).isEmpty());
        assertTrue(read(menu("bestiary", "Hub", "", "Beetle VII", "Kills: 86")).isEmpty());
    }

    @Test void nonMaxedCounterAndFractionalAnita() {
        var rows = read(menu("collection_category", "Farming", "MELON", "Melon", "155,082/250k",
                "Co-op Contributions:", "Steve: 1.4M", "Alex: 2.7k"));
        assertEquals(155082, rows.get("MELON").amount());
        assertEquals(KNOWN, rows.get("MELON").state());
        assertEquals(APPROX, read(menu("unknown", "Anita", "", "Extra Farming Fortune",
                "Permanently gain +4 Farming", "You have: +13 Farming Fortune")).get("anita_tier").state());
    }

    @Test void minions() {
        var visit = new FarmWeightReaders.Visit();
        var a = menu("crafted_minions", "1/2", "", "Wheat Minion", "✔ Tier XII");
        var b = menu("crafted_minions", "2/2", "", "Cactus Minion", "✖ Tier XII");
        assertEquals(APPROX, visit.accept(a, read(a), 1).get("minion.Wheat").state());
        var all = visit.accept(b, read(b), 2);
        assertEquals(12, all.size());
        assertEquals(1, all.get("minion.Wheat").value());
        assertEquals(0, all.get("minion.Cactus").value());
        assertTrue(all.values().stream().allMatch(r -> r.state() == KNOWN));
    }
}
