package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Owns the lifecycle of every feature: decides which are active, creates and releases their
 * resources, and switches off a feature that keeps failing.
 */
public final class FeatureManager implements ErrorSink, CallbackGuard {
    /** Errors after which a feature is switched off for the session. */
    public static final int MAX_ERRORS = 3;

    private boolean everywhere;

    private final ClientThread clientThread;
    private final SimpleEventBus bus;
    private final TickScheduler scheduler;
    private final ServiceRegistry services;
    private final FeatureToggles toggles;
    private final ErrorSink errorLog;
    private final Map<Id, Entry> entries = new LinkedHashMap<>();
    private final LongSupplier millis;
    private final List<Consumer<Id>> listeners = new ArrayList<>();

    private GameContext context = GameContext.NOWHERE;
    /** The feature being activated or called back now: whose callbacks are registered. */
    private ActiveContext running;

    public record LastError(String during, String type, String message) {}
    public record FeatureHealth(Id id, FeatureState state, int errors, Optional<LastError> lastError) {}

    /** Immutable client-thread snapshot in registration order. Messages still need scrubbing for export. */
    public List<FeatureHealth> health() {
        clientThread.check("FeatureManager.health");
        return entries.entrySet().stream().map(e -> new FeatureHealth(e.getKey(), state(e.getKey()),
                e.getValue().errors, Optional.ofNullable(e.getValue().lastError))).toList();
    }

    /** Once per transition to FAILED, including a factory or activation failure. */
    public Subscription onFailure(Consumer<Id> listener) {
        clientThread.check("FeatureManager.onFailure");
        Consumer<Id> registration = Objects.requireNonNull(listener)::accept;
        listeners.add(registration);
        return () -> {
            clientThread.check("FeatureManager.onFailure.close");
            listeners.remove(registration);
        };
    }

    public FeatureManager(
            ClientThread clientThread, SimpleEventBus bus, TickScheduler scheduler, ServiceRegistry services,
            FeatureToggles toggles, ErrorSink errorLog, List<FeatureDescriptor> features) {
        this(clientThread, bus, scheduler, services, toggles, errorLog, features, System::currentTimeMillis);
    }

    public FeatureManager(
            ClientThread clientThread, SimpleEventBus bus, TickScheduler scheduler, ServiceRegistry services,
            FeatureToggles toggles, ErrorSink errorLog, List<FeatureDescriptor> features, LongSupplier millis) {
        this.millis = Objects.requireNonNull(millis);
        this.clientThread = Objects.requireNonNull(clientThread);
        this.bus = Objects.requireNonNull(bus);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.services = Objects.requireNonNull(services);
        this.toggles = Objects.requireNonNull(toggles);
        this.errorLog = Objects.requireNonNull(errorLog);
        for (FeatureDescriptor feature : features) {
            if (entries.putIfAbsent(feature.id(), new Entry(feature)) != null) {
                throw new IllegalArgumentException("duplicate feature id: " + feature.id());
            }
        }
    }

    /** Tells the manager where the player is now, then activates and deactivates to match. */
    public void setContext(GameContext newContext) {
        clientThread.check("FeatureManager.setContext");
        context = Objects.requireNonNull(newContext);
        refresh();
    }

    /**
     * While true, every switched-on feature runs wherever the player is. The HUD editor sets it while it is
     * open (round 11), so an activity's cards can be placed from any island; features that are not for this
     * island leave again when it closes.
     */
    public void setEverywhere(boolean value) {
        clientThread.check("FeatureManager.setEverywhere");
        if (everywhere != value) {
            everywhere = value;
            refresh();
        }
    }

    /**
     * Starts every enabled feature that has not run in this game session for a moment, so that the settings screen
     * knows the cards of islands not visited yet. Costs nothing for a feature that already ran.
     */
    public void introduce() {
        introduce(Long.MAX_VALUE);
    }

