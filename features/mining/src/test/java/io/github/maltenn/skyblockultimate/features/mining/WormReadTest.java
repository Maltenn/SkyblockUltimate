package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WormReadTest {
    private static final Vec3 HERE = new Vec3(0, 0, 0);

    private Mob mob(int id, String name, double x) {
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(name), HERE.add(x, 0, 0), Optional.empty());
    }

    @Test
    void exactKinds() {
        assertEquals(Optional.of(WormKind.WORM), WormRead.kind("Worm"));
        assertEquals(Optional.of(WormKind.SCATHA), WormRead.kind("[Lv10] Scatha"));
        for (String name : List.of("[Lvl 100] Scatha", "Water Worm", "Poisoned Water Worm", "Flaming Worm")) {
            assertTrue(WormRead.kind(name).isEmpty());
        }
    }

    @Test
    void distanceIdentityAndLooseTags() {
        var mobs = List.of(mob(1, "Worm", 12), mob(2, "Scatha", 4));
        var tags = List.of(new NameTag(3, "Scatha", HERE.add(4, 1, 0)));
        assertEquals(WormKind.SCATHA, WormRead.nearest(mobs, tags, HERE, 12, Set.of()).orElseThrow());
        assertEquals(WormKind.WORM, WormRead.nearest(mobs, tags, HERE, 12, Set.of(2)).orElseThrow());
        assertTrue(WormRead.nearest(mobs, tags, HERE, 10, Set.of(2)).isEmpty());
        assertEquals(WormKind.SCATHA, WormRead.nearest(List.of(), tags, HERE, 12, Set.of()).orElseThrow());
    }

    @Test
    void petKeys() {
        assertEquals(Optional.of(Rarity.LEGENDARY), WormRead.petRarity("SCATHA;4"));
        assertEquals(Optional.of(Rarity.RARE), WormRead.petRarity("SCATHA;2"));
        for (String key : List.of("SCATHA;99", "SCATHA;-1", "SCATHA;x", "BAL;4", "SCATHA")) {
            assertTrue(WormRead.petRarity(key).isEmpty());
        }
    }
}
