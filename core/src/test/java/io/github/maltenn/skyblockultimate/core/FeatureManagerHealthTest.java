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
}
