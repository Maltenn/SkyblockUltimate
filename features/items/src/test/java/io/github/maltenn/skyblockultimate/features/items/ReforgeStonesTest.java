package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ReforgeStones;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeParts;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReforgeStonesTest {
    @Test
    void namesAliasesAndMissingStones() {
        var prices = new FixedPrices().name("BLOOD", "Wither Blood").name("PAINT", "Presumed Gallon of Red Paint");
        assertEquals("BLOOD", ReforgeStones.stoneId("withered", prices).orElseThrow());
        assertEquals("PAINT", ReforgeStones.stoneId("bloodsoaked", prices).orElseThrow());
        for (String mod : List.of("heroic", "unknown", "ancient", "withered")) {
            var item = ItemReader.read(Map.of("id", "TEST", "modifier", mod), "Test", List.of(), 1).orElseThrow();
            var result = UpgradeParts.of(item, prices);
            int expected = mod.equals("ancient") || mod.equals("withered") ? 1 : 0;
            assertEquals(expected, result.parts().size());
            assertEquals(expected, result.unpriced());
        }
    }
}
