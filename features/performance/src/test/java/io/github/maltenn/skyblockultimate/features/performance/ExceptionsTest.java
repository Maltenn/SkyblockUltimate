package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ExceptionsTest {
    private static Mob mob(int id, String name, boolean boss, boolean own, String owner, String... lines) {
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), boss,
                Optional.ofNullable(owner), own, List.of(lines), new Vec3(0, 64, 0), Optional.empty());
    }

    @Test
    void independentReasonsAndMalformedLines() {
        var mobs = List.of(mob(1, "A", true, false, null), mob(2, "B", false, true, null),
                mob(3, "C", false, false, "Someone"), mob(4, "D", false, false, null, "", "✯ Archer"),
                mob(5, "Ice Walker", false, false, null), mob(6, "Zombie", false, false, null, "  ", "[.*?"));
        assertEquals(Set.of(1, 2, 3, 4, 5),
                Exceptions.keepIds(mobs, new Exceptions.Rules(" , wolf,  WALK , , ")));
        assertEquals(Set.of(1, 2, 3, 4), Exceptions.keepIds(mobs, new Exceptions.Rules(" , , ")));
    }

    @Test
    void glyphStarKeepsDungeonMob() {
        // Live tag since the stat icon update: the star is the Magic Find glyph (SBO DianaMobDetect.kt).
        var mobs = List.of(mob(7, "Skeleton Master", false, false, null, "\uE01A Skeleton Master 120k\u2764"));
        assertEquals(Set.of(7), Exceptions.keepIds(mobs, new Exceptions.Rules("")));
    }

    @Test
    void namesIgnoreCaseSpacingAndDuplicates() {
        assertEquals(Set.of("sam", "alex"), Exceptions.keepPlayers(" Sam, ,SAM, aLeX ,"));
        assertEquals(Set.of(), Exceptions.keepPlayers(""));
    }
}
