package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MobClass.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class MobClassTest {
    static Mob mob(int id, String name, String line) {
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.of(10), OptionalLong.of(100), false,
                Optional.empty(), false, List.of("Timer", line), new Vec3(id, 0, 0), Optional.empty());
    }

    @Test
    void priority() {
        var rules = new Rules("  Zombie , sKELEton Master  , ", 0);
        assertEquals(Kind.MINIBOSS, classify(mob(1, "Shadow Assassin", "✯ Shadow Assassin"), rules));
        assertEquals(Kind.FEL, classify(mob(2, "Fel", "✯ Fel"), rules));
        assertEquals(Kind.STARRED, classify(mob(3, "Zombie", "✯ Zombie"), rules));
        assertEquals(Kind.DANGER, classify(mob(4, "Skeleton Master", "Skeleton Master"), rules));
        var odd = mob(5, "?", "✯✯ 123 ??");
        assertEquals(Kind.NONE, classify(odd, rules));
        assertEquals(Kind.DANGER, classify(odd, new Rules("", 100)));
        assertEquals(Kind.NONE, classify(odd, new Rules("", 101)));
    }
}
