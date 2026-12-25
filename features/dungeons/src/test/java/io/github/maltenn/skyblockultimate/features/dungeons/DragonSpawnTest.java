package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import org.junit.jupiter.api.Test;

class DragonSpawnTest {
    static ParticleSent packet(DragonKind k) {
        return new ParticleSent(DragonSpawn.FLAME, k.spawn.add(0, 5, 0), new Vec3(2, 3, 2), 20, false, 0);
    }

    @Test void signature() {
        for (var k : DragonKind.ALL) {
            assertTrue(DragonSpawn.isSpawn(packet(k)));
            assertSame(k, DragonKind.atParticle(k.spawn.x(), k.spawn.z()));
        }
        var p = packet(DragonKind.RED);
        assertFalse(DragonSpawn.high(p));
        var high = new ParticleSent(p.type(), p.position().add(0, 8, 0), p.spread(), 20, false, 0);
        assertTrue(DragonSpawn.isSpawn(high) && DragonSpawn.high(high));
        assertFalse(DragonSpawn.isSpawn(new ParticleSent(p.type(), p.position(), p.spread(), 19, false, 0)));
        assertFalse(DragonSpawn.isSpawn(new ParticleSent(p.type(), p.position().add(0,.5,0), p.spread(), 20, false, 0)));
        assertFalse(DragonSpawn.isSpawn(new ParticleSent(p.type(), p.position(), new Vec3(2,2,2), 20, false, 0)));
        assertFalse(DragonSpawn.isSpawn(new ParticleSent(p.type(), p.position().add(.5,0,0), p.spread(), 20, false, 0)));
        assertFalse(DragonSpawn.isSpawn(new ParticleSent("minecraft:soul_fire_flame", p.position(), p.spread(), 20, false, 0)));
        assertNull(DragonKind.atParticle(60, 60));
    }
}
