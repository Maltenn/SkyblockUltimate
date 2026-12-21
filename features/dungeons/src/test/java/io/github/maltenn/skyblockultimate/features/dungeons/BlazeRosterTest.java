package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BlazeDirection.Direction.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BlazeRosterTest {
    private static Mob mob(int id, String name, long hp, long max, int x) {
        return new Mob(id, name, OptionalInt.empty(), hp < 0 ? OptionalLong.empty() : OptionalLong.of(hp),
                max < 0 ? OptionalLong.empty() : OptionalLong.of(max), false, Optional.empty(), false,
                List.of(), new Vec3(x, id, 0), Optional.empty());
    }

    @Test
    void column() {
        var mobs = new ArrayList<Mob>();
        for (int i = 10; i >= 1; i--) mobs.add(mob(i, "Blaze", i == 9 ? 1 : i, i == 5 ? -1 : i, 0));
        mobs.add(mob(11, "Blaze", 1, 1, 40));
        mobs.add(mob(12, "Blaze", -1, -1, 0));
        mobs.add(mob(13, "Smoldering Blaze", 1, 1, 0));
        var roster = new BlazeRoster();
        roster.read(mobs, BlazeRoster.NAME.compiled(), false, Optional.empty());
        assertEquals(10, roster.total());
        assertEquals(1, roster.unreadable());
        var ids = IntStream.rangeClosed(1, 10).boxed().toList();
        assertEquals(ids, roster.ordered(LOWEST_FIRST).stream().map(BlazeRoster.Entry::id).toList());
        assertEquals(ids.reversed(), roster.ordered(HIGHEST_FIRST).stream().map(BlazeRoster.Entry::id).toList());
        assertFalse(roster.tie());
    }

    @Test
    void thresholdAndTie() {
        var roster = new BlazeRoster();
        var two = List.of(mob(2, "Blaze", 2, 3, 0), mob(1, "Blaze", 3, 3, 0));
        roster.read(two, BlazeRoster.NAME.compiled(), false, Optional.empty());
        assertEquals(0, roster.left());
        roster.read(two, BlazeRoster.NAME.compiled(), true, Optional.empty());
        assertTrue(roster.tie());
        assertEquals(1, roster.ordered(HIGHEST_FIRST).getFirst().id());
        roster.kill(1);
        assertFalse(roster.tie());
    }

    @Test
    void patterns() {
        for (var pattern : List.of(BlazeRoster.NAME, BlazeOrder.PUZZLE)) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        for (String other : List.of("Smoldering Blaze", "Mutated Blaze", "Blaze Slayer", "Inferno Demonlord")) {
            assertFalse(BlazeRoster.NAME.compiled().matcher(other).find());
            assertFalse(BlazeOrder.PUZZLE.compiled().matcher(other).find());
        }
        assertFalse(BlazeRoster.NAME.compiled().matcher("blaze").matches());
        assertTrue(BlazeOrder.PUZZLE.compiled().matcher("BLAZE").matches());
    }

    @Test
    void referenceNameTagGivesBlaze() {
        // Odin BlazeSolver.kt reads "[Lv15]  Blaze 1,234/5,678❤"; the domain name group feeds BlazeRoster.NAME.
        var tag = io.github.maltenn.skyblockultimate.domain.world.MobReader.NAME.compiled()
                .matcher("[Lv15]  Blaze 1,234/5,678❤");
        assertTrue(tag.matches());
        assertTrue(BlazeRoster.NAME.compiled().matcher(tag.group("name")).matches());
        assertTrue(BlazeOrder.PUZZLE.compiled().matcher("Higher Or Lower").matches());
    }
}
