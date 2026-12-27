package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * What one feature does with a {@link SharedReading}: its alerts, its own counts and its card, called by the reading
 * whoever it runs for. Switched off, the feature is no longer {@linkplain #of here}, and the reading goes on without a
 * word. Keep one in a static field of the reading. Client thread only.
 */
@Experimental
public final class SharedListener<L> {
    private static final class Line<L> {
        private L listener;
    }

    /** One per running game. The feature that listens keeps its line alive, so an ended game is not held here. */
    private final Map<Values, WeakReference<Line<L>>> lines = Collections.synchronizedMap(new WeakHashMap<>());

    /** Call before the reading is joined, so that the first thing it reads is heard. */
    public void open(FeatureContext context, L listener) {
        Values values = context.service(Values.class);
        Line<L> line = new Line<>();
        line.listener = listener;
        lines.put(values, new WeakReference<>(line));
        context.own((Subscription) () -> line.listener = null);
    }

    /** Empty while the feature is off. */
    public Optional<L> of(Values values) {
        return Optional.ofNullable(lines.get(values)).map(WeakReference::get).map(line -> line.listener);
    }
}
