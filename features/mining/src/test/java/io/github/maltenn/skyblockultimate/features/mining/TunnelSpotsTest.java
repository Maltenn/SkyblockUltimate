package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.Gem.Type.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TunnelSpotsTest {
    private static GemVein own(Gem.Type gem, int x, int y, int z) {
        return new GemVein(gem, x, y, z, x + 1, y + 1, z + 1, new Vec3(x, y, z), 3);
    }

    private static List<GemVein> lost(GemVein... own) {
        var left = TunnelSpots.unseen(List.of(own));
        return TunnelSpots.ALL.stream().filter(p -> !left.contains(p)).toList();
    }

    @Test
    void tenGemsFarEnoughApart() {
        Map<Gem.Type, Integer> count = new EnumMap<>(Gem.Type.class);
        double least = Double.MAX_VALUE;
        for (GemVein a : TunnelSpots.ALL) {
            count.merge(a.gem(), 1, Integer::sum);
            assertTrue(a.place());
            assertFalse(a.valid(), "never loaded as the player's own");
            for (GemVein b : TunnelSpots.ALL) {
                if (a != b && a.gem() == b.gem()) least = Math.min(least, a.distance(b.anchor()));
            }
        }
        assertEquals(Map.of(ONYX, 4, PERIDOT, 5, CITRINE, 4, TOPAZ, 2, RUBY, 2, AQUAMARINE, 4, SAPPHIRE, 7,
                AMETHYST, 6, JADE, 6, AMBER, 6), count);
        assertTrue(least > 2 * TunnelSpots.NEAR, "a block cannot be near two places of one gem: " + least);
    }

    @Test
    void anOwnVeinStandsForThePlaceBesideItOnly() {
        assertSame(TunnelSpots.ALL, TunnelSpots.unseen(List.of()));
        var place = lost(own(ONYX, -2, 141, 442));
        assertEquals(1, place.size());
        assertEquals(new Vec3(-1.5, 140, 437.5), place.getFirst().anchor());
        assertEquals(List.of(), lost(own(ONYX, -2, 141, 457)), "20 blocks away");
        assertEquals(List.of(), lost(own(RUBY, -2, 141, 442)), "another gem");
        // Two Peridot places lie 17 blocks apart, one above the other. A tall vein reaches both.
        assertEquals(1, lost(new GemVein(PERIDOT, -62, 133, 298, -58, 147, 300, new Vec3(-60, 140, 299), 9)).size());
        assertEquals(2, lost(own(PERIDOT, -62, 148, 300), own(PERIDOT, -58, 132, 297)).size());
    }

    @Test
    void aFullListKeepsThePlaces() {
        List<GemVein> own = new ArrayList<>();
        for (int i = 0; i < VeinBook.LIMIT; i++) own.add(own(ONYX, 1000 + 30 * i, 100, 0));
        assertEquals(TunnelSpots.ALL, TunnelSpots.unseen(own));
    }
}
