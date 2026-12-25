package io.github.maltenn.skyblockultimate.core.trigger;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.core.CallbackGuard;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/** The {@link Triggers} service. Listeners run in the order they subscribed, on the client thread. */
public final class TriggerRegistry implements Triggers {
    private static final Id OWNER = Id.of("core.triggers");

    private final ClientThread thread;
    private final ErrorSink errors;
    private final Map<Id, List<Consumer<? super Map<String, Object>>>> byTrigger = new HashMap<>();
    private final List<TriggerListener> all = new ArrayList<>();
    private CallbackGuard guard = CallbackGuard.NONE;

    public TriggerRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = Objects.requireNonNull(thread);
        this.errors = Objects.requireNonNull(errors);
    }

    /** Wraps the listeners that subscribe from now on: the benchmark names whose they are. */
    public void guardWith(CallbackGuard value) {
        guard = Objects.requireNonNull(value);
    }

    @Override
    public void fire(Id trigger, Map<String, Object> fields) {
        thread.check("Triggers.fire");
        Objects.requireNonNull(trigger);
        Map<String, Object> copy = Map.copyOf(fields);
        for (Consumer<? super Map<String, Object>> listener : List.copyOf(byTrigger.getOrDefault(trigger, List.of()))) {
            run(trigger, () -> listener.accept(copy));
        }
        for (TriggerListener listener : List.copyOf(all)) {
            run(trigger, () -> listener.fired(trigger, copy));
        }
    }

    @Override
    public Subscription listen(Id trigger, Consumer<Map<String, Object>> listener) {
        thread.check("Triggers.listen");
        Objects.requireNonNull(listener);
        Consumer<? super Map<String, Object>> guarded = guard.guard("trigger " + trigger, listener);
        List<Consumer<? super Map<String, Object>>> list = byTrigger.computeIfAbsent(Objects.requireNonNull(trigger),
                t -> new ArrayList<>());
        list.add(guarded);
        return () -> list.remove(guarded);
    }

    @Override
    public Subscription listenAll(TriggerListener listener) {
        thread.check("Triggers.listenAll");
        all.add(Objects.requireNonNull(listener));
        return () -> all.remove(listener);
    }

    private void run(Id trigger, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            errors.report(OWNER, "trigger " + trigger, e);
        }
    }
}
