package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.ShopRead.*;
import static org.junit.jupiter.api.Assertions.*;

class ShopReadTest {
    static SkyblockItem item(String name, String... lines) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + name + "\"}"), name, List.of(lines), 1).orElseThrow();
    }

    private Optional<Trade> parse(String... lore) {
        return read(item("TEST", lore), Optional::of);
    }

    @Test void blocks() {
        var brass = parse("Cost", "40 Pests", "Cost:", " 1,500 Brass", "8x Enchanted Pork", "", "Click to buy!").orElseThrow();
        assertTrue(brass.available() && brass.readable());
        assertEquals(1500, brass.amount());
        assertEquals(8, brass.materials().getFirst().amount());
        assertFalse(brass.fits(Kind.ANITA));
        var medal = parse("Costs", "Gold medal x2", "Jacob's Ticket x32", "Talisman", "29.1 Coins").orElseThrow();
        assertEquals(Unit.GOLD, medal.unit());
        assertEquals(2, medal.amount());
        assertEquals(29.1, medal.coins());
        assertEquals(List.of(32L, 1L), medal.materials().stream().map(Material::amount).toList());
        assertFalse(medal.fits(Kind.SKYMART));
        assertFalse(medal.available());
        assertTrue(parse("Cost", "1 Pest").orElseThrow().fits(Kind.PESTHUNTER));
        assertTrue(parse("Cost", "250 Copper").orElseThrow().readable());
        var vacuum = parse("Cost", "40 Pests", "InfiniVacuum™ Hooverius").orElseThrow();
        assertTrue(vacuum.readable());
        assertEquals("InfiniVacuum™ Hooverius", vacuum.materials().getFirst().name());
        assertTrue(parse("Cost", "1 Coin").isEmpty());
        assertTrue(parse("1 Pest").isEmpty());
        assertTrue(parse("Cost: 5,000 Bits", "1 Pest").isEmpty());
        for (String odd : List.of("1 Pest", "100 Brass", "???", "Pork x999999999999999999999")) {
            assertFalse(parse("Cost", "1 Pest", odd).orElseThrow().readable());
        }
        assertFalse(parse("Cost", "999999999999999999999 Pests").orElseThrow().readable());
    }
}
