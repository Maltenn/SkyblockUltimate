package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class SoulWatchTest {
    private final SoulWatch watch = new SoulWatch();
    private final Vec3 here = new Vec3(0, 64, 0);
    private final HeadStand head = new HeadStand(1, Optional.empty(), "hash", here, OptionalLong.of(40));

    @Test
    void textureDoesNotNeedGuessOrSpawn() {
        assertEquals("Soul", watch.update(List.of(head), Set.of("hash"), false, false, 0).getFirst().label());
    }

    @Test
    void onlyFreshCloseUnidentifiedHeadsAndRecentDeaths() {
        watch.deaths("Zombie", 12, 2100000, here.add(2.5, 0, 0), 0);
        var heads = List.of(head, new HeadStand(2, Optional.of("ITEM"), "", here, OptionalLong.of(1)),
                new HeadStand(3, Optional.empty(), "", here, OptionalLong.of(41)),
                new HeadStand(4, Optional.empty(), "", here.add(-.01, 0, 0), OptionalLong.of(1)),
                new HeadStand(5, Optional.empty(), "", here, OptionalLong.empty()));
        assertTrue(watch.update(heads, Set.of(), true, false, 0).isEmpty());
        assertTrue(watch.update(heads, Set.of(), false, true, 0).isEmpty());
        var souls = watch.update(heads, Set.of(), true, true, 2000);
        assertEquals(1, souls.size());
        assertEquals("Soul · [Lv12] Zombie · 2.1M❤", souls.getFirst().label());
        assertEquals(souls, watch.update(heads, Set.of(), true, true, 3000));
        assertTrue(watch.update(List.of(), Set.of(), true, true, 3001).isEmpty());
        assertTrue(watch.update(heads, Set.of(), true, true, 3002).isEmpty());
    }

    private HeadStand skin(int id, String texture) {
        return new HeadStand(id, Optional.empty(), texture, here, OptionalLong.of(1));
    }

    @Test
    void guessesOnlyUntilTheFirstKnownSkin() {
        var seen = new AtomicBoolean();
        var souls = new SoulWatch(seen);
        souls.deaths("Zombie", 1, 100, here, 0);
        var flare = skin(9, "c0062cc98ebda72a6a4b89783adcef2815b483a01d73ea87b3df76072a89d13b");
        assertEquals(1, souls.update(List.of(skin(1, "other"), flare), HeadSkins.SOUL, true, true, 0).size());
        var known = skin(2, "5af4035ec0dc1691778d5e95840170227eb9e3e2943bea853929ce923c5989ad");
        var both = souls.update(List.of(skin(1, "other"), known), HeadSkins.SOUL, true, true, 100);
        assertEquals(List.of(new SoulWatch.Soul(2, here, "Soul · [Lv1] Zombie · 100❤")), both);
        var next = new SoulWatch(seen);
        next.deaths("Zombie", 1, 100, here, 200);
        assertTrue(next.update(List.of(skin(3, "other")), HeadSkins.SOUL, true, true, 200).isEmpty());
    }
}
