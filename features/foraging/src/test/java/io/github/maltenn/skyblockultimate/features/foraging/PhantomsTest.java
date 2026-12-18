package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PhantomsTest {
    private static final String FLAP = "minecraft:entity.phantom.flap";
    private static final String AMBIENT = "minecraft:entity.phantom.ambient";
    private static final String SWOOP = "minecraft:entity.phantom.swoop";
    private final List<Map<String, Integer>> requests = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private int open;
    private boolean ready = true;
    private long stopped = 50;

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.phantoms"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules.toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    private final Sounds fake = new Sounds() {
        @Override public boolean available() { return true; }
        @Override public Subscription watch(Set<String> ids) { throw new AssertionError(); }
        @Override public boolean quietAvailable() { return ready; }
        @Override public long quieted(Set<String> ids) {
            assertEquals(PhantomQuiet.ALL_IDS, ids);
            return stopped;
        }
        @Override public Subscription quiet(Map<String, Integer> gaps) {
            requests.add(gaps);
            open++;
            return () -> open--;
        }
    };

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.services().setSounds(fake);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void defaults(String island) {
        location(island);
        assertEquals(1, open);
        assertEquals(Map.of(FLAP, 0, AMBIENT, 4000, SWOOP, 4000), requests.getLast());
        assertTrue(values.get(Phantoms.ACTIVE).orElseThrow());
    }

    @Test void galatea() { defaults("galatea"); }
    @Test void alternateId() { defaults("foraging_2"); }
    @Test void safari() { defaults("safari"); }

    @Test
    void travel() {
        location("foraging_3");
        location("hub");
        assertTrue(requests.isEmpty());
        defaults("galatea");
        location("hub");
        assertEquals(0, open);
    }

    @Test
    void safariOff() {
        game.kernel().settings().set(Phantoms.SAFARI, false);
        location("safari");
        assertEquals(0, open);
        defaults("galatea");
    }

    @Test
    void changesReplaceRules() {
        defaults("galatea");
        var settings = game.kernel().settings();
        settings.set(Phantoms.GAP, 10L);
        assertEquals(Map.of(FLAP, 0, AMBIENT, 10000, SWOOP, 10000), requests.getLast());
        assertEquals(1, open);
        settings.set(Phantoms.CRIES, "mute");
        assertEquals(Map.of(FLAP, 0, AMBIENT, 0, SWOOP, 0), requests.getLast());
        assertEquals(1, open);
        settings.set(Phantoms.CRIES, "keep");
        settings.set(Phantoms.FLAPS, "keep");
        assertEquals(0, open);
        assertFalse(values.get(Phantoms.ACTIVE).orElseThrow());
    }

    private void counts(long expected) {
        assertEquals(expected, values.get(Phantoms.QUIETED).orElseThrow());
        assertEquals(expected, values.get(Phantoms.TOTAL).orElseThrow());
    }

    @Test
    void countsOnlySinceActivation() {
        defaults("galatea");
        counts(0);
        stopped = 57;
        game.ticks(20);
        counts(7);
        stopped = 60;
        game.ticks(20);
        counts(10);
    }

    @Test
    void unavailableStillRequestsRules() {
        ready = false;
        location("safari");
        assertEquals(1, open);
        assertFalse(values.get(Phantoms.AVAILABLE).orElseThrow());
        assertFalse(values.get(Phantoms.ACTIVE).orElseThrow());
        ready = true;
        game.ticks(20);
        assertTrue(values.get(Phantoms.ACTIVE).orElseThrow());
    }

    @Test
    void missingSource() {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "galatea", null));
        assertFalse(values.get(Phantoms.AVAILABLE).orElseThrow());
        assertFalse(values.get(Phantoms.ACTIVE).orElseThrow());
    }
}
