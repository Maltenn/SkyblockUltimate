package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class KernelTest {
    record Ping(int value) implements Event {
    }

    private static final Id GARDEN_TIMER = Id.of("garden.timer");
    private static final GameContext GARDEN = GameContext.skyblock("garden");
    private static final GameContext HUB = GameContext.skyblock("hub");

    private final List<String> log = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private final Set<Id> switchedOff = new HashSet<>();

    private Kernel kernel(FeatureDescriptor... features) {
        ModuleDescriptor module = new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(features));
        return new Kernel(
                List.of(module),
                f -> f.enabledByDefault() && !switchedOff.contains(f.id()),
                (owner, during, error) -> errors.add(owner + ": " + during));
    }

    private static FeatureDescriptor gardenFeature(Id id, Feature feature) {
        return new FeatureDescriptor(id, Scope.islands("garden"), RulesRating.SAFE, true, () -> feature);
    }

    @Test
    void featureIsActiveOnlyInsideItsScope() {
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> ctx.on(Ping.class, p -> log.add("ping " + p.value()))));
        assertEquals(FeatureState.ENABLED, kernel.features().state(GARDEN_TIMER));

        kernel.events().post(new Ping(1));
        kernel.features().setContext(GARDEN);
        assertEquals(FeatureState.ACTIVE, kernel.features().state(GARDEN_TIMER));
        kernel.events().post(new Ping(2));
        kernel.features().setContext(HUB);
        kernel.events().post(new Ping(3));

        assertEquals(List.of("ping 2"), log);
        assertFalse(kernel.events().hasSubscribers(Ping.class), "leaving the scope must release the listener");
    }

    @Test
    void everywhereRunsFeaturesOfOtherIslandsAndReleasesThemAgain() {
        switchedOff.add(Id.of("garden.off"));
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> { }), gardenFeature(Id.of("garden.off"), ctx -> { }));
        kernel.features().setContext(HUB);
        kernel.features().setEverywhere(true);
        assertEquals(FeatureState.ACTIVE, kernel.features().state(GARDEN_TIMER));
        assertFalse(kernel.features().state(Id.of("garden.off")) == FeatureState.ACTIVE, "a switched-off feature stays off");
        kernel.features().setEverywhere(false);
        assertEquals(FeatureState.ENABLED, kernel.features().state(GARDEN_TIMER));
    }

    @Test
    void introduceStartsFeaturesOfOtherIslandsOnceAndLeavesTheRunningOnesAlone() {
        Id hub = Id.of("hub.sign");
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> log.add("garden")),
                new FeatureDescriptor(hub, Scope.islands("hub"), RulesRating.SAFE, true, () -> ctx -> log.add("hub")));
        kernel.features().setContext(HUB);
        kernel.features().introduce();
        kernel.features().introduce();
        assertEquals(List.of("hub", "garden"), log);
        assertEquals(FeatureState.ENABLED, kernel.features().state(GARDEN_TIMER));
        assertEquals(FeatureState.ACTIVE, kernel.features().state(hub));
    }

    @Test
    void introduceALittleAtATimeAndAFeatureSwitchedOnLater() {
        Id later = Id.of("garden.later");
        switchedOff.add(later);
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> log.add("garden")),
                gardenFeature(later, ctx -> log.add("later")));
        assertFalse(kernel.features().introduce(0), "no time, nothing started");
        assertEquals(List.of(), log);
        assertTrue(kernel.features().introduce(Long.MAX_VALUE));
        switchedOff.clear();
        assertFalse(kernel.features().introduce(0));
        kernel.features().introduce();
        assertTrue(kernel.features().introduce(0));
        assertEquals(List.of("garden", "later"), log);
    }

    @Test
    void aFeatureThatFailsWhileIntroducedStillRunsOnItsIsland() {
        boolean[] ready = {false};
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> {
            if (!ready[0]) throw new IllegalStateException("not here");
            log.add("garden");
        }));
        kernel.features().introduce();
        assertEquals(1, errors.size());
        assertEquals(FeatureState.ENABLED, kernel.features().state(GARDEN_TIMER));
        ready[0] = true;
        kernel.features().setContext(GARDEN);
        assertEquals(FeatureState.ACTIVE, kernel.features().state(GARDEN_TIMER));
        assertEquals(List.of("garden"), log);
    }

    @Test
    void deactivationReleasesEverythingInReverseOrder() {
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> {
            ctx.own(() -> log.add("close first"));
            ctx.own(() -> log.add("close second"));
            ctx.scheduler().every(1, () -> log.add("tick"));
        }));
        kernel.features().setContext(GARDEN);
        kernel.tick();
        kernel.features().setContext(HUB);
        kernel.tick();
        kernel.tick();

        assertEquals(List.of("tick", "close second", "close first"), log);
    }

    @Test
    void eachActivationGetsAFreshInstance() {
        FeatureDescriptor descriptor = new FeatureDescriptor(
                GARDEN_TIMER, Scope.islands("garden"), RulesRating.SAFE, true, () -> {
                    log.add("created");
                    return ctx -> { };
                });
        Kernel kernel = kernel(descriptor);
        kernel.features().setContext(GARDEN);
        kernel.features().setContext(HUB);
        kernel.features().setContext(GARDEN);
        assertEquals(List.of("created", "created"), log);
    }

    @Test
    void userToggleTakesEffectOnRefresh() {
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> { }));
        kernel.features().setContext(GARDEN);
        switchedOff.add(GARDEN_TIMER);
        kernel.features().refresh();
        assertEquals(FeatureState.DISABLED, kernel.features().state(GARDEN_TIMER));
        switchedOff.clear();
        kernel.features().refresh();
        assertEquals(FeatureState.ACTIVE, kernel.features().state(GARDEN_TIMER));
    }

    @Test
    void brokenHandlerDoesNotStopOthersAndTripsTheBreaker() {
        Id broken = Id.of("garden.broken");
        Kernel kernel = kernel(
                gardenFeature(broken, ctx -> ctx.on(Ping.class, EventPriority.EARLY, p -> {
                    throw new IllegalStateException("boom");
                })),
                gardenFeature(GARDEN_TIMER, ctx -> ctx.on(Ping.class, p -> log.add("ok " + p.value()))));
        kernel.features().setContext(GARDEN);

        for (int i = 1; i <= FeatureManager.MAX_ERRORS + 2; i++) {
            kernel.events().post(new Ping(i));
        }

        assertEquals(5, log.size(), "the healthy feature saw every event");
        assertEquals(FeatureManager.MAX_ERRORS, errors.size(), "the broken feature stopped after the limit");
        assertEquals(FeatureState.FAILED, kernel.features().state(broken));
        assertEquals(FeatureState.ACTIVE, kernel.features().state(GARDEN_TIMER));

        kernel.features().resetFailure(broken);
        assertEquals(FeatureState.ACTIVE, kernel.features().state(broken));
    }

    @Test
    void failedActivationLeavesNothingBehind() {
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> {
            ctx.on(Ping.class, p -> log.add("leaked"));
            throw new IllegalStateException("boom");
        }));
        kernel.features().setContext(GARDEN);
        kernel.events().post(new Ping(1));

        assertEquals(FeatureState.FAILED, kernel.features().state(GARDEN_TIMER));
        assertTrue(log.isEmpty());
        assertEquals(List.of("garden.timer: activation"), errors);
    }

    @Test
    void handlersRunByPriorityThenSubscriptionOrder() {
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> {
            ctx.on(Ping.class, EventPriority.LATE, p -> log.add("late"));
            ctx.on(Ping.class, p -> log.add("normal 1"));
            ctx.on(Ping.class, p -> log.add("normal 2"));
            ctx.on(Ping.class, EventPriority.EARLY, p -> log.add("early"));
        }));
        kernel.features().setContext(GARDEN);
        kernel.events().post(new Ping(0));
        assertEquals(List.of("early", "normal 1", "normal 2", "late"), log);
    }

    @Test
    void schedulerRunsOnceAndRepeating() {
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, ctx -> {
            ctx.scheduler().after(2, () -> log.add("once"));
            ctx.scheduler().every(2, () -> log.add("repeat"));
        }));
        kernel.features().setContext(GARDEN);
        for (int i = 0; i < 5; i++) {
            kernel.tick();
        }
        assertEquals(List.of("once", "repeat", "repeat"), log);
    }

    @Test
    void usingTheContextAfterDeactivationFails() {
        AtomicReference<FeatureContext> kept = new AtomicReference<>();
        Kernel kernel = kernel(gardenFeature(GARDEN_TIMER, kept::set));
        kernel.features().setContext(GARDEN);
        kernel.features().setContext(HUB);
        assertThrows(IllegalStateException.class, () -> kept.get().on(Ping.class, p -> { }));
    }

    @Test
    void wrongThreadIsRejected() throws InterruptedException {
        Kernel kernel = kernel();
        AtomicBoolean rejected = new AtomicBoolean();
        Thread other = new Thread(() -> {
            try {
                kernel.events().post(new Ping(1));
            } catch (IllegalStateException e) {
                rejected.set(true);
            }
        });
        other.start();
        other.join();
        assertTrue(rejected.get());
    }

    @Test
    void moduleGraphRejectsCyclesDuplicatesAndUnknownDependencies() {
        ModuleDescriptor a = new ModuleDescriptor(Id.of("a"), Set.of(Id.of("b")), List.of());
        ModuleDescriptor b = new ModuleDescriptor(Id.of("b"), Set.of(Id.of("a")), List.of());
        ModuleDescriptor c = new ModuleDescriptor(Id.of("c"), Set.of(Id.of("missing")), List.of());
        assertThrows(IllegalArgumentException.class, () -> ModuleGraph.validateAndSort(List.of(a, b)));
        assertThrows(IllegalArgumentException.class, () -> ModuleGraph.validateAndSort(List.of(c)));
        assertThrows(IllegalArgumentException.class, () -> ModuleGraph.validateAndSort(List.of(c, c)));
    }

    @Test
    void modulesAreSortedProvidersFirst() {
        ModuleDescriptor prices = new ModuleDescriptor(Id.of("prices"), Set.of(), List.of());
        ModuleDescriptor garden = new ModuleDescriptor(Id.of("garden"), Set.of(Id.of("prices")), List.of());
        List<ModuleDescriptor> sorted = ModuleGraph.validateAndSort(List.of(garden, prices));
        assertEquals(List.of(prices, garden), sorted);
    }

    @Test
    void idsAndDescriptorsAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> Id.of("Garden.Timer"));
        assertThrows(IllegalArgumentException.class, () -> Id.of("garden..timer"));
        assertThrows(IllegalArgumentException.class, () -> Id.of(""));
        assertThrows(IllegalArgumentException.class,
                () -> new FeatureDescriptor(GARDEN_TIMER, Scope.always(), RulesRating.GREY, true, () -> ctx -> { }));
        // The one exception, by name.
        new FeatureDescriptor(Id.of("items.frequent_pets"), Scope.always(), RulesRating.GREY, true, () -> ctx -> { });
        assertThrows(IllegalArgumentException.class, () -> new GameContext(false, true, null));
    }
}
