package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ParticlesDelegateTest {
    @Test
    void packetContract() {
        var p = new Vec3(0, 0, 0);
        assertEquals(0, new ParticleSent("a", p, p, 0, true, 1).count());
        assertThrows(NullPointerException.class, () -> new ParticleSent(null, p, p, 1, false, 1));
        assertThrows(NullPointerException.class, () -> new ParticleSent("a", null, p, 1, false, 1));
        assertThrows(NullPointerException.class, () -> new ParticleSent("a", p, null, 1, false, 1));
        assertThrows(IllegalArgumentException.class, () -> new ParticleSent("a", p, p, -1, false, 1));
    }

    @Test
    void forwardsOnlyToPacketSource(@TempDir Path folder) {
        var kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var services = new StandardServices(kernel, new ValueRegistry(kernel.clientThread()),
                widget -> () -> {}, InstantSource.system(), folder, Runnable::run, message -> fail(message));
        var view = kernel.services().get(Particles.class);
        var types = Set.of("minecraft:portal");
        assertFalse(view.sentAvailable());
        view.watchSent(types).close();
        var seen = new HashSet<String>();
        services.setParticles(new Particles() {
            public boolean available() { return false; }
            public Subscription watch(Set<String> ids) { return fail(); }
            public boolean sentAvailable() { return true; }
            public Subscription watchSent(Set<String> ids) {
                seen.addAll(ids);
                return seen::clear;
            }
        });
        assertTrue(view.sentAvailable());
        var watch = view.watchSent(types);
        assertEquals(types, seen);
        watch.close();
        assertTrue(seen.isEmpty());
    }
}
