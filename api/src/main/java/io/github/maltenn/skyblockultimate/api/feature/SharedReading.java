package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * A reading of the game that several features need, for example the slayer quest in the sidebar. Every
 * feature has its own switch, so what others depend on must not live in one of them: switched off, it would
 * silence the rest. Keep one of these in a static field, and let everyone who reads its values
 * {@link #join} when it activates. The reading runs once, on behalf of the first of them, and moves on to
 * the next when that one goes off.
 *
 * <p>The reading itself is a {@link Feature} without a switch: it only publishes values and fires triggers.
 * Cards, alerts and everything else the player switches off belong to a feature. Client thread only.
 */
@Experimental
public final class SharedReading<T extends Feature> {
    private static final class Line<T> {
        private final List<FeatureContext> joined = new ArrayList<>();
        private T running;
    }

    /** One per running game, so replays and tests stay apart. The features in a line keep it alive. */
    private final Map<Values, WeakReference<Line<T>>> lines = Collections.synchronizedMap(new WeakHashMap<>());
    private final Supplier<T> fresh;

    public SharedReading(Supplier<T> fresh) {
        this.fresh = fresh;
    }

    /** Call first in {@code activate}, so the values are there for the rest of it. */
    public void join(FeatureContext context) {
        Values values = context.service(Values.class);
        Line<T> line = line(values).orElseGet(() -> {
            Line<T> made = new Line<>();
            lines.put(values, new WeakReference<>(made));
            return made;
        });
        // Once is enough: a reading that joins another one may do so for a feature that did it itself. Twice in line,
        // a feature that ends would hand the reading on to itself.
        if (line.joined.contains(context)) return;
        line.joined.add(context);
        // Owned before what the reading owns, so its values are withdrawn when this closes.
        context.own((Subscription) () -> leave(values, line, context));
        if (line.joined.size() == 1) start(line, context);
    }

    /** The one that is running now, for a feature that knows more than the reading sees. */
    public Optional<T> running(Values values) {
        return line(values).map(line -> line.running);
    }

    private Optional<Line<T>> line(Values values) {
        return Optional.ofNullable(lines.get(values)).map(WeakReference::get);
    }

    private void start(Line<T> line, FeatureContext context) {
        T reading = fresh.get();
        reading.activate(context);
        line.running = reading;
    }

    private void leave(Values values, Line<T> line, FeatureContext context) {
        boolean first = line.joined.getFirst() == context;
        line.joined.remove(context);
        if (!first) return;
        line.running = null;
        if (line.joined.isEmpty()) {
            lines.remove(values);
            return;
        }
        // A warp closes all of them in one go: only who is still here a tick later takes over.
        FeatureContext next = line.joined.getFirst();
        next.scheduler().after(1, () -> start(line, next));
    }
}
