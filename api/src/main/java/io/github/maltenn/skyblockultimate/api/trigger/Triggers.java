package io.github.maltenn.skyblockultimate.api.trigger;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Named moments with fields (docs/architecture.md section 8.1): "a skill gained XP", "a chat line
 * arrived", "a quest objective was reached". Features fire them; user rules, alerts and the quest
 * system listen by name, so they work with any feature without knowing its classes.
 *
 * <p>Field values are text, whole or decimal numbers, or booleans. Used on the client thread.
 */
@Experimental
public interface Triggers {
    /** Fires a trigger now. Listeners that throw are reported and skipped. */
    void fire(Id trigger, Map<String, Object> fields);

    /** Listens to one trigger until the subscription is closed. */
    Subscription listen(Id trigger, Consumer<Map<String, Object>> listener);

    /** Listens to every trigger, for rules and the debug report. */
    Subscription listenAll(TriggerListener listener);

    @Experimental
    @FunctionalInterface
    interface TriggerListener {
        void fired(Id trigger, Map<String, Object> fields);
    }
}
