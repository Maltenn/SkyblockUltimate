package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.VoltWatch.State;
import io.github.maltenn.skyblockultimate.features.world.VoltWatch.Volt;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class VoltWatchTest {
    private static final Vec3 ORIGIN = new Vec3(0, 64, 0);
    private final VoltWatch watch = new VoltWatch();

    private static Mob tag(int id, double x) {
        return new Mob(id, "Volt", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(), ORIGIN.add(x, 2, 0), Optional.empty());
    }

    private static HeadStand head(int id, String hash, double x, double y) {
        return new HeadStand(id, Optional.empty(), hash, ORIGIN.add(x, y, 0), OptionalLong.empty());
    }

    private Volt read(String texture, long now, double player) {
        return watch.read(List.of(tag(2, 0)), List.of(head(3, texture, 0, 0)), ORIGIN.add(player, 0, 0), now)
                .volts().getFirst();
    }

    @Test
    void pairingTransitionsAndTimeout() {
        watch.configure("Friendly = A, b, hostile=c, charging = D | e", 8, 10, true, true);
        var tags = List.of(tag(1, 0), tag(2, 2));
        var first = watch.read(tags, List.of(head(3, "a", 0, -2), head(4, "b", 1, 0), head(5, "c", 2, 0)),
                ORIGIN, 0);
        assertEquals(List.of(4, 5), first.volts().stream().map(Volt::headId).toList());
        assertEquals(State.FRIENDLY, first.volts().getFirst().state());
        assertEquals(State.HOSTILE, first.volts().getLast().state());
        var second = watch.read(tags, List.of(head(4, "e", 1, 0)), ORIGIN, 500);
        assertEquals(1, second.volts().size());
        assertEquals(List.of(new VoltWatch.Transition(4, "b", State.FRIENDLY, "e", State.CHARGING)),
                second.transitions());
        assertTrue(watch.read(tags, List.of(head(4, "d", 1, 0)), ORIGIN, 5500).transitions().isEmpty());
    }

    @Test
    void theKnownSkinsNeedNoSetting() {
        String charging = skin(State.CHARGING), friendly = skin(State.FRIENDLY), hostile = skin(State.HOSTILE);
        watch.configure("", 8, 10, true, true);
        assertEquals(State.FRIENDLY, read(friendly, 0, 0).state());
        assertFalse(read(hostile, 1000, 0).guessed(), "a known mood is no guess");
        assertTrue(read("f", 1500, 0).guessed(), "a skin nobody knows still is one");
        var volt = read(charging, 2000, 0);
        assertEquals(State.CHARGING, volt.state());
        assertEquals(10, volt.chargeLeftSeconds().orElseThrow());
        assertTrue(watch.firstWarning(volt));
        // Two strikes over a charge teach nothing new, and a skin of your own wins.
        assertFalse(watch.strike(ORIGIN, 3000).orElseThrow().learned());
        assertFalse(watch.strike(ORIGIN, 3000).orElseThrow().learned());
        watch.configure("hostile=" + charging, 8, 10, true, true);
        assertEquals(State.HOSTILE, read(charging, 4000, 0).state());
    }

    private static String skin(State state) {
        return RiftSkins.VOLT.entrySet().stream().filter(e -> e.getValue() == state).findFirst().orElseThrow().getKey();
    }

    @Test
    void walkInAndMedian() {
        watch.configure("charging=x", 8, 10, true, true);
        assertEquals(10, read("x", 0, 25).chargeLeftSeconds().orElseThrow());
        assertEquals(7, read("x", 3000, 2).chargeLeftSeconds().orElseThrow());
        read("y", 4000, 2);
        assertEquals(4, read("x", 5000, 2).chargeLeftSeconds().orElseThrow());
        assertTrue(read("x", 9000, 2).chargeLeftSeconds().isEmpty());
        read("y", 11000, 2);
        assertEquals(5, read("x", 12000, 2).chargeLeftSeconds().orElseThrow());
    }

    @Test
    void votesPersistenceLateSoundAndOverrides() {
        watch.configure("", 8, 10, true, true);
        read("x", 100, 0);
        assertTrue(watch.strike(ORIGIN.add(15, 0, 0), 150).isEmpty());
        assertFalse(watch.strike(ORIGIN, 200).orElseThrow().learned());
        read("y", 3100, 0);
        assertTrue(watch.strike(ORIGIN, 3200).orElseThrow().learned());
        watch.restore(watch.label());
        assertEquals(State.CHARGING, read("x", 4000, 0).state());
        assertEquals(3, read("x", 4000, 0).chargeLeftSeconds().orElseThrow());
        watch.configure("hostile=x", 8, 10, true, true);
        assertEquals(State.HOSTILE, read("x", 4100, 0).state());
    }
}
