package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ItemSourcesTest {
    @Test
    void readsMobsTradesAndNpcs() {
        var sources = new ItemSources(List.of("# note",
                "M\tBig Fish\t20\tHub\tFishing Skill 5 | Water\tRAW_FISH:1:4@50%,ENCHANTMENT_LOOTING_3:1@1% per Hit,X:1@",
                "M\tFish\t0\t\t\tRAW_FISH:1:1@100%", "M\tShy\t1\tHub\t\t",
                "T\tANVIL:1\tEMERALD:25", "N\tAnn (NPC)\thub\t-1\t70\t3"));
        var fish = sources.drops("RAW_FISH:1");
        // 4 at 50% beats 1 at 100%.
        assertEquals(List.of(0, 1), fish.stream().map(ItemSources.From::mob).toList());
        var mob = sources.mobs.getFirst();
        assertTrue(mob.fished());
        assertEquals(List.of("Fishing Skill 5", "Water"), mob.needs());
        assertEquals(0.5, mob.drops().getFirst().perKill().orElseThrow());
        assertTrue(mob.drops().get(1).perKill().isEmpty());
        assertTrue(mob.drops().get(2).perKill().isEmpty());
        assertTrue(sources.mobs.get(2).drops().isEmpty());
        assertEquals(new ItemSources.Drop("EMERALD", 25, ""), sources.trades("ANVIL").getFirst().cost());
        assertEquals(new ItemSources.Npc("Ann", "hub", -1, 70, 3), sources.npc("Ann (NPC)").orElseThrow());
        assertEquals(0, sources.count("EMERALD"));
    }

    @Test
    void theBundledTableIsWhole() {
        var sources = ItemSources.bundled();
        assertTrue(sources.mobs.size() > 500);
        assertTrue(sources.count("SUMMONING_EYE") > 0);
        assertTrue(sources.count("ENCHANTMENT_PISCARY_6") > 0, "books use the recipe catalogue's ids");
        assertTrue(sources.npc("Agnes (NPC)").isPresent());
        // Moved with the new Hub: tools/recipes/build_sources.py has the source of each place.
        assertEquals(new ItemSources.Npc("Baker", "hub", -37, 69, 16), sources.npc("Baker (NPC)").orElseThrow());
        assertEquals(new ItemSources.Npc("Shen's Agent", "hub", 6, 53, -15), sources.npc("Shen's Agent (NPC)").orElseThrow());
    }
}
