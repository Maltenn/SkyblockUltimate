package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.*;
import org.junit.jupiter.api.Test;

class SlayerCleanupTagsTest {
    static final Vec3 FEET = new Vec3(0, 64, 0);

    static Mob boss(SlayerLevels line, boolean mine) {
        return new Mob(1, line.boss, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), true,
                Optional.of(mine ? "Me" : "Other"), mine, List.of(line.boss, "02:41", "1 Hit"), FEET, Optional.empty());
    }

    @Test
    void positionTextAndOwnership() {
        var line = SlayerLevels.WOLF;
        var tags = List.of(new NameTag(1, line.boss, FEET.add(1.5, 4, 0)), new NameTag(2, "02:41", FEET),
                new NameTag(3, "1 Hit", FEET), new NameTag(4, line.boss, FEET.add(1, 2, 2)),
                new NameTag(5, "other", FEET), new NameTag(6, line.boss, FEET.add(0, -1, 0)),
                new NameTag(7, line.boss, FEET.add(0, 5, 0)));
        var rules = new SlayerCleanupTags(true, true, false, Set.of());
        var other = boss(line, false);
        assertEquals(Set.of(1), rules.hidden(line, List.of(other), tags));
        assertTrue(rules.hidden(line, List.of(other, boss(line, true)), tags).isEmpty());
        var spare = new SlayerCleanupTags(true, true, false, SlayerCleanupTags.names("Alex, OTHER "));
        assertTrue(spare.hidden(line, List.of(other), tags).isEmpty());
    }

    @Test
    void observedPupOnlyOnWolfLine() {
        var catalog = new PatternCatalog();
        catalog.observed("Skyblocker EntityRenderDispatcherMixin.java (hideSvenPupNametag)", SlayerCleanupPatterns.PUP);
        assertEquals(Confidence.OBSERVED, catalog.entries().iterator().next().confidence());
        String name = SlayerCleanupPatterns.ALL.getFirst().examples().getFirst();
        var pup = new Mob(2, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.empty(), false, List.of(name), FEET, Optional.empty());
        var tags = List.of(new NameTag(8, name, FEET));
        var rules = new SlayerCleanupTags(false, true, false, Set.of());
        assertEquals(Set.of(8), rules.hidden(SlayerLevels.WOLF, List.of(pup), tags));
        assertTrue(rules.hidden(SlayerLevels.ZOMBIE, List.of(pup), tags).isEmpty());
    }

    private static Mob mob(String name, long health, long most) {
        return new Mob(3, name, OptionalInt.empty(), OptionalLong.of(health), OptionalLong.of(most),
                false, Optional.empty(), false, List.of(name), FEET, Optional.empty());
    }

    @Test
    void onlyOrdinaryMobsNobodyHitLoseTheirName() {
        var rules = new SlayerCleanupTags(false, false, true, SlayerCleanupTags.names("Crypt Ghoul"));
        for (var name : List.of("Zombie", "Crypt Ghoul", "Golden Ghoul", "Revenant Champion")) {
            assertEquals(name.equals("Zombie") ? Set.of(9) : Set.of(), rules.hidden(SlayerLevels.ZOMBIE,
                    List.of(mob(name, 200, 200)), List.of(new NameTag(9, name, FEET))), name);
        }
        assertTrue(rules.hidden(SlayerLevels.ZOMBIE, List.of(mob("Zombie", 199, 200)),
                List.of(new NameTag(9, "Zombie", FEET))).isEmpty());
    }
}
