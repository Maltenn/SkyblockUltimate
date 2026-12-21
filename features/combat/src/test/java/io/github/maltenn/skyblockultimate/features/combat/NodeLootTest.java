package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class NodeLootTest {
    private NodeLoot.Drop read(String name) {
        return NodeLoot.read(EnderNodePatternsTest.match("ENDER NODE! You found " + name + "!"));
    }

    @Test
    void amountsAndPrices() {
        assertEquals(1, read("Obsidian").amount());
        assertEquals(2500, read("1,000x X").value(name -> OptionalDouble.of(2.5)).orElseThrow());
        assertTrue(read(" endermite nest ").nest());
        var pet = read("Enderman");
        assertEquals("Enderman Pet", pet.name());
        assertTrue(pet.value(name -> fail()).isEmpty());
        assertTrue(read("Unknown").value(name -> OptionalDouble.empty()).isEmpty());
        var rune = read("◆ Magical Rune I");
        assertEquals("◆ Magical Rune I", rune.name());
        assertEquals(8, rune.value(name -> {
            assertEquals("Magical Rune I", name);
            return OptionalDouble.of(8);
        }).orElseThrow());
    }

    @Test
    void slugsAreBoundedAndDistinct() {
        var loot = new NodeLoot();
        assertEquals("drop_magical_rune_i", loot.counter("◆ Magical Rune I"));
        assertEquals("drop_magical_rune_i_2", loot.counter("Magical Rune I"));
        for (int i = 2; i < 64; i++) assertEquals("drop_" + i, loot.counter("" + i));
        assertEquals("drop_other", loot.counter("Extra"));
        assertEquals("drop_magical_rune_i", loot.counter("◆ Magical Rune I"));
    }
}
