package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FeatureManagerHealthTest {
    private final Id id = Id.of("garden.timer");
    private final List<Id> logged = new ArrayList<>();

    private FeatureManager manager(Feature feature) {
        var descriptor = new FeatureDescriptor(id, Scope.islands("garden"), RulesRating.SAFE, true, () -> feature);
        return new Kernel(List.of(new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(descriptor))),
                (owner, during, error) -> logged.add(owner)).features();
    }

    @Test
    void tripsOnceUntilResetAndIsolatesListeners() {
        var manager = manager(ctx -> {});
        List<Id> calls = new ArrayList<>();
        manager.onFailure(owner -> { throw new IllegalStateException(); });
        var subscription = manager.onFailure(calls::add);
        for (int round = 1; round <= 2; round++) {
            manager.report(id, "start", new RuntimeException("first\nsecond"));
            var first = manager.health().getFirst();
            assertEquals("first", first.lastError().orElseThrow().message());
            for (int i = 1; i < FeatureManager.MAX_ERRORS; i++) {
                manager.report(id, "tick", new IllegalArgumentException("x".repeat(250)));
            }
            assertEquals(Id.of("core"), logged.getLast());
            manager.report(id, "extra", new RuntimeException());
            var health = manager.health().getFirst();
            assertEquals(FeatureState.FAILED, health.state());
            assertEquals(3, health.errors());
            assertEquals(new FeatureManager.LastError("tick", "IllegalArgumentException", "x".repeat(200)),
                    health.lastError().orElseThrow());
            assertEquals(round, calls.size());
            manager.resetFailure(id);
            assertEquals(0, manager.health().getFirst().errors());
            assertTrue(manager.health().getFirst().lastError().isEmpty());
            assertEquals(1, first.errors());
        }
        subscription.close();
    }

    @Test
    void activationFailureAlsoNotifies() {
        var manager = manager(ctx -> { throw new IllegalStateException(); });
        List<Id> calls = new ArrayList<>();
        manager.onFailure(calls::add);
        manager.setContext(GameContext.skyblock("garden"));
        assertEquals(List.of(id), calls);
        assertEquals("activation", manager.health().getFirst().lastError().orElseThrow().during());
    }

    private static final io.github.maltenn.skyblockultimate.api.value.ValueKey<String> ZONE =
            io.github.maltenn.skyblockultimate.api.value.ValueKey.of("test.zone", String.class);

    @Test
    void aFailingObserverCountsAgainstItsFeatureOnly() {
        var descriptor = new FeatureDescriptor(id, Scope.islands("garden"), RulesRating.SAFE, true,
                () -> ctx -> ctx.own(ctx.service(io.github.maltenn.skyblockultimate.api.value.Values.class)
                        .observe(ZONE, zone -> { throw new IllegalStateException("bad zone"); })));
        var kernel = new Kernel(List.of(new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(descriptor))),
                (owner, during, error) -> logged.add(owner));
        var values = new io.github.maltenn.skyblockultimate.core.value.ValueRegistry(kernel.clientThread());
        values.guardWith(kernel.features());
        kernel.services().register(io.github.maltenn.skyblockultimate.api.value.Values.class, values);
        kernel.features().setContext(GameContext.skyblock("garden"));
        List<String> seen = new ArrayList<>();
        values.observe(ZONE, zone -> seen.add(zone.orElse("")));
        var zone = values.publish(ZONE);
        zone.set("a");
        zone.set("b");
        zone.set("c");
        zone.set("d");
        assertEquals(List.of("a", "b", "c", "d"), seen, "the next observer still hears every change");
        assertEquals(List.of(id, id, id), logged);
        assertEquals(FeatureState.FAILED, kernel.features().health().getFirst().state());
    }

    /** What outlives a warp is keyed by the Values object (AcrossWarps), so it may never be a per-visit wrapper. */
    @Test
    void everyActivationGetsTheSameServices() {
        var values = io.github.maltenn.skyblockultimate.api.value.Values.class;
        List<Object> got = new ArrayList<>();
        var descriptor = new FeatureDescriptor(id, Scope.islands("garden"), RulesRating.SAFE, true, () -> ctx -> {
            got.add(ctx.service(values));
            got.add(ctx.service(io.github.maltenn.skyblockultimate.api.setting.Settings.class));
        });
        var kernel = new Kernel(List.of(new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(descriptor))),
                (owner, during, error) -> logged.add(owner));
        var registry = new io.github.maltenn.skyblockultimate.core.value.ValueRegistry(kernel.clientThread());
        kernel.services().register(values, registry);
        kernel.features().setContext(GameContext.skyblock("garden"));
        kernel.features().setContext(GameContext.skyblock("hub"));
        kernel.features().setContext(GameContext.skyblock("garden"));
        assertEquals(4, got.size());
        org.junit.jupiter.api.Assertions.assertSame(registry, got.get(0));
        org.junit.jupiter.api.Assertions.assertSame(registry, got.get(2));
        org.junit.jupiter.api.Assertions.assertSame(got.get(1), got.get(3));
    }

    /** The HUD editor starts features everywhere, but may not take a visited Garden for the player's own. */
    @Test
    void anOwnGardenFeatureRestsOnAVisitAlsoInTheEditor() {
        var descriptor = new FeatureDescriptor(id, Scope.own("garden"), RulesRating.SAFE, true, () -> ctx -> {});
        var manager = new Kernel(List.of(new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(descriptor))),
                (owner, during, error) -> logged.add(owner)).features();
        var garden = GameContext.skyblock("garden");
        manager.setContext(garden);
        assertEquals(FeatureState.ACTIVE, manager.health().getFirst().state());
        manager.setContext(garden.visiting(true));
        assertNotEquals(FeatureState.ACTIVE, manager.health().getFirst().state());
        manager.setEverywhere(true);
        assertNotEquals(FeatureState.ACTIVE, manager.health().getFirst().state());
        manager.setContext(GameContext.skyblock("hub"));
        assertEquals(FeatureState.ACTIVE, manager.health().getFirst().state());
    }
}
