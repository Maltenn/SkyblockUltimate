package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.NucleusProfitPatterns.PROFESSOR;
import static io.github.maltenn.skyblockultimate.features.mining.NucleusProfitPatternsTest.match;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import org.junit.jupiter.api.Test;

class NucleusCostsTest {
    private final NucleusCosts costs = new NucleusCosts();
    private final FixedPrices prices = new FixedPrices().name("KEY", "Jungle Key").bazaar("KEY", 12, 8);

    private List<String> names(String mode) {
        return costs.charge(new NucleusCosts.Config(false, false, mode, true), prices)
                .stream().map(NucleusCosts.Cost::name).toList();
    }

    @Test
    void inferOrOverride() {
        var apparatus = List.of("Precursor Apparatus");
        assertEquals(NucleusCosts.PARTS, names("auto"));
        for (int i : List.of(6, 7, 8)) {
            costs.professor(match(PROFESSOR, PROFESSOR.examples().get(i)));
            assertEquals(apparatus, names("auto"));
            assertEquals(NucleusCosts.PARTS, names("parts"));
            costs.clear();
            assertEquals(NucleusCosts.PARTS, names("auto"));
        }
        costs.professor(match(PROFESSOR, PROFESSOR.examples().getFirst()));
        costs.professor(match(PROFESSOR, PROFESSOR.examples().getLast()));
        assertEquals(NucleusCosts.PARTS, names("auto"));
        assertEquals(apparatus, names("apparatus"));
        assertTrue(names("none").isEmpty());
    }

    @Test
    void replacementAndForegoneValue() {
        var buy = costs.charge(new NucleusCosts.Config(true, true, "none", true), prices);
        assertEquals(new NucleusCosts.Cost("Jungle Key", 1, 12, true), buy.getFirst());
        assertEquals(new NucleusCosts.Cost("Goblin Egg", 1, 0, false), buy.getLast());
        var sell = costs.charge(new NucleusCosts.Config(true, false, "none", false), prices);
        assertEquals(8, sell.getFirst().value());
    }

    @Test
    void nothingIsChargedWhereNobodyTrades() {
        prices.valuation(Valuation.NPC);
        assertEquals(List.of(), costs.charge(new NucleusCosts.Config(true, true, "parts", true), prices));
    }
}