    /**
     * The same, a little at a time: starts no further feature once {@code nanos} have passed. The title screen
     * calls it every tick, so that opening the settings finds the work done.
     *
     * @return whether none is left
     */
    public boolean introduce(long nanos) {
        clientThread.check("FeatureManager.introduce");
        long start = System.nanoTime();
        for (Entry entry : entries.values()) {
            if (entry.introduced || entry.failed || !toggles.isEnabled(entry.descriptor)) {
                continue;
            }
            if (System.nanoTime() - start >= nanos) {
                return false;
            }
            activate(entry);
            deactivate(entry);
            if (entry.failed) { // logged; it may still work on its own island
                entry.failed = false;
                entry.errors = 0;
            }
        }
        return true;
    }

    /** Re-evaluates every feature, for example after a setting or the kill switch changed. */
    public void refresh() {
        clientThread.check("FeatureManager.refresh");
        for (Entry entry : entries.values()) {
            if (entry.failed) {
                continue;
            }
            boolean shouldRun = toggles.isEnabled(entry.descriptor) && scopeMatches(entry);
            if (shouldRun && entry.active == null) {
                activate(entry);
            } else if (!shouldRun && entry.active != null) {
                deactivate(entry);
            }
        }
    }

    public FeatureState state(Id featureId) {
        Entry entry = entry(featureId);
        if (entry.failed) {
            return FeatureState.FAILED;
        }
        if (entry.active != null) {
            return FeatureState.ACTIVE;
        }
        return toggles.isEnabled(entry.descriptor) ? FeatureState.ENABLED : FeatureState.DISABLED;
    }

    /** Gives a failed feature another chance, for example from a button in the settings screen. */
    public void resetFailure(Id featureId) {
        clientThread.check("FeatureManager.resetFailure");
        Entry entry = entry(featureId);
        entry.failed = false;
        entry.errors = 0;
        entry.lastError = null;
        entry.lastErrorMillis = 0;
        refresh();
    }

    /** Deactivates everything, for shutdown. */
    public void shutdown() {
        clientThread.check("FeatureManager.shutdown");
        entries.values().stream().filter(e -> e.active != null).forEach(this::deactivate);
    }

    /** Callbacks registered while no feature runs belong to the game side and stay as they are. */
    @Override
    public <T> Consumer<? super T> guard(String during, Consumer<? super T> callback) {
        return running == null ? callback : running.<T>guarded(during, null, callback);
    }

    @Override
    public <T> Consumer<? super T> guard(String during, Id what, Consumer<? super T> callback) {
        return running == null ? callback : running.<T>guarded(during, what, callback);
    }

    /** Counts an error against its feature and switches the feature off when it keeps failing. */
    @Override
    public void report(Id owner, String during, Throwable error) {
        errorLog.report(owner, during, error);
        Entry entry = entries.get(owner);
        if (entry == null || entry.failed) {
            return;
        }
        recordError(entry, during, error, false);
    }

    private void recordError(Entry entry, String during, Throwable error, boolean activation) {
        if (entry.failed) return;
        String message = Objects.toString(error.getMessage(), "").lines().findFirst().orElse("");
        entry.lastError = new LastError(during, error.getClass().getSimpleName(),
                message.substring(0, Math.min(message.length(), 200)));
        entry.lastErrorMillis = millis.getAsLong();
        entry.errors++;
        if (activation || entry.errors >= MAX_ERRORS) {
            entry.failed = true;
            deactivate(entry);
            for (var listener : List.copyOf(listeners)) {
                try {
                    listener.accept(entry.descriptor.id());
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    errorLog.report(Id.of("core"), "feature failure listener", e);
                }
            }
        }
    }

    private boolean scopeMatches(Entry entry) {
        try {
            var scope = entry.descriptor.scope();
            // Another player's Garden is not made the player's own by the open HUD editor.
            return scope.matches(context) || everywhere && !scope.matches(context.visiting(false));
        } catch (RuntimeException e) {
            report(entry.descriptor.id(), "evaluating scope", e);
            return false;
        }
    }

