package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * State that outlives a feature restart, until the game closes. Hypixel opens a new connection on
 * every island change (docs/playtests/2026-12-21.md), which withdraws all values and starts every
 * feature again with fresh fields. "Warn once" memory and running clocks belong here instead.
 */
final class AcrossWarps<T> {
    private final Map<Values, T> kept = Collections.synchronizedMap(new WeakHashMap<>());
    private final Supplier<T> fresh;

    AcrossWarps(Supplier<T> fresh) {
        this.fresh = fresh;
    }

    /** One instance per running game, so replays and tests stay apart. */
    T of(Values values) {
        return kept.computeIfAbsent(values, ignored -> fresh.get());
    }
}
