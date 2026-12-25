package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.CritterKind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.features.foraging.CritterSight.Sighting;

class CritterSightTest {
    private final CritterSight sight = new CritterSight();
    private final Vec3 feet = new Vec3(0, 64, 0);
    private final Sighting fish = new Sighting(1, BIRRIES, feet.add(3, 0, 0), Optional.of(Box.block(3, 64, 0)), false);

    @Test void rememberLastReadEvenAfterBriefAbsence() {
        assertEquals(List.of(fish), sight.update(List.of(fish), 0));
        assertTrue(sight.update(List.of(fish), 25_000).isEmpty());
        sight.update(List.of(), 30_000);
        assertTrue(sight.update(List.of(fish), 35_000).isEmpty());
        assertEquals(List.of(fish), sight.update(List.of(fish), 66_000));
    }

    @Test void mergeTagButKeepDistinctBodiesAndKinds() {
        var tag = new Sighting(2, BIRRIES, fish.position().add(0, .8, 0), Optional.empty(), true);
        var leaf = new Sighting(3, HIDEONLEAF, feet.add(9, 0, 0), Optional.empty(), true);
        var other = new Sighting(4, BIRRIES, feet.add(3.5, 0, 0), Optional.of(Box.block(3, 64, 0)), false);
        assertEquals(3, sight.update(List.of(tag, leaf, other, fish, fish), 10).size());
        assertEquals(3, sight.visible().size());
        assertEquals(fish, sight.nearest(feet).orElseThrow());
        assertEquals(leaf, sight.nearest(feet, HIDEONLEAF).orElseThrow());
    }
}