    private void activate(Entry entry) {
        ActiveContext active = new ActiveContext(entry.descriptor.id());
        entry.active = active;
        entry.introduced = true;
        ActiveContext outer = running;
        running = active;
        Id metered = CostMeter.enter(entry.descriptor.id());
        try {
            Feature feature = Objects.requireNonNull(entry.descriptor.factory().get(), "factory returned null");
            feature.activate(active);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            // A half-activated feature must not keep half of its listeners.
            errorLog.report(entry.descriptor.id(), "activation", e);
            recordError(entry, "activation", e, true);
        } finally {
            CostMeter.leave(metered);
            running = outer;
        }
    }

    private void deactivate(Entry entry) {
        ActiveContext active = entry.active;
        entry.active = null;
        if (active != null) {
            Id metered = CostMeter.enter(entry.descriptor.id());
            try {
                active.closeAll(errorLog);
            } finally {
                CostMeter.leave(metered);
            }
        }
    }

    private Entry entry(Id featureId) {
        Entry entry = entries.get(featureId);
        if (entry == null) {
            throw new IllegalArgumentException("unknown feature: " + featureId);
        }
        return entry;
    }

    private static final class Entry {
        final FeatureDescriptor descriptor;
        ActiveContext active;
        LastError lastError;
        long lastErrorMillis;
        int errors;
        boolean failed;
        /** It has run at least once, so its cards are known. */
        boolean introduced;

        Entry(FeatureDescriptor descriptor) {
            this.descriptor = descriptor;
        }
    }

    /** The context of one activation. Everything it hands out is recorded and closed with it. */
    private final class ActiveContext implements FeatureContext {
        @Override public GameContext gameContext() { return context; }

        private final Id id;
        private final Deque<AutoCloseable> owned = new ArrayDeque<>();
        private Scheduler scopedScheduler;
        private boolean closed;

        ActiveContext(Id id) {
            this.id = id;
        }

        @Override
        public Id featureId() {
            return id;
        }

        @Override
        public <E extends Event> Subscription on(Class<E> type, EventPriority priority, Consumer<? super E> handler) {
            return own(bus.subscribe(id, type, priority, handler));
        }

        @Override
        public Scheduler scheduler() {
            if (scopedScheduler == null) {
                Scheduler raw = scheduler.scopedTo(id);
                scopedScheduler = new Scheduler() {
                    @Override
                    public Subscription after(int delayTicks, Runnable task) {
                        return own(raw.after(delayTicks, task));
                    }

                    @Override
                    public Subscription every(int periodTicks, Runnable task) {
                        return own(raw.every(periodTicks, task));
                    }
                };
            }
            return scopedScheduler;
        }

        @Override
        public <S> S service(Class<S> type) {
            S service = services.get(type);
            if (type == Alerts.class && service instanceof AlertCenter center) return type.cast(center.forFeature(id));
            return service;
        }

        /**
         * A feature's own callback: its error counts against this feature and stops nothing else.
         * Unguarded it would skip the other observers and break off whatever changed the value.
         */
        private <T> Consumer<T> guarded(String during, Id what, Consumer<? super T> callback) {
            Objects.requireNonNull(callback);
            return value -> {
                if (closed) {
                    return; // switched off by an earlier observer of the same change
                }
                ActiveContext outer = running;
                running = this;
                Id metered = CostMeter.enter(id);
                try {
                    callback.accept(value);
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    report(id, what == null ? during : during + what, e);
                } finally {
                    CostMeter.leave(metered);
                    running = outer;
                }
            };
        }

        @Override
        public <R extends AutoCloseable> R own(R resource) {
            clientThread.check("FeatureContext");
            Objects.requireNonNull(resource);
            if (closed) {
                throw new IllegalStateException("feature " + id + " is no longer active");
            }
            owned.push(resource);
            return resource;
        }

        /** Releases in reverse order of acquisition. One failing close does not stop the rest. */
        void closeAll(ErrorSink log) {
            closed = true;
            while (!owned.isEmpty()) {
                try {
                    owned.pop().close();
                } catch (Exception e) {
                    log.report(id, "releasing a resource", e);
                }
            }
        }
    }
}
