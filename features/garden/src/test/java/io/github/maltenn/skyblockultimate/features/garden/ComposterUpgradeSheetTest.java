package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheet.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheet.Upgrade.*;
import static org.junit.jupiter.api.Assertions.*;

class ComposterUpgradeSheetTest {
    static MenuItem button(String name, String... lines) {
        return new MenuItem(3, "minecraft:clay", Optional.empty(), 1, name, List.of(lines));
    }

    static ComposterUpgradeSheet read(MenuItem... items) {
        return ComposterUpgradeSheet.read(new Menu("composter_upgrades", "Composter Upgrades",
                Optional.empty(), 54, List.of(items)));
    }

    @Test void partialAndComplete() {
        var first = read(button("Composter Speed II", " Upgrade Cost: ", " 1,400 Copper", "2x Jacob's Ticket",
                "Hoe of Greatest Tilling", "Enchanted Hay Bale x1,024", " ", "Click to upgrade!"),
                button("Fuel Cap XXV", "Upgrade Cost:", "250 Brass"), button("Multi Drop XXVI"),
                button(" "), button("Go Back"));
        assertEquals(2, first.entries().size());
        assertFalse(first.complete());
        var speed = first.entries().get(SPEED);
        assertTrue(speed.ready());
        assertEquals(new Cost(1400, List.of(new Part("Jacob's Ticket", 2), new Part("Hoe of Greatest Tilling", 1),
                new Part("Enchanted Hay Bale", 1024))), speed.cost().orElseThrow());
        assertTrue(first.entries().get(FUEL).maxed());
        assertTrue(first.entries().get(FUEL).cost().isEmpty());
        var merged = read(button("Organic Matter Cap"), button("Cost Reduction IX"),
                button("Multi Drop", "Upgrade Cost:", "250 Brass")).merge(first);
        assertTrue(merged.complete());
        assertEquals(250, merged.entries().get(MULTI).cost().orElseThrow().brass());
        assertEquals(new ComposterMath(2, 0, 25, 0, 9), merged.math());
        assertEquals(new ComposterMath(2, 1, 25, 0, 9), merged.math(MULTI));
        assertTrue(merged.entries().get(MATTER).cost().isEmpty());
    }

    @Test void invalidBlock() {
        for (String odd : List.of("???", "1x Cactus x2", "Cactus x999999999999999999999", "1,2 Brass")) {
            assertTrue(read(button("Fuel Cap", "Upgrade Cost:", "Cactus", odd)).entries().get(FUEL).cost().isEmpty());
        }
        assertTrue(read(button("Fuel Cap", "Upgrade Cost:")).entries().get(FUEL).cost().isEmpty());
    }
}
