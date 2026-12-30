package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.CommissionPlaces.Source;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommissionPlacesTest {
    private static final String MINES = MiningTab.DWARVEN_MINES;
    private static final String HOLLOWS = MiningTab.CRYSTAL_HOLLOWS;

    private String place(String name, String island) {
        var target = CommissionTargets.open(List.of(name + ": 0%")).getFirst();
        return CommissionPlaces.placeFor(target, island).orElse("");
    }

    @Test
    void locationsDependOnIsland() {
        assertEquals("Lava Springs", place("Lava Springs Mithril", MINES));
        assertEquals("Great Ice Wall", place("Glacite Walker Slayer", MINES));
        assertEquals("Goblin Burrows", place("Goblin Slayer", MINES));
        assertEquals("Goblin Holdout", place("Goblin Slayer", HOLLOWS));
        assertEquals("Glacite Onyx", place("Onyx Collector", MINES));
        assertEquals("Precursor Remnants", place("Automaton Slayer", HOLLOWS));
        assertEquals("Mithril Deposits", place("Team Treasurite Member Slayer", HOLLOWS));
        assertEquals("Jungle", place("Thyst Slayer", HOLLOWS));
        for (String name : List.of("Amethyst Collector", "Hard Stone", "Chest Looter", "Goblin Raid",
                "Raffle", "Star Sentry Puncher", "Treasure Hoarder Puncher", "Mineshaft Explorer",
                "Scrap Collector", "Maniac Slayer", "Corpse Looter", "Elusive Goblin Slayer",
                "Golden Goblin Slayer", "2x Mithril Powder Collector")) {
            assertEquals("", place(name, MINES), name);
            assertEquals("", place(name, HOLLOWS), name);
        }
    }

    @Test
    void bundledMinesPlaces() {
        assertNotNull(CommissionPlaces.class.getResource("/data/mining/commission_places.LICENSE.txt"));
        var places = new CommissionPlaces(MINES, "");
        assertEquals(30, places.names().size());
        assertEquals(List.of("Dwarven Base Camp", "Royal Palace"),
                places.names().stream().filter(n -> places.spots(n).isEmpty()).toList());
        for (String name : places.names()) {
            for (var spot : places.spots(name)) {
                assertEquals(name.equals("Glacite Glacite") ? Source.DERIVED : Source.OPEN_DATA, spot.source());
                assertFalse(spot.source().own());
                // The Tunnels lie south of the Mines on the same map.
                assertEquals(name.startsWith("Glacite ") || name.equals("Lissandra"), spot.pos().z() > 235, name);
            }
            assertTrue(name.startsWith("Glacite ") || places.spots(name).size() <= 1, name);
        }
        assertEquals(new Vec3(129.5, 195, 194.5), places.spots("King").getFirst().pos());
        assertEquals(new Vec3(12.5, 128, 39.5), places.spots("Cliffside Veins").getFirst().pos());
        assertEquals(6, places.spots("Glacite Aquamarine").size());
        assertEquals(8, places.spots("Glacite Peridot").size());
        Vec3 own = new Vec3(1, 130, 2);
        assertTrue(places.learn("Cliffside Veins", own, 3000));
        assertEquals(List.of(new CommissionPlaces.Spot(own, Source.LEARNED)), places.spots("Cliffside Veins"));
    }

    @Test
    void validTableAndPriority() {
        assertEquals(0, CommissionPlaces.invalidRows());
        var places = new CommissionPlaces(HOLLOWS, "");
        assertEquals(5, places.names().size());
        for (String name : places.names()) {
            var spot = places.spots(name).getFirst();
            assertEquals(Source.DERIVED, spot.source());
            assertTrue(StructureLocations.inside(spot.pos()));
        }
        Vec3 p = new Vec3(300, 100, 300);
        assertFalse(places.learn("Jungle", p.add(-200, 0, 0), 4000));
        assertFalse(places.learn("Jungle", p, 2999));
        assertTrue(places.learn("Jungle", p, 3000));
        assertTrue(places.learn("Jungle", p.add(10, 0, 0), 3500));
        assertEquals(p.add(5, 0, 0), places.spots("Jungle").getFirst().pos());
        places.override("Jungle", p);
        assertEquals(Source.PLAYER, places.spots("Jungle").getFirst().source());
        var restored = new CommissionPlaces(HOLLOWS, "bad;crystal_hollows|Jungle|bad|4|5|3;" + places.save()
                + ";crystal_hollows|Jungle|0|0|0|1;mining_3|King|NaN|0|0|1");
        assertEquals(places.save(), restored.save());
        assertEquals(Source.LEARNED, restored.spots("Jungle").getFirst().source());
        for (int i = 2; i < 200; i++) assertTrue(restored.learn("Jungle", p, 5000));
        assertFalse(restored.learn("Jungle", p, 6000));
        assertFalse(restored.learn("Dwarven Mines", p, 6000));
    }
}
