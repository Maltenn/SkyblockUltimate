package io.github.maltenn.skyblockultimate.domain.command;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FuzzyRankTest {
    @Test
    void tiersAndCase() {
        var rank = new FuzzyRank("ENCH dia", true);
        assertEquals(3, rank.score(FuzzyRank.key("Enchanted Diamond")));
        assertEquals(0, rank.score(FuzzyRank.key("diamond")));
        assertEquals(0, new FuzzyRank("zxqzz", true).score(FuzzyRank.key("enchanted diamond")));
        var dia = new FuzzyRank("dia", true);
        assertTrue(dia.score(FuzzyRank.key("enchanted diamond")) > dia.score(FuzzyRank.key("distant")));
        assertTrue(dia.score(FuzzyRank.key("diamond")) > dia.score(FuzzyRank.key("enchanted diamond")));
        assertTrue(dia.score(FuzzyRank.key("dia")) > dia.score(FuzzyRank.key("diamond")));
        assertTrue(dia.score(FuzzyRank.key("radiant")) > dia.score(FuzzyRank.key("distant")));
        assertEquals(0, new FuzzyRank("dia", false).score(FuzzyRank.key("enchanted diamond")));
        assertEquals(4, new FuzzyRank("dia", false).score(FuzzyRank.key("diamond")));
    }
}
